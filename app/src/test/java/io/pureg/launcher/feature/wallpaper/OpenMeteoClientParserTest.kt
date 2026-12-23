package io.pureg.launcher.feature.wallpaper.data

import io.pureg.launcher.core.wallpaper.WeatherCondition as CoreWeatherCondition
import io.pureg.launcher.feature.wallpaper.domain.Season
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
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
    fun `deduplicateCities remove duplicados case-insensitive e limita a 8 sugestoes`() {
        val raw = listOf(
            OpenMeteoClient.GeocodingCity("Lisbon", "Lisbon", "Portugal", 38.72, -9.13),
            OpenMeteoClient.GeocodingCity("lisbon", "Lisbon", "portugal", 38.72, -9.13),
            OpenMeteoClient.GeocodingCity("Lisbon", "Ohio", "United States", 40.77, -80.76),
            OpenMeteoClient.GeocodingCity("Porto", "Porto", "Portugal", 41.15, -8.61),
            OpenMeteoClient.GeocodingCity("Braga", "Braga", "Portugal", 41.55, -8.42),
            OpenMeteoClient.GeocodingCity("Coimbra", "Coimbra", "Portugal", 40.20, -8.41),
            OpenMeteoClient.GeocodingCity("Faro", "Faro", "Portugal", 37.01, -7.93),
            OpenMeteoClient.GeocodingCity("Aveiro", "Aveiro", "Portugal", 40.64, -8.65),
            OpenMeteoClient.GeocodingCity("Setubal", "Setubal", "Portugal", 38.52, -8.89),
            OpenMeteoClient.GeocodingCity("Evora", "Evora", "Portugal", 38.56, -7.90),
        )

        val deduped = OpenMeteoClient.deduplicateCities(raw)
        assertEquals(8, deduped.size)
        assertEquals("Lisbon", deduped[0].name)
        assertEquals("Portugal", deduped[0].country)
        assertEquals("Ohio", deduped[1].admin1)
        assertEquals("Setubal", deduped.last().name)
    }

    @Test
    fun `GeocodingCity subtitleLabel formata Regiao e Pais sem duplicar o nome da cidade`() {
        val sameAdmin = OpenMeteoClient.GeocodingCity("Porto", "Porto", "Portugal", 41.15, -8.61)
        assertEquals("Portugal", sameAdmin.subtitleLabel())

        val diffAdmin = OpenMeteoClient.GeocodingCity("Vila Nova de Gaia", "Porto", "Portugal", 41.13, -8.61)
        assertEquals("Porto, Portugal", diffAdmin.subtitleLabel())

        val noCountry = OpenMeteoClient.GeocodingCity("Funchal", "Madeira", "", 32.65, -16.90)
        assertEquals("Madeira", noCountry.subtitleLabel())
    }

    @Test
    fun `zero deteção automática de localização ou permissões de localização nos manifestos`() {
        val root = listOf(File("app/src/main"), File("src/main")).first { it.isDirectory }
        val locationResolver = File(root, "java/io/pureg/launcher/feature/wallpaper/data/LocationResolver.kt")
        assertFalse("LocationResolver.kt deve estar removido", locationResolver.exists())

        val mainManifest = File(root, "AndroidManifest.xml").readText()
        assertFalse(mainManifest.contains("ACCESS_COARSE_LOCATION"))
        assertFalse(mainManifest.contains("ACCESS_FINE_LOCATION"))

        val repoSource = File(root, "java/io/pureg/launcher/feature/wallpaper/data/DynamicWallpaperRepository.kt").readText()
        assertFalse(repoSource.contains("geojs", ignoreCase = true))
        assertFalse(repoSource.contains("autoDetectLocationAndSync"))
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

    @Test
    fun `parseExtendedForecastJson aplica cloud_cover horario opcional sem quebrar cache antiga e mantem daily null`() {
        val nowMs = Instant.parse("2026-11-26T10:00:00Z").toEpochMilli()
        val jsonWithHourlyClouds = """
            {
              "timezone": "UTC",
              "utc_offset_seconds": 0,
              "current": {
                "temperature_2m": 16.0,
                "weather_code": 1,
                "cloud_cover": 85,
                "precipitation": 0.0,
                "is_day": 1
              },
              "hourly": {
                "time": ["2026-11-26T10:00", "2026-11-26T11:00", "2026-11-26T12:00"],
                "temperature_2m": [16.0, 17.0, 18.0],
                "weather_code": [1, 1, 1],
                "cloud_cover": [10, 45, 85],
                "precipitation_probability": [0, 5, 10],
                "is_day": [1, 1, 1]
              },
              "daily": {
                "time": ["2026-11-26"],
                "sunrise": ["2026-11-26T07:28"],
                "sunset": ["2026-11-26T17:18"],
                "weather_code": [1],
                "temperature_2m_max": [19.0],
                "temperature_2m_min": [11.0],
                "precipitation_probability_max": [10]
              }
            }
        """.trimIndent()

        val parsed = OpenMeteoClient.parseExtendedForecastJson(jsonWithHourlyClouds, nowEpochMillis = nowMs)
        assertNotNull(parsed)
        assertEquals(CoreWeatherCondition.CLEAR, parsed!!.hourly[0].condition)
        assertEquals(CoreWeatherCondition.PARTLY_CLOUDY, parsed.hourly[1].condition)
        assertEquals(CoreWeatherCondition.CLOUDY, parsed.hourly[2].condition)
        assertEquals(CoreWeatherCondition.CLEAR, parsed.daily[0].condition)

        val legacyJsonWithoutClouds = jsonWithHourlyClouds.replace(""""cloud_cover": [10, 45, 85],""", "")
        val parsedLegacy = OpenMeteoClient.parseExtendedForecastJson(legacyJsonWithoutClouds, nowEpochMillis = nowMs)
        assertNotNull(parsedLegacy)
        assertEquals(3, parsedLegacy!!.hourly.size)
        assertEquals(CoreWeatherCondition.CLEAR, parsedLegacy.hourly[0].condition)
        assertEquals(CoreWeatherCondition.CLEAR, parsedLegacy.hourly[1].condition)
        assertEquals(CoreWeatherCondition.CLEAR, parsedLegacy.hourly[2].condition)
    }
}
