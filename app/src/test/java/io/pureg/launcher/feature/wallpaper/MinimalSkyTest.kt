package io.pureg.launcher.feature.wallpaper

import androidx.compose.ui.graphics.Color
import io.pureg.launcher.feature.wallpaper.data.CustomPhotoProcessor
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.LocalAstronomyCalculator
import io.pureg.launcher.feature.wallpaper.domain.SkyMotionMode
import io.pureg.launcher.feature.wallpaper.domain.WallpaperSourceMode
import io.pureg.launcher.feature.wallpaper.domain.WeatherCondition
import io.pureg.launcher.feature.wallpaper.ui.CONVEYOR_OVERLAP_FRACTION
import io.pureg.launcher.feature.wallpaper.ui.CONVEYOR_PANE_WIDTH_FACTOR
import io.pureg.launcher.feature.wallpaper.ui.MINIMAL_SKY_ANIMATED_FRAME_NANOS
import io.pureg.launcher.feature.wallpaper.ui.MOON_SPRITE_MASK_COLORS
import io.pureg.launcher.feature.wallpaper.ui.MOON_SPRITE_MASK_STOPS
import io.pureg.launcher.feature.wallpaper.ui.MoonPhaseSprite
import io.pureg.launcher.feature.wallpaper.ui.SUN_CORE_BASE_RADIUS_PX
import io.pureg.launcher.feature.wallpaper.ui.SUN_CORONA_EXPONENTIAL_ALPHAS
import io.pureg.launcher.feature.wallpaper.ui.SUN_CORONA_EXPONENTIAL_STOPS
import io.pureg.launcher.feature.wallpaper.ui.SUN_DAY_BASE_SIDE_PX
import io.pureg.launcher.feature.wallpaper.ui.SUN_GOLDEN_BASE_SIDE_PX
import io.pureg.launcher.feature.wallpaper.ui.SUN_INNER_CORONA_PERIOD_SEC
import io.pureg.launcher.feature.wallpaper.ui.SUN_OUTER_CORONA_PERIOD_SEC
import io.pureg.launcher.feature.wallpaper.ui.SkyAnimationPausePolicy
import io.pureg.launcher.feature.wallpaper.ui.SkyDecodeTier
import io.pureg.launcher.feature.wallpaper.ui.SkyPhaseAsset
import io.pureg.launcher.feature.wallpaper.ui.SunSpriteAsset
import io.pureg.launcher.feature.wallpaper.ui.TOP_READABILITY_SCRIM_HEIGHT_FRACTION
import io.pureg.launcher.feature.wallpaper.ui.WeatherOverlayAsset
import io.pureg.launcher.feature.wallpaper.ui.buildPreallocatedHailParticles
import io.pureg.launcher.feature.wallpaper.ui.buildSkyStars
import io.pureg.launcher.feature.wallpaper.ui.computeConveyorPaneGeometry
import io.pureg.launcher.feature.wallpaper.ui.computePeriodicPhase
import io.pureg.launcher.feature.wallpaper.ui.defaultCloudCoverFor
import io.pureg.launcher.feature.wallpaper.ui.doesSegmentIntersectMoonZone
import io.pureg.launcher.feature.wallpaper.ui.resolveContinuousSkyPalette
import io.pureg.launcher.feature.wallpaper.ui.resolveContinuousStarVisibility
import io.pureg.launcher.feature.wallpaper.ui.resolveEffectiveSkyMotionProfile
import io.pureg.launcher.feature.wallpaper.ui.resolveMinimalStarVisibility
import io.pureg.launcher.feature.wallpaper.ui.resolveMoonAlpha
import io.pureg.launcher.feature.wallpaper.ui.resolveMoonBreakthroughAlpha
import io.pureg.launcher.feature.wallpaper.ui.resolveMoonNightVisibility
import io.pureg.launcher.feature.wallpaper.ui.resolveMoonOcclusionRadiusPx
import io.pureg.launcher.feature.wallpaper.ui.resolveMoonOrientationSpec
import io.pureg.launcher.feature.wallpaper.ui.resolveMoonSpriteSizePx
import io.pureg.launcher.feature.wallpaper.ui.resolvePhaseLightCalibration
import io.pureg.launcher.feature.wallpaper.ui.resolveSinglePlateCloudTransform
import io.pureg.launcher.feature.wallpaper.ui.resolveSkyPalette
import io.pureg.launcher.feature.wallpaper.ui.resolveSkyPhaseBlend
import io.pureg.launcher.feature.wallpaper.ui.resolveSolarAtmospherePulse
import io.pureg.launcher.feature.wallpaper.ui.resolveSolarWindowSpec
import io.pureg.launcher.feature.wallpaper.ui.resolveTopReadabilityScrimAlpha
import io.pureg.launcher.feature.wallpaper.ui.resolveWeatherClimateRecipe
import io.pureg.launcher.feature.wallpaper.ui.resolveWeatherPhotoOverlays
import io.pureg.launcher.feature.wallpaper.ui.samplePaletteColorAtY
import io.pureg.launcher.feature.wallpaper.ui.shouldPrioritizePrimarySkyColdStart
import io.pureg.launcher.feature.wallpaper.ui.shouldStartSkyTransition
import io.pureg.launcher.feature.wallpaper.ui.spawnShootingStarAvoidingMoon
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.abs

class MinimalSkyTest {

    @Test
    fun `WallpaperSourceMode unifies dynamic mode on MINIMAL_SKY and migrates legacy DYNAMIC_SCENIC safely`() {
        assertEquals(
            listOf(
                WallpaperSourceMode.MINIMAL_SKY,
                WallpaperSourceMode.CUSTOM_PHOTO,
            ),
            WallpaperSourceMode.entries,
        )
        assertEquals("MINIMAL_SKY", WallpaperSourceMode.MINIMAL_SKY.storedValue)
        assertEquals(WallpaperSourceMode.MINIMAL_SKY, WallpaperSourceMode.fromStored("MINIMAL_SKY"))
        assertEquals(WallpaperSourceMode.MINIMAL_SKY, WallpaperSourceMode.fromStored("minimal_sky"))
        assertEquals(WallpaperSourceMode.MINIMAL_SKY, WallpaperSourceMode.fromStored("  Minimal_Sky  "))
        assertEquals(WallpaperSourceMode.MINIMAL_SKY, WallpaperSourceMode.fromStored("DYNAMIC_SCENIC"))
        assertEquals(WallpaperSourceMode.MINIMAL_SKY, WallpaperSourceMode.fromStored("dynamic_scenic"))
        assertEquals(WallpaperSourceMode.MINIMAL_SKY, WallpaperSourceMode.fromStored("  Dynamic_Scenic  "))
        assertEquals(WallpaperSourceMode.MINIMAL_SKY, WallpaperSourceMode.fromStored(null))
        assertEquals(WallpaperSourceMode.MINIMAL_SKY, WallpaperSourceMode.fromStored(""))
        assertEquals(WallpaperSourceMode.MINIMAL_SKY, WallpaperSourceMode.fromStored("invalid"))
        assertEquals(WallpaperSourceMode.CUSTOM_PHOTO, WallpaperSourceMode.fromStored("CUSTOM_PHOTO"))
    }

    @Test
    fun `SkyMotionMode AUTO resolves static 720p on 2 GB or less RAM and animated 1080p ARGB_8888 above 2 GB`() {
        val ram15Gb = (1.5 * 1024 * 1024 * 1024).toLong()
        val ram2GbExact = 2L * 1024L * 1024L * 1024L
        val ram2GbPlusOne = ram2GbExact + 1L
        val ram3Gb = 3L * 1024L * 1024L * 1024L
        val ram4Gb = 4L * 1024L * 1024L * 1024L

        val auto15 = resolveEffectiveSkyMotionProfile(SkyMotionMode.AUTO, ram15Gb, isSystemLowRam = false)
        assertFalse(auto15.isAnimated)
        assertEquals(SkyDecodeTier.STATIC_720P_RGB565, auto15.decodeTier)
        assertTrue(auto15.decodeTier.preferRgb565ForOpaque)
        assertEquals(1280, auto15.decodeTier.skyTargetWidth)
        assertEquals(720, auto15.decodeTier.skyTargetHeight)
        assertEquals(0L, auto15.frameIntervalNanos)

        val auto2Exact = resolveEffectiveSkyMotionProfile(SkyMotionMode.AUTO, ram2GbExact, isSystemLowRam = false)
        assertFalse(auto2Exact.isAnimated)
        assertEquals(SkyDecodeTier.STATIC_720P_RGB565, auto2Exact.decodeTier)

        val autoLowRamFlag = resolveEffectiveSkyMotionProfile(SkyMotionMode.AUTO, ram4Gb, isSystemLowRam = true)
        assertFalse(autoLowRamFlag.isAnimated)
        assertEquals(SkyDecodeTier.STATIC_720P_RGB565, autoLowRamFlag.decodeTier)

        val auto2Plus = resolveEffectiveSkyMotionProfile(SkyMotionMode.AUTO, ram2GbPlusOne, isSystemLowRam = false)
        assertTrue(auto2Plus.isAnimated)
        assertEquals(SkyDecodeTier.ANIMATED_1080P, auto2Plus.decodeTier)
        assertFalse(auto2Plus.decodeTier.preferRgb565ForOpaque)
        assertEquals(1920, auto2Plus.decodeTier.skyTargetWidth)
        assertEquals(1080, auto2Plus.decodeTier.skyTargetHeight)
        assertEquals(MINIMAL_SKY_ANIMATED_FRAME_NANOS, auto2Plus.frameIntervalNanos)

        val auto3 = resolveEffectiveSkyMotionProfile(SkyMotionMode.AUTO, ram3Gb, isSystemLowRam = false)
        assertTrue(auto3.isAnimated)
        assertEquals(SkyDecodeTier.ANIMATED_1080P, auto3.decodeTier)

        val forcedAnimated = resolveEffectiveSkyMotionProfile(SkyMotionMode.ANIMATED, ram15Gb, isSystemLowRam = true)
        assertTrue(forcedAnimated.isAnimated)
        assertEquals(SkyDecodeTier.ANIMATED_1080P, forcedAnimated.decodeTier)

        val forcedStatic = resolveEffectiveSkyMotionProfile(SkyMotionMode.STATIC, ram4Gb, isSystemLowRam = false)
        assertFalse(forcedStatic.isAnimated)
        assertEquals(SkyDecodeTier.STATIC_720P_RGB565, forcedStatic.decodeTier)

        assertTrue(SkyDecodeTier.STATIC_720P_RGB565.maxCacheBytes < SkyDecodeTier.ANIMATED_1080P.maxCacheBytes)
    }

    @Test
    fun `resolveSkyPhaseBlend traverses all 10 photographic sky phases continuously across 24h`() {
        assertEquals(10, SkyPhaseAsset.entries.size)

        val deepNight = resolveSkyPhaseBlend(solarElevationDeg = -18f, isSolarAfternoon = false)
        assertEquals(SkyPhaseAsset.NIGHT, deepNight.primary)
        assertEquals(0f, deepNight.blendFactor, 0.001f)

        val nightToAlvorada = resolveSkyPhaseBlend(solarElevationDeg = -10f, isSolarAfternoon = false)
        assertEquals(SkyPhaseAsset.NIGHT, nightToAlvorada.primary)
        assertEquals(SkyPhaseAsset.ALVORADA, nightToAlvorada.secondary)
        assertTrue(nightToAlvorada.blendFactor in 0.1f..0.9f)

        val alvoradaToDawn = resolveSkyPhaseBlend(solarElevationDeg = -1f, isSolarAfternoon = false)
        assertEquals(SkyPhaseAsset.ALVORADA, alvoradaToDawn.primary)
        assertEquals(SkyPhaseAsset.DAWN, alvoradaToDawn.secondary)
        assertTrue(alvoradaToDawn.blendFactor in 0.1f..0.9f)

        val dawnToEarlyMorning = resolveSkyPhaseBlend(solarElevationDeg = 8f, isSolarAfternoon = false)
        assertEquals(SkyPhaseAsset.DAWN, dawnToEarlyMorning.primary)
        assertEquals(SkyPhaseAsset.EARLY_MORNING, dawnToEarlyMorning.secondary)
        assertTrue(dawnToEarlyMorning.blendFactor in 0.1f..0.9f)

        val earlyToMorning = resolveSkyPhaseBlend(solarElevationDeg = 20f, isSolarAfternoon = false)
        assertEquals(SkyPhaseAsset.EARLY_MORNING, earlyToMorning.primary)
        assertEquals(SkyPhaseAsset.MORNING, earlyToMorning.secondary)
        assertTrue(earlyToMorning.blendFactor in 0.1f..0.9f)

        val morningToMidday = resolveSkyPhaseBlend(solarElevationDeg = 35f, isSolarAfternoon = false)
        assertEquals(SkyPhaseAsset.MORNING, morningToMidday.primary)
        assertEquals(SkyPhaseAsset.MIDDAY, morningToMidday.secondary)
        assertTrue(morningToMidday.blendFactor in 0.1f..0.9f)

        val midday = resolveSkyPhaseBlend(solarElevationDeg = 48f, isSolarAfternoon = false)
        assertEquals(SkyPhaseAsset.MIDDAY, midday.primary)
        assertEquals(0f, midday.blendFactor, 0.001f)

        val middayToAfternoon = resolveSkyPhaseBlend(solarElevationDeg = 34f, isSolarAfternoon = true)
        assertEquals(SkyPhaseAsset.MIDDAY, middayToAfternoon.primary)
        assertEquals(SkyPhaseAsset.AFTERNOON, middayToAfternoon.secondary)
        assertTrue(middayToAfternoon.blendFactor in 0.1f..0.9f)

        val afternoonToLate = resolveSkyPhaseBlend(solarElevationDeg = 18f, isSolarAfternoon = true)
        assertEquals(SkyPhaseAsset.AFTERNOON, afternoonToLate.primary)
        assertEquals(SkyPhaseAsset.LATE_AFTERNOON, afternoonToLate.secondary)
        assertTrue(afternoonToLate.blendFactor in 0.1f..0.9f)

        val lateToSunset = resolveSkyPhaseBlend(solarElevationDeg = 6f, isSolarAfternoon = true)
        assertEquals(SkyPhaseAsset.LATE_AFTERNOON, lateToSunset.primary)
        assertEquals(SkyPhaseAsset.SUNSET, lateToSunset.secondary)
        assertTrue(lateToSunset.blendFactor in 0.1f..0.9f)

        val sunsetToCrepusculo = resolveSkyPhaseBlend(solarElevationDeg = -3f, isSolarAfternoon = true)
        assertEquals(SkyPhaseAsset.SUNSET, sunsetToCrepusculo.primary)
        assertEquals(SkyPhaseAsset.CREPUSCULO, sunsetToCrepusculo.secondary)
        assertTrue(sunsetToCrepusculo.blendFactor in 0.1f..0.9f)

        val crepusculoToNight = resolveSkyPhaseBlend(solarElevationDeg = -11f, isSolarAfternoon = true)
        assertEquals(SkyPhaseAsset.CREPUSCULO, crepusculoToNight.primary)
        assertEquals(SkyPhaseAsset.NIGHT, crepusculoToNight.secondary)
        assertTrue(crepusculoToNight.blendFactor in 0.1f..0.9f)
    }

    @Test
    fun `resolveSolarWindowSpec preserves clean twilight gap, switches Day and Golden, and adds breakthrough through clouds`() {
        // Crepúsculo limpo (-4°): nem Sol nem Lua visíveis
        val twilightSun = resolveSolarWindowSpec(
            solarElevationDeg = -4f,
            isSolarAfternoon = false,
            sunArcProgress = 0f,
            condition = WeatherCondition.CLEAR,
        )
        assertFalse(twilightSun.isVisible)
        assertEquals(0f, resolveMoonAlpha(-4f, WeatherCondition.CLEAR, moonPhaseIndex = 4), 0.001f)

        // Amanhecer: Sol Dourado + brilho lateral esquerdo
        val sunrise = resolveSolarWindowSpec(
            solarElevationDeg = 3f,
            isSolarAfternoon = false,
            sunArcProgress = 0.08f,
            condition = WeatherCondition.CLEAR,
        )
        assertTrue(sunrise.isVisible)
        assertTrue(sunrise.goldenWeight > 0.8f)
        assertTrue(sunrise.dawnHorizonGlowAlpha > 0.25f)
        assertEquals(0f, sunrise.sunsetHorizonGlowAlpha, 0.001f)

        // Meio-dia limpo: Sol de Dia predominante
        val middayClear = resolveSolarWindowSpec(
            solarElevationDeg = 50f,
            isSolarAfternoon = false,
            sunArcProgress = 0.50f,
            condition = WeatherCondition.CLEAR,
        )
        assertTrue(middayClear.isVisible)
        assertEquals(1f, middayClear.dayWeight, 0.001f)
        assertEquals(1f, middayClear.discVisibility, 0.001f)
        assertEquals(0f, middayClear.breakthroughAlpha, 0.001f)

        // Oclusão física real atrás das nuvens: Sol presente em todos os 10 climas,
        // difuso em OVERCAST/FOG e reduzido ~35% em HEAVY_RAIN, THUNDERSTORM e THUNDERSTORM_HAIL
        val overcastDay = resolveSolarWindowSpec(42f, false, 0.5f, WeatherCondition.OVERCAST)
        val fogDay = resolveSolarWindowSpec(42f, false, 0.5f, WeatherCondition.FOG)
        val heavyRainDay = resolveSolarWindowSpec(42f, false, 0.5f, WeatherCondition.HEAVY_RAIN)
        val stormDay = resolveSolarWindowSpec(42f, false, 0.5f, WeatherCondition.THUNDERSTORM)
        val hailStormDay = resolveSolarWindowSpec(42f, false, 0.5f, WeatherCondition.THUNDERSTORM_HAIL)
        assertTrue(overcastDay.discVisibility in 0.50f..0.70f)
        assertTrue(fogDay.discVisibility in 0.48f..0.65f)
        assertTrue("Chuva forte reduz transparência do astro atrás das nuvens", heavyRainDay.discVisibility < overcastDay.discVisibility * 0.60f)
        assertTrue("Trovoada reduz transparência do astro atrás das nuvens", stormDay.discVisibility < overcastDay.discVisibility * 0.55f)
        assertTrue("Trovoada com granizo reduz transparência do astro", hailStormDay.discVisibility < stormDay.discVisibility)
        assertEquals(0f, overcastDay.breakthroughAlpha, 0.001f)
    }

    @Test
    fun `resolveWeatherPhotoOverlays distinguishes all 10 climates in Static and Animated including Showers and Hail`() {
        val lightRainAnim = resolveWeatherPhotoOverlays(WeatherCondition.LIGHT_RAIN, 88, 30f, 0.5f, isAnimated = true)
        val lightRainStatic = resolveWeatherPhotoOverlays(WeatherCondition.LIGHT_RAIN, 88, 30f, 0.5f, isAnimated = false)
        assertTrue(lightRainAnim.rainFarAlpha > 0.3f && lightRainAnim.rainNearAlpha > 0.15f)
        assertTrue(lightRainStatic.rainFarAlpha in 0.25f..0.45f)
        assertEquals(0f, lightRainStatic.rainNearAlpha, 0.001f)

        val heavyRainAnim = resolveWeatherPhotoOverlays(WeatherCondition.HEAVY_RAIN, 95, 30f, 0.5f, isAnimated = true)
        assertTrue("Chuva forte deve ser mais densa que chuva fraca", heavyRainAnim.rainFarAlpha > lightRainAnim.rainFarAlpha)

        val showersAnim = resolveWeatherPhotoOverlays(WeatherCondition.SHOWERS, 70, 30f, 0.5f, isAnimated = true)
        assertTrue("Aguaceiros devem ativar aberta luminosa sunBreak", showersAnim.sunBreakAlpha > 0.35f)
        assertTrue(resolveWeatherClimateRecipe(WeatherCondition.SHOWERS).stormCloudRightMask)

        val snowAnim = resolveWeatherPhotoOverlays(WeatherCondition.SNOW, 88, 20f, 0.5f, isAnimated = true)
        val snowStatic = resolveWeatherPhotoOverlays(WeatherCondition.SNOW, 88, 20f, 0.5f, isAnimated = false)
        assertTrue(snowAnim.snowFarAlpha > 0.5f && snowAnim.snowNearAlpha > 0.4f)
        assertTrue(snowStatic.snowFarAlpha in 0.45f..0.65f)
        assertEquals(0f, snowStatic.snowNearAlpha, 0.001f)

        val stormStatic = resolveWeatherPhotoOverlays(WeatherCondition.THUNDERSTORM, 96, 20f, 0.5f, isAnimated = false)
        assertTrue(stormStatic.rainFarAlpha in 0.40f..0.60f)
        assertEquals(0f, stormStatic.rainNearAlpha, 0.001f)
        assertTrue("Trovoada estática deve mostrar relâmpago imponente", stormStatic.staticLightningBoltAlpha >= 0.85f)
        assertEquals(0f, stormStatic.hailFarAlpha, 0.001f)

        val hailStatic = resolveWeatherPhotoOverlays(WeatherCondition.THUNDERSTORM_HAIL, 98, 20f, 0.5f, isAnimated = false)
        val hailAnim = resolveWeatherPhotoOverlays(WeatherCondition.THUNDERSTORM_HAIL, 98, 20f, 0.5f, isAnimated = true)
        assertTrue("Granizo deve estar visível em Estático", hailStatic.hailFarAlpha > 0.4f)
        assertTrue("Granizo deve ter 2 camadas em Animado", hailAnim.hailFarAlpha > 0.6f && hailAnim.hailNearAlpha > 0.5f)
        assertTrue(buildPreallocatedHailParticles().size >= 50)

        val stormRecipe = resolveWeatherClimateRecipe(WeatherCondition.THUNDERSTORM)
        val hailRecipe = resolveWeatherClimateRecipe(WeatherCondition.THUNDERSTORM_HAIL)
        assertNotEquals(
            "Posição/espelhamento do relâmpago estático deve diferir entre Trovoada e Trovoada c/ Granizo",
            stormRecipe.staticLightningFlipX,
            hailRecipe.staticLightningFlipX,
        )
        assertEquals("No modo Animado o relâmpago é controlado pelo agendador multi-pulso", 0f, hailAnim.staticLightningBoltAlpha, 0.001f)
    }

    @Test
    fun `MoonPhaseSprite maps all 8 lunar phases with New Moon hidden and 7 normalized sprites`() {
        assertNull(MoonPhaseSprite.fromPhaseIndex(0))
        assertEquals(MoonPhaseSprite.WAXING_CRESCENT, MoonPhaseSprite.fromPhaseIndex(1))
        assertEquals(MoonPhaseSprite.FIRST_QUARTER, MoonPhaseSprite.fromPhaseIndex(2))
        assertEquals(MoonPhaseSprite.WAXING_GIBBOUS, MoonPhaseSprite.fromPhaseIndex(3))
        assertEquals(MoonPhaseSprite.FULL, MoonPhaseSprite.fromPhaseIndex(4))
        assertEquals(MoonPhaseSprite.WANING_GIBBOUS, MoonPhaseSprite.fromPhaseIndex(5))
        assertEquals(MoonPhaseSprite.LAST_QUARTER, MoonPhaseSprite.fromPhaseIndex(6))
        assertEquals(MoonPhaseSprite.WANING_CRESCENT, MoonPhaseSprite.fromPhaseIndex(7))

        assertNull(MoonPhaseSprite.fromPhaseFraction(0.0f))
        assertEquals(MoonPhaseSprite.FULL, MoonPhaseSprite.fromPhaseFraction(0.50f))
        assertEquals(7, MoonPhaseSprite.entries.size)

        val size1080 = resolveMoonSpriteSizePx(1080f)
        assertTrue(size1080 in 72f..160f)
        assertTrue("Lua maior e consistente com o protetor de ecrã", size1080 > 148f)
        assertEquals(
            size1080 * MoonPhaseSprite.NORMALIZED_DISC_RADIUS_FRACTION * 0.985f,
            resolveMoonOcclusionRadiusPx(size1080),
            0.01f,
        )

        assertEquals(1f, resolveMoonNightVisibility(-16f), 0.001f)
        assertEquals(0f, resolveMoonNightVisibility(-7.5f), 0.001f)
        assertTrue(resolveMoonAlpha(-14f, WeatherCondition.CLEAR, moonPhaseIndex = 4) > 0.95f)
        assertEquals(0f, resolveMoonAlpha(-14f, WeatherCondition.CLEAR, moonPhaseIndex = 0), 0.001f)
        assertTrue(
            "Lua existe atrás das nuvens em OVERCAST mas mais atenuada que em CLEAR",
            resolveMoonAlpha(-14f, WeatherCondition.OVERCAST, moonPhaseIndex = 4) in 0.45f..0.70f,
        )
        assertTrue(
            "Lua em THUNDERSTORM é reduzida ~35% atrás do teto carregado",
            resolveMoonAlpha(-14f, WeatherCondition.THUNDERSTORM, moonPhaseIndex = 4) < 0.32f,
        )
    }

    @Test
    fun `moon radial mask stops preserve full lunar disc limb in half-size shader coordinates`() {
        assertEquals(MOON_SPRITE_MASK_STOPS.size, MOON_SPRITE_MASK_COLORS.size)
        assertTrue(MOON_SPRITE_MASK_STOPS.size >= 3)
        for (i in 1 until MOON_SPRITE_MASK_STOPS.size) {
            assertTrue(
                "Paragens da máscara lunar devem ser estritamente crescentes",
                MOON_SPRITE_MASK_STOPS[i] > MOON_SPRITE_MASK_STOPS[i - 1],
            )
        }

        // O gradiente DST_IN usa raio `half = sidePx * 0.5f`; o raio do disco lunar (389/1024 de
        // sidePx) corresponde a 389/512 (~0.76) em coordenadas normalizadas de `half`.
        val limbInHalfUnits = MoonPhaseSprite.NORMALIZED_DISC_RADIUS_FRACTION * 2f
        val spriteSize = resolveMoonSpriteSizePx(1080f)
        val occlusionInHalfUnits = resolveMoonOcclusionRadiusPx(spriteSize) / (spriteSize * 0.5f)

        val maxFullOpaqueStop = MOON_SPRITE_MASK_STOPS.indices
            .filter { ((MOON_SPRITE_MASK_COLORS[it] ushr 24) and 0xFF) == 0xFF }
            .maxOf { MOON_SPRITE_MASK_STOPS[it] }

        assertTrue(
            "Máscara opaca ($maxFullOpaqueStop) tem de cobrir todo o limbo lunar ($limbInHalfUnits)",
            maxFullOpaqueStop > limbInHalfUnits,
        )
        assertTrue(
            "Máscara opaca ($maxFullOpaqueStop) tem de cobrir o disco de oclusão ($occlusionInHalfUnits)",
            maxFullOpaqueStop > occlusionInHalfUnits,
        )
        assertEquals(0, (MOON_SPRITE_MASK_COLORS.last() ushr 24) and 0xFF)
        assertTrue(
            "Máscara lunar tem de atingir transparência total antes da borda do quadrado (1.0)",
            MOON_SPRITE_MASK_STOPS.last() in (limbInHalfUnits + 0.08f)..0.99f,
        )
    }

    @Test
    fun `single-plate cloud drift never exposes edges and static mode stays centered`() {
        val staticTx = resolveSinglePlateCloudTransform(
            isStormCanopy = false,
            timeSec = 42f,
            isAnimated = false,
        )
        assertEquals(1f, staticTx.scale, 0.0001f)
        assertEquals(0f, staticTx.offsetXFraction, 0.0001f)
        assertEquals(0f, staticTx.offsetYFraction, 0.0001f)

        for (sec in 0..240 step 7) {
            val animTx = resolveSinglePlateCloudTransform(
                isStormCanopy = true,
                timeSec = sec.toFloat(),
                isAnimated = true,
            )
            val maxSlack = (animTx.scale - 1f) * 0.5f
            assertTrue(abs(animTx.offsetXFraction) < maxSlack)
            assertTrue(abs(animTx.offsetYFraction) < maxSlack)
        }
    }

    @Test
    fun `all 25 Full HD and normalized WebP assets exist in app assets minimal_sky without orphans`() {
        val assetsRoot = sequenceOf(
            File("src/main/assets"),
            File("app/src/main/assets"),
        ).first { it.isDirectory }

        val expectedPaths = buildList {
            SkyPhaseAsset.entries.forEach { add(it.assetPath) }
            SunSpriteAsset.entries.forEach { add(it.assetPath) }
            MoonPhaseSprite.entries.forEach { add(it.assetPath) }
            WeatherOverlayAsset.entries.forEach { add(it.assetPath) }
        }
        assertEquals(25, expectedPaths.size)
        for (rel in expectedPaths) {
            val file = File(assetsRoot, rel)
            assertTrue("Asset em falta: $rel", file.isFile && file.length() > 1024L)
        }
        val actualWebps = File(assetsRoot, "minimal_sky")
            .listFiles { file -> file.isFile && file.extension.equals("webp", ignoreCase = true) }
            ?.map { "minimal_sky/${it.name}" }
            ?.toSet() ?: emptySet()
        assertEquals(expectedPaths.toSet(), actualWebps)
    }

    @Test
    fun `top readability scrim extends smoothly to 34 percent and reinforces on high sun, Snow and Fog`() {
        assertEquals(0.34f, TOP_READABILITY_SCRIM_HEIGHT_FRACTION, 0.001f)
        val nightScrim = resolveTopReadabilityScrimAlpha(-12f, WeatherCondition.CLEAR)
        val morningScrim = resolveTopReadabilityScrimAlpha(20f, WeatherCondition.CLEAR)
        val highNoonScrim = resolveTopReadabilityScrimAlpha(48f, WeatherCondition.CLEAR)
        val snowDayScrim = resolveTopReadabilityScrimAlpha(20f, WeatherCondition.SNOW)
        val fogDayScrim = resolveTopReadabilityScrimAlpha(20f, WeatherCondition.FOG)
        val stormScrim = resolveTopReadabilityScrimAlpha(20f, WeatherCondition.THUNDERSTORM)

        assertTrue(morningScrim > nightScrim + 0.15f)
        assertTrue(morningScrim in 0.30f..0.40f)
        assertTrue("Sol alto (>30°) deve reforçar contraste no topo", highNoonScrim > morningScrim + 0.05f)
        assertTrue("Neve de dia deve reforçar contraste no topo", snowDayScrim >= morningScrim + 0.08f)
        assertTrue("Neblina de dia deve reforçar contraste no topo", fogDayScrim >= morningScrim + 0.09f)
        assertTrue("Scrim nunca deve ficar excessivo", fogDayScrim <= 0.52f && highNoonScrim <= 0.52f)
        assertTrue(stormScrim < morningScrim)
    }

    @Test
    fun `resolveMoonOrientationSpec mirrors moon sprite and halo in Southern Hemisphere`() {
        val north = resolveMoonOrientationSpec(
            isSouthernHemisphere = false,
            haloXFraction = MoonPhaseSprite.WAXING_CRESCENT.haloXFraction,
            rotationDeg = 8f,
        )
        assertFalse(north.flipHorizontal)
        assertEquals(0.66f, north.effectiveHaloXFraction, 0.001f)
        assertEquals(8f, north.effectiveRotationDeg, 0.001f)

        val south = resolveMoonOrientationSpec(
            isSouthernHemisphere = true,
            haloXFraction = MoonPhaseSprite.WAXING_CRESCENT.haloXFraction,
            rotationDeg = 8f,
        )
        assertTrue(south.flipHorizontal)
        assertEquals(0.34f, south.effectiveHaloXFraction, 0.001f)
        assertEquals(-8f, south.effectiveRotationDeg, 0.001f)
    }

    @Test
    fun `resolveMoonBreakthroughAlpha activates subtly on cloudy nights with Full or Gibbous moon`() {
        val partlyFull = resolveMoonBreakthroughAlpha(-15f, WeatherCondition.PARTLY_CLOUDY, moonPhaseIndex = 4, moonIllumination = 1.0f)
        val cloudyGibbous = resolveMoonBreakthroughAlpha(-15f, WeatherCondition.OVERCAST, moonPhaseIndex = 3, moonIllumination = 0.78f)
        val clearNight = resolveMoonBreakthroughAlpha(-15f, WeatherCondition.CLEAR, moonPhaseIndex = 4, moonIllumination = 1.0f)
        val crescentCloudy = resolveMoonBreakthroughAlpha(-15f, WeatherCondition.PARTLY_CLOUDY, moonPhaseIndex = 1, moonIllumination = 0.15f)
        val dayCloudy = resolveMoonBreakthroughAlpha(25f, WeatherCondition.OVERCAST, moonPhaseIndex = 4, moonIllumination = 1.0f)

        assertTrue(partlyFull in 0.18f..0.30f)
        assertTrue(cloudyGibbous in 0.12f..0.24f)
        assertEquals(0f, clearNight, 0.001f)
        assertEquals(0f, crescentCloudy, 0.001f)
        assertEquals(0f, dayCloudy, 0.001f)
    }

    @Test
    fun `sky transition sync and cold-start primarySky priority respect readiness and RAM tier`() {
        assertFalse(shouldStartSkyTransition(targetChanged = false, assetsReady = true))
        assertFalse(shouldStartSkyTransition(targetChanged = true, assetsReady = false))
        assertTrue(shouldStartSkyTransition(targetChanged = true, assetsReady = true))

        assertTrue(
            shouldPrioritizePrimarySkyColdStart(
                tier = SkyDecodeTier.STATIC_720P_RGB565,
                hasLoadedPrimarySky = false,
                hasAdditionalAssetsToLoad = true,
            ),
        )
        assertFalse(
            shouldPrioritizePrimarySkyColdStart(
                tier = SkyDecodeTier.STATIC_720P_RGB565,
                hasLoadedPrimarySky = true,
                hasAdditionalAssetsToLoad = true,
            ),
        )
        assertFalse(
            shouldPrioritizePrimarySkyColdStart(
                tier = SkyDecodeTier.STATIC_720P_RGB565,
                hasLoadedPrimarySky = false,
                hasAdditionalAssetsToLoad = false,
            ),
        )
        assertFalse(
            shouldPrioritizePrimarySkyColdStart(
                tier = SkyDecodeTier.ANIMATED_1080P,
                hasLoadedPrimarySky = false,
                hasAdditionalAssetsToLoad = true,
            ),
        )
    }

    @Test
    fun `CustomPhotoProcessor keeps MINIMAL_SKY untouched and falls back when custom photo is invalid`() {
        assertEquals(
            WallpaperSourceMode.MINIMAL_SKY,
            CustomPhotoProcessor.resolveEffectiveSourceModeFromValidity(WallpaperSourceMode.MINIMAL_SKY, false),
        )
        assertEquals(
            WallpaperSourceMode.CUSTOM_PHOTO,
            CustomPhotoProcessor.resolveEffectiveSourceModeFromValidity(WallpaperSourceMode.CUSTOM_PHOTO, true),
        )
        assertEquals(
            WallpaperSourceMode.MINIMAL_SKY,
            CustomPhotoProcessor.resolveEffectiveSourceModeFromValidity(WallpaperSourceMode.CUSTOM_PHOTO, false),
        )
    }

    @Test
    fun `resolveSkyPalette adapts colors and horizon glow to DayPeriod and WeatherCondition`() {
        val clearDay = resolveSkyPalette(DayPeriod.DAY, WeatherCondition.CLEAR, 5)
        val clearNight = resolveSkyPalette(DayPeriod.NIGHT, WeatherCondition.CLEAR, 5)
        val sunrise = resolveSkyPalette(DayPeriod.SUNRISE, WeatherCondition.CLEAR, 10)
        val sunset = resolveSkyPalette(DayPeriod.SUNSET, WeatherCondition.CLEAR, 10)
        val stormDay = resolveSkyPalette(DayPeriod.DAY, WeatherCondition.THUNDERSTORM, 98)
        val fogDay = resolveSkyPalette(DayPeriod.DAY, WeatherCondition.FOG, 75)
        val snowDay = resolveSkyPalette(DayPeriod.DAY, WeatherCondition.SNOW, 88)
        val snowNight = resolveSkyPalette(DayPeriod.NIGHT, WeatherCondition.SNOW, 88)
        val rainDay = resolveSkyPalette(DayPeriod.DAY, WeatherCondition.HEAVY_RAIN, 95)
        val rainNight = resolveSkyPalette(DayPeriod.NIGHT, WeatherCondition.HEAVY_RAIN, 95)

        assertTrue(relativeLuma(clearDay.stop2) > relativeLuma(clearNight.stop2))
        assertTrue(relativeLuma(stormDay.stop0) < relativeLuma(clearDay.stop0))
        assertTrue(sunrise.horizonGlowAlpha > clearNight.horizonGlowAlpha)
        assertTrue(sunset.horizonGlowAlpha > clearNight.horizonGlowAlpha)
        assertNotEquals(sunrise.stop3, clearDay.stop3)
        assertNotEquals(sunset.stop3, clearDay.stop3)
        assertNotEquals(sunrise.stop1, sunset.stop1)
        assertNotEquals(fogDay.stop0, clearDay.stop0)
        assertTrue(relativeLuma(snowDay.stop4) > relativeLuma(snowNight.stop4))
        assertTrue(relativeLuma(rainDay.stop2) > relativeLuma(rainNight.stop2))

        val nightMoonSky = samplePaletteColorAtY(clearNight, 0.25f)
        assertTrue(relativeLuma(nightMoonSky) < 0.10f)
    }

    @Test
    fun `resolveContinuousSkyPalette transitions smoothly across solar elevation without abrupt jumps`() {
        var previous = resolveContinuousSkyPalette(-14f, false, WeatherCondition.CLEAR, 10)
        for (deg in -13..40) {
            val current = resolveContinuousSkyPalette(deg.toFloat(), false, WeatherCondition.CLEAR, 10)
            val maxChannelJump = maxOf(
                abs(current.stop2.red - previous.stop2.red),
                abs(current.stop2.green - previous.stop2.green),
                abs(current.stop2.blue - previous.stop2.blue),
            )
            assertTrue("Salto de cor demasiado brusco a $deg°: $maxChannelJump", maxChannelJump < 0.14f)
            previous = current
        }
    }

    @Test
    fun `LocalAstronomyCalculator quantizes 10-min buckets and computes continuous sun and moon arcs offline`() {
        val base = Instant.parse("2026-06-21T09:04:32Z").toEpochMilli()
        val sameBucket = Instant.parse("2026-06-21T09:09:59Z").toEpochMilli()
        val nextBucket = Instant.parse("2026-06-21T09:10:00Z").toEpochMilli()

        assertEquals(
            LocalAstronomyCalculator.quantizeToTenMinuteBucket(base),
            LocalAstronomyCalculator.quantizeToTenMinuteBucket(sameBucket),
        )
        assertEquals(
            LocalAstronomyCalculator.quantizeToTenMinuteBucket(base) + LocalAstronomyCalculator.TEN_MINUTE_BUCKET_MILLIS,
            LocalAstronomyCalculator.quantizeToTenMinuteBucket(nextBucket),
        )

        val morning = LocalAstronomyCalculator.calculate(Instant.parse("2026-06-21T08:00:00Z"), ZoneOffset.UTC, 38.7223, -9.1393)
        val noon = LocalAstronomyCalculator.calculate(Instant.parse("2026-06-21T12:30:00Z"), ZoneOffset.UTC, 38.7223, -9.1393)
        val evening = LocalAstronomyCalculator.calculate(Instant.parse("2026-06-21T18:30:00Z"), ZoneOffset.UTC, 38.7223, -9.1393)
        val midnight = LocalAstronomyCalculator.calculate(Instant.parse("2026-06-21T23:30:00Z"), ZoneOffset.UTC, 38.7223, -9.1393)

        assertTrue(morning.sunArcProgress < noon.sunArcProgress)
        assertTrue(noon.sunArcProgress < evening.sunArcProgress)
        assertTrue(noon.solarElevationDeg > morning.solarElevationDeg)
        assertTrue(midnight.solarElevationDeg < -10f)
        assertFalse(morning.isSolarAfternoon)
        assertTrue(evening.isSolarAfternoon)
        assertTrue(midnight.moonArcProgress in 0.02f..0.98f)
    }

    @Test
    fun `resolveMinimalStarVisibility, buildSkyStars and shooting stars respect occlusion and avoid Moon disc`() {
        assertEquals(0f, resolveMinimalStarVisibility(isNight = false, condition = WeatherCondition.CLEAR), 0.001f)
        assertEquals(1f, resolveMinimalStarVisibility(isNight = true, condition = WeatherCondition.CLEAR), 0.001f)
        assertEquals(0.78f, resolveMinimalStarVisibility(isNight = true, condition = WeatherCondition.PARTLY_CLOUDY), 0.001f)

        // Estrelas e estrelas cadentes suprimidas em todos os climas fechados
        val occludedConditions = listOf(
            WeatherCondition.OVERCAST,
            WeatherCondition.FOG,
            WeatherCondition.LIGHT_RAIN,
            WeatherCondition.HEAVY_RAIN,
            WeatherCondition.SHOWERS,
            WeatherCondition.SNOW,
            WeatherCondition.THUNDERSTORM,
            WeatherCondition.THUNDERSTORM_HAIL,
        )
        for (cond in occludedConditions) {
            assertEquals("Sem estrelas em $cond", 0f, resolveMinimalStarVisibility(isNight = true, condition = cond), 0.001f)
            assertEquals("Sem estrelas contínuas em $cond", 0f, resolveContinuousStarVisibility(-15f, cond), 0.001f)
            assertFalse("allowsStars deve ser false em $cond", cond.allowsStars)
        }

        assertEquals(0f, resolveContinuousStarVisibility(10f, WeatherCondition.CLEAR), 0.001f)
        assertEquals(1f, resolveContinuousStarVisibility(-15f, WeatherCondition.CLEAR), 0.001f)
        assertTrue(resolveContinuousStarVisibility(-8f, WeatherCondition.CLEAR) in 0.1f..0.9f)

        val normalStars = buildSkyStars(ultraLight = false)
        val staticStars = buildSkyStars(ultraLight = true)
        assertTrue(normalStars.size in 50..60)
        assertTrue(staticStars.size < normalStars.size)
        assertTrue(defaultCloudCoverFor(WeatherCondition.CLEAR) < defaultCloudCoverFor(WeatherCondition.THUNDERSTORM_HAIL))

        // Trajetória das estrelas cadentes evita sempre nascer ou cruzar sobre o disco da Lua
        val rng = Random(2026)
        val moonX = 0.72f
        val moonY = 0.24f
        repeat(100) { idx ->
            val meteor = spawnShootingStarAvoidingMoon(
                nowSec = idx.toDouble(),
                moonX = moonX,
                moonY = moonY,
                moonVisible = true,
                rng = rng,
            )
            assertFalse(
                "Estrela cadente #$idx não deve cruzar o disco da Lua",
                doesSegmentIntersectMoonZone(
                    x0 = meteor.startX,
                    y0 = meteor.startY,
                    x1 = meteor.startX + meteor.dx,
                    y1 = meteor.startY + meteor.dy,
                    moonX = moonX,
                    moonY = moonY,
                    exclusionRadiusNorm = 0.14f,
                ),
            )
            assertTrue(meteor.durationSec in 0.70f..1.10f)
        }
    }

    @Test
    fun `solar halo removes geometric rays, unifies sun scale with screensaver, and uses smooth dithered DSLR coronas`() {
        // Escala solar unificada com o PureGDreamService (disco maior e mais luminoso)
        assertEquals(360f, SUN_DAY_BASE_SIDE_PX, 0.001f)
        assertEquals(520f, SUN_GOLDEN_BASE_SIDE_PX, 0.001f)
        assertEquals(40f, SUN_CORE_BASE_RADIUS_PX, 0.001f)

        // Curva exponencial suave DSLR para as duas coronas circulares
        assertEquals(listOf(0.00f, 0.15f, 0.35f, 0.62f, 1.00f), SUN_CORONA_EXPONENTIAL_STOPS)
        assertEquals(listOf(1.00f, 0.55f, 0.22f, 0.06f, 0.00f), SUN_CORONA_EXPONENTIAL_ALPHAS)

        // Períodos lentos e dessincronizados (9s–11s interior, 15s–17s exterior)
        assertTrue(SUN_INNER_CORONA_PERIOD_SEC in 9f..11f)
        assertTrue(SUN_OUTER_CORONA_PERIOD_SEC in 15f..17f)

        // Perfil Estático (<= 2 GB) permanece 100% parado em qualquer instante
        val staticEarly = resolveSolarAtmospherePulse(timeSec = 0f, isAnimated = false)
        val staticLater = resolveSolarAtmospherePulse(timeSec = 7.4f, isAnimated = false)
        assertEquals(1f, staticEarly.innerScale, 0.0001f)
        assertEquals(1f, staticEarly.innerAlphaMult, 0.0001f)
        assertEquals(1f, staticEarly.outerScale, 0.0001f)
        assertEquals(1f, staticEarly.outerAlphaMult, 0.0001f)
        assertEquals(0.5f, staticEarly.outerWarmth, 0.0001f)
        assertEquals(staticEarly, staticLater)

        // Perfil Animado (> 2 GB) respira suavemente dentro dos limites esperados e varia calor
        var minInnerScale = Float.MAX_VALUE
        var maxInnerScale = Float.MIN_VALUE
        var minOuterWarmth = Float.MAX_VALUE
        var maxOuterWarmth = Float.MIN_VALUE
        for (step in 0..400) {
            val t = step * 0.1f
            val p = resolveSolarAtmospherePulse(timeSec = t, isAnimated = true)
            assertTrue("Escala interior fora do intervalo: ${p.innerScale}", p.innerScale in 0.969f..1.051f)
            assertTrue("Escala exterior fora do intervalo: ${p.outerScale}", p.outerScale in 0.954f..1.046f)
            minInnerScale = minOf(minInnerScale, p.innerScale)
            maxInnerScale = maxOf(maxInnerScale, p.innerScale)
            minOuterWarmth = minOf(minOuterWarmth, p.outerWarmth)
            maxOuterWarmth = maxOf(maxOuterWarmth, p.outerWarmth)
        }
        assertTrue(maxInnerScale - minInnerScale > 0.07f)
        assertTrue(maxOuterWarmth - minOuterWarmth > 0.90f)

        // Calibração cromática: branco-dourado quente de dia vs âmbar nas horas douradas
        val dayLight = resolvePhaseLightCalibration(solarElevationDeg = 45f, isSolarAfternoon = false)
        val sunsetLight = resolvePhaseLightCalibration(solarElevationDeg = 3f, isSolarAfternoon = true)
        assertTrue("Corona interior de dia deve ser quente (R >= G > B)", dayLight.coronaColorA.red >= dayLight.coronaColorA.green && dayLight.coronaColorA.green > dayLight.coronaColorA.blue)
        assertTrue("Corona interior no pôr do sol deve ser mais âmbar que de dia", sunsetLight.coronaColorA.blue < dayLight.coronaColorA.blue - 0.35f)
        assertNotEquals(sunsetLight.coronaColorB, sunsetLight.coronaOuterWarmColor)

        // Contrato de código: zero raios geométricos/sweepGradient e Sol atrás das nuvens com isDither = true
        val root = sequenceOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val recipesSrc = File(root, "io/pureg/launcher/feature/wallpaper/ui/SkyWeatherRecipes.kt").readText()
        val layerSrc = File(root, "io/pureg/launcher/feature/wallpaper/ui/MinimalSkyWallpaperLayer.kt").readText()
        assertFalse(recipesSrc.contains("drawAnimatedSunRays"))
        assertFalse(layerSrc.contains("drawAnimatedSunRays"))
        assertFalse(recipesSrc.contains("sweepGradient", ignoreCase = true))
        assertFalse(layerSrc.contains("sweepGradient", ignoreCase = true))
        assertTrue(recipesSrc.contains("ditherPaint.isDither = true"))
        assertTrue(recipesSrc.contains("maskPaint.isDither = true"))
        val sunCallIdx = layerSrc.indexOf("drawPhotographicSunLayers(")
        val cloudCallIdx = layerSrc.indexOf("drawConveyorWeatherPlate(")
        assertTrue("Sol e coronas devem ser desenhados antes das nuvens", sunCallIdx in 1 until cloudCallIdx)
    }

    @Test
    fun `conveyor wraps strictly off-screen, covers viewport continuously, and stays smooth across periods`() {
        val viewportW = 1920f
        assertTrue(CONVEYOR_PANE_WIDTH_FACTOR >= 1.5f)
        assertEquals(0.1875f, CONVEYOR_OVERLAP_FRACTION, 0.0001f)

        // Em p = 0f está 100% fora do ecrã à esquerda; em p = 1f está 100% fora do ecrã à direita
        val atZero = computeConveyorPaneGeometry(viewportW, 0f)
        val atOne = computeConveyorPaneGeometry(viewportW, 1f)
        assertTrue("Em p=0 o painel tem de estar à esquerda de 0: right=${atZero.rightPx}", atZero.rightPx <= 0.01f)
        assertTrue("Em p=1 o painel tem de estar à direita de W: left=${atOne.leftPx}", atOne.leftPx >= viewportW - 0.01f)

        // Para qualquer fase p in [0, 1), as duas folhas desfasadas em 0.5 cobrem continuamente [0, W] sem lacunas
        for (i in 0 until 1000) {
            val p0 = i / 1000f
            val p1 = (p0 + 0.5f) % 1f
            val g0 = computeConveyorPaneGeometry(viewportW, p0)
            val g1 = computeConveyorPaneGeometry(viewportW, p1)
            val (first, second) = if (g0.leftPx <= g1.leftPx) g0 to g1 else g1 to g0
            val overlap = first.rightPx - second.leftPx
            assertTrue("Sobreposição insuficiente na fase $p0: $overlap", overlap >= viewportW * 0.29f)
            val coversViewport = (g0.leftPx <= 0f && g0.rightPx >= viewportW) ||
                (g1.leftPx <= 0f && g1.rightPx >= viewportW) ||
                (first.leftPx <= 0f && second.rightPx >= viewportW && first.rightPx >= second.leftPx)
            assertTrue("Lacuna detetada na cobertura [0, W] em p=$p0", coversViewport)
        }

        // Acumulador monotónico em Double: sem saltos ao cruzar múltiplos períodos (60s..86400s)
        val periods = listOf(60.0, 75.0, 110.0, 140.0, 3600.0)
        val dt = 1.0 / 30.0
        for (period in periods) {
            val expectedStep = (dt / period).toFloat()
            for (anchor in listOf(period - 0.05, 3600.0 - 0.05, 14_400.0 - 0.05, 86_400.0 - 0.05)) {
                var prev = computePeriodicPhase(anchor, period)
                repeat(4) { step ->
                    val curr = computePeriodicPhase(anchor + (step + 1) * dt, period)
                    val delta = ((curr - prev) + 1f) % 1f
                    assertTrue(
                        "Salto irregular para período=${period}s perto de ${anchor}s: delta=$delta vs esperado=$expectedStep",
                        abs(delta - expectedStep) < 0.0002f,
                    )
                    prev = curr
                }
            }
        }

        // Contrato estrutural: sem módulo fixo % 14_400f nem chave dependente do clima no relógio
        val root = sequenceOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val skySrc = File(root, "io/pureg/launcher/feature/wallpaper/ui/MinimalSkyWallpaperLayer.kt").readText()
        assertFalse(skySrc.contains("% 14_400f"))
        assertTrue(skySrc.contains("mutableDoubleStateOf(0.0)"))
        assertTrue(skySrc.contains("LaunchedEffect(isAnimated, lifecycleOwner)"))
        assertTrue(skySrc.contains("repeatOnLifecycle(Lifecycle.State.STARTED)"))
    }

    @Test
    fun `ceu dinamico pausa loop withFrameNanos atras das Definicoes e overlays e retoma no Inicio`() {
        assertTrue(
            SkyAnimationPausePolicy.shouldPauseWallpaperAnimation(
                isSettingsOpen = true,
                hasFullscreenOrModalOverlay = false,
                isPreviewMode = false,
            ),
        )
        assertTrue(
            SkyAnimationPausePolicy.shouldPauseWallpaperAnimation(
                isSettingsOpen = false,
                hasFullscreenOrModalOverlay = true,
                isPreviewMode = false,
            ),
        )
        assertFalse(
            SkyAnimationPausePolicy.shouldPauseWallpaperAnimation(
                isSettingsOpen = false,
                hasFullscreenOrModalOverlay = false,
                isPreviewMode = false,
            ),
        )
        assertFalse(
            "Modo de pré-visualização explícito do wallpaper mantém animação ativa",
            SkyAnimationPausePolicy.shouldPauseWallpaperAnimation(
                isSettingsOpen = true,
                hasFullscreenOrModalOverlay = false,
                isPreviewMode = true,
            ),
        )
        assertFalse(
            "Pré-visualização explícita do protetor mantém o céu vivo animado com Definições abertas",
            SkyAnimationPausePolicy.shouldPauseWallpaperAnimation(
                isSettingsOpen = true,
                hasFullscreenOrModalOverlay = false,
                isPreviewMode = false,
                isScreensaverActive = true,
            ),
        )
        assertTrue(
            "Apenas Definições abertas continua a pausar o céu (0 frames)",
            SkyAnimationPausePolicy.shouldPauseWallpaperAnimation(
                isSettingsOpen = true,
                hasFullscreenOrModalOverlay = false,
                isPreviewMode = false,
                isScreensaverActive = false,
            ),
        )
        assertTrue(SkyAnimationPausePolicy.shouldRunFrameClock(isAnimated = true, isAnimationPaused = false))
        assertFalse(SkyAnimationPausePolicy.shouldRunFrameClock(isAnimated = true, isAnimationPaused = true))
        assertFalse(SkyAnimationPausePolicy.shouldRunFrameClock(isAnimated = false, isAnimationPaused = false))

        val root = sequenceOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val skySrc = File(root, "io/pureg/launcher/feature/wallpaper/ui/MinimalSkyWallpaperLayer.kt").readText()
        val photoSrc = File(root, "io/pureg/launcher/feature/wallpaper/ui/CustomPhotoWeatherLayer.kt").readText()
        val mainSrc = File(root, "io/pureg/launcher/MainActivity.kt").readText()
        assertTrue(skySrc.contains("snapshotFlow { pausedState.value }.collectLatest"))
        assertTrue(skySrc.contains("SkyAnimationPausePolicy.shouldRunFrameClock"))
        assertTrue(photoSrc.contains("snapshotFlow { pausedState.value }.collectLatest"))
        assertTrue(mainSrc.contains("SkyAnimationPausePolicy.shouldPauseWallpaperAnimation"))
        assertTrue(mainSrc.contains("isAnimationPaused = isWallpaperAnimationPaused"))
    }

    private fun relativeLuma(color: Color): Float =
        0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue
}
