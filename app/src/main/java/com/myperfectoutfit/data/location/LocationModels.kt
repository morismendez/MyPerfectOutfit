package com.myperfectoutfit.data.location

enum class LocationSource {
    MANUAL,
    IP_CONFIRMED,
    ONE_SHOT_GPS
}

enum class LocationContextMode {
    HOME,
    TRIP
}

data class SavedCity(
    val label: String,
    val countryCode: String? = null,
    val lat: Double? = null,
    val lon: Double? = null
)

data class LocationConfig(
    val activeMode: LocationContextMode = LocationContextMode.HOME,
    val source: LocationSource? = null,
    val homeCity: SavedCity? = null,
    val tripDestination: SavedCity? = null,
    val tripStartAtMs: Long? = null,
    val tripExpiresAtMs: Long? = null,
    val ipBannerDismissed: Boolean = false,
    val lastIpCheckMs: Long? = null,
    val lastKnownCity: SavedCity? = null
)
