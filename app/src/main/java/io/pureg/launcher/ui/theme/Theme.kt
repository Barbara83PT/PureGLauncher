package io.pureg.launcher.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import androidx.tv.material3.lightColorScheme
import io.pureg.launcher.core.performance.DeviceMemoryProfile
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Immutable
data class PureGThemeModeState(
    val menuThemeMode: MenuThemeMode = MenuThemeMode.GOOGLE_TV,
    val materialVariant: MaterialVariant = MaterialVariant.TONAL,
    val nothingVariant: NothingVariant = NothingVariant.DOT,
    val nothingDotDensity: NothingDotDensity = NothingDotDensity.FINE,
)

val LocalPureGThemeMode = compositionLocalOf { PureGThemeModeState(menuThemeMode = MenuThemeMode.GOOGLE_TV) }

/** Controla se o relógio Dot-Matrix 5×7 no Início está ativo quando PureG Nothing está selecionado. */
val LocalNothingDotMatrixClockEnabled = staticCompositionLocalOf { true }

/** Flow leve de tick minuto-a-minuto consumido apenas pelos relógios sem recompor a launcher toda. */
val LocalClockTickMillisFlow = staticCompositionLocalOf<StateFlow<Long>> {
    MutableStateFlow(System.currentTimeMillis()).asStateFlow()
}

private fun buildPureGColorScheme(scheme: PureGVisualScheme) = if (scheme.isDay) {
    lightColorScheme(
        primary = scheme.primary,
        onPrimary = scheme.onPrimary,
        primaryContainer = scheme.primaryContainer,
        onPrimaryContainer = scheme.onPrimaryContainer,
        secondary = scheme.success,
        onSecondary = scheme.onActiveAccent,
        secondaryContainer = scheme.successContainer,
        onSecondaryContainer = scheme.onSuccessContainer,
        tertiary = scheme.tertiary,
        background = scheme.surface,
        onBackground = scheme.onSurface,
        surface = scheme.sheetSurface,
        onSurface = scheme.onSurface,
        surfaceVariant = scheme.surfaceContainerHigh,
        onSurfaceVariant = scheme.onSurfaceVariant,
        border = scheme.outlineVariant,
        error = scheme.error,
    )
} else {
    darkColorScheme(
        primary = scheme.primary,
        onPrimary = scheme.onPrimary,
        primaryContainer = scheme.primaryContainer,
        onPrimaryContainer = scheme.onPrimaryContainer,
        secondary = scheme.success,
        onSecondary = scheme.onActiveAccent,
        secondaryContainer = scheme.successContainer,
        onSecondaryContainer = scheme.onSuccessContainer,
        tertiary = scheme.tertiary,
        background = scheme.surface,
        onBackground = scheme.onSurface,
        surface = scheme.sheetSurface,
        onSurface = scheme.onSurface,
        surfaceVariant = scheme.surfaceContainerHigh,
        onSurfaceVariant = scheme.onSurfaceVariant,
        border = scheme.outlineVariant,
        error = scheme.error,
    )
}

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
    // Sem mutação global: tudo deriva do PureGVisualScheme imutável via CompositionLocal.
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

    val themeModeState = remember(menuThemeMode, materialVariant, nothingVariant, nothingDotDensity) {
        PureGThemeModeState(
            menuThemeMode = menuThemeMode,
            materialVariant = materialVariant,
            nothingVariant = nothingVariant,
            nothingDotDensity = nothingDotDensity,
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
    val visualScheme = remember(designProfile, dayPeriod, accentSelection, nothingMonoDirectInversion) {
        resolveVisualScheme(
            profile = designProfile,
            dayPeriod = dayPeriod,
            accents = accentSelection,
            monoDirectInversion = nothingMonoDirectInversion,
        )
    }
    val materialColorScheme = remember(visualScheme) {
        buildPureGColorScheme(visualScheme)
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
            colorScheme = materialColorScheme,
            shapes = shapesForTheme(menuThemeMode, materialVariant),
            typography = typographyForProfile(designProfile),
            content = content,
        )
    }
}
