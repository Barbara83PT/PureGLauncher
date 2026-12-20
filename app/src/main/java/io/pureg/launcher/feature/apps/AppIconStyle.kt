package io.pureg.launcher.feature.apps

import androidx.annotation.StringRes
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.pureg.launcher.R

/**
 * Forma visual dos cartões/ícones de aplicação em Favoritos, Grelha de Aplicações e Streaming.
 */
enum class AppIconShape(
    @StringRes val labelRes: Int,
) {
    BANNER(R.string.settings_icon_shape_banner),
    SQUARE(R.string.settings_icon_shape_square),
    CIRCLE(R.string.settings_icon_shape_circle),
    SQUIRCLE(R.string.settings_icon_shape_squircle),
    SOFT_RECTANGLE(R.string.settings_icon_shape_soft_rectangle),
    ;

    val aspectRatio: Float
        get() = when (this) {
            BANNER -> 16f / 9f
            SOFT_RECTANGLE -> 16f / 10f
            SQUARE, CIRCLE, SQUIRCLE -> 1f
        }

    fun composeShape(): Shape = when (this) {
        BANNER -> RoundedCornerShape(14.dp)
        SQUARE -> RoundedCornerShape(18.dp)
        CIRCLE -> CircleShape
        SQUIRCLE -> RoundedCornerShape(percent = 28)
        SOFT_RECTANGLE -> RoundedCornerShape(22.dp)
    }

    companion object {
        fun fromStored(raw: String?): AppIconShape =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BANNER
    }
}

/**
 * Escala de tamanho configurável para os ícones/cartões de aplicações.
 */
enum class AppIconSize(
    @StringRes val labelRes: Int,
) {
    SMALL(R.string.settings_icon_size_small),
    MEDIUM(R.string.settings_icon_size_medium),
    LARGE(R.string.settings_icon_size_large),
    ;

    companion object {
        fun fromStored(raw: String?): AppIconSize = entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

/**
 * Métricas calculadas para combinação Forma + Tamanho otimizadas para ecrãs TV 16:9 e baixa RAM.
 */
@Immutable
data class AppIconMetrics(
    val shape: AppIconShape,
    val size: AppIconSize,
    val rowCardWidth: Dp,
    val rowSpacing: Dp,
    val gridColumns: Int,
    val gridSpacing: Dp,
    val fallbackBannerIconPadding: Dp,
    val targetWidthPx: Int,
    val targetHeightPx: Int,
    val ultraLightWidthPx: Int,
    val ultraLightHeightPx: Int,
    val iconTargetPx: Int = minOf(targetWidthPx, targetHeightPx).coerceAtMost(124),
    val ultraLightIconTargetPx: Int = minOf(ultraLightWidthPx, ultraLightHeightPx).coerceAtMost(96),
) {
    fun resolvePixelTargets(
        preferBanner: Boolean,
        ultraLightActive: Boolean,
    ): Pair<Int, Int> = when {
        preferBanner && ultraLightActive -> ultraLightWidthPx to ultraLightHeightPx
        preferBanner -> targetWidthPx to targetHeightPx
        ultraLightActive -> ultraLightIconTargetPx to ultraLightIconTargetPx
        else -> iconTargetPx to iconTargetPx
    }
}

object AppIconStyleResolver {

    fun metricsFor(shape: AppIconShape, size: AppIconSize): AppIconMetrics {
        return when (shape) {
            AppIconShape.BANNER, AppIconShape.SOFT_RECTANGLE -> when (size) {
                AppIconSize.SMALL -> AppIconMetrics(
                    shape = shape,
                    size = size,
                    rowCardWidth = 130.dp,
                    rowSpacing = 14.dp,
                    gridColumns = 7,
                    gridSpacing = 14.dp,
                    fallbackBannerIconPadding = 14.dp,
                    targetWidthPx = 360,
                    targetHeightPx = 202,
                    ultraLightWidthPx = 192,
                    ultraLightHeightPx = 108,
                    iconTargetPx = 192,
                    ultraLightIconTargetPx = 64,
                )

                AppIconSize.MEDIUM -> AppIconMetrics(
                    shape = shape,
                    size = size,
                    rowCardWidth = 156.dp,
                    rowSpacing = 16.dp,
                    gridColumns = 6,
                    gridSpacing = 16.dp,
                    fallbackBannerIconPadding = 16.dp,
                    targetWidthPx = 440,
                    targetHeightPx = 248,
                    ultraLightWidthPx = 220,
                    ultraLightHeightPx = 124,
                    iconTargetPx = 240,
                    ultraLightIconTargetPx = 72,
                )

                AppIconSize.LARGE -> AppIconMetrics(
                    shape = shape,
                    size = size,
                    rowCardWidth = 192.dp,
                    rowSpacing = 18.dp,
                    gridColumns = 5,
                    gridSpacing = 18.dp,
                    fallbackBannerIconPadding = 18.dp,
                    targetWidthPx = 520,
                    targetHeightPx = 292,
                    ultraLightWidthPx = 240,
                    ultraLightHeightPx = 135,
                    iconTargetPx = 288,
                    ultraLightIconTargetPx = 88,
                )
            }

            AppIconShape.SQUARE, AppIconShape.CIRCLE, AppIconShape.SQUIRCLE -> when (size) {
                AppIconSize.SMALL -> AppIconMetrics(
                    shape = shape,
                    size = size,
                    rowCardWidth = 88.dp,
                    rowSpacing = 14.dp,
                    gridColumns = 8,
                    gridSpacing = 14.dp,
                    fallbackBannerIconPadding = 14.dp,
                    targetWidthPx = 192,
                    targetHeightPx = 192,
                    ultraLightWidthPx = 72,
                    ultraLightHeightPx = 72,
                    iconTargetPx = 192,
                    ultraLightIconTargetPx = 72,
                )

                AppIconSize.MEDIUM -> AppIconMetrics(
                    shape = shape,
                    size = size,
                    rowCardWidth = 104.dp,
                    rowSpacing = 16.dp,
                    gridColumns = 7,
                    gridSpacing = 16.dp,
                    fallbackBannerIconPadding = 16.dp,
                    targetWidthPx = 240,
                    targetHeightPx = 240,
                    ultraLightWidthPx = 80,
                    ultraLightHeightPx = 80,
                    iconTargetPx = 240,
                    ultraLightIconTargetPx = 80,
                )

                AppIconSize.LARGE -> AppIconMetrics(
                    shape = shape,
                    size = size,
                    rowCardWidth = 124.dp,
                    rowSpacing = 18.dp,
                    gridColumns = 6,
                    gridSpacing = 18.dp,
                    fallbackBannerIconPadding = 18.dp,
                    targetWidthPx = 288,
                    targetHeightPx = 288,
                    ultraLightWidthPx = 96,
                    ultraLightHeightPx = 96,
                    iconTargetPx = 288,
                    ultraLightIconTargetPx = 96,
                )
            }
        }
    }
}
