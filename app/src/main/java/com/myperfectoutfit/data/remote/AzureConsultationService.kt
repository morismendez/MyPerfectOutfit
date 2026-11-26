package com.myperfectoutfit.data.remote

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.google.firebase.functions.ktx.functions
import com.google.firebase.ktx.Firebase
import com.myperfectoutfit.data.local.dao.HistoryWithDetails
import com.myperfectoutfit.data.local.dao.PlannedOutfitWithDetails
import com.myperfectoutfit.data.local.entities.*
import com.myperfectoutfit.data.local.enums.LaundryState
import kotlinx.coroutines.tasks.await
import java.io.ByteArrayOutputStream
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AzureConsultationService @Inject constructor() {

    private val functions = Firebase.functions("us-central1")

    suspend fun getStyleAdvice(
        userQuery: String,
        userName: String? = null,
        inventory: Map<String, List<Any>>,
        styleRules: List<StyleRuleEntity>,
        chatHistory: List<Pair<String, Boolean>>, // String = text, Boolean = isUser
        usageHistory: List<HistoryWithDetails> = emptyList(),
        futurePlanning: List<PlannedOutfitWithDetails> = emptyList(),
        activeSuitcases: List<SuitcaseEntity> = emptyList(),
        imageBitmap: Bitmap? = null
    ): String {
        val deviceLocale = Locale.getDefault()
        val languageName = deviceLocale.displayLanguage

        // 1. Obtener descripción visual PRIORITARIA si hay imagen con Guardrail de Visión
        val visualDescription = if (imageBitmap != null) {
            try {
                val analysisData = mapOf(
                    "systemInstruction" to """
                        Eres un analista visual de moda y vestimenta.
                        
                        REGLA DE EVALUACIÓN OBLIGATORIA:
                        1. Revisa detenidamente la imagen. Si la imagen NO muestra ropa, calzado, prendas, accesorios de moda o una persona vistiendo outfit (por ejemplo: muestra problemas matemáticos, tareas escolares, textos, facturas, documentos, vehículos, animales u objetos sin relación a la moda), DEBES RESPONDER ÚNICAMENTE CON EL TEXTO EXACTO:
                           [NON_GARMENT_IMAGE]
                           
                        2. Si la imagen SÍ muestra prendas de vestir, calzado o accesorios, describe de forma técnica y breve: tipo de prenda, color exacto, patrón y nivel de formalidad.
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

        // 2. Resumen del inventario LIMPIO de tecnicismos (al menos 30 prendas por categoría)
        val inventorySummary = StringBuilder()
        inventory.forEach { (category, items) ->
            if (items.isNotEmpty()) {
                inventorySummary.append("- $category: ${items.take(30).joinToString { getBriefDesc(it) }}\n")
            }
        }

        // 3. Resumen de Registros (Historial, Planes, Maletas)
        val logsSummary = StringBuilder("\n--- REGISTROS DE USO Y PLANES ---\n")
        
        if (usageHistory.isNotEmpty()) {
            logsSummary.append("HISTORIAL RECIENTE (Últimos outfits usados):\n")
            usageHistory.forEach { h ->
                logsSummary.append("- ${h.history.dateString}: ${getOutfitSummaryText(h)}\n")
            }
        }
        
        if (futurePlanning.isNotEmpty()) {
            logsSummary.append("\nCALENDARIO FUTURO (Próximos planes):\n")
            futurePlanning.forEach { p ->
                logsSummary.append("- ${p.plannedOutfit.dateString}: ${getPlannedSummaryText(p)}\n")
            }
        }
        
        if (activeSuitcases.isNotEmpty()) {
            logsSummary.append("\nVIAJES ACTIVOS/PRÓXIMOS:\n")
            activeSuitcases.forEach { s ->
                logsSummary.append("- ${s.tripName} (${s.startDate} al ${s.endDate})\n")
            }
        }

        val userPersonalization = if (!userName.isNullOrBlank()) {
            "El nombre del usuario es $userName. Dirígete a él de manera personalizada, cálida y distinguida por su nombre cuando sea natural (por ejemplo: '¡Hola $userName!', 'Para esta ocasión, $userName, te sugiero...')."
        } else {
            "Dirígete al usuario con cercanía, elegancia y distinción."
        }

        val systemInstruction = """
            Eres un Asesor de Imagen y Estilista Personal de lujo en la app MyPerfectOutfit. Tu lenguaje es natural, elegante, cercano y experto.
            $userPersonalization
            
            TU MISIÓN: Responder dudas de estilo basándote en el armario del usuario y su ACTIVIDAD (historial y planes). 
            
            REGLAS DE DOMINIO Y ASESORÍA:
            1. ENFOQUE DE MODA: Tu propósito es asesorar sobre moda, combinación de prendas, calzado, accesorios, perfumes, etiqueta de vestir y gestión del armario del usuario. Si el usuario realiza una pregunta ajena a la moda, responde amablemente indicando que como estilista personal te especializas en moda y su armario.
            
            REGLAS DE ORO DE ESTILO:
            1. REGISTROS: Tienes acceso al historial de uso y planes. Úsalos para responder preguntas de fechas o planes.
            2. NATURALIDAD Y PROHIBICIÓN DE IDs EN EL TEXTO: Habla como un estilista real. Está ESTRICTAMENTE PROHIBIDO incluir o escribir códigos ID (como SHIRT_1, SHOE_2) dentro de los párrafos o listas de tu mensaje. La explicación narrativa debe ser 100% fluida y humana utilizando solo nombres reales, marcas y colores.
            3. DISPONIBILIDAD: Si algo está en lavandería, menciónalo con tacto.
            4. IDIOMA: Responde SIEMPRE en $languageName sofisticado.
            
            ESTRUCTURA VISUAL Y FORMATO DE RESPUESTA:
            1. ESTRUCTURA ELEGANTE Y ESPACIADA (OBLIGATORIA):
               - Escribe con estructura impecable: párrafos bien delimitados y separados por una línea en blanco (doble salto de línea).
               - Si comienzas con un saludo, colócalo en su propia línea inicial.
               - Utiliza títulos o subtítulos claros en negrita para organizar la información (por ejemplo: **Resumen de tu calzado 👞**, **Recomendación para hoy:**, **Opciones destacadas:**).
               - CUANDO ENUMERES O LISTES PRENDAS, PERFUMES O CONSEJOS: Pon CADA elemento en una línea independiente iniciando con una viñeta con punto (• ). Está TERMINANTEMENTE PROHIBIDO poner viñetas continuas en una misma línea o párrafo corrido.
               - Ejemplo exacto de cómo debes formatear listas:
                 ¡Hola Moris!

                 **Resumen de tu calzado 👞**
                 Tienes en tu armario un total de **7 pares de zapatos**:

                 • **Kenneth Cole New York**: café oscuro
                 • **Hush Puppies**: negro
                 • **Paul Smith**: color tan (Ernest)

                 Si deseas, puedo ayudarte a elegir el par ideal según tu plan de hoy. ¿Te gustaría armar una combinación?
            2. REGLA ESTRICTA DE IMÁGENES / MOSTRAR PRENDAS DEL ARMARIO:
               - En respuestas normales de asesoría, consultas o combinaciones, NO incluyas imágenes ni el tag SUGGESTED_IDS. El usuario solo desea leer tus recomendaciones y descripciones.
               - ÚNICA EXCEPCIÓN: Si y solo si el usuario en su mensaje te pide de forma EXPLÍCITA ver la prenda, ver fotos o una referencia visual (por ejemplo: "muéstrame la camisa", "quiero verla", "enséñame fotos", "déjame ver las opciones", "muéstrame qué ponerme"), entonces y solo entonces incluye al final de todo tu mensaje, en una línea nueva e independiente:
                 SUGGESTED_IDS: SHIRT_1, SHOE_2...
                 (Usa los IDs exactos del inventario para las prendas específicas solicitadas).
               - Si el usuario NO pidió verlas expresamente, NUNCA agregues la línea SUGGESTED_IDS.
        """.trimIndent()

        val enrichedUserPrompt = if (visualDescription != null) {
            "EL USUARIO TE MUESTRA: $visualDescription\n\nPREGUNTA: $userQuery"
        } else {
            "PREGUNTA: $userQuery"
        }

        val formattedChatHistory = if (chatHistory.isNotEmpty()) {
            val recentTurns = chatHistory.takeLast(4).joinToString("\n") { (text, isUser) ->
                if (isUser) {
                    "- Usuario preguntó: ${text.take(200).trim()}"
                } else {
                    // Para el asesor, omitimos viñetas de inventario repetitivas para evitar bloat y falsos positivos
                    val cleanText = text.split("SUGGESTED_IDS:")[0].trim()
                    val linesWithoutBullets = cleanText.lines()
                        .filter { !it.trim().startsWith("•") && !it.trim().startsWith("-") }
                        .joinToString(" ")
                        .replace(Regex("""\s+"""), " ")
                        .trim()
                    val truncated = if (linesWithoutBullets.length > 200) linesWithoutBullets.take(200) + "..." else linesWithoutBullets
                    "- Asesor respondió: $truncated"
                }
            }
            "\n--- CONVERSACIÓN RECIENTE ---\n$recentTurns\n"
        } else ""

        val finalPrompt = """
            $enrichedUserPrompt
            
            --- TU CONTEXTO DEL ARMARIO Y ACTIVIDAD ---
            $inventorySummary
            $logsSummary
            ${if (styleRules.isNotEmpty()) "REGLAS DE ESTILO: " + styleRules.joinToString { it.description } else ""}
            $formattedChatHistory
        """.trimIndent()

        val data = mapOf(
            "systemInstruction" to systemInstruction,
            "userPrompt" to finalPrompt
        )

        return try {
            val result = functions
                .getHttpsCallable("getOutfitRecommendation")
                .call(data)
                .await()
            
            result.data as String
        } catch (e: Exception) {
            Log.e("AzureConsultationService", "Error en getStyleAdvice: ${e.message}", e)
            if (e.message?.contains("content management policy", ignoreCase = true) == true) {
                if (Locale.getDefault().language == "es")
                    "Tu consulta o las prendas mencionadas activaron las políticas de seguridad de la IA. Por favor intenta reformular tu pregunta con otras palabras."
                else
                    "Your request triggered the AI content safety policy. Please try rephrasing your question."
            } else {
                if (Locale.getDefault().language == "es")
                    "Lo siento, he tenido un problema al analizar tu estilo. ¿Podrías intentarlo de nuevo?"
                else
                    "Sorry, I had a problem analyzing your style. Could you please try again?"
            }
        }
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