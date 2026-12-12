package io.pureg.launcher.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import io.pureg.launcher.core.performance.DeviceMemoryProfile
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod

@Immutable
data class PureGThemeModeState(
    val menuThemeMode: MenuThemeMode = MenuThemeMode.GOOGLE_TV,
    val materialVariant: MaterialVariant = MaterialVariant.TONAL,
    val nothingVariant: NothingVariant = NothingVariant.DOT,
)

val LocalPureGThemeMode = compositionLocalOf { PureGThemeModeState(menuThemeMode = MenuThemeMode.GOOGLE_TV) }

/** Controla se o relógio Dot-Matrix 5×7 no Início está ativo quando PureG Nothing está selecionado. */
val LocalNothingDotMatrixClockEnabled = staticCompositionLocalOf { true }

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
 * No tema PureG Glass, [liquidGlassVariant] e [dayPeriod] resolvem a [LocalGlassPalette].
 */
@Composable
fun PureGTheme(
    performanceProfile: DeviceMemoryProfile,
    menuThemeMode: MenuThemeMode = MenuThemeMode.GOOGLE_TV,
    materialVariant: MaterialVariant = MaterialVariant.TONAL,
    nothingVariant: NothingVariant = NothingVariant.DOT,
    nothingDotDensity: NothingDotDensity = NothingDotDensity.FINE,
    nothingMonoDirectInversion: Boolean = true,
    nothingDotMatrixClockEnabled: Boolean = true,
    liquidGlassVariant: LiquidGlassVariant = LiquidGlassVariant.MONOCHROME_ADAPTIVE,
    expressiveAccentPalette: ExpressiveAccentPalette = ExpressiveAccentPalette.PUREG,
    prismaAccentPalette: PrismaAccentPalette = PrismaAccentPalette.AURORA_PG,
    glyphAccentPalette: GlyphAccentPalette = GlyphAccentPalette.CLASSICO,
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
    if (PureGTokens.activeNothingVariant != nothingVariant) {
        PureGTokens.activeNothingVariant = nothingVariant
    }
    if (PureGTokens.activeNothingDotDensity != nothingDotDensity) {
        PureGTokens.activeNothingDotDensity = nothingDotDensity
    }
    if (PureGTokens.activeNothingMonoDirectInversion != nothingMonoDirectInversion) {
        PureGTokens.activeNothingMonoDirectInversion = nothingMonoDirectInversion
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
        if (PureGTokens.activeNothingVariant != nothingVariant) {
            PureGTokens.activeNothingVariant = nothingVariant
        }
        if (PureGTokens.activeNothingDotDensity != nothingDotDensity) {
            PureGTokens.activeNothingDotDensity = nothingDotDensity
        }
        if (PureGTokens.activeNothingMonoDirectInversion != nothingMonoDirectInversion) {
            PureGTokens.activeNothingMonoDirectInversion = nothingMonoDirectInversion
        }
        if (PureGTokens.activeGlassVariant != liquidGlassVariant) {
            PureGTokens.activeGlassVariant = liquidGlassVariant
        }
        if (PureGTokens.activeGlassDayPeriod != dayPeriod) {
            PureGTokens.activeGlassDayPeriod = dayPeriod
        }
    }

    // Cada tema controla o seu próprio acabamento visual (vidro/sheen apenas no PureG Glass;
    // Monocromo nunca usa shader espelhado/metálico nem gradiente sheen).
    val effectiveVisualConfig = remember(visualConfig, menuThemeMode, liquidGlassVariant) {
        when (menuThemeMode) {
            MenuThemeMode.LIQUID_GLASS -> if (liquidGlassVariant == LiquidGlassVariant.MONOCHROME_ADAPTIVE) {
                visualConfig.copy(
                    enableSheen = false,
                    enableLiquidGlassShader = false,
                )
            } else {
                visualConfig
            }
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

    val themeModeState = remember(menuThemeMode, materialVariant, nothingVariant) {
        PureGThemeModeState(
            menuThemeMode = menuThemeMode,
            materialVariant = materialVariant,
            nothingVariant = nothingVariant,
        )
    }
    val materialPalette = remember(materialVariant, dayPeriod) {
        resolveMaterialPalette(materialVariant, dayPeriod)
    }
    val nothingPalette = remember(nothingVariant, dayPeriod, nothingMonoDirectInversion) {
        resolveNothingPalette(nothingVariant, dayPeriod, nothingMonoDirectInversion)
    }
    val resolvedGlassPalette = remember(liquidGlassVariant, dayPeriod) {
        resolveGlassPalette(liquidGlassVariant, dayPeriod)
    }
    val designProfile = remember(menuThemeMode, materialVariant, liquidGlassVariant, nothingVariant) {
        resolveDesignProfile(
            menuThemeMode = menuThemeMode,
            materialVariant = materialVariant,
            liquidGlassVariant = liquidGlassVariant,
            nothingVariant = nothingVariant,
        )
    }
    val accentSelection = remember(expressiveAccentPalette, prismaAccentPalette, glyphAccentPalette) {
        AccentPaletteSelection(
            expressive = expressiveAccentPalette,
            prisma = prismaAccentPalette,
            glyph = glyphAccentPalette,
        )
    }
    val visualScheme = remember(designProfile, dayPeriod, accentSelection) {
        resolveVisualScheme(profile = designProfile, dayPeriod = dayPeriod, accents = accentSelection)
    }

    CompositionLocalProvider(
        LocalPerformanceProfile provides performanceProfile,
        LocalExpressiveVisualConfig provides effectiveVisualConfig,
        LocalPureGThemeMode provides themeModeState,
        LocalMaterialPalette provides materialPalette,
        LocalNothingPalette provides nothingPalette,
        LocalNothingDotMatrixClockEnabled provides nothingDotMatrixClockEnabled,
        LocalGlassPalette provides resolvedGlassPalette,
        LocalPureGVisualScheme provides visualScheme,
        LocalExpressiveFocusScaleEnabled provides expressiveFocusScaleEnabled,
        LocalDominantIconAccentEnabled provides dominantIconAccentEnabled,
    ) {
        MaterialTheme(
            colorScheme = buildPureGColorScheme(),
            shapes = shapesForTheme(menuThemeMode, materialVariant),
            typography = typographyForProfile(designProfile),
            content = content,
        )
    }
}
