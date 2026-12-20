package io.pureg.launcher.feature.weather

import io.pureg.launcher.core.wallpaper.Season
import io.pureg.launcher.core.wallpaper.WeatherCondition
import org.json.JSONObject

/**
 * Parser puro para as respostas JSON da API pública Open-Meteo e mapeamento meteorológico/sazonal.
 */
object OpenMeteoParser {

    data class GeocodingResult(
        val resolvedName: String,
        val latitude: Double,
        val longitude: Double,
    )

    data class CurrentWeatherResult(
        val temperatureCelsius: Double,
        val weatherCode: Int,
        val isNight: Boolean,
    )

    fun parseGeocodingResponse(json: String): GeocodingResult? {
        return runCatching {
            val root = JSONObject(json)
            val results = root.optJSONArray("results") ?: return null
            if (results.length() == 0) return null
            val first = results.optJSONObject(0) ?: return null
            val name = first.optString("name").trim()
            if (name.isEmpty()) return null
            val latitude = first.optDouble("latitude", Double.NaN)
            val longitude = first.optDouble("longitude", Double.NaN)
            if (latitude.isNaN() || longitude.isNaN()) return null
            GeocodingResult(
                resolvedName = name,
                latitude = latitude,
                longitude = longitude,
            )
        }.getOrNull()
    }

    fun parseForecastResponse(json: String): CurrentWeatherResult? {
        return runCatching {
            val root = JSONObject(json)
            val current = root.optJSONObject("current") ?: return null
            val temp = current.optDouble("temperature_2m", Double.NaN)
            if (temp.isNaN()) return null
            val code = current.optInt("weather_code", 0)
            val isDay = current.optInt("is_day", 1)
            CurrentWeatherResult(
                temperatureCelsius = temp,
                weatherCode = code,
                isNight = isDay == 0,
            )
        }.getOrNull()
    }

    fun mapWmoCodeToCondition(wmoCode: Int): WeatherCondition {
        return when (wmoCode) {
            0, 1 -> WeatherCondition.CLEAR
            2, 3 -> WeatherCondition.CLOUDY
            45, 48 -> WeatherCondition.FOG
            in 51..67, in 80..82 -> WeatherCondition.RAIN
            in 71..77, 85, 86 -> WeatherCondition.SNOW
            in 95..99 -> WeatherCondition.STORM
            else -> WeatherCondition.CLOUDY
        }
    }

    fun currentSeasonForMonth(monthValue: Int, southernHemisphere: Boolean): Season {
        val northernSeason = when (monthValue) {
            3, 4, 5 -> Season.SPRING
            6, 7, 8 -> Season.SUMMER
            9, 10, 11 -> Season.AUTUMN
            else -> Season.WINTER
        }
        if (!southernHemisphere) return northernSeason
        return when (northernSeason) {
            Season.SPRING -> Season.AUTUMN
            Season.SUMMER -> Season.WINTER
            Season.AUTUMN -> Season.SPRING
            Season.WINTER -> Season.SUMMER
        }
    }
}
