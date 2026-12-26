package io.pureg.launcher.feature.wallpaper

import androidx.compose.ui.graphics.Color
import io.pureg.launcher.feature.wallpaper.data.CustomPhotoProcessor
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.WallpaperSourceMode
import io.pureg.launcher.feature.wallpaper.domain.WeatherCondition
import io.pureg.launcher.feature.wallpaper.ui.buildSkyClouds
import io.pureg.launcher.feature.wallpaper.ui.buildSkyStars
import io.pureg.launcher.feature.wallpaper.ui.defaultCloudCoverFor
import io.pureg.launcher.feature.wallpaper.ui.resolveMinimalStarVisibility
import io.pureg.launcher.feature.wallpaper.ui.resolveSkyPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MinimalSkyTest {

    @Test
    fun `WallpaperSourceMode includes MINIMAL_SKY and parses case-insensitively`() {
        assertEquals(
            listOf(
                WallpaperSourceMode.DYNAMIC_SCENIC,
                WallpaperSourceMode.MINIMAL_SKY,
                WallpaperSourceMode.CUSTOM_PHOTO,
            ),
            WallpaperSourceMode.entries,
        )
        assertEquals("MINIMAL_SKY", WallpaperSourceMode.MINIMAL_SKY.storedValue)
        assertEquals(WallpaperSourceMode.MINIMAL_SKY, WallpaperSourceMode.fromStored("MINIMAL_SKY"))
        assertEquals(WallpaperSourceMode.MINIMAL_SKY, WallpaperSourceMode.fromStored("minimal_sky"))
        assertEquals(WallpaperSourceMode.MINIMAL_SKY, WallpaperSourceMode.fromStored("  Minimal_Sky  "))
        assertEquals(WallpaperSourceMode.DYNAMIC_SCENIC, WallpaperSourceMode.fromStored(null))
        assertEquals(WallpaperSourceMode.DYNAMIC_SCENIC, WallpaperSourceMode.fromStored("invalid"))
    }

    @Test
    fun `CustomPhotoProcessor keeps MINIMAL_SKY untouched regardless of photo validity`() {
        assertEquals(
            WallpaperSourceMode.MINIMAL_SKY,
            CustomPhotoProcessor.resolveEffectiveSourceModeFromValidity(
                configuredMode = WallpaperSourceMode.MINIMAL_SKY,
                hasValidPhoto = false,
            ),
        )
        assertEquals(
            WallpaperSourceMode.MINIMAL_SKY,
            CustomPhotoProcessor.resolveEffectiveSourceModeFromValidity(
                configuredMode = WallpaperSourceMode.MINIMAL_SKY,
                hasValidPhoto = true,
            ),
        )
    }

    @Test
    fun `resolveSkyPalette adapts colors and horizon glow to DayPeriod and WeatherCondition`() {
        val clearDay = resolveSkyPalette(DayPeriod.DAY, WeatherCondition.CLEAR, 5)
        val clearNight = resolveSkyPalette(DayPeriod.NIGHT, WeatherCondition.CLEAR, 5)
        val sunrise = resolveSkyPalette(DayPeriod.SUNRISE, WeatherCondition.CLEAR, 10)
        val sunset = resolveSkyPalette(DayPeriod.SUNSET, WeatherCondition.CLEAR, 10)
        val stormDay = resolveSkyPalette(DayPeriod.DAY, WeatherCondition.STORM_WET, 98)
        val fogDay = resolveSkyPalette(DayPeriod.DAY, WeatherCondition.FOG, 75)

        // Dia limpo é significativamente mais luminoso do que noite limpa
        assertTrue(relativeLuma(clearDay.stop2) > relativeLuma(clearNight.stop2))
        // Tempestade escurece o céu diurno face a céu limpo
        assertTrue(relativeLuma(stormDay.stop0) < relativeLuma(clearDay.stop0))
        // Nascer e pôr do sol têm brilho de horizonte mais marcado do que a noite
        assertTrue(sunrise.horizonGlowAlpha > clearNight.horizonGlowAlpha)
        assertTrue(sunset.horizonGlowAlpha > clearNight.horizonGlowAlpha)
        // Paletas distintas para cada período principal
        assertNotEquals(sunrise.stop3, clearDay.stop3)
        assertNotEquals(sunset.stop3, clearDay.stop3)
        assertNotEquals(fogDay.stop0, clearDay.stop0)
    }

    @Test
    fun `buildSkyClouds scales with weather condition and reduces layers in ultraLight`() {
        val clearLow = buildSkyClouds(WeatherCondition.CLEAR, cloudCoverPercent = 5, ultraLight = false)
        assertTrue(clearLow.isEmpty())

        val clearLight = buildSkyClouds(WeatherCondition.CLEAR, cloudCoverPercent = 20, ultraLight = false)
        val partly = buildSkyClouds(WeatherCondition.PARTLY_CLOUDY, cloudCoverPercent = 45, ultraLight = false)
        val cloudy = buildSkyClouds(WeatherCondition.CLOUDY, cloudCoverPercent = 85, ultraLight = false)
        val storm = buildSkyClouds(WeatherCondition.STORM_WET, cloudCoverPercent = 98, ultraLight = false)
        val cloudyUltra = buildSkyClouds(WeatherCondition.CLOUDY, cloudCoverPercent = 85, ultraLight = true)

        assertTrue(clearLight.isNotEmpty())
        assertTrue(partly.size > clearLight.size)
        assertTrue(cloudy.size > partly.size)
        assertTrue(storm.size >= cloudy.size)
        assertTrue(cloudyUltra.size < cloudy.size)
        assertTrue(cloudy.all { it.puffs.isNotEmpty() && it.baseAlpha in 0.05f..0.75f })
    }

    @Test
    fun `resolveMinimalStarVisibility shows stars only on clear or partly cloudy nights`() {
        assertEquals(0f, resolveMinimalStarVisibility(isNight = false, condition = WeatherCondition.CLEAR), 0.001f)
        assertEquals(0f, resolveMinimalStarVisibility(isNight = false, condition = WeatherCondition.PARTLY_CLOUDY), 0.001f)
        assertEquals(1f, resolveMinimalStarVisibility(isNight = true, condition = WeatherCondition.CLEAR), 0.001f)
        assertEquals(0.50f, resolveMinimalStarVisibility(isNight = true, condition = WeatherCondition.PARTLY_CLOUDY), 0.001f)
        assertEquals(0f, resolveMinimalStarVisibility(isNight = true, condition = WeatherCondition.CLOUDY), 0.001f)
        assertEquals(0f, resolveMinimalStarVisibility(isNight = true, condition = WeatherCondition.RAIN), 0.001f)
        assertEquals(0f, resolveMinimalStarVisibility(isNight = true, condition = WeatherCondition.STORM_WET), 0.001f)
        assertEquals(0f, resolveMinimalStarVisibility(isNight = true, condition = WeatherCondition.SNOW), 0.001f)
        assertEquals(0f, resolveMinimalStarVisibility(isNight = true, condition = WeatherCondition.FOG), 0.001f)
    }

    @Test
    fun `buildSkyStars reduces count in ultraLight and stays within valid screen bounds`() {
        val normalStars = buildSkyStars(ultraLight = false)
        val ultraLightStars = buildSkyStars(ultraLight = true)

        assertTrue(ultraLightStars.size < normalStars.size)
        assertTrue(normalStars.isNotEmpty())
        assertTrue(normalStars.all { it.xFraction in 0f..1f && it.yFraction in 0f..1f && it.baseAlpha in 0f..1f })
    }

    @Test
    fun `defaultCloudCoverFor increases from clear to storm`() {
        assertTrue(defaultCloudCoverFor(WeatherCondition.CLEAR) < defaultCloudCoverFor(WeatherCondition.PARTLY_CLOUDY))
        assertTrue(defaultCloudCoverFor(WeatherCondition.PARTLY_CLOUDY) < defaultCloudCoverFor(WeatherCondition.CLOUDY))
        assertTrue(defaultCloudCoverFor(WeatherCondition.CLOUDY) <= defaultCloudCoverFor(WeatherCondition.STORM_WET))
    }

    private fun relativeLuma(color: Color): Float =
        0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue
}
