package com.myperfectoutfit.data.weather

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DirectWeatherDataSource @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    suspend fun fetchForecast(
        query: String,
        startDateIso: String?,
        endDateIso: String?,
        horizon: ForecastHorizon
    ): WeatherForecastResult? = withContext(Dispatchers.IO) {
        try {
            val datePath = if (!startDateIso.isNullOrBlank() && !endDateIso.isNullOrBlank() && startDateIso != endDateIso) {
                "$startDateIso/$endDateIso"
            } else if (!startDateIso.isNullOrBlank()) {
                startDateIso
            } else {
                "today"
            }

            val encodedQuery = URLEncoder.encode(query, "UTF-8")
            val urlString = "https://weather.visualcrossing.com/VisualCrossingWebServices/rest/services/timeline/$encodedQuery/$datePath?unitGroup=metric&include=days&contentType=json"
            val url = URL(urlString)

            val connection = url.openConnection() as HttpURLConnection
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Android; MyPerfectOutfit)")
            connection.connectTimeout = 7000
            connection.readTimeout = 7000

            if (connection.responseCode == 200) {
                val responseStr = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(responseStr)

                val resolvedAddress = json.optString("resolvedAddress", "")
                val isCoords = resolvedAddress.matches(Regex("^-?\\d+(\\.\\d+)?,-?\\d+(\\.\\d+)?$"))
                val finalLabel = if (!isCoords && resolvedAddress.isNotBlank()) resolvedAddress else query

                val daysArray = json.optJSONArray("days")
                val daysList = mutableListOf<DailyForecast>()

                if (daysArray != null) {
                    for (i in 0 until daysArray.length()) {
                        val d = daysArray.getJSONObject(i)
                        val datetime = d.optString("datetime", "")
                        val tempMin = d.optDouble("tempmin", 15.0)
                        val tempMax = d.optDouble("tempmax", 25.0)
                        val feelsLike = if (d.has("feelslike") && !d.isNull("feelslike")) d.getDouble("feelslike") else null
                        val rainProb = d.optInt("precipprob", 0)
                        val precip = d.optDouble("precip", 0.0)
                        val windSpeed = d.optDouble("windspeed", 0.0)
                        val rawConditions = d.optString("conditions", "Despejado")

                        daysList.add(
                            DailyForecast(
                                dateIso = datetime,
                                tempMinC = tempMin,
                                tempMaxC = tempMax,
                                feelsLikeC = feelsLike,
                                rainProbPercent = rainProb,
                                precipMm = precip,
                                windKmh = windSpeed,
                                condition = translateCondition(rawConditions),
                                isHistoricalEstimate = false,
                                sourceLabel = "Visual Crossing"
                            )
                        )
                    }
                }

                val now = System.currentTimeMillis()
                val ttlMs = when (horizon) {
                    ForecastHorizon.DAILY -> (2.5 * 60 * 60 * 1000).toLong()
                    ForecastHorizon.MULTI_DAY_RANGE -> (8.0 * 60 * 60 * 1000).toLong()
                    ForecastHorizon.TRIP_RANGE -> (24.0 * 60 * 60 * 1000).toLong()
                }

                return@withContext WeatherForecastResult(
                    locationLabel = finalLabel,
                    horizon = horizon,
                    startDateIso = startDateIso ?: daysList.firstOrNull()?.dateIso ?: "",
                    endDateIso = endDateIso ?: daysList.lastOrNull()?.dateIso ?: "",
                    days = daysList,
                    fetchedAtMs = now,
                    expiresAtMs = now + ttlMs,
                    isFromCache = false,
                    hasHistoricalEstimate = false
                )
            } else {
                Log.e("DirectWeatherDataSource", "HTTP error ${connection.responseCode}: ${connection.responseMessage}")
            }
        } catch (e: Exception) {
            Log.e("DirectWeatherDataSource", "Direct weather fetch error: ${e.message}", e)
        }
        null
    }

    private fun translateCondition(condition: String): String {
        val locale = Locale.getDefault()
        if (locale.language == "es") {
            val lower = condition.lowercase()
            return when {
                lower.contains("partially cloudy") || lower.contains("partly cloudy") -> "Parcialmente nublado"
                lower.contains("cloudy") || lower.contains("overcast") -> "Nublado"
                lower.contains("rain") || lower.contains("showers") || lower.contains("drizzle") -> "Lluvia"
                lower.contains("snow") -> "Nieve"
                lower.contains("thunder") || lower.contains("storm") -> "Tormenta"
                lower.contains("clear") || lower.contains("sunny") -> "Despejado"
                else -> condition
            }
        }
        return condition
    }
}
