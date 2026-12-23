package io.pureg.launcher.feature.wallpaper.domain

import io.pureg.launcher.core.wallpaper.WeatherCondition as CoreWeatherCondition
import io.pureg.launcher.feature.weather.MoonPhaseCalculator as WeatherMoonPhaseCalculator
import io.pureg.launcher.feature.weather.WeatherState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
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
        val earlySunrise = 15.0 // 00:15 -> dawnStart envolve para 23:45 (1425 min)
        val eveningSunset = 1200.0
        assertEquals(DayPeriod.NIGHT, WallpaperStateResolver.resolveDayPeriod(1424.0, earlySunrise, eveningSunset))
        assertEquals(DayPeriod.SUNRISE, WallpaperStateResolver.resolveDayPeriod(1425.0, earlySunrise, eveningSunset))
        assertEquals(DayPeriod.SUNRISE, WallpaperStateResolver.resolveDayPeriod(1435.0, earlySunrise, eveningSunset))
        assertEquals(DayPeriod.SUNRISE, WallpaperStateResolver.resolveDayPeriod(5.0, earlySunrise, eveningSunset))
        assertEquals(DayPeriod.DAY, WallpaperStateResolver.resolveDayPeriod(61.0, earlySunrise, eveningSunset))

        val normalSunrise = 360.0
        val lateSunset = 1425.0 // 23:45 -> duskEnd envolve para 00:15 (15 min)
        assertEquals(DayPeriod.SUNSET, WallpaperStateResolver.resolveDayPeriod(1435.0, normalSunrise, lateSunset))
        assertEquals(DayPeriod.SUNSET, WallpaperStateResolver.resolveDayPeriod(10.0, normalSunrise, lateSunset))
        assertEquals(DayPeriod.SUNSET, WallpaperStateResolver.resolveDayPeriod(15.0, normalSunrise, lateSunset))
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
    fun `lua dinamica e seletiva ativa apenas em NIGHT CLEAR ou PARTLY_CLOUDY e desligada em CLOUDY ou oclusao`() {
        val lookup = FakeLookup(
            availableFiles = setOf(
                "winter_night_clear.webp",
                "winter_night_partly_cloudy.webp",
                "winter_night_cloudy.webp",
                "winter_night_fog.webp",
                "winter_night_rain.webp",
                "winter_night_snow.webp",
                "winter_night_storm_dry_dark.webp",
                "winter_night_storm_wet_dark.webp",
                "summer_day_clear.webp",
            ),
        )
        // Data de Quarto Minguante (~22 dias após Lua Nova): lua iluminada e fora de Lua Nova
        val baseNight = WeatherSnapshot(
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
        fun resolveNight(wmoCode: Int, clouds: Int, precip: Double = 0.0) =
            WallpaperStateResolver.resolveScene(
                snapshot = baseNight.copy(wmoCode = wmoCode, cloudCoverPercent = clouds, precipitationMm = precip),
                nowInstant = Instant.parse("2026-01-11T21:30:00Z"),
                fallbackZoneId = ZoneOffset.UTC,
                previewOverride = WallpaperPreviewOverride(enabled = false),
                assetLookup = lookup,
            )

        val clearScene = resolveNight(wmoCode = 0, clouds = 10)
        assertEquals(DayPeriod.NIGHT, clearScene.period)
        assertEquals(WeatherCondition.CLEAR, clearScene.condition)
        assertTrue(clearScene.celestial.moon.phaseIndex in 1..7)
        assertEquals(CelestialStage.EARLY, clearScene.celestial.moon.stage)
        assertTrue("NIGHT + CLEAR deve ativar Lua sintética", clearScene.celestial.moon.isVisible)
        assertTrue("NIGHT + CLEAR deve ter reflexo lunar subtil", clearScene.showWaterReflection)
        assertTrue(clearScene.reflectionAlpha in 0.01f..0.26f)

        val partlyCloudyScene = resolveNight(wmoCode = 2, clouds = 45)
        assertEquals(WeatherCondition.PARTLY_CLOUDY, partlyCloudyScene.condition)
        assertTrue("NIGHT + PARTLY_CLOUDY deve ativar Lua sintética", partlyCloudyScene.celestial.moon.isVisible)
        assertTrue(
            "Lua em PARTLY_CLOUDY deve estar atenuada face a CLEAR",
            partlyCloudyScene.celestial.moon.alpha < clearScene.celestial.moon.alpha,
        )
        assertTrue(partlyCloudyScene.showWaterReflection)

        val cloudyScene = resolveNight(wmoCode = 3, clouds = 85)
        assertEquals(WeatherCondition.CLOUDY, cloudyScene.condition)
        assertFalse("NIGHT + CLOUDY deve desligar Lua sintética (foto já tem lua)", cloudyScene.celestial.moon.isVisible)
        assertEquals(0f, cloudyScene.celestial.moon.alpha, 0.0001f)
        assertFalse(cloudyScene.showWaterReflection)
        assertEquals(0f, cloudyScene.reflectionAlpha, 0.0001f)

        val occluded = listOf(
            Triple(45, 100, 0.0), // FOG
            Triple(61, 95, 2.0),  // RAIN
            Triple(73, 95, 1.5),  // SNOW
            Triple(95, 90, 0.0),  // STORM_DRY
            Triple(96, 95, 4.0),  // STORM_WET
        )
        for ((wmo, clouds, precip) in occluded) {
            val scene = resolveNight(wmoCode = wmo, clouds = clouds, precip = precip)
            assertFalse("WMO $wmo deve desligar Lua sintética", scene.celestial.moon.isVisible)
            assertEquals(0f, scene.celestial.moon.alpha, 0.0001f)
            assertFalse("WMO $wmo não deve desenhar reflexo sintético", scene.showWaterReflection)
            assertEquals(0f, scene.reflectionAlpha, 0.0001f)
        }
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

    @Test
    fun `previewOverride nao contamina dados reais nem calculo lunar meteorologico e isNight segue sol real`() {
        val lookup = FakeLookup(
            availableFiles = setOf(
                "summer_day_clear.webp",
                "winter_night_storm_wet_dark.webp",
                "winter_night_storm_wet_flash.webp",
            ),
        )
        // Snapshot real: céu limpo com 10% de nuvens às 12:30 UTC (dia astronómico real)
        val realSnapshot = baseDaySnapshot.copy(
            wmoCode = 0,
            cloudCoverPercent = 10,
            precipitationMm = 0.0,
            isDay = false, // Simula flag cached stale da API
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
            assetLookup = lookup,
        )
        assertTrue(previewScene.isPreviewMode)
        assertEquals(95, previewScene.cloudCoverPercent)

        // O estado meteorológico real e o cálculo lunar usam sempre o cloudCover real (10%), nunca o da preview (95%)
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
        assertFalse("Às 12:30 entre nascer 05:20 e pôr 19:55 deve ser dia astronómico real", realWeatherState.isNight)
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
        assertFalse("Nuvens reais (10%) não devem ocluir a lua", realMoon.isObscuredByClouds)
        assertTrue("Nuvens de preview (95%) ocluiriam erradamente a lua", contaminatedMoon.isObscuredByClouds)

        // Crepúsculo astronómico: 05:19 é noite, 05:30 é dia, 19:40 é dia, 19:55 é noite
        assertTrue(
            WallpaperStateResolver.resolveAstronomicalIsNight(
                realSnapshot,
                Instant.parse("2026-07-15T05:19:00Z"),
                ZoneOffset.UTC,
            ),
        )
        assertFalse(
            WallpaperStateResolver.resolveAstronomicalIsNight(
                realSnapshot,
                Instant.parse("2026-07-15T05:30:00Z"),
                ZoneOffset.UTC,
            ),
        )
        assertFalse(
            WallpaperStateResolver.resolveAstronomicalIsNight(
                realSnapshot,
                Instant.parse("2026-07-15T19:40:00Z"),
                ZoneOffset.UTC,
            ),
        )
        assertTrue(
            WallpaperStateResolver.resolveAstronomicalIsNight(
                realSnapshot,
                Instant.parse("2026-07-15T19:55:00Z"),
                ZoneOffset.UTC,
            ),
        )

        // Garante que HomeScreen e WeatherForecastSideSheet não leem scene?.cloudCoverPercent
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
}
