package io.pureg.launcher.feature.wallpaper.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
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

    private class FakeLookup(
        private val availableFiles: Set<String>,
        private val hasMaskSeasons: Set<Season> = emptySet(),
        private val hasMoonSprites: Boolean = false,
    ) : WallpaperAssetLookup {
        override fun resolvePrimaryUri(
            season: Season,
            period: DayPeriod,
            condition: WeatherCondition,
        ): String {
            for ((candSeason, fileName) in WallpaperFallbackPlanner.buildPrimaryCandidates(season, period, condition)) {
                val key = "${candSeason.assetKey}/$fileName"
                if (key in availableFiles || fileName in availableFiles) {
                    return "asset://$fileName"
                }
            }
            return "asset://${WallpaperFallbackPlanner.FALLBACK_BASE_ASSET}"
        }

        override fun resolveFlashUri(
            season: Season,
            period: DayPeriod,
            condition: WeatherCondition,
        ): String? {
            for ((candSeason, fileName) in WallpaperFallbackPlanner.buildFlashCandidates(season, period, condition)) {
                val key = "${candSeason.assetKey}/$fileName"
                if (key in availableFiles || fileName in availableFiles) {
                    return "asset://$fileName"
                }
            }
            return null
        }

        override fun resolveForegroundMaskUri(season: Season): String? {
            return if (season in hasMaskSeasons) "asset://${season.assetKey}_foreground_mask.webp" else null
        }

        override fun resolveMoonSpriteUri(phaseIndex: Int): String? {
            return if (hasMoonSprites) "asset://moon_${phaseIndex.coerceIn(0, 7)}.webp" else null
        }

        override fun resolveSkyMaskUri(): String? = "asset://sky_mask.webp"

        override fun resolveWaterMaskUri(): String? = "asset://water_mask.webp"
    }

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
        assertEquals(DayPeriod.TWILIGHT, WallpaperStateResolver.resolveDayPeriod(sunrise - 30.0, sunrise, sunset))
        assertEquals(DayPeriod.TWILIGHT, WallpaperStateResolver.resolveDayPeriod(sunrise + 45.0, sunrise, sunset))
        assertEquals(DayPeriod.DAY, WallpaperStateResolver.resolveDayPeriod(sunrise + 46.0, sunrise, sunset))
        assertEquals(DayPeriod.DAY, WallpaperStateResolver.resolveDayPeriod(sunset - 46.0, sunrise, sunset))
        assertEquals(DayPeriod.TWILIGHT, WallpaperStateResolver.resolveDayPeriod(sunset - 45.0, sunrise, sunset))
        assertEquals(DayPeriod.TWILIGHT, WallpaperStateResolver.resolveDayPeriod(sunset + 30.0, sunrise, sunset))
        assertEquals(DayPeriod.NIGHT, WallpaperStateResolver.resolveDayPeriod(sunset + 31.0, sunrise, sunset))
    }

    @Test
    fun `resolveDayPeriod calcula crepúsculo com wrap modular à meia-noite`() {
        val earlySunrise = 15.0 // 00:15 -> dawnStart envolve para 23:45 (1425 min)
        val eveningSunset = 1200.0
        assertEquals(DayPeriod.NIGHT, WallpaperStateResolver.resolveDayPeriod(1424.0, earlySunrise, eveningSunset))
        assertEquals(DayPeriod.TWILIGHT, WallpaperStateResolver.resolveDayPeriod(1425.0, earlySunrise, eveningSunset))
        assertEquals(DayPeriod.TWILIGHT, WallpaperStateResolver.resolveDayPeriod(1435.0, earlySunrise, eveningSunset))
        assertEquals(DayPeriod.TWILIGHT, WallpaperStateResolver.resolveDayPeriod(5.0, earlySunrise, eveningSunset))
        assertEquals(DayPeriod.DAY, WallpaperStateResolver.resolveDayPeriod(61.0, earlySunrise, eveningSunset))

        val normalSunrise = 360.0
        val lateSunset = 1425.0 // 23:45 -> duskEnd envolve para 00:15 (15 min)
        assertEquals(DayPeriod.TWILIGHT, WallpaperStateResolver.resolveDayPeriod(1435.0, normalSunrise, lateSunset))
        assertEquals(DayPeriod.TWILIGHT, WallpaperStateResolver.resolveDayPeriod(10.0, normalSunrise, lateSunset))
        assertEquals(DayPeriod.TWILIGHT, WallpaperStateResolver.resolveDayPeriod(15.0, normalSunrise, lateSunset))
        assertEquals(DayPeriod.NIGHT, WallpaperStateResolver.resolveDayPeriod(16.0, normalSunrise, lateSunset))
    }

    @Test
    fun `cascata de fallback degrada condição, período e estação até summer_day_clear`() {
        val candidates = WallpaperFallbackPlanner.buildPrimaryCandidates(
            season = Season.WINTER,
            period = DayPeriod.NIGHT,
            condition = WeatherCondition.STORM_WET,
        )
        assertEquals(Season.WINTER to "winter_night_storm_wet_dark.webp", candidates.first())
        assertEquals(Season.SUMMER to "summer_day_clear.webp", candidates.last())

        val onlyBaseLookup = FakeLookup(setOf("summer_day_clear.webp"))
        assertEquals(
            "asset://summer_day_clear.webp",
            onlyBaseLookup.resolvePrimaryUri(Season.WINTER, DayPeriod.NIGHT, WeatherCondition.STORM_WET),
        )

        val partialSeasonLookup = FakeLookup(setOf("winter_night_rain.webp", "summer_day_clear.webp"))
        assertEquals(
            "asset://winter_night_rain.webp",
            partialSeasonLookup.resolvePrimaryUri(Season.WINTER, DayPeriod.NIGHT, WeatherCondition.STORM_WET),
        )
    }

    @Test
    fun `resolveScene aplica reflexo na água apenas até 60 por cento de nuvens e suporta QA preview`() {
        val lookup = FakeLookup(
            availableFiles = setOf(
                "summer_day_clear.webp",
                "autumn_day_storm_dry_dark.webp",
                "autumn_day_storm_dry_flash.webp",
            ),
            hasMaskSeasons = setOf(Season.SUMMER),
            hasMoonSprites = false,
        )
        val snapshot = WeatherSnapshot(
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

        val clearScene = WallpaperStateResolver.resolveScene(
            snapshot = snapshot,
            nowInstant = Instant.parse("2026-07-15T12:30:00Z"),
            fallbackZoneId = ZoneOffset.UTC,
            previewOverride = WallpaperPreviewOverride(enabled = false),
            assetLookup = lookup,
        )
        assertEquals(Season.SUMMER, clearScene.season)
        assertEquals(WeatherCondition.PARTLY_CLOUDY, clearScene.condition)
        assertTrue(clearScene.showWaterReflection)
        assertEquals(CelestialStage.ZENITH, clearScene.activeCelestialStage)
        assertTrue(clearScene.reflectionAlpha > 0.05f)
        assertTrue(clearScene.reflectionAlpha < 0.45f)
        assertFalse(clearScene.isStormActive)
        assertNull(clearScene.moonSpriteUri)

        val overcastSnapshot = snapshot.copy(wmoCode = 2, cloudCoverPercent = 75)
        val overcastScene = WallpaperStateResolver.resolveScene(
            snapshot = overcastSnapshot,
            nowInstant = Instant.parse("2026-07-15T12:30:00Z"),
            fallbackZoneId = ZoneOffset.UTC,
            previewOverride = WallpaperPreviewOverride(enabled = false),
            assetLookup = lookup,
        )
        assertFalse(overcastScene.showWaterReflection)

        val qaStormScene = WallpaperStateResolver.resolveScene(
            snapshot = snapshot,
            nowInstant = Instant.parse("2026-07-15T12:30:00Z"),
            fallbackZoneId = ZoneOffset.UTC,
            previewOverride = WallpaperPreviewOverride(
                enabled = true,
                season = Season.AUTUMN,
                weatherCondition = WeatherCondition.STORM_DRY,
                timeOfDayMinutes = 14 * 60,
                moonPhaseIndex = 4,
            ),
            assetLookup = lookup,
        )
        assertEquals(Season.AUTUMN, qaStormScene.season)
        assertEquals(WeatherCondition.STORM_DRY, qaStormScene.condition)
        assertTrue(qaStormScene.isStormActive)
        assertTrue(qaStormScene.isPreviewMode)
        assertFalse(qaStormScene.isFallbackAsset)
        assertEquals("asset://autumn_day_storm_dry_dark.webp", qaStormScene.primaryImageUri)
        assertEquals("asset://autumn_day_storm_dry_flash.webp", qaStormScene.flashImageUri)
        assertEquals("asset://sky_mask.webp", qaStormScene.skyMaskUri)
        assertEquals("asset://water_mask.webp", qaStormScene.waterMaskUri)
        assertFalse(qaStormScene.showWaterReflection)
    }

    @Test
    fun `buildFlashCandidates nunca mistura estação nem transforma noite em dia e assinala fallback corretamente`() {
        val winterNightFlashCandidates = WallpaperFallbackPlanner.buildFlashCandidates(
            season = Season.WINTER,
            period = DayPeriod.NIGHT,
            condition = WeatherCondition.STORM_WET,
        )
        assertEquals(1, winterNightFlashCandidates.size)
        assertEquals(Season.WINTER to "winter_night_storm_wet_flash.webp", winterNightFlashCandidates.first())

        val summerNightDryCandidates = WallpaperFallbackPlanner.buildFlashCandidates(
            season = Season.SUMMER,
            period = DayPeriod.NIGHT,
            condition = WeatherCondition.STORM_DRY,
        )
        assertEquals(1, summerNightDryCandidates.size)
        assertEquals(Season.SUMMER to "summer_night_storm_dry_flash.webp", summerNightDryCandidates.first())

        // Com apenas verão no FakeLookup, trovoada de inverno não deve ir buscar flash verde de verão
        val lookupWithoutWinterFlash = FakeLookup(
            availableFiles = setOf(
                "winter_night_rain.webp",
                "summer_day_storm_wet_flash.webp",
                "summer_night_storm_wet_flash.webp",
                "summer_day_clear.webp",
            ),
        )
        val snapshot = WeatherSnapshot(
            cityName = "Lisbon",
            latitude = 38.7223,
            longitude = -9.1393,
            wmoCode = 96,
            cloudCoverPercent = 95,
            precipitationMm = 4.0,
            isDay = false,
            temperatureCelsius = 10.0,
            sunriseEpochMillis = Instant.parse("2026-01-15T07:50:00Z").toEpochMilli(),
            sunsetEpochMillis = Instant.parse("2026-01-15T17:38:00Z").toEpochMilli(),
            timezoneId = "UTC",
            updatedAtMillis = 1_000L,
        )
        val winterStorm = WallpaperStateResolver.resolveScene(
            snapshot = snapshot,
            nowInstant = Instant.parse("2026-01-15T22:00:00Z"),
            fallbackZoneId = ZoneOffset.UTC,
            previewOverride = WallpaperPreviewOverride(enabled = false),
            assetLookup = lookupWithoutWinterFlash,
        )
        assertNull(winterStorm.flashImageUri)
        assertTrue(winterStorm.isFallbackAsset)
    }

    @Test
    fun `modo real mantem Lua visivel todas as noites sobre o arco das colinas com a fase real do dia`() {
        val lookup = FakeLookup(
            availableFiles = setOf("winter_night_clear.webp", "summer_day_clear.webp"),
            hasMoonSprites = true,
        )
        // Data de Quarto Minguante (~22 dias após Lua Nova): no modo astronómico clássico não teria nascido às 21:30
        val snapshot = WeatherSnapshot(
            cityName = "Lisbon",
            latitude = 38.7223,
            longitude = -9.1393,
            wmoCode = 0,
            cloudCoverPercent = 10,
            precipitationMm = 0.0,
            isDay = false,
            temperatureCelsius = 12.0,
            sunriseEpochMillis = Instant.parse("2026-01-11T07:50:00Z").toEpochMilli(),
            sunsetEpochMillis = Instant.parse("2026-01-11T17:35:00Z").toEpochMilli(),
            timezoneId = "UTC",
            updatedAtMillis = 1_000L,
        )
        val nightScene = WallpaperStateResolver.resolveScene(
            snapshot = snapshot,
            nowInstant = Instant.parse("2026-01-11T21:30:00Z"),
            fallbackZoneId = ZoneOffset.UTC,
            previewOverride = WallpaperPreviewOverride(enabled = false),
            assetLookup = lookup,
        )
        assertTrue(nightScene.celestial.moon.isVisible)
        assertTrue(nightScene.celestial.moon.phaseIndex in 1..7)
        assertEquals(CelestialStage.EARLY, nightScene.celestial.moon.stage)
        assertTrue(nightScene.celestial.moon.x in CelestialPositionCalculator.ARC_MIN_X..CelestialPositionCalculator.ARC_MAX_X)
        assertTrue(nightScene.celestial.moon.y <= CelestialPositionCalculator.DEFAULT_HORIZON_Y)
        assertEquals("asset://moon_${nightScene.celestial.moon.phaseIndex}.webp", nightScene.moonSpriteUri)
    }

    @Test
    fun `reflexos atenuam progressivamente com nebulosidade e desaparecem com oclusão`() {
        val lookup = FakeLookup(availableFiles = setOf("summer_day_clear.webp"))

        fun sceneFor(wmoCode: Int, clouds: Int, precipitationMm: Double = 0.0) =
            WallpaperStateResolver.resolveScene(
                snapshot = baseDaySnapshot.copy(
                    wmoCode = wmoCode,
                    cloudCoverPercent = clouds,
                    precipitationMm = precipitationMm,
                ),
                nowInstant = Instant.parse("2026-07-15T12:30:00Z"),
                fallbackZoneId = ZoneOffset.UTC,
                previewOverride = WallpaperPreviewOverride(enabled = false),
                assetLookup = lookup,
            )

        val clearLowClouds = sceneFor(wmoCode = 0, clouds = 10)
        val clearMidClouds = sceneFor(wmoCode = 0, clouds = 55)
        val clearHeavyClouds = sceneFor(wmoCode = 0, clouds = 85)
        val rain = sceneFor(wmoCode = 61, clouds = 90, precipitationMm = 1.2)

        assertTrue(clearLowClouds.showWaterReflection)
        assertTrue(clearLowClouds.reflectionAlpha > clearMidClouds.reflectionAlpha)
        assertTrue(clearMidClouds.reflectionAlpha > 0f)
        assertFalse(clearHeavyClouds.showWaterReflection)
        assertEquals(0f, clearHeavyClouds.reflectionAlpha, 0.0001f)
        assertFalse("Chuva deve ocultar o reflexo na água", rain.showWaterReflection)
        assertEquals(0f, rain.reflectionAlpha, 0.0001f)
        assertFalse("Chuva forte deve ocultar o Sol (banho de luz a zero)", rain.celestial.sun.isVisible)
        assertEquals(0f, rain.celestial.sun.alpha, 0.0001f)
    }

    @Test
    fun `Natal ativo preserva a paisagem da estação e a camada festiva fica sinalizada`() {
        val lookup = FakeLookup(
            availableFiles = setOf(
                "winter_night_clear.webp",
                "winter_night_storm_wet_dark.webp",
                "winter_night_storm_wet_flash.webp",
            ),
        )
        val decNightInstant = Instant.parse("2026-12-25T22:00:00Z")

        val clearScene = WallpaperStateResolver.resolveScene(
            snapshot = null,
            nowInstant = decNightInstant,
            fallbackZoneId = ZoneOffset.UTC,
            previewOverride = WallpaperPreviewOverride(enabled = false),
            assetLookup = lookup,
            christmasMode = ChristmasWallpaperMode.AUTO,
        )
        assertTrue(clearScene.isChristmasActive)
        assertEquals("asset://winter_night_clear.webp", clearScene.primaryImageUri)
        assertFalse(clearScene.isFallbackAsset)
        assertNull(clearScene.flashImageUri)

        val stormSnapshot = baseDaySnapshot.copy(
            wmoCode = 96,
            cloudCoverPercent = 95,
            precipitationMm = 4.0,
            isDay = false,
            temperatureCelsius = 4.0,
            updatedAtMillis = decNightInstant.toEpochMilli(),
        )
        val stormScene = WallpaperStateResolver.resolveScene(
            snapshot = stormSnapshot,
            nowInstant = decNightInstant,
            fallbackZoneId = ZoneOffset.UTC,
            previewOverride = WallpaperPreviewOverride(enabled = false),
            assetLookup = lookup,
            christmasMode = ChristmasWallpaperMode.AUTO,
        )
        assertTrue(stormScene.isChristmasActive)
        assertTrue(stormScene.isStormActive)
        assertEquals("asset://winter_night_storm_wet_flash.webp", stormScene.flashImageUri)
        assertEquals("asset://winter_night_storm_wet_dark.webp", stormScene.primaryImageUri)
    }
}
