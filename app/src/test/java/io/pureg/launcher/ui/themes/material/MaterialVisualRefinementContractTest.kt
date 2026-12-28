package io.pureg.launcher.ui.themes.material

import androidx.compose.ui.graphics.Color
import io.pureg.launcher.feature.wallpaper.domain.WeatherCondition
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.ResolvedWallpaperScene
import io.pureg.launcher.feature.wallpaper.domain.Season
import io.pureg.launcher.feature.wallpaper.domain.WallpaperSourceMode
import io.pureg.launcher.feature.wallpaper.ui.DynamicWallpaperUiState
import io.pureg.launcher.ui.components.resolveAmbientScreensaverStyle
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.resolveVisualScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MaterialVisualRefinementContractTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `resolveMaterialAppLabelStyle evita pilulas brancas em fundos dinamicos e escuros`() {
        val onSurface = Color(0xFF1F1F1F)
        val nightScene = ResolvedWallpaperScene(
            season = Season.WINTER,
            period = DayPeriod.NIGHT,
            condition = WeatherCondition.CLEAR,
            cloudCoverPercent = 10,
            isStormActive = false,
            isPreviewMode = false,
        )
        val dayScene = nightScene.copy(period = DayPeriod.DAY)

        // 1. Modo Noite: nunca usa pílula clara
        val nightStyle = resolveMaterialAppLabelStyle(
            isDay = false,
            hasDynamicScene = true,
            schemeOnSurface = onSurface,
            dynamicWallpaper = DynamicWallpaperUiState(sourceMode = WallpaperSourceMode.MINIMAL_SKY, scene = nightScene),
        )
        assertFalse(nightStyle.useLightPill)
        assertNull(nightStyle.labelBackdropColor)
        assertNull(nightStyle.labelColorOverride)

        // 2. Modo Dia + Céu Dinâmico: texto claro com sombra subtil, sem pílula branca
        val dynamicSkyDay = resolveMaterialAppLabelStyle(
            isDay = true,
            hasDynamicScene = true,
            schemeOnSurface = onSurface,
            dynamicWallpaper = DynamicWallpaperUiState(sourceMode = WallpaperSourceMode.MINIMAL_SKY, scene = dayScene),
        )
        assertFalse(dynamicSkyDay.useLightPill)
        assertNull(dynamicSkyDay.labelBackdropColor)

        // 3. Modo Dia + Foto personalizada escura: sem pílula branca
        val darkPhoto = resolveMaterialAppLabelStyle(
            isDay = true,
            hasDynamicScene = true,
            schemeOnSurface = onSurface,
            dynamicWallpaper = DynamicWallpaperUiState(
                sourceMode = WallpaperSourceMode.CUSTOM_PHOTO,
                scene = dayScene,
                customPhotoTopLuma = 0.25f,
                customPhotoBottomLuma = 0.30f,
            ),
        )
        assertFalse(darkPhoto.useLightPill)
        assertNull(darkPhoto.labelBackdropColor)

        // 4. Modo Dia + Foto personalizada clara mas escurecida de noite: sem pílula branca
        val nightDimmedPhoto = resolveMaterialAppLabelStyle(
            isDay = true,
            hasDynamicScene = true,
            schemeOnSurface = onSurface,
            dynamicWallpaper = DynamicWallpaperUiState(
                sourceMode = WallpaperSourceMode.CUSTOM_PHOTO,
                scene = nightScene,
                customPhotoNightDimming = true,
                customPhotoTopLuma = 0.85f,
                customPhotoBottomLuma = 0.85f,
            ),
        )
        assertFalse(nightDimmedPhoto.useLightPill)
        assertNull(nightDimmedPhoto.labelBackdropColor)

        // 5. Modo Dia + Foto personalizada genuinamente clara: usa pílula clara translúcida
        val brightPhoto = resolveMaterialAppLabelStyle(
            isDay = true,
            hasDynamicScene = true,
            schemeOnSurface = onSurface,
            dynamicWallpaper = DynamicWallpaperUiState(
                sourceMode = WallpaperSourceMode.CUSTOM_PHOTO,
                scene = dayScene,
                customPhotoTopLuma = 0.78f,
                customPhotoBottomLuma = 0.82f,
            ),
        )
        assertTrue(brightPhoto.useLightPill)
        assertNotNull(brightPhoto.labelBackdropColor)
        assertEquals(onSurface, brightPhoto.labelColorOverride)

        // 6. Modo Dia + Fundo estático claro: reserva a pílula clara translúcida
        val staticLightDay = resolveMaterialAppLabelStyle(
            isDay = true,
            hasDynamicScene = false,
            schemeOnSurface = onSurface,
        )
        assertTrue(staticLightDay.useLightPill)
        assertNotNull(staticLightDay.labelBackdropColor)
        assertEquals(onSurface, staticLightDay.labelColorOverride)
    }

    @Test
    fun `MaterialWatchNext corrige padding das pilulas de contagem e scrim inferior no Modo Dia`() {
        val src = appFile("src/main/java/io/pureg/launcher/ui/themes/material/MaterialWatchNext.kt").readText()
        assertTrue(src.contains("padding(horizontal = 12.dp, vertical = 4.dp)"))
        assertFalse(src.contains("horizontal = if (scheme.isDay) 0.dp else 10.dp"))
        assertTrue(src.contains("bottomHeight = if (scheme.isDay) 0.dp else 22.dp"))
        assertTrue(src.contains("contentPadding = PaddingValues(top = 10.dp, bottom = 32.dp)"))
    }

    @Test
    fun `Home Apps e IconCard aplicam refinamentos Material sem alterar Glass nem Nothing`() {
        val homeSrc = appFile("src/main/java/io/pureg/launcher/ui/screens/HomeScreen.kt").readText()
        assertTrue(homeSrc.contains(".wrapContentWidth(Alignment.Start)"))
        assertTrue(homeSrc.contains("resolveMaterialAppLabelStyle("))
        assertTrue(homeSrc.contains("Color.White.copy(alpha = 0.60f)"))

        val favSrc = appFile("src/main/java/io/pureg/launcher/ui/themes/material/MaterialHomeFavorites.kt").readText()
        assertTrue(favSrc.contains("useDarkTonalOverBackdrop"))
        assertTrue(favSrc.contains("BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))"))

        val appsSrc = appFile("src/main/java/io/pureg/launcher/ui/screens/AppsScreen.kt").readText()
        assertTrue(appsSrc.contains("val buttonSize = if (isMaterial || isNothing) 40.dp else 38.dp"))
        assertTrue(appsSrc.contains("val iconSize = if (isMaterial || isNothing) 20.dp else 18.dp"))
        assertTrue(appsSrc.contains("val hiddenShape = if (isNothing) {\n        RoundedCornerShape(scheme.chipRadius)\n    } else {\n        CircleShape\n    }"))

        val iconCardSrc = appFile("src/main/java/io/pureg/launcher/ui/components/PureGAppIconCard.kt").readText()
        assertTrue(iconCardSrc.contains("scheme.profile.isMaterial -> Color(0xFF131314).copy(alpha = 0.88f)"))
    }

    @Test
    fun `protetor de ecra Material reduz opacidade do cartao e preserva Glass e Nothing`() {
        val materialDay = resolveAmbientScreensaverStyle(
            PureGDesignProfile.MATERIAL_TONAL,
            resolveVisualScheme(PureGDesignProfile.MATERIAL_TONAL, DayPeriod.DAY),
        )
        val materialNight = resolveAmbientScreensaverStyle(
            PureGDesignProfile.MATERIAL_TONAL,
            resolveVisualScheme(PureGDesignProfile.MATERIAL_TONAL, DayPeriod.NIGHT),
        )
        val dayAlpha = (materialDay.surfaceColorArgb ushr 24) and 0xFF
        val nightAlpha = (materialNight.surfaceColorArgb ushr 24) and 0xFF
        assertTrue("Opacidade do cartão Material Dia deve ser reduzida (< 0xA0), era 0x${dayAlpha.toString(16)}", dayAlpha < 0xA0)
        assertTrue("Opacidade do cartão Material Noite deve ser reduzida (< 0xA8), era 0x${nightAlpha.toString(16)}", nightAlpha < 0xA8)

        // Preserva valor original de Nothing e valida opacidade reduzida no Glass Dia
        val glassDay = resolveAmbientScreensaverStyle(
            PureGDesignProfile.GLASS_CRISTAL,
            resolveVisualScheme(PureGDesignProfile.GLASS_CRISTAL, DayPeriod.DAY),
        )
        val nothingDay = resolveAmbientScreensaverStyle(
            PureGDesignProfile.NOTHING_DOT,
            resolveVisualScheme(PureGDesignProfile.NOTHING_DOT, DayPeriod.DAY),
        )
        assertEquals(0x78FFFFFF.toInt(), glassDay.surfaceColorArgb)
        assertEquals(0x80FAFAFC.toInt(), nothingDay.surfaceColorArgb)

        val overlaySrc = appFile("src/main/java/io/pureg/launcher/ui/components/PureGScreensaverOverlay.kt").readText()
        assertTrue(overlaySrc.contains("scheme.profile.isMaterial -> FontWeight.SemiBold"))
    }
}
