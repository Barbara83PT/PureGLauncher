package io.pureg.launcher.core.wallpaper

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Immutable

enum class Season {
    SPRING,
    SUMMER,
    AUTUMN,
    WINTER,
}

enum class WeatherCondition {
    CLEAR,
    PARTLY_CLOUDY,
    CLOUDY,
    RAIN,
    SNOW,
    STORM,
    FOG,
}

/**
 * Especificação imutável de fundo consumida pela camada de apresentação quando o wallpaper dinâmico está desligado.
 */
@Immutable
sealed interface WallpaperSpec {
    @Immutable
    data class StaticGradient(
        val topColorArgb: Long,
        val middleColorArgb: Long,
        val bottomColorArgb: Long,
        val accentGlowArgb: Long,
    ) : WallpaperSpec

    @Immutable
    data class StaticDrawable(
        @DrawableRes val drawableResId: Int,
        val fallbackColorArgb: Long,
    ) : WallpaperSpec

    @Immutable
    data class DynamicUri(
        val uri: String,
        val fallbackColorArgb: Long,
    ) : WallpaperSpec

    companion object {
        val DEFAULT_STATIC_GRADIENT = StaticGradient(
            topColorArgb = 0xFF090C12,
            middleColorArgb = 0xFF090C12,
            bottomColorArgb = 0xFF090C12,
            accentGlowArgb = 0xFF182438,
        )
    }
}
