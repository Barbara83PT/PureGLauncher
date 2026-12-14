package io.pureg.launcher.ui.glass

import io.pureg.launcher.core.performance.DeviceMemoryProfile
import io.pureg.launcher.ui.theme.ExpressiveVisualConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpressiveVisualEffectsTest {

    private fun boxProfile(forceUltraLight: Boolean) = DeviceMemoryProfile.evaluate(
        isSystemLowRam = false,
        // 4 GB: hardware alto (estes testes são de gates por API/toggles, não de lowRAM).
        // Em <=2 GB + AUTO o Ciclo 3 desliga efeitos via ultraLightActive.
        totalRamBytes = 4096L * 1024L * 1024L,
        forceUltraLight = forceUltraLight,
    )

    @Test
    fun `configuracao visual adapta-se corretamente as APIs 26, 31 e 33`() {
        val profile = boxProfile(forceUltraLight = false)

        val api26 = ExpressiveVisualConfig.evaluate(
            sdkInt = 26,
            memoryProfile = profile,
            liquidGlassEnabled = true,
            liquidClockEnabled = true,
        )
        assertTrue(api26.enableSheen)
        assertTrue(api26.enableAdaptiveFocusGlow)
        assertTrue(api26.enableSpringMotion)
        assertTrue(api26.enableAntiBandingGrain)
        assertFalse(api26.enableDialogBackdropBlur)
        assertFalse(api26.enableLiquidGlassShader)
        assertFalse(api26.enableLiquidClock)

        val api31 = ExpressiveVisualConfig.evaluate(
            sdkInt = 31,
            memoryProfile = profile,
            liquidGlassEnabled = true,
            liquidClockEnabled = true,
        )
        assertTrue(api31.enableDialogBackdropBlur)
        assertFalse(api31.enableLiquidGlassShader)
        assertFalse(api31.enableLiquidClock)

        val api34 = ExpressiveVisualConfig.evaluate(
            sdkInt = 34,
            memoryProfile = profile,
            liquidGlassEnabled = true,
            liquidClockEnabled = true,
        )
        assertTrue(api34.enableDialogBackdropBlur)
        assertTrue(api34.enableLiquidGlassShader)
        assertTrue(api34.enableLiquidClock)
    }

    @Test
    fun `modo ultra-leve manual desativa simultaneamente Fase 1 e Fase 2 mesmo com toggles ativos`() {
        val ultraLightProfile = boxProfile(forceUltraLight = true)
        val config = ExpressiveVisualConfig.evaluate(
            sdkInt = 34,
            memoryProfile = ultraLightProfile,
            liquidGlassEnabled = true,
            liquidClockEnabled = true,
        )

        assertTrue(config.ultraLightActive)
        assertFalse(config.enableSheen)
        assertFalse(config.enableAdaptiveFocusGlow)
        assertFalse(config.enableSpringMotion)
        assertFalse(config.enableAntiBandingGrain)
        assertFalse(config.enableDialogBackdropBlur)
        assertFalse(config.enableLiquidGlassShader)
        assertFalse(config.enableLiquidClock)
    }

    @Test
    fun `toggles individuais em Aparencia desativam Liquid Glass ou Relogio sem desligar Fase 1`() {
        val profile = boxProfile(forceUltraLight = false)
        val onlyBasicGlass = ExpressiveVisualConfig.evaluate(
            sdkInt = 34,
            memoryProfile = profile,
            liquidGlassEnabled = false,
            liquidClockEnabled = false,
        )

        assertTrue(onlyBasicGlass.enableSheen)
        assertTrue(onlyBasicGlass.enableAdaptiveFocusGlow)
        assertFalse(onlyBasicGlass.enableDialogBackdropBlur)
        assertFalse(onlyBasicGlass.enableLiquidGlassShader)
        assertFalse(onlyBasicGlass.enableLiquidClock)
    }

    @Test
    fun `boxBlurRgb suaviza transicoes e extractWallpaperSeedRgb captura cor dominante`() {
        val w = 16
        val h = 16
        val px = IntArray(w * h) { i ->
            val x = i % w
            if (x < 8) 0xFF1848A8.toInt() else 0xFF101824.toInt()
        }

        val blurred = BackdropPixelProcessor.boxBlurRgb(px, w, h, radius = 2, passes = 2)
        val boundaryBlue = blurred[8 * w + 8] and 0xFF
        val farBlue = blurred[8 * w + 15] and 0xFF
        assertTrue("Fronteira deve receber contribuicao azul apos blur ($boundaryBlue > $farBlue)", boundaryBlue > farBlue)

        val seed = BackdropPixelProcessor.extractWallpaperSeedRgb(px)
        assertNotEquals(0, seed)
        val seedBlue = seed and 0xFF
        val seedRed = (seed ushr 16) and 0xFF
        assertTrue("Cor seed deve refletir tonalidade azul do fundo ($seedBlue > $seedRed)", seedBlue > seedRed)
    }
}
