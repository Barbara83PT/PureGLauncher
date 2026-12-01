package io.pureg.launcher.core.performance

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Perfil de desempenho e memória calculado para o dispositivo atual.
 * Em equipamentos <= 2 GB RAM aplica limites internos seguros de memória no Coil/decode,
 * mantendo os efeitos visuais controlados pelo Modo Ultra-Leve Manual.
 */
@Immutable
data class DeviceMemoryProfile(
    val totalRamMb: Long,
    val isSystemLowRamDevice: Boolean,
    val isLowRamHardware: Boolean = false,
    val forceUltraLightMode: Boolean,
    val ultraLightActive: Boolean,
    val enableRealTimeBlur: Boolean,
    val enableHeavyShadowsAndGlow: Boolean,
    val enableComplexAnimations: Boolean,
    val coilMemoryCachePercent: Double,
    val preferRgb565: Boolean,
    val maxWallpaperWidthPx: Int,
    val maxWallpaperHeightPx: Int,
) {
    companion object {
        private const val LOW_RAM_THRESHOLD_MB = 2048L
        private const val BYTES_PER_MIB = 1024L * 1024L
        private const val ULTRA_LIGHT_COIL_CACHE_PERCENT = 0.10
        private const val STANDARD_COIL_CACHE_PERCENT = 0.15

        /**
         * Calcula o perfil de memória de forma determinística a partir dos dados de hardware
         * e da preferência manual de Modo Ultra-Leve Manual.
         */
        fun evaluate(
            isSystemLowRam: Boolean,
            totalRamBytes: Long,
            forceUltraLight: Boolean,
        ): DeviceMemoryProfile {
            val totalRamMb = (totalRamBytes / BYTES_PER_MIB).coerceAtLeast(0L)
            val isLowRamHardware = isSystemLowRam || (totalRamMb in 1L..LOW_RAM_THRESHOLD_MB)
            val ultraLightActive = forceUltraLight
            val conservativeMemory = ultraLightActive || isLowRamHardware

            return DeviceMemoryProfile(
                totalRamMb = totalRamMb,
                isSystemLowRamDevice = isSystemLowRam,
                isLowRamHardware = isLowRamHardware,
                forceUltraLightMode = forceUltraLight,
                ultraLightActive = ultraLightActive,
                enableRealTimeBlur = !ultraLightActive,
                enableHeavyShadowsAndGlow = !ultraLightActive,
                enableComplexAnimations = !ultraLightActive,
                coilMemoryCachePercent = if (conservativeMemory) {
                    ULTRA_LIGHT_COIL_CACHE_PERCENT
                } else {
                    STANDARD_COIL_CACHE_PERCENT
                },
                preferRgb565 = conservativeMemory,
                maxWallpaperWidthPx = if (ultraLightActive) 1280 else 1920,
                maxWallpaperHeightPx = if (ultraLightActive) 720 else 1080,
            )
        }
    }
}

val LocalPerformanceProfile = staticCompositionLocalOf {
    DeviceMemoryProfile.evaluate(
        isSystemLowRam = false,
        totalRamBytes = 4096L * 1024L * 1024L,
        forceUltraLight = false,
    )
}
