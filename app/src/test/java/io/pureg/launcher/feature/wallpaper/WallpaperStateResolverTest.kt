package io.pureg.launcher.feature.wallpaper.domain

import io.pureg.launcher.core.wallpaper.WeatherCondition as CoreWeatherCondition
import io.pureg.launcher.feature.weather.MoonPhaseCalculator as WeatherMoonPhaseCalculator
import io.pureg.launcher.feature.weather.WeatherState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class WallpaperStateResolverTest {

    private val baseDaySnapshot = WeatherSnapshot(
        cityName = "Lisbon",
        latitude = 38.7223,
        longitude = -9.1393,
        wmoCode = 1,
        cloudCoverPercent = 50,
        precipitationMm = 0.0,
        isDay = true,
        temperatureCelsius = 22.0,
        sunriseEpochMillis = Instant.parse("2026-07-15T05:20:00Z").toEpochMilli(),
        sunsetEpochMillis = Instant.parse("2026-07-15T19:55:00Z").toEpochMilli(),
        timezoneId = "UTC",
        updatedAtMillis = 1_000L,
    )

    @Test
    fun `mapeamento completo dos 28 codigos WMO Open-Meteo para os 10 climas finais e fallback seguro`() {
        // 1. CLEAR: WMO 0
        assertEquals(WeatherCondition.CLEAR, WallpaperStateResolver.mapWeatherCondition(0, 0, 0.0))
        // 2. PARTLY_CLOUDY: WMO 1, 2
        listOf(1, 2).forEach { code ->
            assertEquals("WMO $code", WeatherCondition.PARTLY_CLOUDY, WallpaperStateResolver.mapWeatherCondition(code, 45, 0.0))
        }
        // 3. OVERCAST: WMO 3
        assertEquals(WeatherCondition.OVERCAST, WallpaperStateResolver.mapWeatherCondition(3, 90, 0.0))
        // 4. FOG: WMO 45, 48
        listOf(45, 48).forEach { code ->
            assertEquals("WMO $code", WeatherCondition.FOG, WallpaperStateResolver.mapWeatherCondition(code, 95, 0.0))
        }
        // 5. LIGHT_RAIN: WMO 51, 53, 55, 56, 57, 61, 66
        listOf(51, 53, 55, 56, 57, 61, 66).forEach { code ->
            assertEquals("WMO $code", WeatherCondition.LIGHT_RAIN, WallpaperStateResolver.mapWeatherCondition(code, 85, 0.5))
        }
        // 6. HEAVY_RAIN: WMO 63, 65, 67
        listOf(63, 65, 67).forEach { code ->
            assertEquals("WMO $code", WeatherCondition.HEAVY_RAIN, WallpaperStateResolver.mapWeatherCondition(code, 95, 4.5))
        }
        // 7. SHOWERS: WMO 80, 81, 82
        listOf(80, 81, 82).forEach { code ->
            assertEquals("WMO $code", WeatherCondition.SHOWERS, WallpaperStateResolver.mapWeatherCondition(code, 70, 2.0))
        }
        // 8. SNOW: WMO 71, 73, 75, 77, 85, 86
        listOf(71, 73, 75, 77, 85, 86).forEach { code ->
            assertEquals("WMO $code", WeatherCondition.SNOW, WallpaperStateResolver.mapWeatherCondition(code, 90, 1.5))
        }
        // 9. THUNDERSTORM: WMO 95
        assertEquals(WeatherCondition.THUNDERSTORM, WallpaperStateResolver.mapWeatherCondition(95, 95, 0.0))
        assertEquals(WeatherCondition.THUNDERSTORM, WallpaperStateResolver.mapWeatherCondition(95, 95, 3.1))
        // 10. THUNDERSTORM_HAIL: WMO 96, 99
        listOf(96, 99).forEach { code ->
            assertEquals("WMO $code", WeatherCondition.THUNDERSTORM_HAIL, WallpaperStateResolver.mapWeatherCondition(code, 100, 6.0))
        }

        // Fallback seguro para códigos desconhecidos
        assertEquals(WeatherCondition.CLEAR, WallpaperStateResolver.mapWeatherConditionNullable(10, 10))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, WallpaperStateResolver.mapWeatherConditionNullable(10, 50))
        assertEquals(WeatherCondition.OVERCAST, WallpaperStateResolver.mapWeatherConditionNullable(10, 85))
        assertEquals(WeatherCondition.OVERCAST, WallpaperStateResolver.mapWeatherConditionNullable(999, null))

        // Retrocompatibilidade de valores antigos no DataStore
        assertEquals(WeatherCondition.OVERCAST, WeatherCondition.fromStored("CLOUDY"))
        assertEquals(WeatherCondition.LIGHT_RAIN, WeatherCondition.fromStored("RAIN"))
        assertEquals(WeatherCondition.THUNDERSTORM, WeatherCondition.fromStored("STORM_DRY"))
        assertEquals(WeatherCondition.THUNDERSTORM, WeatherCondition.fromStored("STORM_WET"))
        assertEquals(WeatherCondition.THUNDERSTORM_HAIL, WeatherCondition.fromStored("THUNDERSTORM_HAIL"))
        assertEquals(WeatherCondition.CLEAR, WeatherCondition.fromStored("unknown"))
    }

    @Test
    fun `janelas de DayPeriod respeitam intervalos de amanhecer, entardecer, dia e noite`() {
        val sunrise = 6 * 60.0
        val sunset = 19 * 60.0

        assertEquals(DayPeriod.NIGHT, WallpaperStateResolver.resolveDayPeriod(sunrise - 31.0, sunrise, sunset))
        assertEquals(DayPeriod.SUNRISE, WallpaperStateResolver.resolveDayPeriod(sunrise - 30.0, sunrise, sunset))
        assertEquals(DayPeriod.SUNRISE, WallpaperStateResolver.resolveDayPeriod(sunrise + 45.0, sunrise, sunset))
        assertEquals(DayPeriod.DAY, WallpaperStateResolver.resolveDayPeriod(sunrise + 46.0, sunrise, sunset))
        assertEquals(DayPeriod.DAY, WallpaperStateResolver.resolveDayPeriod(sunset - 46.0, sunrise, sunset))
        assertEquals(DayPeriod.SUNSET, WallpaperStateResolver.resolveDayPeriod(sunset - 45.0, sunrise, sunset))
        assertEquals(DayPeriod.SUNSET, WallpaperStateResolver.resolveDayPeriod(sunset + 30.0, sunrise, sunset))
        assertEquals(DayPeriod.NIGHT, WallpaperStateResolver.resolveDayPeriod(sunset + 31.0, sunrise, sunset))
    }

    @Test
    fun `resolveDayPeriod calcula nascer e pôr do sol com wrap modular à meia-noite`() {
        val earlySunrise = 15.0
        val eveningSunset = 1200.0
        assertEquals(DayPeriod.NIGHT, WallpaperStateResolver.resolveDayPeriod(1424.0, earlySunrise, eveningSunset))
        assertEquals(DayPeriod.SUNRISE, WallpaperStateResolver.resolveDayPeriod(1425.0, earlySunrise, eveningSunset))
        assertEquals(DayPeriod.SUNRISE, WallpaperStateResolver.resolveDayPeriod(1435.0, earlySunrise, eveningSunset))
        assertEquals(DayPeriod.SUNRISE, WallpaperStateResolver.resolveDayPeriod(5.0, earlySunrise, eveningSunset))
        assertEquals(DayPeriod.DAY, WallpaperStateResolver.resolveDayPeriod(61.0, earlySunrise, eveningSunset))

        val normalSunrise = 360.0
        val lateSunset = 1425.0
        assertEquals(DayPeriod.SUNSET, WallpaperStateResolver.resolveDayPeriod(1435.0, normalSunrise, lateSunset))
        assertEquals(DayPeriod.SUNSET, WallpaperStateResolver.resolveDayPeriod(10.0, normalSunrise, lateSunset))
        assertEquals(DayPeriod.SUNSET, WallpaperStateResolver.resolveDayPeriod(15.0, normalSunrise, lateSunset))
        assertEquals(DayPeriod.NIGHT, WallpaperStateResolver.resolveDayPeriod(16.0, normalSunrise, lateSunset))
    }

    @Test
    fun `resolveScene calcula estacao, astronomia local e distingue THUNDERSTORM vs THUNDERSTORM_HAIL`() {
        val clearScene = WallpaperStateResolver.resolveScene(
            snapshot = baseDaySnapshot,
            nowInstant = Instant.parse("2026-07-15T12:30:00Z"),
            fallbackZoneId = ZoneOffset.UTC,
            previewOverride = WallpaperPreviewOverride(enabled = false),
        )
        assertEquals(Season.SUMMER, clearScene.season)
        assertEquals(DayPeriod.DAY, clearScene.period)
        assertEquals(WeatherCondition.PARTLY_CLOUDY, clearScene.condition)
        assertTrue(clearScene.solarElevationDeg > 40f)
        assertTrue(clearScene.sunArcProgress in 0.40f..0.60f)
        assertFalse(clearScene.isStormActive)

        val stormScene = WallpaperStateResolver.resolveScene(
            snapshot = baseDaySnapshot.copy(wmoCode = 95, cloudCoverPercent = 90, precipitationMm = 2.4),
            nowInstant = Instant.parse("2026-07-15T12:30:00Z"),
            fallbackZoneId = ZoneOffset.UTC,
        )
        assertEquals(WeatherCondition.THUNDERSTORM, stormScene.condition)
        assertTrue(stormScene.isStormActive)

        val hailStormScene = WallpaperStateResolver.resolveScene(
            snapshot = baseDaySnapshot.copy(wmoCode = 99, cloudCoverPercent = 98, precipitationMm = 6.0),
            nowInstant = Instant.parse("2026-07-15T12:30:00Z"),
            fallbackZoneId = ZoneOffset.UTC,
        )
        assertEquals(WeatherCondition.THUNDERSTORM_HAIL, hailStormScene.condition)
        assertTrue(hailStormScene.isStormActive)
        assertTrue(hailStormScene.condition.hasHail)

        val previewScene = WallpaperStateResolver.resolveScene(
            snapshot = baseDaySnapshot,
            nowInstant = Instant.parse("2026-07-15T12:30:00Z"),
            fallbackZoneId = ZoneOffset.UTC,
            previewOverride = WallpaperPreviewOverride(
                enabled = true,
                season = Season.AUTUMN,
                weatherCondition = WeatherCondition.THUNDERSTORM,
                timeOfDayMinutes = 22 * 60 + 30,
                moonPhaseIndex = 4,
            ),
        )
        assertEquals(Season.AUTUMN, previewScene.season)
        assertEquals(DayPeriod.NIGHT, previewScene.period)
        assertEquals(WeatherCondition.THUNDERSTORM, previewScene.condition)
        assertEquals(4, previewScene.moonPhaseIndex)
        assertTrue(previewScene.moonIlluminationFraction > 0.9f)
        assertTrue(previewScene.solarElevationDeg < -10f)
        assertTrue(previewScene.isPreviewMode)
    }

    @Test
    fun `previewOverride nao contamina dados reais nem calculo lunar meteorologico e isNight segue sol real`() {
        val realSnapshot = baseDaySnapshot.copy(
            wmoCode = 0,
            cloudCoverPercent = 10,
            precipitationMm = 0.0,
            isDay = false,
        )
        val previewInstant = Instant.parse("2026-07-15T12:30:00Z")
        val previewScene = WallpaperStateResolver.resolveScene(
            snapshot = realSnapshot,
            nowInstant = previewInstant,
            fallbackZoneId = ZoneOffset.UTC,
            previewOverride = WallpaperPreviewOverride(
                enabled = true,
                season = Season.WINTER,
                weatherCondition = WeatherCondition.THUNDERSTORM_HAIL,
                timeOfDayMinutes = 23 * 60,
                moonPhaseIndex = 0,
            ),
        )
        assertTrue(previewScene.isPreviewMode)
        assertEquals(95, previewScene.cloudCoverPercent)

        val realWeatherState = WeatherState(
            cityName = realSnapshot.cityName,
            temperatureCelsius = 22,
            condition = CoreWeatherCondition.CLEAR,
            cloudCoverPercent = realSnapshot.cloudCoverPercent,
            isNight = WallpaperStateResolver.resolveAstronomicalIsNight(
                snapshot = realSnapshot,
                nowInstant = previewInstant,
                fallbackZoneId = ZoneOffset.UTC,
                fallbackIsNight = !realSnapshot.isDay,
            ),
        )
        assertFalse(realWeatherState.isNight)
        val realMoon = WeatherMoonPhaseCalculator.calculate(
            epochMillisUtc = previewInstant.toEpochMilli(),
            condition = realWeatherState.condition,
            cloudCoverPercent = realWeatherState.cloudCoverPercent,
        )
        val contaminatedMoon = WeatherMoonPhaseCalculator.calculate(
            epochMillisUtc = previewInstant.toEpochMilli(),
            condition = realWeatherState.condition,
            cloudCoverPercent = previewScene.cloudCoverPercent,
        )
        assertFalse(realMoon.isObscuredByClouds)
        assertTrue(contaminatedMoon.isObscuredByClouds)

        assertTrue(WallpaperStateResolver.resolveAstronomicalIsNight(realSnapshot, Instant.parse("2026-07-15T05:19:00Z"), ZoneOffset.UTC))
        assertFalse(WallpaperStateResolver.resolveAstronomicalIsNight(realSnapshot, Instant.parse("2026-07-15T05:30:00Z"), ZoneOffset.UTC))
        assertFalse(WallpaperStateResolver.resolveAstronomicalIsNight(realSnapshot, Instant.parse("2026-07-15T19:40:00Z"), ZoneOffset.UTC))
        assertTrue(WallpaperStateResolver.resolveAstronomicalIsNight(realSnapshot, Instant.parse("2026-07-15T19:55:00Z"), ZoneOffset.UTC))

        val homeSrc = listOf(
            File("app/src/main/java/io/pureg/launcher/ui/screens/HomeScreen.kt"),
            File("src/main/java/io/pureg/launcher/ui/screens/HomeScreen.kt"),
        ).first { it.exists() }.readText()
        val sheetSrc = listOf(
            File("app/src/main/java/io/pureg/launcher/ui/components/WeatherForecastSideSheet.kt"),
            File("src/main/java/io/pureg/launcher/ui/components/WeatherForecastSideSheet.kt"),
        ).first { it.exists() }.readText()
        assertFalse(homeSrc.contains("scene?.cloudCoverPercent"))
        assertFalse(sheetSrc.contains("scene?.cloudCoverPercent"))
    }

    @Test
    fun `estimateLatitudeFromZoneId e resolveScene detetam Hemisferio Sul offline sem cidade configurada`() {
        assertTrue(WallpaperStateResolver.estimateLatitudeFromZoneId(ZoneId.of("America/Sao_Paulo")) < 0.0)
        assertTrue(WallpaperStateResolver.estimateLatitudeFromZoneId(ZoneId.of("Australia/Sydney")) < 0.0)
        assertTrue(WallpaperStateResolver.estimateLatitudeFromZoneId(ZoneId.of("Pacific/Auckland")) < 0.0)
        assertTrue(WallpaperStateResolver.estimateLatitudeFromZoneId(ZoneId.of("Africa/Johannesburg")) < 0.0)
        assertTrue(WallpaperStateResolver.estimateLatitudeFromZoneId(ZoneId.of("Asia/Jakarta")) < 0.0)
        assertTrue(WallpaperStateResolver.estimateLatitudeFromZoneId(ZoneId.of("Europe/Lisbon")) > 0.0)
        assertTrue(WallpaperStateResolver.estimateLatitudeFromZoneId(ZoneId.of("America/New_York")) > 0.0)
        assertEquals(
            WallpaperStateResolver.DEFAULT_LATITUDE,
            WallpaperStateResolver.estimateLatitudeFromZoneId(ZoneOffset.UTC),
            0.0001,
        )

        val julyInstant = Instant.parse("2026-07-15T12:00:00Z")
        val sydneyOffline = WallpaperStateResolver.resolveScene(
            snapshot = null,
            nowInstant = julyInstant,
            fallbackZoneId = ZoneId.of("Australia/Sydney"),
        )
        assertEquals(Season.WINTER, sydneyOffline.season)
        assertTrue(sydneyOffline.isSouthernHemisphere)

        val lisbonOffline = WallpaperStateResolver.resolveScene(
            snapshot = null,
            nowInstant = julyInstant,
            fallbackZoneId = ZoneId.of("Europe/Lisbon"),
        )
        assertEquals(Season.SUMMER, lisbonOffline.season)
        assertFalse(lisbonOffline.isSouthernHemisphere)

        val configuredSouth = WallpaperStateResolver.resolveScene(
            snapshot = baseDaySnapshot.copy(
                cityName = "Buenos Aires",
                latitude = -34.6037,
                longitude = -58.3816,
                timezoneId = "America/Argentina/Buenos_Aires",
            ),
            nowInstant = julyInstant,
            fallbackZoneId = ZoneOffset.UTC,
        )
        assertEquals(Season.WINTER, configuredSouth.season)
        assertTrue(configuredSouth.isSouthernHemisphere)
    }

    @Test
    fun `Reiquiavique no verao com por do sol apos meia-noite mantem dia as 21h e noite apenas apos 00h03`() {
        // Reiquiavique (64.15°N, UTC): nascer às 02:55 e pôr do sol às 00:03 do dia seguinte
        val reykjavikSummer = WeatherSnapshot(
            cityName = "Reykjavik",
            latitude = 64.1466,
            longitude = -21.9426,
            wmoCode = 0,
            cloudCoverPercent = 10,
            precipitationMm = 0.0,
            isDay = true,
            temperatureCelsius = 13.0,
            sunriseEpochMillis = Instant.parse("2026-06-21T02:55:00Z").toEpochMilli(),
            sunsetEpochMillis = Instant.parse("2026-06-22T00:03:00Z").toEpochMilli(),
            timezoneId = "Atlantic/Reykjavik",
            updatedAtMillis = 1_000L,
        )

        val (riseMin, setMin) = WallpaperStateResolver.resolveSunBoundsMinutes(
            reykjavikSummer,
            ZoneId.of("Atlantic/Reykjavik"),
        )
        assertEquals(175.0, riseMin, 0.5)
        assertEquals(1443.0, setMin, 0.5)

        val at21h = Instant.parse("2026-06-21T21:00:00Z")
        val scene21h = WallpaperStateResolver.resolveScene(
            snapshot = reykjavikSummer,
            nowInstant = at21h,
            fallbackZoneId = ZoneOffset.UTC,
        )
        assertEquals(DayPeriod.DAY, scene21h.period)
        assertTrue("Sol às 21h em Reiquiavique deve estar acima do horizonte", scene21h.solarElevationDeg > 0f)
        assertFalse(WallpaperStateResolver.resolveAstronomicalIsNight(reykjavikSummer, at21h, ZoneOffset.UTC))

        val at00h01 = Instant.parse("2026-06-22T00:01:00Z")
        assertFalse(WallpaperStateResolver.resolveAstronomicalIsNight(reykjavikSummer, at00h01, ZoneOffset.UTC))

        val at01h30 = Instant.parse("2026-06-22T01:30:00Z")
        val scene01h30 = WallpaperStateResolver.resolveScene(
            snapshot = reykjavikSummer.copy(isDay = false),
            nowInstant = at01h30,
            fallbackZoneId = ZoneOffset.UTC,
        )
        assertEquals(DayPeriod.NIGHT, scene01h30.period)
        assertTrue(WallpaperStateResolver.resolveAstronomicalIsNight(reykjavikSummer, at01h30, ZoneOffset.UTC))
    }

    @Test
    fun `Tromso respeita Sol da Meia-Noite no verao e Noite Polar no inverno sem NaN nem Sol falso`() {
        val tromsoZone = ZoneId.of("Europe/Oslo")

        // 1. Sol da Meia-Noite (21 junho às 00:10 locais em Tromsø 69.65°N)
        val summerMidnight = Instant.parse("2026-06-20T22:10:00Z")
        val polarDaySnapshot = WeatherSnapshot(
            cityName = "Tromso",
            latitude = 69.6492,
            longitude = 18.9553,
            wmoCode = 0,
            cloudCoverPercent = 15,
            precipitationMm = 0.0,
            isDay = true,
            temperatureCelsius = 11.0,
            sunriseEpochMillis = 0L,
            sunsetEpochMillis = 0L,
            timezoneId = "Europe/Oslo",
            updatedAtMillis = 1_000L,
        )
        val polarDayAstro = LocalAstronomyCalculator.calculate(
            nowInstant = summerMidnight,
            zoneId = tromsoZone,
            latitude = 69.6492,
            longitude = 18.9553,
            isDayHint = true,
        )
        assertTrue(polarDayAstro.isPolarDay)
        assertFalse(polarDayAstro.isPolarNight)
        assertTrue(polarDayAstro.solarElevationDeg.isFinite())
        assertTrue("Sol da Meia-Noite deve manter elevação > 0°", polarDayAstro.solarElevationDeg > 0f)

        val polarDayScene = WallpaperStateResolver.resolveScene(
            snapshot = polarDaySnapshot,
            nowInstant = summerMidnight,
            fallbackZoneId = tromsoZone,
        )
        assertEquals(DayPeriod.DAY, polarDayScene.period)
        assertTrue(polarDayScene.solarElevationDeg > 0f)

        // 2. Noite Polar (21 dezembro às 12:00 locais em Tromsø 69.65°N)
        val winterNoon = Instant.parse("2026-12-21T11:00:00Z")
        val polarNightSnapshot = polarDaySnapshot.copy(
            isDay = false,
            temperatureCelsius = -5.0,
        )
        val polarNightAstro = LocalAstronomyCalculator.calculate(
            nowInstant = winterNoon,
            zoneId = tromsoZone,
            latitude = 69.6492,
            longitude = 18.9553,
            isDayHint = false,
        )
        assertTrue(polarNightAstro.isPolarNight)
        assertFalse(polarNightAstro.isPolarDay)
        assertTrue(polarNightAstro.solarElevationDeg.isFinite())
        assertTrue(
            "Noite Polar ao meio-dia nunca pode desenhar Sol acima do horizonte (obtido=${polarNightAstro.solarElevationDeg})",
            polarNightAstro.solarElevationDeg <= 0f,
        )

        val polarNightScene = WallpaperStateResolver.resolveScene(
            snapshot = polarNightSnapshot,
            nowInstant = winterNoon,
            fallbackZoneId = tromsoZone,
        )
        assertEquals(DayPeriod.NIGHT, polarNightScene.period)
        assertTrue(polarNightScene.solarElevationDeg <= 0f)
        assertTrue(WallpaperStateResolver.resolveAstronomicalIsNight(polarNightSnapshot, winterNoon, tromsoZone))
    }
}
