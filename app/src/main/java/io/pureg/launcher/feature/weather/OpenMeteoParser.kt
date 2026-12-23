package io.pureg.launcher.feature.weather

import io.pureg.launcher.core.wallpaper.WeatherCondition
import io.pureg.launcher.feature.wallpaper.domain.WallpaperStateResolver
import io.pureg.launcher.feature.wallpaper.domain.WeatherCondition as DomainWeatherCondition
import org.json.JSONObject

/**
 * Parser puro para as respostas JSON da API pública Open-Meteo e delegação do mapeamento
 * meteorológico para a fonte única de verdade em [WallpaperStateResolver].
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

    fun mapWmoCodeToCondition(
        wmoCode: Int,
        cloudCoverPercent: Int? = null,
    ): WeatherCondition = when (
        WallpaperStateResolver.mapWeatherConditionNullable(
            wmoCode = wmoCode,
            cloudCoverPercent = cloudCoverPercent,
            precipitationMm = 0.0,
        )
    ) {
        DomainWeatherCondition.CLEAR -> WeatherCondition.CLEAR
        DomainWeatherCondition.PARTLY_CLOUDY -> WeatherCondition.PARTLY_CLOUDY
        DomainWeatherCondition.CLOUDY -> WeatherCondition.CLOUDY
        DomainWeatherCondition.FOG -> WeatherCondition.FOG
        DomainWeatherCondition.RAIN -> WeatherCondition.RAIN
        DomainWeatherCondition.SNOW -> WeatherCondition.SNOW
        DomainWeatherCondition.STORM_DRY,
        DomainWeatherCondition.STORM_WET,
        -> WeatherCondition.STORM
    }
}
