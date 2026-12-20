package io.pureg.launcher.core.performance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceMemoryProfileTest {

    @Test
    fun `dispositivo com 1536 MB em AUTO desliga efeitos e protege Coil e RGB565 (Ciclo 3)`() {
        val profile = DeviceMemoryProfile.evaluate(
            isSystemLowRam = false,
            totalRamBytes = 1536L * 1024L * 1024L,
            forceUltraLight = false,
        )

        assertEquals(1536L, profile.totalRamMb)
        assertTrue(profile.isLowRamHardware)
        assertFalse(profile.forceUltraLightMode)
        assertTrue(profile.ultraLightActive)
        assertFalse(profile.enableRealTimeBlur)
        assertFalse(profile.enableHeavyShadowsAndGlow)
        assertFalse(profile.enableComplexAnimations)
        assertTrue(profile.preferRgb565)
        assertEquals(0.10, profile.coilMemoryCachePercent, 0.0001)
    }

    @Test
    fun `dispositivo exatamente no limite de 2048 MB aplica limite seguro de cache e desliga efeitos em AUTO`() {
        val profile = DeviceMemoryProfile.evaluate(
            isSystemLowRam = false,
            totalRamBytes = 2048L * 1024L * 1024L,
            forceUltraLight = false,
        )

        assertTrue(profile.isLowRamHardware)
        assertTrue(profile.ultraLightActive)
        assertFalse(profile.enableRealTimeBlur)
        assertFalse(profile.enableHeavyShadowsAndGlow)
        assertTrue(profile.preferRgb565)
        assertEquals(0.10, profile.coilMemoryCachePercent, 0.0001)
    }

    @Test
    fun `dispositivo com 4096 MB RAM sem flag lowRam mantem efeitos e limite 15 por cento no Coil`() {
        val profile = DeviceMemoryProfile.evaluate(
            isSystemLowRam = false,
            totalRamBytes = 4096L * 1024L * 1024L,
            forceUltraLight = false,
        )

        assertEquals(4096L, profile.totalRamMb)
        assertFalse(profile.isLowRamHardware)
        assertFalse(profile.ultraLightActive)
        assertTrue(profile.enableRealTimeBlur)
        assertTrue(profile.enableHeavyShadowsAndGlow)
        assertTrue(profile.enableComplexAnimations)
        assertFalse(profile.preferRgb565)
        assertEquals(0.15, profile.coilMemoryCachePercent, 0.0001)
    }

    @Test
    fun `modo ultra-leve manual desativa todos os efeitos pesados em qualquer hardware`() {
        val profile = DeviceMemoryProfile.evaluate(
            isSystemLowRam = false,
            totalRamBytes = 4096L * 1024L * 1024L,
            forceUltraLight = true,
        )

        assertTrue(profile.forceUltraLightMode)
        assertTrue(profile.ultraLightActive)
        assertFalse(profile.enableRealTimeBlur)
        assertFalse(profile.enableHeavyShadowsAndGlow)
        assertFalse(profile.enableComplexAnimations)
        assertTrue(profile.preferRgb565)
        assertEquals(0.10, profile.coilMemoryCachePercent, 0.0001)
        assertEquals(1280, profile.maxWallpaperWidthPx)
        assertEquals(720, profile.maxWallpaperHeightPx)
    }

    @Test
    fun `flag de sistema isLowRamDevice em AUTO desliga efeitos tal como o Ultra-Leve`() {
        val profile = DeviceMemoryProfile.evaluate(
            isSystemLowRam = true,
            totalRamBytes = 1536L * 1024L * 1024L,
            forceUltraLight = false,
        )

        assertTrue(profile.isSystemLowRamDevice)
        assertTrue(profile.isLowRamHardware)
        assertTrue(profile.ultraLightActive)
        assertTrue(profile.preferRgb565)
        assertEquals(0.10, profile.coilMemoryCachePercent, 0.0001)

        val forced = DeviceMemoryProfile.evaluate(
            isSystemLowRam = true,
            totalRamBytes = 1536L * 1024L * 1024L,
            forceUltraLight = true,
        )
        assertTrue(forced.ultraLightActive)
        assertFalse(forced.enableRealTimeBlur)
        assertFalse(forced.enableHeavyShadowsAndGlow)
    }
}
