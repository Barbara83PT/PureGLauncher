package io.pureg.launcher.feature.weather

import io.pureg.launcher.core.wallpaper.WeatherCondition
import io.pureg.launcher.feature.wallpaper.domain.WallpaperStateResolver
import io.pureg.launcher.feature.wallpaper.domain.WeatherCondition as DomainWeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Test

class OpenMeteoParserTest {

    @Test
    fun `mapWmoCodeToCondition mapeia estados ambientais e mantem paridade total com WallpaperStateResolver`() {
        assertEquals(WeatherCondition.CLEAR, OpenMeteoParser.mapWmoCodeToCondition(0))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, OpenMeteoParser.mapWmoCodeToCondition(1))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, OpenMeteoParser.mapWmoCodeToCondition(1, cloudCoverPercent = 10))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, OpenMeteoParser.mapWmoCodeToCondition(2))
        assertEquals(WeatherCondition.CLOUDY, OpenMeteoParser.mapWmoCodeToCondition(3))
        assertEquals(WeatherCondition.FOG, OpenMeteoParser.mapWmoCodeToCondition(45))
        assertEquals(WeatherCondition.FOG, OpenMeteoParser.mapWmoCodeToCondition(48))
        assertEquals(WeatherCondition.RAIN, OpenMeteoParser.mapWmoCodeToCondition(51))
        assertEquals(WeatherCondition.RAIN, OpenMeteoParser.mapWmoCodeToCondition(63))
        assertEquals(WeatherCondition.RAIN, OpenMeteoParser.mapWmoCodeToCondition(81))
        assertEquals(WeatherCondition.SNOW, OpenMeteoParser.mapWmoCodeToCondition(75))
        assertEquals(WeatherCondition.SNOW, OpenMeteoParser.mapWmoCodeToCondition(86))
        assertEquals(WeatherCondition.STORM, OpenMeteoParser.mapWmoCodeToCondition(95))
        assertEquals(WeatherCondition.STORM, OpenMeteoParser.mapWmoCodeToCondition(96))
        assertEquals(WeatherCondition.STORM, OpenMeteoParser.mapWmoCodeToCondition(99))

        // Ramo desconhecido (else): usa os mesmos limiares quando cloudCoverPercent != null e cai para CLOUDY se null
        assertEquals(WeatherCondition.CLEAR, OpenMeteoParser.mapWmoCodeToCondition(10, cloudCoverPercent = 10))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, OpenMeteoParser.mapWmoCodeToCondition(10, cloudCoverPercent = 45))
        assertEquals(WeatherCondition.CLOUDY, OpenMeteoParser.mapWmoCodeToCondition(10, cloudCoverPercent = 85))
        assertEquals(WeatherCondition.CLOUDY, OpenMeteoParser.mapWmoCodeToCondition(10, cloudCoverPercent = null))

        // Contrato cruzado: OpenMeteoParser vs WallpaperStateResolver para os 28 códigos WMO + desconhecido
        val codes = listOf(0, 1, 2, 3, 45, 48, 51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 71, 73, 75, 77, 80, 81, 82, 85, 86, 95, 96, 99, 10)
        val cloudSamples = listOf(10, 45, 85, null)
        for (code in codes) {
            for (clouds in cloudSamples) {
                val parserCondition = OpenMeteoParser.mapWmoCodeToCondition(code, cloudCoverPercent = clouds)
                val resolverCondition = WallpaperStateResolver.mapWeatherConditionNullable(
                    wmoCode = code,
                    cloudCoverPercent = clouds,
                    precipitationMm = 0.0,
                )
                val expectedFromResolver = when (resolverCondition) {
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
                assertEquals(
                    "Divergência entre OpenMeteoParser e WallpaperStateResolver para wmo=$code clouds=$clouds",
                    expectedFromResolver,
                    parserCondition,
                )
                if (clouds != null) {
                    assertEquals(
                        "mapWeatherCondition e mapWeatherConditionNullable devem coincidir para wmo=$code clouds=$clouds",
                        resolverCondition,
                        WallpaperStateResolver.mapWeatherCondition(code, clouds, 0.0),
                    )
                }
            }
        }
    }
}
