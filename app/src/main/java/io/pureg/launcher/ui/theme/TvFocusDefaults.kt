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
        focusedContentColor: Color = PureGTokens.FocusContent.takeIf {
            PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS ||
                PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS
        } ?: PureGTokens.OnSurface,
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
        val materialPalette = LocalMaterialPalette.current
        val nothingPalette = LocalNothingPalette.current
        val glassPalette = LocalGlassPalette.current
        val focusWidth = when (PureGTokens.activeTheme) {
            MenuThemeMode.GOOGLE_TV -> materialPalette.focusRingWidth
            MenuThemeMode.NOTHING_OS -> nothingPalette.focusRingWidth
            MenuThemeMode.LIQUID_GLASS -> glassPalette.focusRingWidth
        }
        ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, PureGTokens.BorderSoft),
                shape = shape,
            ),
            focusedBorder = Border(
                border = BorderStroke(focusWidth, PureGTokens.FocusBorderBrush),
                shape = shape,
            ),
            pressedBorder = Border(
                border = BorderStroke(focusWidth, PureGTokens.FocusBorderBrush),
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

    @Composable
    fun bannerScale(): ClickableSurfaceScale {
        val ultraLight = LocalPerformanceProfile.current.ultraLightActive
        val expressiveScale = LocalExpressiveFocusScaleEnabled.current
        val targetFocused = when {
            ultraLight -> 1.025f
            !expressiveScale -> 1.02f
            PureGTokens.activeTheme == MenuThemeMode.GOOGLE_TV -> LocalMaterialPalette.current.focusScaleTile
            PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS -> LocalNothingPalette.current.focusScaleTile
            PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS -> LocalGlassPalette.current.focusScaleTile
            else -> 1.045f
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
        val isMaterial = PureGTokens.activeTheme == MenuThemeMode.GOOGLE_TV
        val isNothing = PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS
        val isGlass = PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS
        val targetFocusedScale = when {
            ultraLight -> if (isBanner) 1.03f else 1.015f
            !expressiveScale -> if (isListRow) 1.008f else 1.02f
            isMaterial -> {
                val p = LocalMaterialPalette.current
                when {
                    isListRow -> p.focusScaleCard
                    isBanner -> p.focusScaleTile
                    else -> p.focusScaleTile
                }
            }
            isNothing -> {
                val p = LocalNothingPalette.current
                when {
                    isListRow -> p.focusScaleCard
                    isBanner -> p.focusScaleTile
                    else -> p.focusScaleTile
                }
            }
            isGlass -> {
                val p = LocalGlassPalette.current
                when {
                    isListRow -> p.focusScaleCard
                    isBanner -> p.focusScaleTile
                    else -> p.focusScaleTile
                }
            }
            else -> if (isBanner) 1.08f else 1.06f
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
        val isMaterial = PureGTokens.activeTheme == MenuThemeMode.GOOGLE_TV
        val isNothing = PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS
        val isGlass = PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS
        val materialPalette = LocalMaterialPalette.current
        val nothingPalette = LocalNothingPalette.current
        val glassPalette = LocalGlassPalette.current
        val selectedContainer = when {
            isMaterial -> materialPalette.surfaceChipSelected
            isNothing -> nothingPalette.surfaceChipSelected
            isGlass -> glassPalette.chipSelectedBg
            else -> PureGTokens.SurfaceSelected
        }
        val baseContainer = when {
            isMaterial -> materialPalette.surfaceChip
            isNothing -> nothingPalette.surfaceChip
            isGlass -> glassPalette.chipBg
            else -> PureGTokens.SurfaceElevated
        }
        SelectableSurfaceDefaults.colors(
            containerColor = baseContainer,
            contentColor = PureGTokens.OnSurfaceSecondary,
            focusedContainerColor = PureGTokens.FocusSurface,
            focusedContentColor = PureGTokens.FocusContent,
            pressedContainerColor = PureGTokens.FocusSurface,
            pressedContentColor = PureGTokens.FocusContent,
            disabledContainerColor = PureGTokens.SurfacePanel,
            disabledContentColor = PureGTokens.OnSurfaceSecondary.copy(alpha = 0.6f),
            selectedContainerColor = selectedContainer,
            selectedContentColor = PureGTokens.OnSurface,
            focusedSelectedContainerColor = PureGTokens.FocusSurface,
            focusedSelectedContentColor = PureGTokens.FocusContent,
            pressedSelectedContainerColor = PureGTokens.FocusSurface,
            pressedSelectedContentColor = PureGTokens.FocusContent,
        )
    }

    @Composable
    fun chipBorder(shape: Shape = PureGPillShape) = run {
        val focusWidth = when (PureGTokens.activeTheme) {
            MenuThemeMode.GOOGLE_TV -> LocalMaterialPalette.current.focusRingWidth
            MenuThemeMode.NOTHING_OS -> LocalNothingPalette.current.focusRingWidth
            MenuThemeMode.LIQUID_GLASS -> LocalGlassPalette.current.focusRingWidth
        }
        SelectableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, PureGTokens.BorderSoft),
                shape = shape,
            ),
            focusedBorder = Border(
                border = BorderStroke(focusWidth, PureGTokens.FocusBorderBrush),
                shape = shape,
            ),
            selectedBorder = Border.None,
            focusedSelectedBorder = Border(
                border = BorderStroke(focusWidth, PureGTokens.FocusBorderBrush),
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
        val focusedScale = when {
            ultraLight -> 1.015f
            !expressiveScale -> 1.02f
            PureGTokens.activeTheme == MenuThemeMode.GOOGLE_TV -> LocalMaterialPalette.current.focusScaleChip
            PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS -> LocalNothingPalette.current.focusScaleChip
            PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS -> LocalGlassPalette.current.focusScaleChip
            else -> 1.05f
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
            if (isBanner) 1.04f else 1.03f
        } else {
            if (isBanner) 1.08f else 1.06f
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
