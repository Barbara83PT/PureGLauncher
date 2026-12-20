package io.pureg.launcher.feature.wallpaper.data

import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Resolve e persiste a localização do utilizador em DataStore, com deteção automática leve por IP
 * no primeiro arranque (sem GPS nem armazenamento do endereço IP) e fallback seguro offline.
 */
class LocationResolver(
    private val preferencesRepository: LauncherPreferencesRepository,
) {
    data class ResolvedLocation(
        val cityName: String,
        val latitude: Double,
        val longitude: Double,
        val isFallback: Boolean = false,
    )

    suspend fun resolveOrDetect(forceAutoDetect: Boolean = false): ResolvedLocation {
        val prefs = preferencesRepository.preferences.first()
        if (!forceAutoDetect && prefs.weatherCity.isNotBlank()) {
            return if (prefs.weatherLatitude != null && prefs.weatherLongitude != null) {
                ResolvedLocation(
                    cityName = prefs.weatherCity,
                    latitude = prefs.weatherLatitude,
                    longitude = prefs.weatherLongitude,
                    isFallback = false,
                )
            } else {
                ResolvedLocation(
                    cityName = prefs.weatherCity,
                    latitude = OFFLINE_FALLBACK_LOCATION.latitude,
                    longitude = OFFLINE_FALLBACK_LOCATION.longitude,
                    isFallback = true,
                )
            }
        }

        val detected = detectByIp()
        if (detected != null) {
            preferencesRepository.saveWeatherLocation(
                city = detected.cityName,
                latitude = detected.latitude,
                longitude = detected.longitude,
            )
            return detected
        }

        return OFFLINE_FALLBACK_LOCATION
    }

    private suspend fun detectByIp(): ResolvedLocation? = withContext(Dispatchers.IO) {
        runCatching {
            val connection = (URL(GEOJS_ENDPOINT).openConnection() as HttpURLConnection).apply {
                connectTimeout = GEO_TIMEOUT_MS
                readTimeout = GEO_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", "PureGLauncher/1.2")
            }
            try {
                val code = connection.responseCode
                if (code !in 200..299) return@runCatching null
                val declaredLength = connection.contentLengthLong
                if (declaredLength > OpenMeteoClient.MAX_RESPONSE_BYTES) {
                    throw IOException("GeoJS response exceeded ${OpenMeteoClient.MAX_RESPONSE_BYTES} bytes")
                }
                val json = connection.inputStream.use {
                    OpenMeteoClient.readBoundedUtf8(it, OpenMeteoClient.MAX_RESPONSE_BYTES)
                }
                parseGeoJsJson(json)
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }

    companion object {
        private const val GEOJS_ENDPOINT = "https://get.geojs.io/v1/ip/geo.json"
        private const val GEO_TIMEOUT_MS = 3_000

        val OFFLINE_FALLBACK_LOCATION = ResolvedLocation(
            cityName = "Lisbon",
            latitude = 38.7223,
            longitude = -9.1393,
            isFallback = true,
        )

        fun parseGeoJsJson(json: String): ResolvedLocation? {
            return runCatching {
                val root = JSONObject(json)
                val latRaw = root.optString("latitude").ifBlank { root.optDouble("latitude", Double.NaN).toString() }
                val lonRaw = root.optString("longitude").ifBlank { root.optDouble("longitude", Double.NaN).toString() }
                val lat = latRaw.toDoubleOrNull() ?: return null
                val lon = lonRaw.toDoubleOrNull() ?: return null
                if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
                val city = root.optString("city").trim()
                    .ifBlank { root.optString("region").trim() }
                    .ifBlank { root.optString("country").trim() }
                    .ifBlank { "Local" }
                ResolvedLocation(
                    cityName = city,
                    latitude = lat,
                    longitude = lon,
                    isFallback = false,
                )
            }.getOrNull()
        }
    }
}
