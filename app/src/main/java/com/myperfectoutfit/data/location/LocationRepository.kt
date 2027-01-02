package com.myperfectoutfit.data.location

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

private val Context.locationDataStore by preferencesDataStore(name = "location_prefs")

@Singleton
class LocationRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val ipDataSource: IpLocationDataSource,
    private val oneShotLocationDataSource: OneShotLocationDataSource
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private object PreferencesKeys {
        val ACTIVE_MODE = stringPreferencesKey("active_mode")
        val SOURCE = stringPreferencesKey("source")
        val HOME_LABEL = stringPreferencesKey("home_label")
        val HOME_COUNTRY = stringPreferencesKey("home_country")
        val HOME_LAT = doublePreferencesKey("home_lat")
        val HOME_LON = doublePreferencesKey("home_lon")
        val TRIP_LABEL = stringPreferencesKey("trip_label")
        val TRIP_COUNTRY = stringPreferencesKey("trip_country")
        val TRIP_LAT = doublePreferencesKey("trip_lat")
        val TRIP_LON = doublePreferencesKey("trip_lon")
        val TRIP_START_AT = longPreferencesKey("trip_start_at")
        val TRIP_EXPIRES_AT = longPreferencesKey("trip_expires_at")
        val IP_BANNER_DISMISSED = booleanPreferencesKey("ip_banner_dismissed")
        val LAST_IP_CHECK_MS = longPreferencesKey("last_ip_check_ms")
        val LAST_KNOWN_LABEL = stringPreferencesKey("last_known_label")
        val LAST_KNOWN_COUNTRY = stringPreferencesKey("last_known_country")
        val LAST_KNOWN_LAT = doublePreferencesKey("last_known_lat")
        val LAST_KNOWN_LON = doublePreferencesKey("last_known_lon")
    }

    private val _locationConfig = MutableStateFlow(LocationConfig())
    val locationConfig: StateFlow<LocationConfig> = _locationConfig.asStateFlow()

    val effectiveLocation: StateFlow<SavedCity?> = _locationConfig.map { config ->
        val nowMs = System.currentTimeMillis()
        // Only return trip destination if current time is within [tripStartAtMs, tripExpiresAtMs]
        if (config.tripDestination != null && config.tripStartAtMs != null && config.tripExpiresAtMs != null) {
            if (nowMs in config.tripStartAtMs..config.tripExpiresAtMs) {
                return@map config.tripDestination
            }
        }
        config.homeCity ?: config.lastKnownCity ?: SavedCity("Ubicación por defecto", null, null, null)
    }.stateIn(scope, SharingStarted.Eagerly, null)

    init {
        scope.launch {
            context.locationDataStore.data.collect { prefs ->
                val modeStr = prefs[PreferencesKeys.ACTIVE_MODE] ?: LocationContextMode.HOME.name
                val mode = try { LocationContextMode.valueOf(modeStr) } catch (_: Exception) { LocationContextMode.HOME }

                val sourceStr = prefs[PreferencesKeys.SOURCE]
                val source = sourceStr?.let { try { LocationSource.valueOf(it) } catch (_: Exception) { null } }

                val homeLabel = prefs[PreferencesKeys.HOME_LABEL]
                val homeCity = homeLabel?.let {
                    SavedCity(
                        label = it,
                        countryCode = prefs[PreferencesKeys.HOME_COUNTRY],
                        lat = prefs[PreferencesKeys.HOME_LAT],
                        lon = prefs[PreferencesKeys.HOME_LON]
                    )
                }

                val tripLabel = prefs[PreferencesKeys.TRIP_LABEL]
                val tripDestination = tripLabel?.let {
                    SavedCity(
                        label = it,
                        countryCode = prefs[PreferencesKeys.TRIP_COUNTRY],
                        lat = prefs[PreferencesKeys.TRIP_LAT],
                        lon = prefs[PreferencesKeys.TRIP_LON]
                    )
                }

                val lastLabel = prefs[PreferencesKeys.LAST_KNOWN_LABEL]
                val lastKnownCity = lastLabel?.let {
                    SavedCity(
                        label = it,
                        countryCode = prefs[PreferencesKeys.LAST_KNOWN_COUNTRY],
                        lat = prefs[PreferencesKeys.LAST_KNOWN_LAT],
                        lon = prefs[PreferencesKeys.LAST_KNOWN_LON]
                    )
                }

                val config = LocationConfig(
                    activeMode = mode,
                    source = source,
                    homeCity = homeCity,
                    tripDestination = tripDestination,
                    tripStartAtMs = prefs[PreferencesKeys.TRIP_START_AT],
                    tripExpiresAtMs = prefs[PreferencesKeys.TRIP_EXPIRES_AT],
                    ipBannerDismissed = prefs[PreferencesKeys.IP_BANNER_DISMISSED] ?: false,
                    lastIpCheckMs = prefs[PreferencesKeys.LAST_IP_CHECK_MS],
                    lastKnownCity = lastKnownCity
                )
                _locationConfig.value = config

                checkSilentIpLocation(config)
            }
        }
    }

    private suspend fun checkSilentIpLocation(config: LocationConfig) {
        if (config.source == LocationSource.MANUAL) return
        if (config.homeCity != null && config.source == LocationSource.IP_CONFIRMED) return

        val now = System.currentTimeMillis()
        val ttlMs = 4 * 60 * 60 * 1000L
        val lastCheck = config.lastIpCheckMs ?: 0L

        if (config.homeCity == null && (now - lastCheck > ttlMs)) {
            val ipCity = ipDataSource.fetchApproximateLocation()
            if (ipCity != null) {
                context.locationDataStore.edit { prefs ->
                    prefs[PreferencesKeys.LAST_IP_CHECK_MS] = now
                    if (prefs[PreferencesKeys.HOME_LABEL] == null) {
                        prefs[PreferencesKeys.HOME_LABEL] = ipCity.label
                        prefs[PreferencesKeys.HOME_COUNTRY] = ipCity.countryCode ?: ""
                        if (ipCity.lat != null) prefs[PreferencesKeys.HOME_LAT] = ipCity.lat
                        if (ipCity.lon != null) prefs[PreferencesKeys.HOME_LON] = ipCity.lon
                        prefs[PreferencesKeys.SOURCE] = LocationSource.IP_CONFIRMED.name

                        prefs[PreferencesKeys.LAST_KNOWN_LABEL] = ipCity.label
                        prefs[PreferencesKeys.LAST_KNOWN_COUNTRY] = ipCity.countryCode ?: ""
                        if (ipCity.lat != null) prefs[PreferencesKeys.LAST_KNOWN_LAT] = ipCity.lat
                        if (ipCity.lon != null) prefs[PreferencesKeys.LAST_KNOWN_LON] = ipCity.lon
                    }
                }
            }
        }
    }

    suspend fun setHomeCity(city: SavedCity, source: LocationSource = LocationSource.MANUAL) {
        context.locationDataStore.edit { prefs ->
            prefs[PreferencesKeys.HOME_LABEL] = city.label
            prefs[PreferencesKeys.HOME_COUNTRY] = city.countryCode ?: ""
            if (city.lat != null) prefs[PreferencesKeys.HOME_LAT] = city.lat else prefs.remove(PreferencesKeys.HOME_LAT)
            if (city.lon != null) prefs[PreferencesKeys.HOME_LON] = city.lon else prefs.remove(PreferencesKeys.HOME_LON)
            prefs[PreferencesKeys.SOURCE] = source.name
            prefs[PreferencesKeys.IP_BANNER_DISMISSED] = true

            prefs[PreferencesKeys.LAST_KNOWN_LABEL] = city.label
            prefs[PreferencesKeys.LAST_KNOWN_COUNTRY] = city.countryCode ?: ""
            if (city.lat != null) prefs[PreferencesKeys.LAST_KNOWN_LAT] = city.lat else prefs.remove(PreferencesKeys.LAST_KNOWN_LAT)
            if (city.lon != null) prefs[PreferencesKeys.LAST_KNOWN_LON] = city.lon else prefs.remove(PreferencesKeys.LAST_KNOWN_LON)
        }
    }

    suspend fun setTripDestination(destination: SavedCity, startAtMs: Long?, expiresAtMs: Long?) {
        context.locationDataStore.edit { prefs ->
            prefs[PreferencesKeys.TRIP_LABEL] = destination.label
            prefs[PreferencesKeys.TRIP_COUNTRY] = destination.countryCode ?: ""
            if (destination.lat != null) prefs[PreferencesKeys.TRIP_LAT] = destination.lat else prefs.remove(PreferencesKeys.TRIP_LAT)
            if (destination.lon != null) prefs[PreferencesKeys.TRIP_LON] = destination.lon else prefs.remove(PreferencesKeys.TRIP_LON)
            if (startAtMs != null) prefs[PreferencesKeys.TRIP_START_AT] = startAtMs else prefs.remove(PreferencesKeys.TRIP_START_AT)
            if (expiresAtMs != null) prefs[PreferencesKeys.TRIP_EXPIRES_AT] = expiresAtMs else prefs.remove(PreferencesKeys.TRIP_EXPIRES_AT)
            prefs[PreferencesKeys.ACTIVE_MODE] = LocationContextMode.TRIP.name
        }
    }

    suspend fun refreshOneShotGps(): SavedCity? {
        val gpsCity = oneShotLocationDataSource.getCurrentCity()
        if (gpsCity != null) {
            setHomeCity(gpsCity, LocationSource.ONE_SHOT_GPS)
        }
        return gpsCity
    }

    suspend fun refreshIpLocation(): SavedCity? {
        val ipCity = ipDataSource.fetchApproximateLocation()
        if (ipCity != null) {
            context.locationDataStore.edit { prefs ->
                prefs[PreferencesKeys.HOME_LABEL] = ipCity.label
                prefs[PreferencesKeys.HOME_COUNTRY] = ipCity.countryCode ?: ""
                if (ipCity.lat != null) prefs[PreferencesKeys.HOME_LAT] = ipCity.lat else prefs.remove(PreferencesKeys.HOME_LAT)
                if (ipCity.lon != null) prefs[PreferencesKeys.HOME_LON] = ipCity.lon else prefs.remove(PreferencesKeys.HOME_LON)
                prefs[PreferencesKeys.SOURCE] = LocationSource.IP_CONFIRMED.name
                prefs[PreferencesKeys.IP_BANNER_DISMISSED] = false

                prefs[PreferencesKeys.LAST_KNOWN_LABEL] = ipCity.label
                prefs[PreferencesKeys.LAST_KNOWN_COUNTRY] = ipCity.countryCode ?: ""
                if (ipCity.lat != null) prefs[PreferencesKeys.LAST_KNOWN_LAT] = ipCity.lat else prefs.remove(PreferencesKeys.LAST_KNOWN_LAT)
                if (ipCity.lon != null) prefs[PreferencesKeys.LAST_KNOWN_LON] = ipCity.lon else prefs.remove(PreferencesKeys.LAST_KNOWN_LON)
            }
        }
        return ipCity
    }

    suspend fun dismissIpBanner() {
        context.locationDataStore.edit { prefs ->
            prefs[PreferencesKeys.IP_BANNER_DISMISSED] = true
        }
    }

    suspend fun confirmIpLocation() {
        context.locationDataStore.edit { prefs ->
            prefs[PreferencesKeys.SOURCE] = LocationSource.IP_CONFIRMED.name
            prefs[PreferencesKeys.IP_BANNER_DISMISSED] = true
        }
    }
}
