package io.pureg.launcher.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import io.pureg.launcher.core.performance.DeviceMemoryProfile
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod

@Immutable
data class PureGThemeModeState(
    val menuThemeMode: MenuThemeMode = MenuThemeMode.GOOGLE_TV,
    val materialVariant: MaterialVariant = MaterialVariant.TONAL,
)

val LocalPureGThemeMode = compositionLocalOf { PureGThemeModeState(menuThemeMode = MenuThemeMode.GOOGLE_TV) }

@Composable
private fun buildPureGColorScheme() = darkColorScheme(
    primary = PureGTokens.Primary,
    onPrimary = PureGTokens.FocusContent,
    primaryContainer = PureGTokens.PrimaryContainer,
    onPrimaryContainer = PureGTokens.OnSurface,
    secondary = PureGTokens.Success,
    onSecondary = PureGTokens.FocusContent,
    secondaryContainer = PureGTokens.SuccessContainer,
    onSecondaryContainer = PureGTokens.OnSurface,
    tertiary = PureGTokens.Tertiary,
    background = PureGTokens.Background,
    onBackground = PureGTokens.OnSurface,
    surface = PureGTokens.SurfacePanel,
    onSurface = PureGTokens.OnSurface,
    surfaceVariant = PureGTokens.SurfaceElevated,
    onSurfaceVariant = PureGTokens.OnSurfaceSecondary,
    border = PureGTokens.BorderSubtle,
    error = PureGTokens.Error,
)

/**
 * Tema principal da launcher baseado em `androidx.tv.material3.MaterialTheme`,
 * no perfil visual adaptativo de [LocalExpressiveVisualConfig] e no estilo exclusivo escolhido
 * ([MenuThemeMode.GOOGLE_TV], [MenuThemeMode.LIQUID_GLASS] ou [MenuThemeMode.NOTHING_OS]).
 *
 * No tema PureG Material, [materialVariant] e [dayPeriod] resolvem a [LocalMaterialPalette].
 * No tema Liquid Glass, [liquidGlassVariant] e [dayPeriod] resolvem a [LocalLiquidGlassPalette].
 */
@Composable
fun PureGTheme(
    performanceProfile: DeviceMemoryProfile,
    menuThemeMode: MenuThemeMode = MenuThemeMode.GOOGLE_TV,
    materialVariant: MaterialVariant = MaterialVariant.TONAL,
    liquidGlassVariant: LiquidGlassVariant = LiquidGlassVariant.MONOCHROME_ADAPTIVE,
    dayPeriod: DayPeriod = DayPeriod.DAY,
    expressiveFocusScaleEnabled: Boolean = true,
    dominantIconAccentEnabled: Boolean = true,
    visualConfig: ExpressiveVisualConfig = ExpressiveVisualConfig.evaluate(
        memoryProfile = performanceProfile,
        liquidGlassEnabled = !performanceProfile.ultraLightActive,
        liquidClockEnabled = !performanceProfile.ultraLightActive,
    ),
    content: @Composable () -> Unit,
) {
    // Atualiza imediatamente antes de construir colorScheme/shapes/typography para transição instantânea
    if (PureGTokens.activeTheme != menuThemeMode) {
        PureGTokens.activeTheme = menuThemeMode
    }
    if (PureGTokens.activeMaterialVariant != materialVariant) {
        PureGTokens.activeMaterialVariant = materialVariant
    }
    if (PureGTokens.activeGlassVariant != liquidGlassVariant) {
        PureGTokens.activeGlassVariant = liquidGlassVariant
    }
    if (PureGTokens.activeGlassDayPeriod != dayPeriod) {
        PureGTokens.activeGlassDayPeriod = dayPeriod
    }
    SideEffect {
        if (PureGTokens.activeTheme != menuThemeMode) {
            PureGTokens.activeTheme = menuThemeMode
        }
        if (PureGTokens.activeMaterialVariant != materialVariant) {
            PureGTokens.activeMaterialVariant = materialVariant
        }
        if (PureGTokens.activeGlassVariant != liquidGlassVariant) {
            PureGTokens.activeGlassVariant = liquidGlassVariant
        }
        if (PureGTokens.activeGlassDayPeriod != dayPeriod) {
            PureGTokens.activeGlassDayPeriod = dayPeriod
        }
    }

    // Cada tema controla o seu próprio acabamento visual (vidro/sheen apenas no Liquid Glass)
    val effectiveVisualConfig = remember(visualConfig, menuThemeMode) {
        when (menuThemeMode) {
            MenuThemeMode.LIQUID_GLASS -> visualConfig
            MenuThemeMode.GOOGLE_TV -> visualConfig.copy(
                enableSheen = false,
                enableAdaptiveFocusGlow = false,
                enableDialogBackdropBlur = false,
                enableLiquidGlassShader = false,
                enableLiquidClock = false,
            )
            MenuThemeMode.NOTHING_OS -> visualConfig.copy(
                enableSheen = false,
                enableAdaptiveFocusGlow = false,
                enableDialogBackdropBlur = false,
                enableLiquidGlassShader = false,
                enableLiquidClock = false,
            )
        }
    }

    val themeModeState = remember(menuThemeMode, materialVariant) {
        PureGThemeModeState(menuThemeMode = menuThemeMode, materialVariant = materialVariant)
    }
    val materialPalette = remember(materialVariant, dayPeriod) {
        resolveMaterialPalette(materialVariant, dayPeriod)
    }
    val glassPalette = remember(liquidGlassVariant, dayPeriod) {
        resolveLiquidGlassPalette(liquidGlassVariant, dayPeriod)
    }

    CompositionLocalProvider(
        LocalPerformanceProfile provides performanceProfile,
        LocalExpressiveVisualConfig provides effectiveVisualConfig,
        LocalPureGThemeMode provides themeModeState,
        LocalMaterialPalette provides materialPalette,
        LocalLiquidGlassPalette provides glassPalette,
        LocalExpressiveFocusScaleEnabled provides expressiveFocusScaleEnabled,
        LocalDominantIconAccentEnabled provides dominantIconAccentEnabled,
    ) {
        MaterialTheme(
            colorScheme = buildPureGColorScheme(),
            shapes = shapesForTheme(menuThemeMode, materialVariant),
            typography = typographyForTheme(menuThemeMode),
            content = content,
        )
    }
}
