package io.pureg.launcher.ui.theme

import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import io.pureg.launcher.core.performance.DeviceMemoryProfile

/**
 * Configuração efetiva dos motores visuais Expressive (Fase 1) e Liquid Glass (Fase 2).
 * Todas as capacidades são desligadas de imediato quando [ultraLightActive] está ativo
 * através do Modo Ultra-Leve Manual.
 */
@Immutable
data class ExpressiveVisualConfig(
    val sdkInt: Int,
    val ultraLightActive: Boolean,
    val enableSheen: Boolean,
    val enableAdaptiveFocusGlow: Boolean,
    val enableSpringMotion: Boolean,
    val enableAntiBandingGrain: Boolean,
    val enableDialogBackdropBlur: Boolean,
    val enableLiquidGlassShader: Boolean,
    val enableLiquidClock: Boolean,
) {
    companion object {
        const val API_RENDER_EFFECT_BLUR = Build.VERSION_CODES.S
        const val API_AGSL_SHADER = Build.VERSION_CODES.TIRAMISU

        fun evaluate(
            sdkInt: Int = Build.VERSION.SDK_INT,
            memoryProfile: DeviceMemoryProfile,
        ): ExpressiveVisualConfig {
            val ultraLight = memoryProfile.ultraLightActive
            val effectsActive = !ultraLight

            return ExpressiveVisualConfig(
                sdkInt = sdkInt,
                ultraLightActive = ultraLight,
                enableSheen = effectsActive,
                enableAdaptiveFocusGlow = effectsActive,
                enableSpringMotion = effectsActive,
                enableAntiBandingGrain = effectsActive,
                enableDialogBackdropBlur = effectsActive && sdkInt >= API_RENDER_EFFECT_BLUR,
                enableLiquidGlassShader = effectsActive && sdkInt >= API_AGSL_SHADER,
                enableLiquidClock = effectsActive && sdkInt >= API_AGSL_SHADER,
            )
        }

        fun defaultPreview(): ExpressiveVisualConfig = evaluate(
            sdkInt = API_AGSL_SHADER,
            memoryProfile = DeviceMemoryProfile.evaluate(
                isSystemLowRam = false,
                totalRamBytes = 4096L * 1024L * 1024L,
                forceUltraLight = false,
            ),
        )
    }
}

val LocalExpressiveVisualConfig = staticCompositionLocalOf {
    ExpressiveVisualConfig.defaultPreview()
}
