package io.pureg.launcher.ui.theme

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ClickableSurfaceScale
import androidx.tv.material3.Glow
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.SelectableSurfaceDefaults
import androidx.tv.material3.SelectableSurfaceScale
import androidx.tv.material3.SwitchDefaults
import io.pureg.launcher.core.performance.LocalPerformanceProfile

/** Controla se a escala marcada no foco D-Pad está ativa (ou reduzida para escala discreta). */
val LocalExpressiveFocusScaleEnabled = staticCompositionLocalOf { true }

/** Controla se o realce por cor dominante do ícone da app está ativo nos cartões. */
val LocalDominantIconAccentEnabled = staticCompositionLocalOf { true }

/**
 * Física de foco D-Pad única ("PureG Pro") baseada exclusivamente em [LocalPureGVisualScheme]:
 * - Em repouso: superfície limpa sem borda permanente (*Quiet Until Focused*), escala `1.0f`
 * - Focado: escala `1.04f` em tiles / `1.02f` em linhas (`1.0f` em modo Ultra-Leve),
 *   borda única `2.5.dp` ([PureGVisualScheme.itemFocusedBorder]) e curva `tween(140ms, FastOutSlowInEasing)`.
 */
object TvFocusDefaults {

    const val FOCUS_ANIMATION_DURATION_MS = 140
    val FocusEasing = FastOutSlowInEasing

    val FocusScaleAnimationSpec: AnimationSpec<Float> = tween(
        durationMillis = FOCUS_ANIMATION_DURATION_MS,
        easing = FocusEasing,
    )

    fun scaleAnimationSpec(ultraLightActive: Boolean): AnimationSpec<Float> {
        return if (ultraLightActive) snap() else FocusScaleAnimationSpec
    }

    @Composable
    fun cardColors(
        containerColor: Color? = null,
        contentColor: Color? = null,
        focusedContainerColor: Color? = null,
        focusedContentColor: Color? = null,
        pressedContainerColor: Color? = null,
        pressedContentColor: Color? = null,
    ) = run {
        val scheme = LocalPureGVisualScheme.current
        ClickableSurfaceDefaults.colors(
            containerColor = containerColor ?: scheme.cardSurface,
            contentColor = contentColor ?: scheme.onSurface,
            focusedContainerColor = focusedContainerColor ?: scheme.itemFocusedBg,
            focusedContentColor = focusedContentColor ?: scheme.itemFocusedText,
            pressedContainerColor = pressedContainerColor ?: scheme.itemSelectedBg,
            pressedContentColor = pressedContentColor ?: scheme.itemSelectedText,
        )
    }

    @Composable
    fun cardBorder(shape: Shape = MaterialTheme.shapes.medium) = run {
        val scheme = LocalPureGVisualScheme.current
        ClickableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = shape,
            ),
            pressedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = shape,
            ),
        )
    }

    /**
     * Borda de cartão compatível com [expressiveFocusChrome]:
     * quando o contorno Fresnel adaptativo está ativo, delega o foco ao modificador Expressive
     * para evitar duas bordas sobrepostas; em Modo Ultra-Leve volta à borda sólida única.
     */
    @Composable
    fun expressiveCardBorder(shape: Shape = MaterialTheme.shapes.medium) =
        if (LocalExpressiveVisualConfig.current.enableAdaptiveFocusGlow) {
            ClickableSurfaceDefaults.border(
                border = Border.None,
                focusedBorder = Border.None,
                pressedBorder = Border.None,
            )
        } else {
            cardBorder(shape = shape)
        }

    // Escalas focadas UNIFICADAS ("PureG Pro"):
    // 1.04f em tiles/banners, 1.02f em linhas, 1.0f em Modo Ultra-Leve.
    const val SCALE_ULTRA_BANNER: Float = 1.0f
    const val SCALE_ULTRA_CARD: Float = 1.0f
    const val SCALE_ULTRA_LIST_ROW: Float = 1.0f
    const val SCALE_DISCRETE_LIST_ROW: Float = 1.0f
    const val SCALE_DISCRETE_CARD: Float = 1.02f
    const val SCALE_HIGHLIGHT_BANNER_ULTRA: Float = 1.0f
    const val SCALE_HIGHLIGHT_ROW_ULTRA: Float = 1.0f
    const val SCALE_HIGHLIGHT_BANNER: Float = 1.04f
    const val SCALE_HIGHLIGHT_ROW: Float = 1.02f

    @Composable
    fun bannerScale(): ClickableSurfaceScale {
        val ultraLight = LocalPerformanceProfile.current.ultraLightActive
        val expressiveScale = LocalExpressiveFocusScaleEnabled.current
        val scheme = LocalPureGVisualScheme.current
        val targetFocused = when {
            ultraLight -> SCALE_ULTRA_BANNER
            !expressiveScale -> SCALE_DISCRETE_CARD
            else -> scheme.focusScale
        }
        return ClickableSurfaceDefaults.scale(
            focusedScale = targetFocused,
            pressedScale = if (ultraLight) 1.0f else 0.98f,
        )
    }

    @Composable
    fun cardScale(
        isBanner: Boolean = false,
        isListRow: Boolean = false,
    ): ClickableSurfaceScale {
        val ultraLight = LocalPerformanceProfile.current.ultraLightActive
        val expressiveScale = LocalExpressiveFocusScaleEnabled.current
        val scheme = LocalPureGVisualScheme.current
        val targetFocusedScale = when {
            ultraLight -> if (isBanner) SCALE_ULTRA_BANNER else SCALE_ULTRA_CARD
            !expressiveScale -> if (isListRow) SCALE_DISCRETE_LIST_ROW else SCALE_DISCRETE_CARD
            isListRow -> scheme.focusScaleLine
            else -> scheme.focusScale
        }
        return ClickableSurfaceDefaults.scale(
            focusedScale = targetFocusedScale,
            pressedScale = if (ultraLight) 1.0f else 0.98f,
        )
    }

    @Composable
    fun cardGlow(): androidx.tv.material3.ClickableSurfaceGlow {
        val scheme = LocalPureGVisualScheme.current
        return ClickableSurfaceDefaults.glow(
            glow = Glow.None,
            focusedGlow = if (
                LocalPerformanceProfile.current.enableHeavyShadowsAndGlow &&
                !LocalExpressiveVisualConfig.current.enableAdaptiveFocusGlow
            ) {
                Glow(
                    elevationColor = scheme.primary.copy(alpha = 0.25f),
                    elevation = 12.dp,
                )
            } else {
                Glow.None
            },
        )
    }

    @Composable
    fun chipColors() = run {
        val scheme = LocalPureGVisualScheme.current
        SelectableSurfaceDefaults.colors(
            containerColor = scheme.itemNormalBg,
            contentColor = scheme.itemNormalText,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
            disabledContainerColor = scheme.surfaceContainerLow,
            disabledContentColor = scheme.onSurfaceVariant.copy(alpha = 0.6f),
            selectedContainerColor = scheme.itemSelectedBg,
            selectedContentColor = scheme.itemSelectedText,
            focusedSelectedContainerColor = scheme.itemFocusedBg,
            focusedSelectedContentColor = scheme.itemFocusedText,
            pressedSelectedContainerColor = scheme.itemFocusedBg,
            pressedSelectedContentColor = scheme.itemFocusedText,
        )
    }

    @Composable
    fun chipBorder(shape: Shape = PureGPillShape) = run {
        val scheme = LocalPureGVisualScheme.current
        SelectableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = shape,
            ),
            selectedBorder = Border(
                border = BorderStroke(scheme.selectedBorderWidth, scheme.itemSelectedBorder),
                shape = shape,
            ),
            focusedSelectedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = shape,
            ),
        )
    }

    @Composable
    fun switchColors() = run {
        val scheme = LocalPureGVisualScheme.current
        SwitchDefaults.colors(
            checkedThumbColor = scheme.switchOnThumb,
            checkedTrackColor = scheme.switchOnTrack,
            checkedBorderColor = scheme.switchOnBorder,
            uncheckedThumbColor = scheme.switchOffThumb,
            uncheckedTrackColor = scheme.switchOffTrack,
            uncheckedBorderColor = scheme.switchOffBorder,
            disabledCheckedThumbColor = scheme.switchOnThumb.copy(alpha = 0.65f),
            disabledCheckedTrackColor = scheme.switchOnTrack.copy(alpha = 0.45f),
            disabledCheckedBorderColor = scheme.switchOnBorder.copy(alpha = 0.45f),
            disabledUncheckedThumbColor = scheme.switchOffThumb.copy(alpha = 0.65f),
            disabledUncheckedTrackColor = scheme.switchOffTrack.copy(alpha = 0.70f),
            disabledUncheckedBorderColor = scheme.switchOffBorder.copy(alpha = 0.65f),
        )
    }

    @Composable
    fun chipScale(): SelectableSurfaceScale {
        val ultraLight = LocalPerformanceProfile.current.ultraLightActive
        val expressiveScale = LocalExpressiveFocusScaleEnabled.current
        val scheme = LocalPureGVisualScheme.current
        val focusedScale = when {
            ultraLight -> SCALE_ULTRA_CARD
            !expressiveScale -> SCALE_DISCRETE_CARD
            else -> scheme.focusScale
        }
        return SelectableSurfaceDefaults.scale(
            focusedScale = focusedScale,
            selectedScale = 1.0f,
            focusedSelectedScale = focusedScale,
        )
    }
}

/**
 * Modificador de foco D-Pad único ("PureG Pro"):
 * - Não focado = escala 1.0f sem borda (*Quiet Until Focused*)
 * - Focado = escala 1.04f em tiles / 1.02f em linhas (1.0f em Ultra-Leve), borda única 2.5.dp
 * - Animação tween(140ms, FastOutSlowInEasing)
 */
@Composable
fun Modifier.tvFocusHighlight(
    isFocused: Boolean,
    isBanner: Boolean = false,
    shape: Shape = MaterialTheme.shapes.medium,
    borderColor: Color = LocalPureGVisualScheme.current.itemFocusedBorder,
    borderWidth: Dp = LocalPureGVisualScheme.current.focusBorderWidth,
): Modifier {
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val targetScale = if (isFocused) {
        if (ultraLight) {
            if (isBanner) TvFocusDefaults.SCALE_HIGHLIGHT_BANNER_ULTRA else TvFocusDefaults.SCALE_HIGHLIGHT_ROW_ULTRA
        } else {
            if (isBanner) TvFocusDefaults.SCALE_HIGHLIGHT_BANNER else TvFocusDefaults.SCALE_HIGHLIGHT_ROW
        }
    } else {
        1.0f
    }
    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = TvFocusDefaults.scaleAnimationSpec(ultraLight),
        label = "tvFocusScale",
    )
    return this
        .scale(animatedScale)
        .then(
            if (isFocused) {
                Modifier.border(BorderStroke(borderWidth, borderColor), shape)
            } else {
                Modifier
            },
        )
}
