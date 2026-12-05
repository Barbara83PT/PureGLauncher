package io.pureg.launcher.feature.wallpaper.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class ChristmasWallpaperModeTest {

    @Test
    fun christmasSeason_coversDec1ToJan6InclusiveOnly() {
        assertFalse(SeasonCalculator.isChristmasPeriod(LocalDate.of(2026, 11, 30)))
        assertTrue(SeasonCalculator.isChristmasPeriod(LocalDate.of(2026, 12, 1)))
        assertTrue(SeasonCalculator.isChristmasPeriod(LocalDate.of(2026, 12, 25)))
        assertTrue(SeasonCalculator.isChristmasPeriod(LocalDate.of(2026, 12, 31)))
        assertTrue(SeasonCalculator.isChristmasPeriod(LocalDate.of(2027, 1, 1)))
        assertTrue(SeasonCalculator.isChristmasPeriod(LocalDate.of(2027, 1, 6)))
        assertFalse(SeasonCalculator.isChristmasPeriod(LocalDate.of(2027, 1, 7)))
    }

    @Test
    fun christmasWallpaperMode_respectsAutoOnAndOff() {
        val dec4 = LocalDate.of(2026, 12, 4)
        val jul15 = LocalDate.of(2026, 7, 15)

        assertTrue(ChristmasWallpaperMode.AUTO.isActive(dec4))
        assertFalse(ChristmasWallpaperMode.AUTO.isActive(jul15))

        assertTrue(ChristmasWallpaperMode.ON.isActive(jul15))
        assertFalse(ChristmasWallpaperMode.OFF.isActive(dec4))
    }

    @Test
    fun resolver_prefersChristmasUriWhenActiveAndFallsBackOtherwise() {
        val fakeLookup = object : WallpaperAssetLookup {
            override fun resolvePrimaryUri(
                season: Season,
                period: DayPeriod,
                condition: WeatherCondition,
            ): String = "file:///android_asset/wallpapers/packs/default/${season.assetKey}_${period.assetKey}_clear.webp"

            override fun resolveFlashUri(
                season: Season,
                period: DayPeriod,
                condition: WeatherCondition,
            ): String? = if (condition.isStorm) {
                "file:///android_asset/wallpapers/packs/default/${season.assetKey}_${period.assetKey}_storm_wet_flash.webp"
            } else {
                null
            }

            override fun resolveForegroundMaskUri(season: Season): String? = null
            override fun resolveMoonSpriteUri(phaseIndex: Int): String? = null
            override fun resolveChristmasUri(period: DayPeriod, condition: WeatherCondition): String =
                "file:///android_asset/wallpapers/packs/christmas/christmas_${period.assetKey}_clear.webp"
        }

        val decNightInstant = Instant.parse("2026-12-04T22:00:00Z")
        val julNightInstant = Instant.parse("2026-07-04T22:00:00Z")

        val sceneDecAuto = WallpaperStateResolver.resolveScene(
            snapshot = null,
            nowInstant = decNightInstant,
            fallbackZoneId = ZoneOffset.UTC,
            previewOverride = WallpaperPreviewOverride(),
            assetLookup = fakeLookup,
            christmasMode = ChristmasWallpaperMode.AUTO,
        )
        assertTrue(sceneDecAuto.isChristmasActive)
        assertEquals(
            "file:///android_asset/wallpapers/packs/christmas/christmas_night_clear.webp",
            sceneDecAuto.primaryImageUri,
        )

        val sceneDecStorm = WallpaperStateResolver.resolveScene(
            snapshot = WeatherSnapshot(
                cityName = "Test",
                latitude = 38.7,
                longitude = -9.1,
                wmoCode = 99,
                cloudCoverPercent = 95,
                precipitationMm = 8.0,
                isDay = false,
                temperatureCelsius = 9.0,
                sunriseEpochMillis = 0L,
                sunsetEpochMillis = 0L,
                timezoneId = "UTC",
                updatedAtMillis = decNightInstant.toEpochMilli(),
            ),
            nowInstant = decNightInstant,
            fallbackZoneId = ZoneOffset.UTC,
            previewOverride = WallpaperPreviewOverride(),
            assetLookup = fakeLookup,
            christmasMode = ChristmasWallpaperMode.AUTO,
        )
        assertTrue(sceneDecStorm.isChristmasActive)
        assertTrue(sceneDecStorm.isStormActive)
        assertEquals(null, sceneDecStorm.flashImageUri)

        val sceneJulAuto = WallpaperStateResolver.resolveScene(
            snapshot = null,
            nowInstant = julNightInstant,
            fallbackZoneId = ZoneOffset.UTC,
            previewOverride = WallpaperPreviewOverride(),
            assetLookup = fakeLookup,
            christmasMode = ChristmasWallpaperMode.AUTO,
        )
        assertFalse(sceneJulAuto.isChristmasActive)
        assertTrue(sceneJulAuto.primaryImageUri.contains("/packs/default/"))
    }
}
