package io.pureg.launcher.feature.weather

import io.pureg.launcher.core.wallpaper.Season
import io.pureg.launcher.core.wallpaper.WeatherCondition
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
    fun `mapWmoCodeToCondition e currentSeasonForMonth mapeiam estados ambientais`() {
        assertEquals(WeatherCondition.CLEAR, OpenMeteoParser.mapWmoCodeToCondition(0))
        assertEquals(WeatherCondition.CLOUDY, OpenMeteoParser.mapWmoCodeToCondition(3))
        assertEquals(WeatherCondition.FOG, OpenMeteoParser.mapWmoCodeToCondition(45))
        assertEquals(WeatherCondition.RAIN, OpenMeteoParser.mapWmoCodeToCondition(63))
        assertEquals(WeatherCondition.SNOW, OpenMeteoParser.mapWmoCodeToCondition(75))
        assertEquals(WeatherCondition.STORM, OpenMeteoParser.mapWmoCodeToCondition(95))

        assertEquals(Season.AUTUMN, OpenMeteoParser.currentSeasonForMonth(11, southernHemisphere = false))
        assertEquals(Season.SPRING, OpenMeteoParser.currentSeasonForMonth(11, southernHemisphere = true))
    }
}
