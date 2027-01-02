package com.myperfectoutfit.data.weather

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.myperfectoutfit.data.location.LocationRepository
import com.myperfectoutfit.data.location.SavedCity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*
import javax.inject.Inject
import javax.inject.Singleton

private val Context.weatherDataStore by preferencesDataStore(name = "weather_cache_prefs")

@Singleton
class WeatherRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val locationRepository: LocationRepository,
    private val directWeatherDataSource: DirectWeatherDataSource
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gson = Gson()

    private val _dailyWeatherState = MutableStateFlow<WeatherForecastResult?>(null)
    val dailyWeatherState: StateFlow<WeatherForecastResult?> = _dailyWeatherState.asStateFlow()

    init {
        scope.launch {
            loadInitialCachedWeather()
        }

        scope.launch {
            locationRepository.effectiveLocation.filterNotNull().collect { city ->
                refreshForecastForCity(city)
            }
        }
    }

    private suspend fun loadInitialCachedWeather() {
        val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val prefs = context.weatherDataStore.data.firstOrNull() ?: return

        prefs.asMap().forEach { (key, value) ->
            if (key.name.contains("DAILY") && key.name.contains(todayIso)) {
                try {
                    val type = object : TypeToken<WeatherForecastResult>() {}.type
                    val result = gson.fromJson<WeatherForecastResult>(value.toString(), type)
                    if (result != null) {
                        _dailyWeatherState.value = result.copy(isFromCache = true)
                        return
                    }
                } catch (_: Exception) {}
            }
        }
    }

    private suspend fun refreshForecastForCity(city: SavedCity) {
        val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val forecast = getForecast(ForecastHorizon.DAILY, todayIso, todayIso, city)
        if (forecast != null) {
            _dailyWeatherState.value = forecast
        }
    }

    suspend fun getForecast(
        horizon: ForecastHorizon,
        startDateIso: String,
        endDateIso: String,
        targetCity: SavedCity? = null
    ): WeatherForecastResult? = withContext(Dispatchers.IO) {
        val effectiveLoc = targetCity ?: locationRepository.effectiveLocation.filterNotNull().first()
        val locationLabel = effectiveLoc.label
        val lat = effectiveLoc.lat ?: 0.0
        val lon = effectiveLoc.lon ?: 0.0

        val cacheKeyString = "${horizon.name}|$locationLabel|$startDateIso|$endDateIso"
        val prefsKey = stringPreferencesKey(cacheKeyString)

        val nowMs = System.currentTimeMillis()
        val ttlMs = when (horizon) {
            ForecastHorizon.DAILY -> (2.5 * 60 * 60 * 1000).toLong()
            ForecastHorizon.MULTI_DAY_RANGE -> (8.0 * 60 * 60 * 1000).toLong()
            ForecastHorizon.TRIP_RANGE -> (24.0 * 60 * 60 * 1000).toLong()
        }

        // 1. Check local cache
        try {
            val prefs = context.weatherDataStore.data.first()
            val cachedJson = prefs[prefsKey]
            if (cachedJson != null) {
                val type = object : TypeToken<WeatherForecastResult>() {}.type
                val cachedResult = gson.fromJson<WeatherForecastResult>(cachedJson, type)
                if (cachedResult != null && nowMs <= cachedResult.expiresAtMs) {
                    return@withContext cachedResult.copy(isFromCache = true)
                }
            }
        } catch (e: Exception) {
            Log.e("WeatherRepository", "Cache read error: ${e.message}")
        }

        // 2. Fetch directly from Visual Crossing using user's client IP
        try {
            val queryParam = if (lat != 0.0 && lon != 0.0) "$lat,$lon" else locationLabel
            val freshResult = directWeatherDataSource.fetchForecast(
                query = queryParam,
                startDateIso = startDateIso,
                endDateIso = endDateIso,
                horizon = horizon
            )

            if (freshResult != null) {
                val expiresAt = nowMs + ttlMs
                val finalResult = freshResult.copy(
                    locationLabel = locationLabel,
                    fetchedAtMs = nowMs,
                    expiresAtMs = expiresAt,
                    isFromCache = false
                )

                try {
                    context.weatherDataStore.edit { prefs ->
                        prefs[prefsKey] = gson.toJson(finalResult)
                    }
                } catch (e: Exception) {
                    Log.e("WeatherRepository", "Cache write error: ${e.message}")
                }

                return@withContext finalResult
            }
        } catch (e: Exception) {
            Log.e("WeatherRepository", "Direct weather fetch error: ${e.message}")
        }

        // 3. Fallback to expired cache if offline or error
        try {
            val prefs = context.weatherDataStore.data.first()
            val cachedJson = prefs[prefsKey]
            if (cachedJson != null) {
                val type = object : TypeToken<WeatherForecastResult>() {}.type
                val cachedResult = gson.fromJson<WeatherForecastResult>(cachedJson, type)
                if (cachedResult != null) {
                    return@withContext cachedResult.copy(isFromCache = true)
                }
            }
        } catch (_: Exception) {}

        null
    }

    suspend fun getDailyForecast(): WeatherForecastResult? {
        val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        return getForecast(ForecastHorizon.DAILY, todayIso, todayIso)
    }
}
