package io.pureg.launcher.feature.wallpaper.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

/**
 * Cliente HTTP leve (sem chave API) para previsão meteorológica e geocodificação Open-Meteo.
 */
class OpenMeteoClient(
    private val textFetcher: ((String) -> String)? = null,
) {

    data class GeocodingCity(
        val name: String,
        val admin1: String,
        val country: String,
        val latitude: Double,
        val longitude: Double,
    ) {
        fun displayLabel(): String = buildString {
            append(name)
            if (admin1.isNotBlank() && !admin1.equals(name, ignoreCase = true)) {
                append(", ").append(admin1)
            }
            if (country.isNotBlank()) {
                append(" (").append(country).append(')')
            }
        }
    }

    data class OpenMeteoForecast(
        val temperatureCelsius: Double,
        val wmoCode: Int,
        val cloudCoverPercent: Int,
        val precipitationMm: Double,
        val isDay: Boolean,
        val sunriseEpochMillis: Long,
        val sunsetEpochMillis: Long,
        val timezoneId: String,
    )

    suspend fun searchCitiesResult(
        query: String,
        languageCode: String = Locale.getDefault().language,
    ): Result<List<GeocodingCity>> {
        val cleaned = query.trim()
        if (cleaned.length < 2) return Result.success(emptyList())
        return withContext(Dispatchers.IO) {
            runCatching {
                val encoded = URLEncoder.encode(cleaned, Charsets.UTF_8.name())
                val lang = languageCode.ifBlank { "en" }
                val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=5&language=$lang&format=json"
                parseGeocodingJson(fetchText(url))
            }
        }
    }

    suspend fun searchCities(
        query: String,
        languageCode: String = Locale.getDefault().language,
    ): List<GeocodingCity> = searchCitiesResult(query, languageCode).getOrDefault(emptyList())

    suspend fun fetchForecastResult(latitude: Double, longitude: Double): Result<OpenMeteoForecast?> {
        return withContext(Dispatchers.IO) {
            runCatching {
                val url = String.format(
                    Locale.US,
                    "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
                        "&current=weather_code,cloud_cover,precipitation,is_day,temperature_2m" +
                        "&daily=sunrise,sunset&timezone=auto&forecast_days=1",
                    latitude,
                    longitude,
                )
                parseForecastJson(fetchText(url))
            }
        }
    }

    suspend fun fetchForecast(latitude: Double, longitude: Double): OpenMeteoForecast? =
        fetchForecastResult(latitude, longitude).getOrNull()

    private fun fetchText(urlString: String): String {
        textFetcher?.let { return it(urlString) }
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = HTTP_TIMEOUT_MS
            readTimeout = HTTP_TIMEOUT_MS
            requestMethod = "GET"
            setRequestProperty("User-Agent", "PureGLauncher/1.2")
        }
        return try {
            val code = connection.responseCode
            if (code !in 200..299) {
                error("HTTP $code")
            }
            val declaredLength = connection.contentLengthLong
            if (declaredLength > MAX_RESPONSE_BYTES) {
                throw IOException("HTTP response exceeded $MAX_RESPONSE_BYTES bytes")
            }
            connection.inputStream.use { readBoundedUtf8(it, MAX_RESPONSE_BYTES) }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val HTTP_TIMEOUT_MS = 8_000
        const val MAX_RESPONSE_BYTES = 512 * 1024

        fun readBoundedUtf8(
            input: InputStream,
            maxBytes: Int = MAX_RESPONSE_BYTES,
        ): String {
            val buffer = ByteArray(8 * 1024)
            val output = ByteArrayOutputStream()
            var totalBytes = 0
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                totalBytes += read
                if (totalBytes > maxBytes) {
                    throw IOException("HTTP response exceeded $maxBytes bytes")
                }
                output.write(buffer, 0, read)
            }
            return output.toString(Charsets.UTF_8.name())
        }

        fun parseGeocodingJson(json: String): List<GeocodingCity> {
            return runCatching {
                val root = JSONObject(json)
                val results = root.optJSONArray("results") ?: return emptyList()
                buildList {
                    for (i in 0 until results.length()) {
                        val item = results.optJSONObject(i) ?: continue
                        val name = item.optString("name").trim()
                        val lat = item.optDouble("latitude", Double.NaN)
                        val lon = item.optDouble("longitude", Double.NaN)
                        if (name.isEmpty() || lat.isNaN() || lon.isNaN()) continue
                        add(
                            GeocodingCity(
                                name = name,
                                admin1 = item.optString("admin1").trim(),
                                country = item.optString("country").trim(),
                                latitude = lat,
                                longitude = lon,
                            ),
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }

        fun parseForecastJson(json: String): OpenMeteoForecast? {
            return runCatching {
                val root = JSONObject(json)
                val current = root.optJSONObject("current") ?: return null
                val temp = current.optDouble("temperature_2m", Double.NaN)
                if (temp.isNaN()) return null

                val wmoCode = current.optInt("weather_code", 0)
                val cloudCover = current.optInt("cloud_cover", 0).coerceIn(0, 100)
                val precipitation = current.optDouble("precipitation", 0.0)
                    .let { if (it.isNaN() || it < 0.0) 0.0 else it }
                val isDay = current.optInt("is_day", 1) != 0

                val timezoneRaw = root.optString("timezone").trim()
                val utcOffsetSeconds = root.optInt("utc_offset_seconds", 0)
                val zoneId: ZoneId = if (timezoneRaw.isNotBlank()) {
                    runCatching { ZoneId.of(timezoneRaw) }
                        .getOrElse { ZoneOffset.ofTotalSeconds(utcOffsetSeconds) }
                } else {
                    ZoneOffset.ofTotalSeconds(utcOffsetSeconds)
                }

                val daily = root.optJSONObject("daily")
                val sunriseIso = daily?.optJSONArray("sunrise")?.optString(0).orEmpty().trim()
                val sunsetIso = daily?.optJSONArray("sunset")?.optString(0).orEmpty().trim()

                val sunriseMs = parseLocalIsoToEpochMillis(sunriseIso, zoneId)
                val sunsetMs = parseLocalIsoToEpochMillis(sunsetIso, zoneId)

                OpenMeteoForecast(
                    temperatureCelsius = temp,
                    wmoCode = wmoCode,
                    cloudCoverPercent = cloudCover,
                    precipitationMm = precipitation,
                    isDay = isDay,
                    sunriseEpochMillis = sunriseMs,
                    sunsetEpochMillis = sunsetMs,
                    timezoneId = zoneId.id,
                )
            }.getOrNull()
        }

        private fun parseLocalIsoToEpochMillis(isoLocalDateTime: String, zoneId: ZoneId): Long {
            if (isoLocalDateTime.isBlank()) return 0L
            return runCatching {
                LocalDateTime.parse(isoLocalDateTime).atZone(zoneId).toInstant().toEpochMilli()
            }.getOrElse {
                runCatching {
                    java.time.Instant.parse(isoLocalDateTime).toEpochMilli()
                }.getOrDefault(0L)
            }
        }
    }
}
