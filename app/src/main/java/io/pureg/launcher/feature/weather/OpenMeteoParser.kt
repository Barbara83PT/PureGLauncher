package io.pureg.launcher.feature.weather

import io.pureg.launcher.core.wallpaper.WeatherCondition
import io.pureg.launcher.feature.wallpaper.domain.WallpaperStateResolver
import io.pureg.launcher.feature.wallpaper.domain.WeatherCondition as DomainWeatherCondition

/**
 * Delegação do mapeamento meteorológico WMO para a fonte única de verdade em [WallpaperStateResolver].
 */
object OpenMeteoParser {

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
        DomainWeatherCondition.OVERCAST -> WeatherCondition.CLOUDY
        DomainWeatherCondition.FOG -> WeatherCondition.FOG
        DomainWeatherCondition.LIGHT_RAIN,
        DomainWeatherCondition.HEAVY_RAIN,
        DomainWeatherCondition.SHOWERS,
        -> WeatherCondition.RAIN
        DomainWeatherCondition.SNOW -> WeatherCondition.SNOW
        DomainWeatherCondition.THUNDERSTORM,
        DomainWeatherCondition.THUNDERSTORM_HAIL,
        -> WeatherCondition.STORM
    }
}
