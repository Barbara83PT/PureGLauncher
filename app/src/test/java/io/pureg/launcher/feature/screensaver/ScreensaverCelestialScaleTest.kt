package io.pureg.launcher.feature.screensaver

import io.pureg.launcher.feature.wallpaper.ui.MOON_HALO_PEAK_FACTOR
import io.pureg.launcher.feature.wallpaper.ui.MOON_HALO_RADIUS_FACTOR
import io.pureg.launcher.feature.wallpaper.ui.MOON_SPRITE_MAX_SIZE_PX
import io.pureg.launcher.feature.wallpaper.ui.MOON_SPRITE_MIN_SIZE_PX
import io.pureg.launcher.feature.wallpaper.ui.SUN_CORE_BASE_RADIUS_PX
import io.pureg.launcher.feature.wallpaper.ui.SUN_DAY_BASE_SIDE_PX
import io.pureg.launcher.feature.wallpaper.ui.SUN_DAY_SPRITE_ALPHA
import io.pureg.launcher.feature.wallpaper.ui.SUN_GOLDEN_BASE_SIDE_PX
import io.pureg.launcher.feature.wallpaper.ui.SUN_GOLDEN_SPRITE_ALPHA
import io.pureg.launcher.feature.wallpaper.ui.SUN_OUTER_CORONA_BASE_RADIUS_PX
import io.pureg.launcher.feature.wallpaper.ui.resolveMoonHaloPeakAlpha
import io.pureg.launcher.feature.wallpaper.ui.resolveMoonHaloRadiusPx
import io.pureg.launcher.feature.wallpaper.ui.resolveMoonSpriteSizePx
import io.pureg.launcher.feature.wallpaper.ui.resolveSunCoreScale
import io.pureg.launcher.feature.wallpaper.ui.resolveSunDiscScale
import io.pureg.launcher.feature.wallpaper.ui.resolveSunHaloRadiusPx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Regressão da unificação do Sol/Lua entre a Home (`MinimalSkyWallpaperLayer`) e o protetor de
 * ecrã (`PureGDreamService` + overlay interno): mesma escala de disco e halo nos 3 temas, Dia/Noite.
 */
class ScreensaverCelestialScaleTest {

    private fun appFile(relative: String): File =
        listOf(File("app/$relative"), File(relative)).first { it.isFile }

    @Test
    fun `escala do Sol e da Lua e unica e corresponde ao protetor de ecra`() {
        assertEquals(360f, SUN_DAY_BASE_SIDE_PX, 0.001f)
        assertEquals(520f, SUN_GOLDEN_BASE_SIDE_PX, 0.001f)
        assertEquals(40f, SUN_CORE_BASE_RADIUS_PX, 0.001f)
        assertEquals(380f, SUN_OUTER_CORONA_BASE_RADIUS_PX, 0.001f)
        assertEquals(1.0f, SUN_DAY_SPRITE_ALPHA, 0.001f)
        assertEquals(1.0f, SUN_GOLDEN_SPRITE_ALPHA, 0.001f)

        val elevation = 0.42f
        assertEquals(1.14f - elevation * 0.24f, resolveSunDiscScale(elevation), 0.0001f)
        assertEquals(1.18f - elevation * 0.26f, resolveSunCoreScale(elevation), 0.0001f)
        assertEquals(
            380f * 0.8f * (1.28f - elevation * 0.34f),
            resolveSunHaloRadiusPx(refScale = 0.8f, elevationNorm = elevation),
            0.0001f,
        )

        assertEquals(1.35f, MOON_HALO_RADIUS_FACTOR, 0.0001f)
        assertEquals(0.22f, MOON_HALO_PEAK_FACTOR, 0.0001f)
        assertEquals(72f, MOON_SPRITE_MIN_SIZE_PX, 0.001f)
        assertEquals(160f, MOON_SPRITE_MAX_SIZE_PX, 0.001f)

        val moonSprite = resolveMoonSpriteSizePx(1080f)
        assertTrue("Lua a 1080p deve ser maior do que a escala antiga (148 px)", moonSprite > 148f)
        assertEquals(moonSprite * 1.35f, resolveMoonHaloRadiusPx(moonSprite, haloScale = 1f), 0.0001f)
        assertEquals(
            0.22f * 1f * (0.24f + 0.76f * 1f),
            resolveMoonHaloPeakAlpha(moonAlpha = 1f, illumination = 1f),
            0.0001f,
        )
        assertTrue(resolveMoonHaloPeakAlpha(moonAlpha = 1f, illumination = 1f, pulse = 0.5f) <= 0.24f)
    }

    @Test
    fun `Home e DreamService usam as mesmas constantes e nao existem protetores duplicados`() {
        val homeSrc = appFile("src/main/java/io/pureg/launcher/feature/wallpaper/ui/MinimalSkyWallpaperLayer.kt").readText()
        assertTrue(homeSrc.contains("resolveSunDiscScale("))
        assertTrue(homeSrc.contains("resolveSunCoreScale("))
        assertTrue(homeSrc.contains("resolveSunHaloRadiusPx("))
        assertTrue(homeSrc.contains("resolveMoonHaloRadiusPx("))
        assertTrue(homeSrc.contains("resolveMoonHaloPeakAlpha("))
        assertFalse(
            "A Home não pode manter raios/halos antigos divergentes",
            homeSrc.contains("1.22f - spec.elevationNorm * 0.24f"),
        )

        val dreamSrc = appFile("src/main/java/io/pureg/launcher/feature/screensaver/PureGDreamService.kt").readText()
        assertTrue(dreamSrc.contains("SUN_DAY_BASE_SIDE_PX"))
        assertTrue(dreamSrc.contains("SUN_GOLDEN_BASE_SIDE_PX"))
        assertTrue(dreamSrc.contains("SUN_CORE_BASE_RADIUS_PX"))
        assertTrue(dreamSrc.contains("resolveSunHaloRadiusPx("))
        assertTrue(dreamSrc.contains("resolveSunDiscScale("))
        assertTrue(dreamSrc.contains("resolveSunCoreScale("))
        assertTrue(dreamSrc.contains("resolveMoonHaloRadiusPx("))
        assertTrue(dreamSrc.contains("resolveMoonHaloPeakAlpha("))
        assertFalse("DreamService não pode manter 380f hardcoded", dreamSrc.contains("380f * refScale"))

        val deadGlass = File("app/src/main/java/io/pureg/launcher/ui/themes/glass/GlassScreensaver.kt")
        val deadNothing = File("app/src/main/java/io/pureg/launcher/ui/themes/nothing/NothingScreensaver.kt")
        assertFalse("GlassScreensaver.kt duplicado/morto deve ser removido", deadGlass.exists())
        assertFalse("NothingScreensaver.kt duplicado/morto deve ser removido", deadNothing.exists())

        val manifest = appFile("src/main/AndroidManifest.xml").readText()
        val dreamServiceCount = Regex("""android\.service\.dreams\.DreamService""").findAll(manifest).count()
        assertEquals("Deve existir apenas um DreamService no AndroidManifest.xml", 1, dreamServiceCount)
    }
}
