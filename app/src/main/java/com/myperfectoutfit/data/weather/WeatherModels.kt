package com.myperfectoutfit.data.weather

enum class ForecastHorizon {
    DAILY,
    MULTI_DAY_RANGE,
    TRIP_RANGE
}

data class DailyForecast(
    val dateIso: String,
    val tempMinC: Double,
    val tempMaxC: Double,
    val feelsLikeC: Double?,
    val rainProbPercent: Int,
    val precipMm: Double,
    val windKmh: Double,
    val condition: String,
    val isHistoricalEstimate: Boolean = false,
    val sourceLabel: String = "Visual Crossing"
)

data class WeatherForecastResult(
    val locationLabel: String,
    val horizon: ForecastHorizon,
    val startDateIso: String,
    val endDateIso: String,
    val days: List<DailyForecast>,
    val fetchedAtMs: Long,
    val expiresAtMs: Long,
    val isFromCache: Boolean = false,
    val hasHistoricalEstimate: Boolean = false
)
