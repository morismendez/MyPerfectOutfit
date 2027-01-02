package com.myperfectoutfit.data.location

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class IpLocationDataSource @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    suspend fun fetchApproximateLocation(): SavedCity? = withContext(Dispatchers.IO) {
        try {
            val url = URL("https://ipwho.is/")
            val connection = url.openConnection() as java.net.HttpURLConnection
            connection.setRequestProperty("User-Agent", "Mozilla/5.0")
            connection.connectTimeout = 6000
            connection.readTimeout = 6000

            if (connection.responseCode == 200) {
                val responseStr = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(responseStr)
                if (json.optBoolean("success", false)) {
                    val city = json.optString("city", "")
                    val countryCode = json.optString("country_code", "")
                    val lat = json.optDouble("latitude", Double.NaN)
                    val lon = json.optDouble("longitude", Double.NaN)

                    if (city.isNotBlank()) {
                        return@withContext SavedCity(
                            label = city,
                            countryCode = countryCode.ifBlank { null },
                            lat = if (!lat.isNaN()) lat else null,
                            lon = if (!lon.isNaN()) lon else null
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("IpLocationDataSource", "Error ipwho.is: ${e.message}")
        }
        null
    }
}
