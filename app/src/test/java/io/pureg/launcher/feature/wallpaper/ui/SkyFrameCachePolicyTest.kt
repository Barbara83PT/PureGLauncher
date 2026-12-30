package io.pureg.launcher.feature.wallpaper.ui

import io.pureg.launcher.feature.wallpaper.domain.WeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SkyFrameCachePolicyTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(File(relativePath), File("app/$relativePath"))
        return candidates.first { it.exists() }
    }

    @Test
    fun `resolveBakeSpec usa 720p RGB_565 em baixa RAM e 1080p ARGB_8888 acima de 2 GB`() {
        val lowRam = SkyRenderCachePolicy.resolveBakeSpec(
            viewportWidthPx = 1920,
            viewportHeightPx = 1080,
            isLowRamHardware = true,
        )
        assertEquals(1280, lowRam.widthPx)
        assertEquals(720, lowRam.heightPx)
        assertTrue(lowRam.useRgb565)
        assertEquals(960, lowRam.cloudFeatherWidthPx)
        assertEquals(540, lowRam.cloudFeatherHeightPx)
        assertEquals(1, lowRam.maxAnimatedCloudLayers)
        assertTrue(lowRam.preferLowRamAssetDecode)

        val highRam = SkyRenderCachePolicy.resolveBakeSpec(
            viewportWidthPx = 1920,
            viewportHeightPx = 1080,
            isLowRamHardware = false,
        )
        assertEquals(1920, highRam.widthPx)
        assertEquals(1080, highRam.heightPx)
        assertFalse(highRam.useRgb565)
        assertEquals(1280, highRam.cloudFeatherWidthPx)
        assertEquals(720, highRam.cloudFeatherHeightPx)
        assertEquals(3, highRam.maxAnimatedCloudLayers)
        assertFalse(highRam.preferLowRamAssetDecode)

        val smallViewport = SkyRenderCachePolicy.resolveBakeSpec(
            viewportWidthPx = 960,
            viewportHeightPx = 540,
            isLowRamHardware = true,
        )
        assertEquals(960, smallViewport.widthPx)
        assertEquals(540, smallViewport.heightPx)
    }

    @Test
    fun `resolveAnimatedCloudLayerPlan limita camadas moveis a no maximo 1 em baixa RAM sem perder atmosfera`() {
        for (condition in WeatherCondition.entries) {
            val overlays = resolveWeatherPhotoOverlays(
                condition = condition,
                cloudCoverPercent = defaultCloudCoverFor(condition),
                solarElevationDeg = 28f,
                moonIllumination = 0.5f,
                isAnimated = true,
            )
            val denseAlpha = maxOf(overlays.overcastCanopyAlpha, overlays.stormCanopyAlpha)
            val hasPrecip = overlays.rainFarAlpha > 0.008f ||
                overlays.snowFarAlpha > 0.008f ||
                overlays.hailFarAlpha > 0.008f

            val lowPlan = SkyRenderCachePolicy.resolveAnimatedCloudLayerPlan(
                upperCloudsAlpha = overlays.upperCloudsAlpha,
                denseCanopyAlpha = denseAlpha,
                lowMistAlpha = overlays.lowMistAlpha,
                hasPrecip = hasPrecip,
                isLowRamHardware = true,
            )
            val movingCount = listOf(
                lowPlan.animateUpperClouds,
                lowPlan.animateStormCanopy,
                lowPlan.animateLowMist,
            ).count { it }
            assertTrue(
                "Condição $condition em <= 2 GB RAM não deve exceder 1 camada móvel de nuvem/neblina (obteve $movingCount)",
                movingCount <= 1,
            )
            assertFalse("saveLayer deve ser evitado em <= 2 GB RAM para $condition", lowPlan.useSaveLayerRightMask)
            if (hasPrecip) {
                assertFalse("2.ª camada de precipitação deve ser desligada em <= 2 GB RAM para $condition", lowPlan.enableSecondaryPrecipLayer)
            }

            // Cada camada ativa deve continuar visível (animada OU dobrada no bake estático)
            if (overlays.upperCloudsAlpha > 0.008f) {
                assertTrue(lowPlan.animateUpperClouds || lowPlan.foldUpperCloudsToStatic)
            }
            if (denseAlpha > 0.008f) {
                assertTrue(lowPlan.animateStormCanopy || lowPlan.foldStormCanopyToStatic)
            }
            if (overlays.lowMistAlpha > 0.008f) {
                assertTrue(lowPlan.animateLowMist || lowPlan.foldLowMistToStatic)
            }

            val highPlan = SkyRenderCachePolicy.resolveAnimatedCloudLayerPlan(
                upperCloudsAlpha = overlays.upperCloudsAlpha,
                denseCanopyAlpha = denseAlpha,
                lowMistAlpha = overlays.lowMistAlpha,
                hasPrecip = hasPrecip,
                isLowRamHardware = false,
            )
            assertFalse(highPlan.foldUpperCloudsToStatic)
            assertFalse(highPlan.foldStormCanopyToStatic)
            assertFalse(highPlan.foldLowMistToStatic)
            assertTrue(highPlan.enableSecondaryPrecipLayer)
            assertTrue(highPlan.useSaveLayerRightMask)
        }
    }

    @Test
    fun `shouldUseFullFrameSnapshot ativa snapshot unico em pausa ou modo estatico`() {
        assertTrue(SkyRenderCachePolicy.shouldUseFullFrameSnapshot(isAnimated = false, isAnimationPaused = false))
        assertTrue(SkyRenderCachePolicy.shouldUseFullFrameSnapshot(isAnimated = false, isAnimationPaused = true))
        assertTrue(SkyRenderCachePolicy.shouldUseFullFrameSnapshot(isAnimated = true, isAnimationPaused = true))
        assertFalse(SkyRenderCachePolicy.shouldUseFullFrameSnapshot(isAnimated = true, isAnimationPaused = false))
    }

    @Test
    fun `contrato estrutural garante limpeza de bitmaps em ON_STOP e onDispose sem recycle`() {
        val layerSrc = appFile("src/main/java/io/pureg/launcher/feature/wallpaper/ui/MinimalSkyWallpaperLayer.kt").readText()
        val cacheSrc = appFile("src/main/java/io/pureg/launcher/feature/wallpaper/ui/SkyFrameCache.kt").readText()
        val assetCacheSrc = appFile("src/main/java/io/pureg/launcher/feature/wallpaper/ui/MinimalSkyAssetCache.kt").readText()

        assertTrue(layerSrc.contains("skyFrameCache.clear()"))
        assertTrue(layerSrc.contains("skyFrameCache.releasePausedSnapshot()"))
        assertTrue(layerSrc.contains("getOrBakeStaticSky("))
        assertTrue(layerSrc.contains("getOrBakePausedSnapshot("))
        assertTrue(layerSrc.contains("getPreFeatheredCloudPlate("))
        assertTrue(layerSrc.contains("BlendMode.Src"))
        assertTrue(layerSrc.contains("downscaleForLowRam = isLowRamHardware"))
        assertTrue(assetCacheSrc.contains("downscaleForLowRam: Boolean = false"))
        val cacheCodeOnly = cacheSrc.lines()
            .filterNot { line ->
                val trimmed = line.trimStart()
                trimmed.startsWith("*") || trimmed.startsWith("/*") || trimmed.startsWith("//")
            }
            .joinToString("\n")
        assertFalse("SkyFrameCache não deve chamar Bitmap.recycle()", cacheCodeOnly.contains(".recycle()"))
    }
}
