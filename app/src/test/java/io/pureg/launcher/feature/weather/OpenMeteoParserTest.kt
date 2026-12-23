package io.pureg.launcher.feature.weather

import io.pureg.launcher.core.wallpaper.WeatherCondition
import io.pureg.launcher.feature.wallpaper.domain.WallpaperStateResolver
import io.pureg.launcher.feature.wallpaper.domain.WeatherCondition as DomainWeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenMeteoParserTest {

    @Test
    fun `parseGeocodingResponse extrai cidade e coordenadas corretamente`() {
        val json = """
            {
              "results": [
                {
                  "name": "Lisbon",
                  "latitude": 38.71667,
                  "longitude": -9.13333
                }
              ]
            }
        """.trimIndent()

        val result = OpenMeteoParser.parseGeocodingResponse(json)
        assertNotNull(result)
        assertEquals("Lisbon", result!!.resolvedName)
        assertEquals(38.71667, result.latitude, 0.0001)
        assertEquals(-9.13333, result.longitude, 0.0001)
    }

    @Test
    fun `parseGeocodingResponse devolve null quando results esta vazio`() {
        assertNull(OpenMeteoParser.parseGeocodingResponse("""{"results":[]}"""))
        assertNull(OpenMeteoParser.parseGeocodingResponse("""{}"""))
    }

    @Test
    fun `parseForecastResponse extrai temperatura codigo WMO e ciclo dia noite`() {
        val json = """
            {
              "current": {
                "temperature_2m": 18.4,
                "weather_code": 61,
                "is_day": 0
              }
            }
        """.trimIndent()

        val result = OpenMeteoParser.parseForecastResponse(json)
        assertNotNull(result)
        assertEquals(18.4, result!!.temperatureCelsius, 0.001)
        assertEquals(61, result.weatherCode)
        assertTrue(result.isNight)

        val daytimeJson = """{"current":{"temperature_2m":23.0,"weather_code":0,"is_day":1}}"""
        assertFalse(OpenMeteoParser.parseForecastResponse(daytimeJson)!!.isNight)
    }

    @Test
    fun `mapWmoCodeToCondition mapeia estados ambientais e mantem paridade total com WallpaperStateResolver`() {
        assertEquals(WeatherCondition.CLEAR, OpenMeteoParser.mapWmoCodeToCondition(0))
        assertEquals(WeatherCondition.CLEAR, OpenMeteoParser.mapWmoCodeToCondition(1))
        assertEquals(WeatherCondition.CLEAR, OpenMeteoParser.mapWmoCodeToCondition(1, cloudCoverPercent = 10))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, OpenMeteoParser.mapWmoCodeToCondition(1, cloudCoverPercent = 45))
        assertEquals(WeatherCondition.CLOUDY, OpenMeteoParser.mapWmoCodeToCondition(1, cloudCoverPercent = 85))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, OpenMeteoParser.mapWmoCodeToCondition(2))
        assertEquals(WeatherCondition.CLOUDY, OpenMeteoParser.mapWmoCodeToCondition(2, cloudCoverPercent = 75))
        assertEquals(WeatherCondition.CLOUDY, OpenMeteoParser.mapWmoCodeToCondition(3))
        assertEquals(WeatherCondition.FOG, OpenMeteoParser.mapWmoCodeToCondition(45))
        assertEquals(WeatherCondition.RAIN, OpenMeteoParser.mapWmoCodeToCondition(63))
        assertEquals(WeatherCondition.SNOW, OpenMeteoParser.mapWmoCodeToCondition(75))
        assertEquals(WeatherCondition.STORM, OpenMeteoParser.mapWmoCodeToCondition(95))

        // Ramo desconhecido (else): usa os mesmos limiares quando cloudCoverPercent != null e cai para CLOUDY se null
        assertEquals(WeatherCondition.CLEAR, OpenMeteoParser.mapWmoCodeToCondition(10, cloudCoverPercent = 10))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, OpenMeteoParser.mapWmoCodeToCondition(10, cloudCoverPercent = 45))
        assertEquals(WeatherCondition.CLOUDY, OpenMeteoParser.mapWmoCodeToCondition(10, cloudCoverPercent = 85))
        assertEquals(WeatherCondition.CLOUDY, OpenMeteoParser.mapWmoCodeToCondition(10, cloudCoverPercent = null))

        // Contrato cruzado: OpenMeteoParser vs WallpaperStateResolver para 0, 1, 2, 3, 99 e desconhecido
        val codes = listOf(0, 1, 2, 3, 99, 10)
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
                    DomainWeatherCondition.CLOUDY -> WeatherCondition.CLOUDY
                    DomainWeatherCondition.FOG -> WeatherCondition.FOG
                    DomainWeatherCondition.RAIN -> WeatherCondition.RAIN
                    DomainWeatherCondition.SNOW -> WeatherCondition.SNOW
                    DomainWeatherCondition.STORM_DRY,
                    DomainWeatherCondition.STORM_WET,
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
