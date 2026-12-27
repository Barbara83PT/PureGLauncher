package io.pureg.launcher.core.performance

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Perfil de memória selecionável pelo utilizador (3 níveis):
 * - [AUTO]: em hardware `<= 2 GB RAM`, desliga efeitos pesados (blur/shader) e reduz cache/RGB565.
 * - [BALANCED]: mantém efeitos fluídos com cache padrão.
 * - [ULTRA_LIGHT]: desativa blurs, brilhos e animações pesadas (equivalente ao antigo toggle Ultra-Leve).
 */
enum class MemoryProfileMode(val storedValue: String) {
    AUTO("AUTO"),
    BALANCED("BALANCED"),
    ULTRA_LIGHT("ULTRA_LIGHT"),
    ;

    companion object {
        fun fromStored(
            raw: String?,
            legacyForceUltraLight: Boolean = false,
        ): MemoryProfileMode {
            val matched = entries.firstOrNull { it.storedValue.equals(raw, ignoreCase = true) }
            if (matched != null) return matched
            return if (legacyForceUltraLight) ULTRA_LIGHT else AUTO
        }
    }
}

/**
 * Perfil de desempenho e memória calculado para o dispositivo atual.
 * Em equipamentos <= 2 GB RAM aplica limites internos seguros de memória no Coil/decode,
 * mantendo os efeitos visuais controlados pelo Modo Ultra-Leve / Perfil de Memória.
 */
@Immutable
data class DeviceMemoryProfile(
    val totalRamMb: Long,
    val totalRamBytes: Long = totalRamMb * 1024L * 1024L,
    val isSystemLowRamDevice: Boolean,
    val isLowRamHardware: Boolean = false,
    val memoryMode: MemoryProfileMode = MemoryProfileMode.AUTO,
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
         * e da preferência manual de Modo Ultra-Leve Manual (mantido para compatibilidade).
         */
        fun evaluate(
            isSystemLowRam: Boolean,
            totalRamBytes: Long,
            forceUltraLight: Boolean,
        ): DeviceMemoryProfile = evaluate(
            isSystemLowRam = isSystemLowRam,
            totalRamBytes = totalRamBytes,
            memoryMode = if (forceUltraLight) MemoryProfileMode.ULTRA_LIGHT else MemoryProfileMode.AUTO,
        )

        /**
         * Calcula o perfil de memória a partir dos dados de hardware e do [MemoryProfileMode].
         */
        fun evaluate(
            isSystemLowRam: Boolean,
            totalRamBytes: Long,
            memoryMode: MemoryProfileMode,
        ): DeviceMemoryProfile {
            val totalRamMb = (totalRamBytes / BYTES_PER_MIB).coerceAtLeast(0L)
            val isLowRamHardware = isSystemLowRam || (totalRamMb in 1L..LOW_RAM_THRESHOLD_MB)
            val forceUltraLight = memoryMode == MemoryProfileMode.ULTRA_LIGHT
            // AUTO em hardware <=2GB desliga efeitos pesados tal como o Ultra-Leve manual
            // (blur/shader/sheen/glow via ExpressiveVisualConfig), preservando o controlo
            // manual: BALANCED continua a poder manter efeitos se o utilizador escolher.
            val ultraLightActive = forceUltraLight ||
                (memoryMode == MemoryProfileMode.AUTO && isLowRamHardware)
            val conservativeMemory = ultraLightActive || isLowRamHardware

            return DeviceMemoryProfile(
                totalRamMb = totalRamMb,
                totalRamBytes = totalRamBytes.coerceAtLeast(0L),
                isSystemLowRamDevice = isSystemLowRam,
                isLowRamHardware = isLowRamHardware,
                memoryMode = memoryMode,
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
