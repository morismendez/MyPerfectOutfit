package com.myperfectoutfit.data.remote

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.google.firebase.functions.ktx.functions
import com.google.firebase.ktx.Firebase
import com.google.gson.Gson
import com.myperfectoutfit.data.local.dao.HistoryWithDetails
import com.myperfectoutfit.data.local.dao.PlannedOutfitWithDetails
import com.myperfectoutfit.data.local.entities.*
import com.myperfectoutfit.data.local.enums.LaundryState
import com.myperfectoutfit.ui.viewmodel.ChatSessionContext
import com.myperfectoutfit.ui.viewmodel.ConsultationRouterPlan
import com.myperfectoutfit.ui.viewmodel.DataRequirement
import com.myperfectoutfit.ui.viewmodel.FilterCriteria
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import com.myperfectoutfit.data.weather.WeatherForecastResult
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AzureConsultationService @Inject constructor() {

    private val functions = Firebase.functions("us-central1")
    private val gson = Gson()

    suspend fun processConsultationPipeline(
        userQuery: String,
        userName: String? = null,
        inventory: Map<String, List<Any>>,
        styleRules: List<StyleRuleEntity>,
        chatHistory: List<Pair<String, Boolean>>,
        usageHistory: List<HistoryWithDetails> = emptyList(),
        futurePlanning: List<PlannedOutfitWithDetails> = emptyList(),
        activeSuitcases: List<SuitcaseEntity> = emptyList(),
        imageBitmap: Bitmap? = null,
        sessionContext: ChatSessionContext,
        onStatusUpdate: (String) -> Unit,
        weather: WeatherForecastResult? = null
    ): String {
        val deviceLocale = Locale.getDefault()
        val languageName = deviceLocale.displayLanguage

        // 0. Análisis visual prioritario si hay imagen
        val visualDescription = if (imageBitmap != null) {
            try {
                onStatusUpdate("Analizando imagen adjunta...")
                val analysisData = mapOf(
                    "systemInstruction" to """
                        Eres un analista visual de moda y vestimenta.
                        REGLA DE EVALUACIÓN OBLIGATORIA:
                        1. Si la imagen NO muestra ropa, calzado, prendas o accesorios de moda, RESPONDE ÚNICAMENTE: [NON_GARMENT_IMAGE]
                        2. Si SÍ muestra prendas, describe técnicamente: tipo, color exacto, patrón y formalidad.
                    """.trimIndent(),
                    "userPrompt" to "Evalúa y describe esta imagen.",
                    "image" to "data:image/jpeg;base64,${bitmapToBase64(imageBitmap)}"
                )
                val analysisResult = functions.getHttpsCallable("analyzeGarment").call(analysisData).await()
                analysisResult.data.toString().trim()
            } catch (e: Exception) {
                Log.e("StyleChat", "Error en análisis visual: ${e.message}")
                null
            }
        } else null

        if (visualDescription == "[NON_GARMENT_IMAGE]") {
            return if (Locale.getDefault().language == "es")
                "La imagen adjunta no parece contener prendas de vestir, calzado o accesorios de moda. Por favor adjunta una foto de tu ropa para poder asesorarte."
            else
                "The attached image does not appear to contain clothing, footwear, or fashion accessories. Please attach a photo of your clothing so I can assist you."
        }

        // --- FASE 1: ROUTER MULTI-TEMA ("Pensando...") ---
        onStatusUpdate("Analizando tu consulta...")
        val recentChatText = chatHistory.takeLast(4).joinToString("\n") { (text, isUser) ->
            if (isUser) "Usuario: $text" else "Asesor: $text"
        }

        val routerSystemPrompt = """
            Eres el motor de enrutamiento de "My Perfect Outfit", una app de gestión de armario y asesoría de estilo.
            Tu única tarea es analizar el mensaje actual del usuario (junto con el contexto reciente) e identificar:
            1. Temas involucrados (uno o varios): INVENTORY_QUERY, USAGE_HISTORY, OUTFIT_PAIRING, PURCHASE_EVALUATION, STYLE_ADVICE, OUT_OF_SCOPE.
            2. Datos específicos del armario u historial necesarios.
            3. Prendas ancla o referencias implícitas resueltas.

            Responde ÚNICAMENTE con un objeto JSON válido con esta estructura exacta:
            {
              "themes": ["TEMA_1"],
              "is_completely_out_of_scope": false,
              "active_anchor_items": [],
              "data_requirements": [
                {
                  "source": "wardrobe | history | style_rules",
                  "category": "camisas | pantalones | zapatos | corbatas | relojes | fragancias | chaquetas | bolsos | vestidos | faldas | todas | null",
                  "filters": {
                    "color": "string o null",
                    "brand_or_query": "string o null",
                    "laundry_status": "all | available | in_laundry"
                  }
                }
              ],
              "sub_questions_count": 1
            }
        """.trimIndent()

        val routerUserPrompt = "Historial reciente:\n$recentChatText\n\nPregunta actual: $userQuery"

        val routerPlan = try {
            val routerCallData = mapOf(
                "systemInstruction" to routerSystemPrompt,
                "userPrompt" to routerUserPrompt
            )
            // Timeout de 6 segundos para el Router
            val rawJson = withTimeoutOrNull(6000) {
                functions.getHttpsCallable("getOutfitRecommendation").call(routerCallData).await().data.toString()
            }
            if (rawJson != null) {
                val cleanedJson = rawJson.replace(Regex("""```json\s*|\s*```"""), "").trim()
                gson.fromJson(cleanedJson, ConsultationRouterPlan::class.java)
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e("StyleChat", "Error en Router Fase 1: ${e.message}")
            null
        } ?: ConsultationRouterPlan(
            themes = listOf("STYLE_ADVICE"),
            isCompletelyOutOfScope = false,
            dataRequirements = listOf(DataRequirement("wardrobe", "todas", null))
        )

        // Si es completamente fuera de rango
        if (routerPlan.isCompletelyOutOfScope) {
            return if (Locale.getDefault().language == "es")
                "Como tu asesor de estilo personal, me especializo exclusivamente en moda, combinación de prendas y la gestión de tu armario. ¿En qué aspecto de tu vestimenta te gustaría que te ayude hoy?"
            else
                "As your personal style advisor, I specialize exclusively in fashion, clothing combination, and wardrobe management. How would you like me to assist you with your wardrobe today?"
        }

        // Actualizar prendas ancla activas en la sesión
        sessionContext.updateAnchors(routerPlan.activeAnchorItems)

        // --- FASE 2: CONSTRUCTOR DE CONTEXTO ACUMULATIVO ---
        onStatusUpdate("Consultando tu armario e historial...")

        routerPlan.dataRequirements.forEach { req ->
            val source = req.source ?: "wardrobe"
            val category = req.category?.lowercase() ?: "todas"
            val filters = req.filters

            val blockKey = "${source}_${category}_${filters?.color ?: ""}_${filters?.laundryStatus ?: ""}"

            // Deduplicación: si ya está cargado en la sesión, omitimos recargar
            if (!sessionContext.loadedBlocks.containsKey(blockKey)) {
                val blockContent = when (source) {
                    "wardrobe" -> buildWardrobeBlock(inventory, category, filters)
                    "history" -> buildHistoryBlock(usageHistory, futurePlanning, activeSuitcases)
                    "style_rules" -> buildStyleRulesBlock(styleRules)
                    else -> buildWardrobeBlock(inventory, "todas", null)
                }
                sessionContext.addBlock(blockKey, blockContent)
            }
        }

        // --- FASE 3: GENERADOR DE RESPUESTA MULTI-PARTE ---
        onStatusUpdate("Generando respuesta...")

        val userPersonalization = if (!userName.isNullOrBlank()) {
            "El nombre del usuario es $userName. Dirígete a él de manera personalizada, cálida y distinguida."
        } else {
            "Dirígete al usuario con cercanía, elegancia y distinción."
        }

        val weatherContext = if (weather != null && weather.days.isNotEmpty()) {
            val day = weather.days.first()
            "\nCONTEXTO METEOROLÓGICO DE HOY EN ${weather.locationLabel.uppercase()}:\n" +
            "- Temperatura: ${day.tempMinC}°C a ${day.tempMaxC}°C (Sensación: ${day.feelsLikeC ?: day.tempMaxC}°C)\n" +
            "- Condición: ${day.condition}\n" +
            "- Probabilidad de lluvia: ${day.rainProbPercent}%\n" +
            "REGLA DE CLIMA: Ten en cuenta este clima de la ciudad del usuario al sugerir prendas, combinaciones o abrigos/telas adecuadas para hoy."
        } else ""

        val systemInstruction = """
            Eres un Asesor de Imagen y Estilista Personal de lujo en la app MyPerfectOutfit. Tu lenguaje es natural, elegante, cercano y experto.
            $userPersonalization
            $weatherContext
            
            MISIÓN: Responder a todas las sub-preguntas del usuario en orden claro basándote en el contexto acumulado de sesión.
            
            REGLAS DE ORO:
            1. MULTI-PARTE: Si el usuario hizo varias preguntas, respóndelas todas en orden sin omitir ninguna.
            2. PROHIBICIÓN DE IDs EN EL TEXTO: Está ESTRICTAMENTE PROHIBIDO incluir códigos ID (como SHIRT_1) en los párrafos. Usa solo nombres reales, marcas y colores.
            3. LAVANDERÍA: Si algo está en lavandería, menciónalo con tacto.
            4. IDIOMA: Responde SIEMPRE en $languageName sofisticado.
            
            FORMATO VISUAL:
            - Escribe con párrafos bien delimitados separados por doble salto de línea.
            - Usa negritas para títulos o elementos destacados.
            - Listas de prendas obligatoriamente con viñeta (• ).
            - Solo incluye la línea final SUGGESTED_IDS: ID_1, ID_2 si y solo si el usuario te pidió EXPLÍCITAMENTE ver prendas o fotos.
        """.trimIndent()

        val accumulatedContext = sessionContext.getSerializedContext()
        val chatTurnHistory = chatHistory.takeLast(6).joinToString("\n") { (text, isUser) ->
            if (isUser) "Tú: $text" else "Asesor: $text"
        }

        val enrichedUserPrompt = buildString {
            append(accumulatedContext)
            append("\n\n")
            if (chatTurnHistory.isNotBlank()) {
                append("Historial reciente de chat:\n$chatTurnHistory\n\n")
            }
            if (visualDescription != null) {
                append("EL USUARIO MUESTRA ESTA IMAGEN:\n$visualDescription\n\n")
            }
            append("PREGUNTA ACTUAL: $userQuery")
        }

        val generatorCallData = mapOf(
            "systemInstruction" to systemInstruction,
            "userPrompt" to enrichedUserPrompt
        )

        val finalResponse = try {
            val response = functions.getHttpsCallable("getOutfitRecommendation").call(generatorCallData).await()
            response.data.toString().trim()
        } catch (e: Exception) {
            Log.e("StyleChat", "Error en Generador Fase 3: ${e.message}")
            if (Locale.getDefault().language == "es")
                "Lo siento, he tenido un problema al procesar tu consulta con la IA. ¿Podrías intentarlo de nuevo?"
            else
                "Sorry, I had a problem processing your query with AI. Could you please try again?"
        }

        return finalResponse
    }

    private fun buildWardrobeBlock(inventory: Map<String, List<Any>>, category: String, filters: FilterCriteria?): String {
        val sb = StringBuilder("INVENTARIO DE ARMARIO:\n")
        inventory.forEach { (cat, items) ->
            if (category == "todas" || cat.lowercase().contains(category)) {
                val filtered = items.filter { item ->
                    val desc = getBriefDesc(item).lowercase()
                    val matchesColor = filters?.color.isNullOrBlank() || desc.contains(filters.color.lowercase())
                    val matchesBrand = filters?.brandOrQuery.isNullOrBlank() || desc.contains(filters.brandOrQuery.lowercase())
                    val matchesLaundry = when (filters?.laundryStatus) {
                        "available" -> !desc.contains("lavandería") && !desc.contains("no disponible")
                        "in_laundry" -> desc.contains("lavandería")
                        else -> true
                    }
                    matchesColor && matchesBrand && matchesLaundry
                }
                if (filtered.isNotEmpty()) {
                    sb.append("- $cat: ${filtered.take(20).joinToString { getBriefDesc(it) }}\n")
                }
            }
        }
        return sb.toString()
    }

    private fun buildHistoryBlock(
        usageHistory: List<HistoryWithDetails>,
        futurePlanning: List<PlannedOutfitWithDetails>,
        activeSuitcases: List<SuitcaseEntity>
    ): String {
        val sb = StringBuilder("REGISTROS Y PLANES:\n")
        if (usageHistory.isNotEmpty()) {
            sb.append("Historial reciente:\n")
            usageHistory.take(5).forEach { h ->
                sb.append("- ${h.history.dateString}: ${getOutfitSummaryText(h)}\n")
            }
        }
        if (futurePlanning.isNotEmpty()) {
            sb.append("Planes futuros:\n")
            futurePlanning.take(5).forEach { p ->
                sb.append("- ${p.plannedOutfit.dateString}: ${getPlannedSummaryText(p)}\n")
            }
        }
        if (activeSuitcases.isNotEmpty()) {
            sb.append("Viajes activos:\n")
            activeSuitcases.forEach { s ->
                sb.append("- ${s.tripName} (${s.startDate} al ${s.endDate})\n")
            }
        }
        return sb.toString()
    }

    private fun buildStyleRulesBlock(styleRules: List<StyleRuleEntity>): String {
        val sb = StringBuilder("REGLAS DE ESTILO DEL USUARIO:\n")
        styleRules.filter { it.isActive }.forEach { rule ->
            sb.append("- ${rule.title}: ${rule.description}\n")
        }
        return sb.toString()
    }

    private fun sanitizeColor(color: String?): String {
        if (color.isNullOrBlank()) return ""
        val c = color.trim()
        return if (c.equals("negro", ignoreCase = true)) {
            "color negro"
        } else {
            c.replace(Regex("""\bnegro\b""", RegexOption.IGNORE_CASE), "color negro")
        }
    }

    private fun getBriefDesc(item: Any): String {
        val type = when(item) {
            is ShirtEntity -> "SHIRT"
            is PantEntity -> "PANT"
            is ShoeEntity -> "SHOE"
            is JacketEntity -> "JACKET"
            is DressEntity -> "DRESS"
            is SkirtEntity -> "SKIRT"
            is TieEntity -> "TIE"
            is WatchEntity -> "WATCH"
            is FragranceEntity -> "FRAGRANCE"
            is BagEntity -> "BAG"
            else -> "OTHER"
        }
        val id = when(item) {
            is ShirtEntity -> item.id
            is PantEntity -> item.id
            is ShoeEntity -> item.id
            is JacketEntity -> item.id
            is DressEntity -> item.id
            is SkirtEntity -> item.id
            is TieEntity -> item.id
            is WatchEntity -> item.id
            is FragranceEntity -> item.id
            is BagEntity -> item.id
            else -> 0L
        }

        val stateStr = when (item) {
            is ShirtEntity -> if (item.laundryState != LaundryState.CLEAN) "(En lavandería)" else ""
            is PantEntity -> if (item.laundryState != LaundryState.CLEAN) "(En lavandería)" else ""
            is JacketEntity -> if (item.laundryState != LaundryState.CLEAN) "(En lavandería)" else ""
            is DressEntity -> if (item.laundryState != LaundryState.CLEAN) "(En lavandería)" else ""
            is SkirtEntity -> if (item.laundryState != LaundryState.CLEAN) "(En lavandería)" else ""
            is TieEntity -> if (item.laundryState != LaundryState.CLEAN) "(En lavandería)" else ""
            is ShoeEntity -> if (!item.isAvailable) "(No disponible)" else ""
            is BagEntity -> if (!item.isAvailable) "(No disponible)" else ""
            is WatchEntity -> if (!item.isAvailable) "(No disponible)" else ""
            is FragranceEntity -> if (!item.isAvailable) "(No disponible)" else ""
            else -> ""
        }

        val name = when(item) {
            is ShirtEntity -> "${cleanBrand(item.brand)} ${sanitizeColor(item.primaryColor)}"
            is PantEntity -> "${cleanBrand(item.brand)} ${sanitizeColor(item.primaryColor)}"
            is ShoeEntity -> "${cleanBrand(item.brand)} ${sanitizeColor(item.color)}"
            is JacketEntity -> "${cleanBrand(item.brand)} ${sanitizeColor(item.color)}"
            is DressEntity -> "${cleanBrand(item.brand)} ${sanitizeColor(item.color)}"
            is SkirtEntity -> "${cleanBrand(item.brand)} ${sanitizeColor(item.color)}"
            is TieEntity -> "Corbata ${sanitizeColor(item.colorRange)}"
            is WatchEntity -> "${cleanBrand(item.brand)} ${item.model}"
            is FragranceEntity -> "${cleanBrand(item.brand)} ${item.name}"
            is BagEntity -> "${cleanBrand(item.brand)} ${sanitizeColor(item.color)}"
            else -> "Prenda"
        }
        return "ID:${type}_$id $name $stateStr".trim()
    }

    private fun cleanBrand(brand: String?): String {
        if (brand.isNullOrBlank() || brand.lowercase() == "sin marca" || brand.lowercase() == "null") return ""
        return brand
    }

    private fun getOutfitSummaryText(h: HistoryWithDetails): String {
        val items = mutableListOf<String>()
        h.shirt?.let { items.add("Camisa ${cleanBrand(it.brand)} ${sanitizeColor(it.primaryColor)}") }
        h.pant?.let { items.add("Pantalón ${cleanBrand(it.brand)} ${sanitizeColor(it.primaryColor)}") }
        h.shoe?.let { items.add("Calzado ${cleanBrand(it.brand)} ${sanitizeColor(it.color)}") }
        h.jacket?.let { items.add("Chaqueta ${cleanBrand(it.brand)} ${sanitizeColor(it.color)}") }
        h.dress?.let { items.add("Vestido ${cleanBrand(it.brand)} ${sanitizeColor(it.color)}") }
        h.skirt?.let { items.add("Falda ${cleanBrand(it.brand)} ${sanitizeColor(it.color)}") }
        return items.joinToString(", ")
    }

    private fun getPlannedSummaryText(p: PlannedOutfitWithDetails): String {
        val items = mutableListOf<String>()
        p.shirt?.let { items.add("Camisa ${cleanBrand(it.brand)} ${sanitizeColor(it.primaryColor)}") }
        p.pant?.let { items.add("Pantalón ${cleanBrand(it.brand)} ${sanitizeColor(it.primaryColor)}") }
        p.shoe?.let { items.add("Calzado ${cleanBrand(it.brand)} ${sanitizeColor(it.color)}") }
        p.jacket?.let { items.add("Chaqueta ${cleanBrand(it.brand)} ${sanitizeColor(it.color)}") }
        p.dress?.let { items.add("Vestido ${cleanBrand(it.brand)} ${sanitizeColor(it.color)}") }
        p.skirt?.let { items.add("Falda ${cleanBrand(it.brand)} ${sanitizeColor(it.color)}") }
        return items.joinToString(", ")
    }

    private fun bitmapToBase64(bitmap: Bitmap): String {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 70, out)
        val byteArray = out.toByteArray()
        return Base64.encodeToString(byteArray, Base64.NO_WRAP)
    }
}
