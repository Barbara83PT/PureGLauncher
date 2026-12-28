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
    fun `mapeamento WMO cobre trovoada seca vs molhada, nuvens, nevoeiro, chuva e neve`() {
        assertEquals(WeatherCondition.CLEAR, WallpaperStateResolver.mapWeatherCondition(0, 0, 0.0))
        assertEquals(WeatherCondition.CLEAR, WallpaperStateResolver.mapWeatherCondition(1, 20, 0.0))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, WallpaperStateResolver.mapWeatherCondition(1, 45, 0.0))
        assertEquals(WeatherCondition.CLOUDY, WallpaperStateResolver.mapWeatherCondition(1, 85, 0.0))
        assertEquals(WeatherCondition.PARTLY_CLOUDY, WallpaperStateResolver.mapWeatherCondition(2, 50, 0.0))
        assertEquals(WeatherCondition.CLOUDY, WallpaperStateResolver.mapWeatherCondition(2, 75, 0.0))
        assertEquals(WeatherCondition.CLOUDY, WallpaperStateResolver.mapWeatherCondition(3, 90, 0.0))
        assertEquals(WeatherCondition.FOG, WallpaperStateResolver.mapWeatherCondition(45, 100, 0.0))
        assertEquals(WeatherCondition.FOG, WallpaperStateResolver.mapWeatherCondition(48, 95, 0.0))
        assertEquals(WeatherCondition.RAIN, WallpaperStateResolver.mapWeatherCondition(51, 80, 0.4))
        assertEquals(WeatherCondition.RAIN, WallpaperStateResolver.mapWeatherCondition(82, 95, 4.2))
        assertEquals(WeatherCondition.SNOW, WallpaperStateResolver.mapWeatherCondition(71, 90, 1.0))
        assertEquals(WeatherCondition.SNOW, WallpaperStateResolver.mapWeatherCondition(86, 95, 2.5))
        assertEquals(WeatherCondition.STORM_DRY, WallpaperStateResolver.mapWeatherCondition(95, 85, 0.0))
        assertEquals(WeatherCondition.STORM_WET, WallpaperStateResolver.mapWeatherCondition(95, 95, 3.1))
        assertEquals(WeatherCondition.STORM_WET, WallpaperStateResolver.mapWeatherCondition(96, 95, 0.0))
        assertEquals(WeatherCondition.STORM_WET, WallpaperStateResolver.mapWeatherCondition(99, 100, 10.0))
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
    fun `resolveScene calcula estacao, astronomia local e distingue STORM_DRY vs STORM_WET`() {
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

        val dryStormScene = WallpaperStateResolver.resolveScene(
            snapshot = baseDaySnapshot.copy(wmoCode = 95, cloudCoverPercent = 90, precipitationMm = 0.0),
            nowInstant = Instant.parse("2026-07-15T12:30:00Z"),
            fallbackZoneId = ZoneOffset.UTC,
        )
        assertEquals(WeatherCondition.STORM_DRY, dryStormScene.condition)
        assertTrue(dryStormScene.isStormActive)

        val wetStormScene = WallpaperStateResolver.resolveScene(
            snapshot = baseDaySnapshot.copy(wmoCode = 95, cloudCoverPercent = 95, precipitationMm = 2.4),
            nowInstant = Instant.parse("2026-07-15T12:30:00Z"),
            fallbackZoneId = ZoneOffset.UTC,
        )
        assertEquals(WeatherCondition.STORM_WET, wetStormScene.condition)
        assertTrue(wetStormScene.isStormActive)

        val previewScene = WallpaperStateResolver.resolveScene(
            snapshot = baseDaySnapshot,
            nowInstant = Instant.parse("2026-07-15T12:30:00Z"),
            fallbackZoneId = ZoneOffset.UTC,
            previewOverride = WallpaperPreviewOverride(
                enabled = true,
                season = Season.AUTUMN,
                weatherCondition = WeatherCondition.STORM_DRY,
                timeOfDayMinutes = 22 * 60 + 30,
                moonPhaseIndex = 4,
            ),
        )
        assertEquals(Season.AUTUMN, previewScene.season)
        assertEquals(DayPeriod.NIGHT, previewScene.period)
        assertEquals(WeatherCondition.STORM_DRY, previewScene.condition)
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
                weatherCondition = WeatherCondition.STORM_WET,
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
