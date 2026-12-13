package io.pureg.launcher.ui.theme

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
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
 * Foco D-Pad estilo tvOS reutilizável e centralizado:
 * - Não focado = escala 1.0f com separação subtil definida por [PureGTokens]
 * - Focado = escala suave (1.06f em banners, 1.02f em linhas/chips), borda branca luminosa 2.5.dp (#F8FAFC)
 * - Animação curta (120ms, FastOutSlowInEasing)
 * - Sem sombras pesadas em dispositivos low-RAM (<= 2 GB RAM ou Modo Ultra-Leve)
 */
object TvFocusDefaults {

    const val FOCUS_ANIMATION_DURATION_MS = 120
    val FocusEasing = FastOutSlowInEasing

    val FocusScaleAnimationSpec = tween<Float>(
        durationMillis = FOCUS_ANIMATION_DURATION_MS,
        easing = FocusEasing,
    )

    val ExpressiveSpringSpec: AnimationSpec<Float> = spring(
        dampingRatio = 0.80f,
        stiffness = Spring.StiffnessMedium,
    )

    fun scaleAnimationSpec(ultraLightActive: Boolean): AnimationSpec<Float> {
        return if (ultraLightActive) snap() else ExpressiveSpringSpec
    }

    @Composable
    fun cardColors(
        containerColor: Color = PureGTokens.SurfaceCard,
        contentColor: Color = PureGTokens.OnSurface,
        focusedContainerColor: Color = PureGTokens.SurfaceCardFocused,
        focusedContentColor: Color = when (PureGTokens.activeTheme) {
            MenuThemeMode.NOTHING_OS -> LocalNothingPalette.current.focusContent
            MenuThemeMode.LIQUID_GLASS -> LocalGlassPalette.current.focusText
            MenuThemeMode.GOOGLE_TV -> PureGTokens.OnSurface
        },
        pressedContainerColor: Color = PureGTokens.SurfaceSelected,
        pressedContentColor: Color = PureGTokens.OnSurface,
    ) = ClickableSurfaceDefaults.colors(
        containerColor = containerColor,
        contentColor = contentColor,
        focusedContainerColor = focusedContainerColor,
        focusedContentColor = focusedContentColor,
        pressedContainerColor = pressedContainerColor,
        pressedContentColor = pressedContentColor,
    )

    @Composable
    fun cardBorder(shape: Shape = MaterialTheme.shapes.medium) = run {
        val scheme = LocalPureGVisualScheme.current
        ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, PureGTokens.BorderSoft),
                shape = shape,
            ),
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
     * para evitar duas bordas sobrepostas; em Modo Ultra-Leve Manual volta à borda sólida leve.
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

    // Escalas focadas UNIFICADAS (único caminho): expressive usa scheme.focusScale;
    // ultra-leve/desativado usa valores discretos nomeados abaixo. Sem escalas por paleta.
    const val SCALE_ULTRA_BANNER: Float = 1.02f
    const val SCALE_ULTRA_CARD: Float = 1.015f
    const val SCALE_ULTRA_LIST_ROW: Float = 1.015f
    const val SCALE_DISCRETE_LIST_ROW: Float = 1.008f
    const val SCALE_DISCRETE_CARD: Float = 1.02f
    const val SCALE_HIGHLIGHT_BANNER_ULTRA: Float = 1.04f
    const val SCALE_HIGHLIGHT_ROW_ULTRA: Float = 1.03f
    const val SCALE_HIGHLIGHT_BANNER: Float = 1.08f
    const val SCALE_HIGHLIGHT_ROW: Float = 1.06f

    @Composable
    fun bannerScale(): ClickableSurfaceScale {
        val ultraLight = LocalPerformanceProfile.current.ultraLightActive
        val expressiveScale = LocalExpressiveFocusScaleEnabled.current
        val scheme = LocalPureGVisualScheme.current
        val targetFocused = when {
            ultraLight -> SCALE_ULTRA_BANNER
            !expressiveScale -> SCALE_ULTRA_BANNER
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
            isListRow -> SCALE_ULTRA_LIST_ROW
            else -> scheme.focusScale
        }
        return ClickableSurfaceDefaults.scale(
            focusedScale = targetFocusedScale,
            pressedScale = if (ultraLight) 1.0f else 0.98f,
        )
    }

    @Composable
    fun cardGlow() = ClickableSurfaceDefaults.glow(
        glow = Glow.None,
        focusedGlow = if (
            LocalPerformanceProfile.current.enableHeavyShadowsAndGlow &&
            !LocalExpressiveVisualConfig.current.enableAdaptiveFocusGlow
        ) {
            Glow(
                elevationColor = PureGTokens.Primary.copy(alpha = 0.25f),
                elevation = 12.dp,
            )
        } else {
            Glow.None
        },
    )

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
            disabledContainerColor = PureGTokens.SurfacePanel,
            disabledContentColor = PureGTokens.OnSurfaceSecondary.copy(alpha = 0.6f),
            selectedContainerColor = scheme.itemSelectedBg,
            selectedContentColor = PureGTokens.OnSurface,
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
            border = Border(
                border = BorderStroke(1.dp, scheme.itemNormalBorder),
                shape = shape,
            ),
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
    fun switchColors() = SwitchDefaults.colors(
        checkedThumbColor = PureGTokens.SwitchOnThumb,
        checkedTrackColor = PureGTokens.SwitchOnTrack,
        checkedBorderColor = PureGTokens.SwitchOnBorder,
        uncheckedThumbColor = PureGTokens.SwitchOffThumb,
        uncheckedTrackColor = PureGTokens.SwitchOffTrack,
        uncheckedBorderColor = PureGTokens.SwitchOffBorder,
        disabledCheckedThumbColor = PureGTokens.SwitchOnThumb.copy(alpha = 0.65f),
        disabledCheckedTrackColor = PureGTokens.SwitchOnTrack.copy(alpha = 0.45f),
        disabledCheckedBorderColor = PureGTokens.SwitchOnBorder.copy(alpha = 0.45f),
        disabledUncheckedThumbColor = PureGTokens.SwitchOffThumb.copy(alpha = 0.65f),
        disabledUncheckedTrackColor = PureGTokens.SwitchOffTrack.copy(alpha = 0.70f),
        disabledUncheckedBorderColor = PureGTokens.SwitchOffBorder.copy(alpha = 0.65f),
    )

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
 * Modificador de foco D-Pad estilo tvOS reutilizável:
 * - Não focado = escala 1.0f sem borda
 * - Focado = escala nítida (1.08f em banners, 1.06f em linhas/chips), borda luminosa 2.dp
 * - Animação curta (120ms, FastOutSlowInEasing)
 * - Sem sombras pesadas em dispositivos low-RAM
 */
@Composable
fun Modifier.tvFocusHighlight(
    isFocused: Boolean,
    isBanner: Boolean = false,
    shape: Shape = MaterialTheme.shapes.medium,
    borderColor: Color = PureGColors.BorderFocused,
    borderWidth: Dp = 2.dp,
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
                Modifier.border(BorderStroke(borderWidth, PureGTokens.FocusBorderBrush), shape)
            } else {
                Modifier
            }
        )
}
