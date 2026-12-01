package io.pureg.launcher.feature.wallpaper.data

import io.pureg.launcher.feature.wallpaper.domain.Season
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class OpenMeteoClientParserTest {

    @Test
    fun `parseForecastJson extrai campos completos e sunrise sunset locais no fuso da Open-Meteo`() {
        val json = """
            {
              "timezone": "Europe/Lisbon",
              "utc_offset_seconds": 0,
              "current": {
                "temperature_2m": 16.5,
                "weather_code": 95,
                "cloud_cover": 85,
                "precipitation": 0.0,
                "is_day": 1
              },
              "daily": {
                "sunrise": ["2026-11-26T07:28"],
                "sunset": ["2026-11-26T17:18"]
              }
            }
        """.trimIndent()

        val parsed = OpenMeteoClient.parseForecastJson(json)
        assertNotNull(parsed)
        assertEquals(16.5, parsed!!.temperatureCelsius, 0.001)
        assertEquals(95, parsed.wmoCode)
        assertEquals(85, parsed.cloudCoverPercent)
        assertEquals(0.0, parsed.precipitationMm, 0.001)
        assertTrue(parsed.isDay)
        assertEquals("Europe/Lisbon", parsed.timezoneId)
        assertEquals(
            Instant.parse("2026-11-26T07:28:00Z").toEpochMilli(),
            parsed.sunriseEpochMillis,
        )
        assertEquals(
            Instant.parse("2026-11-26T17:18:00Z").toEpochMilli(),
            parsed.sunsetEpochMillis,
        )
    }

    @Test
    fun `parseGeocodingJson extrai lista de cidades e ignora resultados inválidos`() {
        val json = """
            {
              "results": [
                {"name": "Porto", "admin1": "Porto", "country": "Portugal", "latitude": 41.1496, "longitude": -8.611},
                {"name": "", "latitude": 10.0, "longitude": 10.0},
                {"name": "Braga", "admin1": "Braga", "country": "Portugal", "latitude": 41.5503, "longitude": -8.42}
              ]
            }
        """.trimIndent()

        val list = OpenMeteoClient.parseGeocodingJson(json)
        assertEquals(2, list.size)
        assertEquals("Porto", list[0].name)
        assertEquals("Portugal", list[0].country)
        assertEquals("Braga", list[1].name)
    }

    @Test
    fun `parseGeoJsJson valida localização IP e rejeita payload inválido`() {
        val valid = LocationResolver.parseGeoJsJson(
            """{"city":"Coimbra","region":"Coimbra","country":"Portugal","latitude":"40.2033","longitude":"-8.4103"}""",
        )
        assertNotNull(valid)
        assertEquals("Coimbra", valid!!.cityName)
        assertEquals(40.2033, valid.latitude, 0.0001)

        assertNull(LocationResolver.parseGeoJsJson("""{"latitude":"999","longitude":"0"}"""))
        assertNull(LocationResolver.parseGeoJsJson("""{}"""))
    }

    @Test
    fun `parseRemoteManifest valida nomes seguros e apenas URLs HTTPS`() {
        val json = """
            {
              "version": 2,
              "seasons": {
                "winter": [
                  {"file": "winter_day_clear.webp", "url": "https://cdn.example.com/w1.webp", "sha256": "abc"},
                  {"file": "../escape.webp", "url": "https://cdn.example.com/bad.webp"},
                  {"file": "winter_night_clear.webp", "url": "http://insecure.example.com/w2.webp"}
                ]
              }
            }
        """.trimIndent()

        val manifest = WallpaperPackRepository.parseRemoteManifest(json)
        assertNotNull(manifest)
        assertEquals(2, manifest!!.version)
        val winterEntries = manifest.seasons[Season.WINTER].orEmpty()
        assertEquals(1, winterEntries.size)
        assertEquals("winter_day_clear.webp", winterEntries[0].fileName)
        assertEquals("https://cdn.example.com/w1.webp", winterEntries[0].url)
    }
}
