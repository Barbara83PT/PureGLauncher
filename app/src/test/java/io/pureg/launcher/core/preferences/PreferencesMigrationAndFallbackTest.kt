package io.pureg.launcher.core.preferences

import io.pureg.launcher.core.performance.DeviceMemoryProfile
import io.pureg.launcher.core.performance.MemoryProfileMode
import io.pureg.launcher.core.wallpaper.StaticWallpaperStyle
import io.pureg.launcher.feature.apps.AppIconShape
import io.pureg.launcher.ui.theme.MaterialVariant
import io.pureg.launcher.ui.theme.NothingDotDensity
import io.pureg.launcher.ui.theme.NothingVariant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreferencesMigrationAndFallbackTest {

    @Test
    fun `migracao retrocompatível do perfil de memoria em 3 niveis a partir do booleano antigo`() {
        // Utilizador antigo com Ultra-Leve ligado (sem nova chave gravada)
        assertEquals(
            MemoryProfileMode.ULTRA_LIGHT,
            MemoryProfileMode.fromStored(raw = null, legacyForceUltraLight = true),
        )
        // Utilizador antigo com Ultra-Leve desligado
        assertEquals(
            MemoryProfileMode.AUTO,
            MemoryProfileMode.fromStored(raw = null, legacyForceUltraLight = false),
        )
        // Nova chave tem prioridade sobre o booleano legado
        assertEquals(
            MemoryProfileMode.BALANCED,
            MemoryProfileMode.fromStored(raw = "BALANCED", legacyForceUltraLight = true),
        )
        assertEquals(
            MemoryProfileMode.AUTO,
            MemoryProfileMode.fromStored(raw = "auto", legacyForceUltraLight = true),
        )
        // Valor corrompido cai em fallback seguro
        assertEquals(
            MemoryProfileMode.AUTO,
            MemoryProfileMode.fromStored(raw = "INVALID_VALUE", legacyForceUltraLight = false),
        )
        assertEquals(
            MemoryProfileMode.ULTRA_LIGHT,
            MemoryProfileMode.fromStored(raw = "INVALID_VALUE", legacyForceUltraLight = true),
        )
    }

    @Test
    fun `DeviceMemoryProfile avalia os 3 modos respeitando boxes de 2 GB RAM`() {
        val autoLowRam = DeviceMemoryProfile.evaluate(
            isSystemLowRam = false,
            totalRamBytes = 1536L * 1024L * 1024L,
            memoryMode = MemoryProfileMode.AUTO,
        )
        assertEquals(MemoryProfileMode.AUTO, autoLowRam.memoryMode)
        // Ciclo 3: AUTO em hardware <=2GB desliga efeitos tal como o Ultra-Leve.
        assertTrue(autoLowRam.ultraLightActive)
        assertTrue(autoLowRam.preferRgb565)
        assertEquals(0.10, autoLowRam.coilMemoryCachePercent, 0.0001)

        val balanced4Gb = DeviceMemoryProfile.evaluate(
            isSystemLowRam = false,
            totalRamBytes = 4096L * 1024L * 1024L,
            memoryMode = MemoryProfileMode.BALANCED,
        )
        assertEquals(MemoryProfileMode.BALANCED, balanced4Gb.memoryMode)
        assertFalse(balanced4Gb.ultraLightActive)
        assertFalse(balanced4Gb.preferRgb565)

        val ultraLight = DeviceMemoryProfile.evaluate(
            isSystemLowRam = false,
            totalRamBytes = 4096L * 1024L * 1024L,
            memoryMode = MemoryProfileMode.ULTRA_LIGHT,
        )
        assertEquals(MemoryProfileMode.ULTRA_LIGHT, ultraLight.memoryMode)
        assertTrue(ultraLight.ultraLightActive)
        assertTrue(ultraLight.memoryMode == MemoryProfileMode.ULTRA_LIGHT && ultraLight.forceUltraLightMode)
        assertFalse(ultraLight.enableRealTimeBlur)
    }

    @Test
    fun `novas formas de icones e estilos de fundo estatico resolvem com fallback seguro`() {
        assertEquals(AppIconShape.SQUIRCLE, AppIconShape.fromStored("SQUIRCLE"))
        assertEquals(AppIconShape.SOFT_RECTANGLE, AppIconShape.fromStored("SOFT_RECTANGLE"))
        assertEquals(AppIconShape.BANNER, AppIconShape.fromStored("INEXISTENTE"))

        assertEquals(StaticWallpaperStyle.SYSTEM_THEME, StaticWallpaperStyle.fromStored(null))
        assertEquals(StaticWallpaperStyle.PUREG_BRAND, StaticWallpaperStyle.fromStored("PUREG_BRAND"))
        assertEquals(StaticWallpaperStyle.SLATE_GRADIENT, StaticWallpaperStyle.fromStored("slate_gradient"))
        assertEquals(StaticWallpaperStyle.SOLID_MINIMAL, StaticWallpaperStyle.fromStored("SOLID_MINIMAL"))
        assertEquals(StaticWallpaperStyle.NOTHING_DOT_GRID, StaticWallpaperStyle.fromStored("NOTHING_DOT_GRID"))
        assertEquals(StaticWallpaperStyle.NOTHING_TECH_GRID, StaticWallpaperStyle.fromStored("nothing_tech_grid"))
        assertEquals(StaticWallpaperStyle.SYSTEM_THEME, StaticWallpaperStyle.fromStored("DESCONHECIDO"))

        assertEquals(NothingVariant.DOT, NothingVariant.fromStored("glyph"))
        assertEquals(NothingVariant.DOT, NothingVariant.fromStored("MONO"))
        assertEquals(NothingVariant.DOT, NothingVariant.fromStored("DESCONHECIDO"))
        assertEquals(MaterialVariant.TONAL, MaterialVariant.fromStored("EXPRESSIVE"))
        assertEquals(MaterialVariant.TONAL, MaterialVariant.fromStored("OLED"))
        assertEquals(NothingDotDensity.COMPACT, NothingDotDensity.fromStored("COMPACT"))
        assertEquals(NothingDotDensity.FINE, NothingDotDensity.fromStored("DESCONHECIDO"))
    }

    @Test
    fun `valores por omissao de LauncherPreferences preservam compatibilidade`() {
        val defaults = LauncherPreferences()
        assertEquals(MaterialVariant.TONAL, defaults.materialVariant)
        assertEquals(NothingVariant.DOT, defaults.nothingVariant)
        assertEquals(NothingDotDensity.FINE, defaults.nothingDotDensity)
        assertTrue(defaults.nothingDotMatrixClockEnabled)
        assertEquals(MemoryProfileMode.AUTO, defaults.memoryProfileMode)
        assertEquals(MemoryProfileMode.AUTO, defaults.memoryProfileMode)
        assertTrue(defaults.dominantIconAccentEnabled)
        assertTrue(defaults.showWidgetsTab)
        assertTrue(defaults.mediaIslandEnabled)
        assertTrue(defaults.topBarVpnBadgeEnabled)
        assertTrue(defaults.expressiveFocusScaleEnabled)
        assertEquals(StaticWallpaperStyle.SYSTEM_THEME, defaults.staticWallpaperStyle)
    }
}
