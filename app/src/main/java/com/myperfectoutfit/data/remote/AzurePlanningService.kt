package com.myperfectoutfit.data.remote

import com.google.firebase.functions.ktx.functions
import com.google.firebase.ktx.Firebase
import com.myperfectoutfit.data.local.entities.*
import com.myperfectoutfit.data.weather.WeatherForecastResult
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AzurePlanningService @Inject constructor() {

    private val functions = Firebase.functions("us-central1")

    suspend fun generateMultiDayPlanning(
        daysCount: Int,
        startDate: Date,
        shirts: List<ShirtEntity>,
        pants: List<PantEntity>,
        shoes: List<ShoeEntity>,
        ties: List<TieEntity>,
        watches: List<WatchEntity>,
        fragrances: List<FragranceEntity>,
        jackets: List<JacketEntity>,
        bags: List<BagEntity>,
        dresses: List<DressEntity>,
        skirts: List<SkirtEntity>,
        customGarments: List<CustomGarmentEntity> = emptyList(),
        styleRules: List<StyleRuleEntity> = emptyList(),
        userInstruction: String = "",
        weather: WeatherForecastResult? = null
    ): String {
        val deviceLocale = Locale.getDefault()
        val languageName = deviceLocale.displayLanguage
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val startDateStr = sdf.format(startDate)

        // 1. RECOPILEMOS EL INVENTARIO (Simplificado para el prompt de planificación masiva)
        val inventory = StringBuilder()
        if (shirts.isNotEmpty()) inventory.append("CAMISAS: ${shirts.joinToString(", ") { "ID:${it.id}(${it.brand} ${it.primaryColor} ${it.subType})" }}\n")
        if (pants.isNotEmpty()) inventory.append("PANTALONES: ${pants.joinToString(", ") { "ID:${it.id}(${it.brand ?: ""} ${it.primaryColor} ${it.subType})" }}\n")
        if (shoes.isNotEmpty()) inventory.append("ZAPATOS: ${shoes.joinToString(", ") { "ID:${it.id}(${it.brand} ${it.color} ${it.style})" }}\n")
        if (jackets.isNotEmpty()) inventory.append("CHAQUETAS: ${jackets.joinToString(", ") { "ID:${it.id}(${it.brand ?: ""} ${it.color} ${it.type})" }}\n")
        if (ties.isNotEmpty()) inventory.append("CORBATAS: ${ties.joinToString(", ") { "ID:${it.id}(${it.colorRange} ${it.pattern})" }}\n")
        if (watches.isNotEmpty()) inventory.append("RELOJES: ${watches.joinToString(", ") { "ID:${it.id}(${it.brand} ${it.model})" }}\n")
        if (fragrances.isNotEmpty()) inventory.append("FRAGANCIAS: ${fragrances.joinToString(", ") { "ID:${it.id}(${it.brand} ${it.name})" }}\n")
        if (bags.isNotEmpty()) inventory.append("BOLSOS: ${bags.joinToString(", ") { "ID:${it.id}(${it.brand ?: ""} ${it.color} ${it.style})" }}\n")
        if (dresses.isNotEmpty()) inventory.append("VESTIDOS: ${dresses.joinToString(", ") { "ID:${it.id}(${it.brand ?: ""} ${it.color})" }}\n")
        if (skirts.isNotEmpty()) inventory.append("FALDAS: ${skirts.joinToString(", ") { "ID:${it.id}(${it.brand ?: ""} ${it.color})" }}\n")
        if (customGarments.isNotEmpty()) inventory.append("PERSONALIZADOS: ${customGarments.joinToString(", ") { "ID:${it.id}(${it.attributeValues})" }}\n")

        val rulesStr = if (styleRules.isNotEmpty()) "REGLAS DE ESTILO:\n${styleRules.joinToString("\n") { "- ${it.title}: ${it.description}" }}\n" else ""

        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            time = startDate
        }
        val weatherDaysMap = weather?.days?.associateBy { it.dateIso } ?: emptyMap()

        val datesWithWeatherList = mutableListOf<String>()
        for (i in 0 until daysCount) {
            val dateStr = sdf.format(calendar.time)
            val dayWeather = weatherDaysMap[dateStr] ?: weather?.days?.getOrNull(i)
            val weatherInfo = if (dayWeather != null) {
                "CLIMA: Mín ${dayWeather.tempMinC}°C, Máx ${dayWeather.tempMaxC}°C, ${dayWeather.condition}, Lluvia ${dayWeather.rainProbPercent}%${if (dayWeather.isHistoricalEstimate) " (Histórico)" else ""}"
            } else "CLIMA: Templado"

            datesWithWeatherList.add("- FECHA $dateStr | $weatherInfo")
            calendar.add(Calendar.DAY_OF_MONTH, 1)
        }

        val datesWithWeatherBlock = datesWithWeatherList.joinToString("\n")

        val systemInstruction = """
            Eres un Planificador de Moda experto. Tu tarea es generar una propuesta de outfit elegante y completa para cada fecha solicitada.
            IMPORTANTE: Solo puedes usar las prendas listadas en el INVENTARIO proporcionado. No inventes prendas.
            REGLAS DE FORMATO OBLIGATORIAS:
            1. NO REPITAS la misma combinación exacta en el periodo solicitado.
            2. ARMONÍA Y CLIMA: Aplica teoría del color y adapta las prendas al clima específico de cada fecha.
            3. IDIOMA: Responde SIEMPRE en $languageName.
            4. FORMATO DE SALIDA ESTRICTO (un bloque conciso por cada fecha):
               FECHA: yyyy-MM-dd
               NOTAS: Explicación fluida y elegante (2 a 3 oraciones sobre armonía de colores y adecuación al clima de este día).
               IDS: SHIRT=id, PANT=id, SHOE=id, TIE=id, WATCH=id, FRAGRANCE=id, JACKET=id, BAG=id, DRESS=id, SKIRT=id
               (Usa "null" o "NONE" si el ID no aplica).
        """.trimIndent()

        val userPrompt = """
            PLANIFICACIÓN SOLICITADA POR DÍA Y CLIMA ASOCIADO (${weather?.locationLabel ?: "Ubicación"}):
            $datesWithWeatherBlock

            INSTRUCCIÓN ESPECIAL: "$userInstruction"
            $rulesStr
            INVENTARIO:
            $inventory

            Genera OBLIGATORIAMENTE un outfit completo para CADA FECHA exacta listada arriba con su breve nota explicativa en NOTAS, respetando su clima específico, la variedad de prendas y el estilo personal.
        """.trimIndent()

        val data = mapOf(
            "systemInstruction" to systemInstruction,
            "userPrompt" to userPrompt
        )

        return try {
            val result = functions
                .getHttpsCallable("getOutfitRecommendation") // Reutilizamos la función genérica si es posible o una nueva
                .call(data)
                .await()
            
            result.data as String
        } catch (e: Exception) {
            "Error en el servidor de planificación: ${e.localizedMessage}"
        }
    }
}