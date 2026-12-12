package io.pureg.launcher.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod

/**
 * Os 9 perfis visuais oficiais da PureG Launcher (3 famílias × 3 variantes),
 * cada um com disposição própria por ecrã e paletas completas Dia / Noite.
 */
enum class PureGDesignProfile {
    MATERIAL_TONAL,
    MATERIAL_EXPRESSIVE,
    MATERIAL_OLED,
    GLASS_MONOCHROME,
    GLASS_CRISTAL,
    GLASS_PRISMA,
    NOTHING_DOT,
    NOTHING_GLYPH,
    NOTHING_MONO,
    ;

    val isMaterial: Boolean
        get() = this == MATERIAL_TONAL || this == MATERIAL_EXPRESSIVE || this == MATERIAL_OLED

    val isGlass: Boolean
        get() = this == GLASS_MONOCHROME || this == GLASS_CRISTAL || this == GLASS_PRISMA

    val isNothing: Boolean
        get() = this == NOTHING_DOT || this == NOTHING_GLYPH || this == NOTHING_MONO
}

fun resolveDesignProfile(
    menuThemeMode: MenuThemeMode,
    materialVariant: MaterialVariant,
    liquidGlassVariant: LiquidGlassVariant,
    nothingVariant: NothingVariant,
): PureGDesignProfile = when (menuThemeMode) {
    MenuThemeMode.GOOGLE_TV -> when (materialVariant) {
        MaterialVariant.TONAL -> PureGDesignProfile.MATERIAL_TONAL
        MaterialVariant.EXPRESSIVE -> PureGDesignProfile.MATERIAL_EXPRESSIVE
        MaterialVariant.OLED -> PureGDesignProfile.MATERIAL_OLED
    }

    MenuThemeMode.LIQUID_GLASS -> when (liquidGlassVariant) {
        LiquidGlassVariant.MONOCHROME_ADAPTIVE -> PureGDesignProfile.GLASS_MONOCHROME
        LiquidGlassVariant.CLEAR_GLASS -> PureGDesignProfile.GLASS_CRISTAL
        LiquidGlassVariant.OBSIDIAN_ORIGINAL -> PureGDesignProfile.GLASS_PRISMA
    }

    MenuThemeMode.NOTHING_OS -> when (nothingVariant) {
        NothingVariant.DOT -> PureGDesignProfile.NOTHING_DOT
        NothingVariant.GLYPH -> PureGDesignProfile.NOTHING_GLYPH
        NothingVariant.MONO -> PureGDesignProfile.NOTHING_MONO
    }
}

/**
 * Esquema completo de tokens visuais e estruturais resolvido para o tema e modo solar ativos.
 * Alinhado diretamente com `tailwind.config` e regras CSS do pacote Stitch.
 */
@Immutable
data class PureGVisualScheme(
    val profile: PureGDesignProfile,
    val isDay: Boolean,
    val surface: Color,
    val surfaceDim: Color,
    val surfaceContainerLowest: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val onTertiary: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val outline: Color,
    val outlineVariant: Color,
    val success: Color,
    val accent: Color,
    val displayFont: FontFamily,
    val headlineFont: FontFamily,
    val bodyFont: FontFamily,
    val labelFont: FontFamily,
    val cardRadius: Dp,
    val pillRadius: Dp,
    val borderWidth: Dp,
    val activeAccent: Color,
    val onActiveAccent: Color,
    val backdropScrimAlpha: Float,
    // Estados D-Pad oficiais (Guia Visual D-Pad Selecionado vs. Focado, Regra 7)
    val itemNormalBg: Color = surfaceContainer,
    val itemNormalBorder: Color = outlineVariant,
    val itemNormalText: Color = onSurfaceVariant,
    val itemSelectedBg: Color = primaryContainer,
    val itemSelectedBorder: Color = primary.copy(alpha = 0.50f),
    val itemSelectedText: Color = onPrimaryContainer,
    val itemFocusedBg: Color = activeAccent,
    val itemFocusedBorder: Color = Color.White,
    val itemFocusedText: Color = onActiveAccent,
    val settingsSelectedBg: Color = secondaryContainer,
    val settingsSelectedBorder: Color = primary,
    val settingsSelectedIcon: Color = onSecondaryContainer,
    val selectedBorderWidth: Dp = 1.dp,
    val focusBorderWidth: Dp = 3.dp,
    val focusScale: Float = 1.03f,
) {
    /** Fundo recomendado para painéis/folhas principais que preserva legibilidade WCAG AAA em Dia e Noite. */
    val sheetSurface: Color
        get() = when {
            profile == PureGDesignProfile.GLASS_CRISTAL && !isDay -> Color(0xA30F172A)
            profile == PureGDesignProfile.GLASS_CRISTAL && isDay -> Color(0xCCFFFFFF)
            profile == PureGDesignProfile.GLASS_MONOCHROME && !isDay -> Color(0xB8111318)
            profile == PureGDesignProfile.GLASS_MONOCHROME && isDay -> Color(0xE8FFFFFF)
            profile == PureGDesignProfile.GLASS_PRISMA && !isDay -> Color(0xAD0F172A)
            profile == PureGDesignProfile.GLASS_PRISMA && isDay -> Color(0xE0F3F3FA)
            profile == PureGDesignProfile.MATERIAL_OLED && !isDay -> Color(0xFF0C0E13)
            profile == PureGDesignProfile.MATERIAL_OLED && isDay -> Color(0xFFF3F3FA)
            isDay -> surfaceContainerLowest.copy(alpha = 0.94f)
            else -> surfaceContainer.copy(alpha = 0.92f)
        }

    /** Fundo secundário para sub-cartões dentro de uma folha. */
    val cardSurface: Color
        get() = when {
            profile.isGlass && !isDay -> Color(0x8A1A1B21)
            profile.isGlass && isDay -> Color(0xDDF3F3FA)
            profile == PureGDesignProfile.MATERIAL_OLED && !isDay -> Color(0xFF14161D)
            isDay -> surfaceContainerLow
            else -> surfaceContainerLow
        }

    /** Borda subtil para folhas e cartões. */
    val sheetBorder: Color
        get() = when {
            profile == PureGDesignProfile.GLASS_PRISMA && !isDay -> Color(0x5C8B5CF6)
            profile == PureGDesignProfile.GLASS_PRISMA && isDay -> Color(0x703359D4)
            profile == PureGDesignProfile.GLASS_CRISTAL && !isDay -> Color(0x3DFFFFFF)
            profile == PureGDesignProfile.GLASS_CRISTAL && isDay -> Color(0x99FFFFFF)
            isDay -> outlineVariant
            else -> outlineVariant
        }

    /** Pílula/botão ativo no esquema da variante (ex.: Vermelho #D71921 no Nothing Dot, Rosa/Tertiary no Expressive, Branco P&B no Mono). */
    val focusRingColor: Color
        get() = when (profile) {
            PureGDesignProfile.MATERIAL_EXPRESSIVE -> tertiary
            PureGDesignProfile.NOTHING_DOT -> if (isDay) Color(0xFFBA1A1A) else Color(0xFFFFB4AB)
            PureGDesignProfile.NOTHING_GLYPH, PureGDesignProfile.NOTHING_MONO -> onSurface
            PureGDesignProfile.GLASS_MONOCHROME -> onSurface
            else -> primary
        }
}

fun resolveVisualScheme(
    profile: PureGDesignProfile,
    dayPeriod: DayPeriod,
    accents: AccentPaletteSelection = AccentPaletteSelection(),
): PureGVisualScheme {
    val isDay = dayPeriod == DayPeriod.DAY
    val (displayFont, headlineFont, bodyFont, labelFont) = when (profile) {
        PureGDesignProfile.MATERIAL_TONAL,
        PureGDesignProfile.MATERIAL_EXPRESSIVE,
        PureGDesignProfile.MATERIAL_OLED -> listOf(
            PureGFonts.MaterialDisplay,
            PureGFonts.MaterialDisplay,
            PureGFonts.MaterialBody,
            PureGFonts.MaterialBody,
        )

        PureGDesignProfile.GLASS_MONOCHROME,
        PureGDesignProfile.GLASS_CRISTAL,
        PureGDesignProfile.GLASS_PRISMA -> listOf(
            PureGFonts.GlassDisplay,
            PureGFonts.GlassDisplay,
            PureGFonts.GlassBody,
            PureGFonts.GlassBody,
        )

        PureGDesignProfile.NOTHING_DOT -> listOf(
            PureGFonts.NothingDot,
            PureGFonts.NothingDot,
            PureGFonts.NothingBody,
            PureGFonts.NothingMono,
        )

        PureGDesignProfile.NOTHING_GLYPH,
        PureGDesignProfile.NOTHING_MONO -> listOf(
            PureGFonts.NothingBody,
            PureGFonts.NothingBody,
            PureGFonts.NothingBody,
            PureGFonts.NothingMono,
        )
    }

    val base = if (!isDay) {
        // Dark tokens oficiais do Stitch
        PureGVisualScheme(
            profile = profile,
            isDay = false,
            surface = Color(0xFF111318),
            surfaceDim = Color(0xFF0C0E13),
            surfaceContainerLowest = Color(0xFF0C0E13),
            surfaceContainerLow = Color(0xFF1A1B21),
            surfaceContainer = Color(0xFF1E2025),
            surfaceContainerHigh = Color(0xFF282A2F),
            surfaceContainerHighest = Color(0xFF33353A),
            onSurface = Color(0xFFE2E2E9),
            onSurfaceVariant = Color(0xFFBEC8CE),
            primary = Color(0xFF7BD1FA),
            onPrimary = Color(0xFF003547),
            primaryContainer = Color(0xFF004D66),
            onPrimaryContainer = Color(0xFFC0E8FF),
            secondary = Color(0xFFA9C8FB),
            onSecondary = Color(0xFF0A315B),
            secondaryContainer = Color(0xFF274773),
            onSecondaryContainer = Color(0xFFD5E3FF),
            tertiary = Color(0xFFEE7FFF),
            onTertiary = Color(0xFF570067),
            tertiaryContainer = Color(0xFF7B0190),
            onTertiaryContainer = Color(0xFFFFD6FF),
            error = Color(0xFFFFB4AB),
            onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A),
            onErrorContainer = Color(0xFFFFDAD6),
            outline = Color(0xFF899298),
            outlineVariant = Color(0xFF3F484E),
            success = Color(0xFF6EE7B7),
            accent = Color(0xFFF8ACFF),
            displayFont = displayFont,
            headlineFont = headlineFont,
            bodyFont = bodyFont,
            labelFont = labelFont,
            cardRadius = 20.dp,
            pillRadius = 999.dp,
            borderWidth = 1.dp,
            activeAccent = Color(0xFF7BD1FA),
            onActiveAccent = Color(0xFF003547),
            backdropScrimAlpha = 0.48f,
        )
    } else {
        // Light tokens oficiais do Stitch
        PureGVisualScheme(
            profile = profile,
            isDay = true,
            surface = Color(0xFFF9F9FF),
            surfaceDim = Color(0xFFEDEDF5),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF3F3FA),
            surfaceContainer = Color(0xFFEDEDF5),
            surfaceContainerHigh = Color(0xFFE8E7EF),
            surfaceContainerHighest = Color(0xFFE2E2E9),
            onSurface = Color(0xFF1A1B21),
            onSurfaceVariant = Color(0xFF3F484E),
            primary = Color(0xFF006686),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFC0E8FF),
            onPrimaryContainer = Color(0xFF003547),
            secondary = Color(0xFF405F8C),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFD5E3FF),
            onSecondaryContainer = Color(0xFF0A315B),
            tertiary = Color(0xFF972CAB),
            onTertiary = Color(0xFFFFFFFF),
            tertiaryContainer = Color(0xFFFFD6FF),
            onTertiaryContainer = Color(0xFF570067),
            error = Color(0xFFBA1A1A),
            onError = Color(0xFFFFFFFF),
            errorContainer = Color(0xFFFFDAD6),
            onErrorContainer = Color(0xFF93000A),
            outline = Color(0xFF6F787E),
            outlineVariant = Color(0xFFBEC8CE),
            success = Color(0xFF059669),
            accent = Color(0xFF972CAB),
            displayFont = displayFont,
            headlineFont = headlineFont,
            bodyFont = bodyFont,
            labelFont = labelFont,
            cardRadius = 20.dp,
            pillRadius = 999.dp,
            borderWidth = 1.dp,
            activeAccent = Color(0xFF006686),
            onActiveAccent = Color(0xFFFFFFFF),
            backdropScrimAlpha = 0.18f,
        )
    }

    return when (profile) {
        PureGDesignProfile.MATERIAL_TONAL -> base.copy(
            cardRadius = 16.dp,
            activeAccent = base.primary,
            onActiveAccent = base.onPrimary,
            itemNormalBg = if (isDay) Color(0xFFFFFFFF) else Color(0xFF1E2025),
            itemNormalBorder = if (isDay) Color(0xFFBEC8CE) else Color(0xFF3F484E),
            itemNormalText = if (isDay) Color(0xFF3F484E) else Color(0xFFBEC8CE),
            itemSelectedBg = if (isDay) Color(0xFFC0E8FF) else Color(0xFF004D66),
            itemSelectedBorder = if (isDay) Color(0x80006686) else Color(0x807BD1FA),
            itemSelectedText = if (isDay) Color(0xFF003547) else Color(0xFFC0E8FF),
            itemFocusedBg = if (isDay) Color(0xFF006686) else Color(0xFF7BD1FA),
            itemFocusedBorder = if (isDay) Color(0xFF003547) else Color(0xFFFFFFFF),
            itemFocusedText = if (isDay) Color(0xFFFFFFFF) else Color(0xFF003547),
            settingsSelectedBg = if (isDay) Color(0xFFD5E3FF) else Color(0xFF274773),
            settingsSelectedBorder = if (isDay) Color(0xFF006686) else Color(0xFF7BD1FA),
            settingsSelectedIcon = if (isDay) Color(0xFF0A315B) else Color(0xFFD5E3FF),
        )

        PureGDesignProfile.MATERIAL_EXPRESSIVE -> base.copy(
            cardRadius = 24.dp,
            activeAccent = if (isDay) Color(0xFF972CAB) else Color(0xFFEE7FFF),
            onActiveAccent = if (isDay) Color(0xFFFFFFFF) else Color(0xFF570067),
            itemNormalBg = if (isDay) Color(0xFFFFFFFF) else Color(0xFF1E2025),
            itemNormalBorder = if (isDay) Color(0xFFBEC8CE) else Color(0xFF3F484E),
            itemNormalText = if (isDay) Color(0xFF3F484E) else Color(0xFFBEC8CE),
            itemSelectedBg = if (isDay) Color(0xFFFFD6FF) else Color(0xFF7B0190),
            itemSelectedBorder = if (isDay) Color(0x80972CAB) else Color(0x80EE7FFF),
            itemSelectedText = if (isDay) Color(0xFF570067) else Color(0xFFFFD6FF),
            itemFocusedBg = if (isDay) Color(0xFF972CAB) else Color(0xFFEE7FFF),
            itemFocusedBorder = if (isDay) Color(0xFF570067) else Color(0xFFFFFFFF),
            itemFocusedText = if (isDay) Color(0xFFFFFFFF) else Color(0xFF570067),
            settingsSelectedBg = if (isDay) Color(0xFF972CAB) else Color(0xFFEE7FFF),
            settingsSelectedBorder = if (isDay) Color(0xFFFFD6FF) else Color(0xFFF8ACFF),
            settingsSelectedIcon = if (isDay) Color(0xFFFFFFFF) else Color(0xFF570067),
        )

        PureGDesignProfile.MATERIAL_OLED -> base.copy(
            surface = if (isDay) Color(0xFFF9F9FF) else Color(0xFF000000),
            surfaceDim = if (isDay) Color(0xFFEDEDF5) else Color(0xFF000000),
            surfaceContainerLowest = if (isDay) Color(0xFFFFFFFF) else Color(0xFF07090D),
            cardRadius = 18.dp,
            borderWidth = 1.5.dp,
            activeAccent = if (isDay) Color(0xFF1A1B21) else Color(0xFFFFFFFF),
            onActiveAccent = if (isDay) Color(0xFFFFFFFF) else Color(0xFF0C0E13),
            backdropScrimAlpha = if (isDay) 0.22f else 0.58f,
            itemNormalBg = if (isDay) Color(0xFFF3F3FA) else Color(0xFF1A1B21),
            itemNormalBorder = if (isDay) Color(0xFFBEC8CE) else Color(0x993F484E),
            itemNormalText = if (isDay) Color(0xFF3F484E) else Color(0xFFBEC8CE),
            itemSelectedBg = if (isDay) Color(0xFFE8E7EF) else Color(0xFF1E2025),
            itemSelectedBorder = if (isDay) Color(0x99006686) else Color(0x997BD1FA),
            itemSelectedText = if (isDay) Color(0xFF006686) else Color(0xFF7BD1FA),
            itemFocusedBg = if (isDay) Color(0xFF1A1B21) else Color(0xFFFFFFFF),
            itemFocusedBorder = if (isDay) Color(0xFF006686) else Color(0xFF7BD1FA),
            itemFocusedText = if (isDay) Color(0xFFFFFFFF) else Color(0xFF0C0E13),
            settingsSelectedBg = if (isDay) Color(0xFF006686) else Color(0xFF7BD1FA),
            settingsSelectedBorder = Color(0xFFC0E8FF),
            settingsSelectedIcon = if (isDay) Color(0xFFFFFFFF) else Color(0xFF003547),
        )

        PureGDesignProfile.GLASS_MONOCHROME -> base.copy(
            cardRadius = 22.dp,
            activeAccent = if (isDay) Color(0xFF1A1B21) else Color(0xF2FFFFFF),
            onActiveAccent = if (isDay) Color(0xFFFFFFFF) else Color(0xFF0C0E13),
            itemNormalBg = if (isDay) Color(0xCCFFFFFF) else Color(0x0DFFFFFF),
            itemNormalBorder = if (isDay) Color(0xFFBEC8CE) else Color(0x26FFFFFF),
            itemNormalText = if (isDay) Color(0xFF3F484E) else Color(0xFFBEC8CE),
            itemSelectedBg = if (isDay) Color(0x1A1A1B21) else Color(0x33FFFFFF),
            itemSelectedBorder = if (isDay) Color(0x4D1A1B21) else Color(0x66FFFFFF),
            itemSelectedText = if (isDay) Color(0xFF1A1B21) else Color(0xFFE2E2E9),
            itemFocusedBg = if (isDay) Color(0xFF1A1B21) else Color(0xF2FFFFFF),
            itemFocusedBorder = Color(0xFFFFFFFF),
            itemFocusedText = if (isDay) Color(0xFFFFFFFF) else Color(0xFF0C0E13),
            settingsSelectedBg = if (isDay) Color(0xFF1A1B21) else Color(0xFFE2E2E9),
            settingsSelectedBorder = if (isDay) Color(0xFF1A1B21) else Color(0xFFE2E2E9),
            settingsSelectedIcon = if (isDay) Color(0xFFFFFFFF) else Color(0xFF111318),
        )

        PureGDesignProfile.GLASS_CRISTAL -> base.copy(
            cardRadius = 24.dp,
            activeAccent = if (isDay) Color(0xFF006686) else Color(0xF2C0E8FF),
            onActiveAccent = if (isDay) Color(0xFFFFFFFF) else Color(0xFF003547),
            itemNormalBg = if (isDay) Color(0xD9FFFFFF) else Color(0x0DFFFFFF),
            itemNormalBorder = if (isDay) Color(0xFFBEC8CE) else Color(0x26FFFFFF),
            itemNormalText = if (isDay) Color(0xFF3F484E) else Color(0xFFBEC8CE),
            itemSelectedBg = if (isDay) Color(0x26006686) else Color(0x337BD1FA),
            itemSelectedBorder = if (isDay) Color(0x73006686) else Color(0x807BD1FA),
            itemSelectedText = if (isDay) Color(0xFF003547) else Color(0xFFC0E8FF),
            itemFocusedBg = if (isDay) Color(0xFF006686) else Color(0xF2C0E8FF),
            itemFocusedBorder = if (isDay) Color(0xFFC0E8FF) else Color(0xFF7BD1FA),
            itemFocusedText = if (isDay) Color(0xFFFFFFFF) else Color(0xFF003547),
            settingsSelectedBg = if (isDay) Color(0xFF006686) else Color(0xFF7BD1FA),
            settingsSelectedBorder = if (isDay) Color(0xFF006686) else Color(0xFFC0E8FF),
            settingsSelectedIcon = if (isDay) Color(0xFFFFFFFF) else Color(0xFF003547),
        )

        PureGDesignProfile.GLASS_PRISMA -> base.copy(
            cardRadius = 22.dp,
            activeAccent = if (isDay) Color(0xFF972CAB) else Color(0xF2FFD6FF),
            onActiveAccent = if (isDay) Color(0xFFFFFFFF) else Color(0xFF570067),
            itemNormalBg = if (isDay) Color(0xD9FFFFFF) else Color(0x0DFFFFFF),
            itemNormalBorder = if (isDay) Color(0xFFBEC8CE) else Color(0x26FFFFFF),
            itemNormalText = if (isDay) Color(0xFF3F484E) else Color(0xFFBEC8CE),
            itemSelectedBg = if (isDay) Color(0x26972CAB) else Color(0x33EE7FFF),
            itemSelectedBorder = if (isDay) Color(0x73972CAB) else Color(0x807BD1FA),
            itemSelectedText = if (isDay) Color(0xFF570067) else Color(0xFFFFD6FF),
            itemFocusedBg = if (isDay) Color(0xFF972CAB) else Color(0xF2FFD6FF),
            itemFocusedBorder = if (isDay) Color(0xFFFFD6FF) else Color(0xFFEE7FFF),
            itemFocusedText = if (isDay) Color(0xFFFFFFFF) else Color(0xFF570067),
            settingsSelectedBg = if (isDay) Color(0xFF006686) else Color(0xFF7BD1FA),
            settingsSelectedBorder = if (isDay) Color(0xFF006686) else Color(0xFFC0E8FF),
            settingsSelectedIcon = if (isDay) Color(0xFFFFFFFF) else Color(0xFF003547),
        )

        PureGDesignProfile.NOTHING_DOT -> base.copy(
            cardRadius = 16.dp,
            activeAccent = if (isDay) Color(0xFFBA1A1A) else Color(0xFF93000A),
            onActiveAccent = Color.White,
            itemNormalBg = if (isDay) Color(0xFFFFFFFF) else Color(0xFF1A1B21),
            itemNormalBorder = if (isDay) Color(0xFFBEC8CE) else Color(0xFF3F484E),
            itemNormalText = if (isDay) Color(0xFF3F484E) else Color(0xFFBEC8CE),
            itemSelectedBg = if (isDay) Color(0xFFFFDAD6) else Color(0xFF1E2025),
            itemSelectedBorder = if (isDay) Color(0x80BA1A1A) else Color(0x80FFB4AB),
            itemSelectedText = if (isDay) Color(0xFF93000A) else Color(0xFFE2E2E9),
            itemFocusedBg = if (isDay) Color(0xFFBA1A1A) else Color(0xFF93000A),
            itemFocusedBorder = if (isDay) Color(0xFF1A1B21) else Color(0xFFFFFFFF),
            itemFocusedText = Color.White,
            settingsSelectedBg = if (isDay) Color(0xFFBA1A1A) else Color(0xFF93000A),
            settingsSelectedBorder = if (isDay) Color(0xFFBA1A1A) else Color(0xFFFFB4AB),
            settingsSelectedIcon = if (isDay) Color(0xFFFFFFFF) else Color(0xFFFFDAD6),
        )

        PureGDesignProfile.NOTHING_GLYPH -> base.copy(
            cardRadius = 16.dp,
            activeAccent = if (isDay) Color(0xFF1A1B21) else Color(0xFFFFFFFF),
            onActiveAccent = if (isDay) Color(0xFFFFFFFF) else Color(0xFF0C0E13),
            itemNormalBg = if (isDay) Color(0xFFFFFFFF) else Color(0xFF1A1B21),
            itemNormalBorder = if (isDay) Color(0xFFBEC8CE) else Color(0xFF3F484E),
            itemNormalText = if (isDay) Color(0xFF3F484E) else Color(0xFFBEC8CE),
            itemSelectedBg = if (isDay) Color(0xFFE8E7EF) else Color(0xFF282A2F),
            itemSelectedBorder = if (isDay) Color(0x731A1B21) else Color(0x80E2E2E9),
            itemSelectedText = if (isDay) Color(0xFF1A1B21) else Color(0xFFE2E2E9),
            itemFocusedBg = if (isDay) Color(0xFF1A1B21) else Color(0xFFFFFFFF),
            itemFocusedBorder = if (isDay) Color(0xFFBA1A1A) else Color(0xFFE2E2E9),
            itemFocusedText = if (isDay) Color(0xFFFFFFFF) else Color(0xFF0C0E13),
            settingsSelectedBg = if (isDay) Color(0xFF1A1B21) else Color(0xFFE2E2E9),
            settingsSelectedBorder = if (isDay) Color(0xFF1A1B21) else Color(0xFFE2E2E9),
            settingsSelectedIcon = if (isDay) Color(0xFFFFFFFF) else Color(0xFF0C0E13),
        )

        PureGDesignProfile.NOTHING_MONO -> base.copy(
            surface = if (isDay) Color(0xFFFFFFFF) else Color(0xFF090B0E),
            surfaceDim = if (isDay) Color(0xFFF3F3FA) else Color(0xFF000000),
            cardRadius = 12.dp,
            activeAccent = if (isDay) Color(0xFF1A1B21) else Color(0xFFFFFFFF),
            onActiveAccent = if (isDay) Color(0xFFFFFFFF) else Color(0xFF0C0E13),
            itemNormalBg = if (isDay) Color(0xFFFFFFFF) else Color(0xFF1A1B21),
            itemNormalBorder = if (isDay) Color(0xFFBEC8CE) else Color(0xFF3F484E),
            itemNormalText = if (isDay) Color(0xFF3F484E) else Color(0xFFBEC8CE),
            itemSelectedBg = if (isDay) Color(0xFFE8E7EF) else Color(0xFF1E2025),
            itemSelectedBorder = if (isDay) Color(0x731A1B21) else Color(0x80E2E2E9),
            itemSelectedText = if (isDay) Color(0xFF1A1B21) else Color(0xFFE2E2E9),
            itemFocusedBg = if (isDay) Color(0xFF1A1B21) else Color(0xFFFFFFFF),
            itemFocusedBorder = if (isDay) Color(0xFF1A1B21) else Color(0xFFFFFFFF),
            itemFocusedText = if (isDay) Color(0xFFFFFFFF) else Color(0xFF0C0E13),
            settingsSelectedBg = if (isDay) Color(0xFF1A1B21) else Color(0xFFE2E2E9),
            settingsSelectedBorder = if (isDay) Color(0xFF1A1B21) else Color(0xFFE2E2E9),
            settingsSelectedIcon = if (isDay) Color(0xFFFFFFFF) else Color(0xFF0C0E13),
        )
    }.let { resolved ->
        // Paletas de acento reais: só nos perfis com paleta própria; defaults ficam intactos.
        when (profile) {
            PureGDesignProfile.MATERIAL_EXPRESSIVE -> {
                val p = accents.expressive
                resolved.copy(
                    primary = if (isDay) p.dayPrimary else p.nightPrimary,
                    secondary = if (isDay) p.daySecondary else p.nightSecondary,
                    tertiary = if (isDay) p.dayTertiary else p.nightTertiary,
                    accent = if (isDay) p.dayAccent else p.nightAccent,
                    activeAccent = if (isDay) p.dayTertiary else p.nightTertiary,
                )
            }
            PureGDesignProfile.GLASS_PRISMA -> {
                val p = accents.prisma
                resolved.copy(
                    primary = if (isDay) p.dayPrimary else p.nightPrimary,
                    secondary = if (isDay) p.daySecondary else p.nightSecondary,
                    tertiary = if (isDay) p.dayTertiary else p.nightTertiary,
                    accent = if (isDay) p.dayAccent else p.nightAccent,
                    activeAccent = if (isDay) p.dayTertiary else p.nightTertiary,
                )
            }
            PureGDesignProfile.NOTHING_GLYPH -> {
                val p = accents.glyph
                resolved.copy(
                    primary = if (isDay) p.dayPrimary else p.nightPrimary,
                    secondary = if (isDay) p.daySecondary else p.nightSecondary,
                    tertiary = if (isDay) p.dayTertiary else p.nightTertiary,
                    accent = if (isDay) p.dayAccent else p.nightAccent,
                )
            }
            else -> resolved
        }
    }
}

val LocalPureGVisualScheme = compositionLocalOf {
    resolveVisualScheme(
        profile = PureGDesignProfile.MATERIAL_EXPRESSIVE,
        dayPeriod = DayPeriod.NIGHT,
    )
}

/**
 * Fundo técnico em grelha de pontos (para o tema Nothing Dot) sem alocações por frame (`drawWithCache`).
 */
fun Modifier.nothingDotMatrixBackground(
    scheme: PureGVisualScheme,
    spacingDp: Dp = 14.dp,
): Modifier = nothingDotMatrixBackground(
    enabled = scheme.profile == PureGDesignProfile.NOTHING_DOT,
    dotColor = scheme.onSurface.copy(alpha = if (scheme.isDay) 0.07f else 0.09f),
    spacingDp = spacingDp,
)

fun Modifier.nothingDotMatrixBackground(
    enabled: Boolean,
    dotColor: Color,
    spacingDp: Dp = 14.dp,
): Modifier {
    if (!enabled) return this
    return this.drawWithCache {
        val step = spacingDp.toPx().coerceAtLeast(8f)
        val radius = 1.1.dp.toPx()
        val cols = (size.width / step).toInt() + 1
        val rows = (size.height / step).toInt() + 1
        val points = ArrayList<Offset>(cols * rows)
        for (r in 0 until rows) {
            val y = r * step
            for (c in 0 until cols) {
                points += Offset(c * step, y)
            }
        }
        onDrawBehind {
            for (i in 0 until points.size) {
                drawCircle(color = dotColor, radius = radius, center = points[i])
            }
        }
    }
}

/**
 * Pincel prismático para bordas/painéis da variante Glass Prisma.
 */
fun prismaGlassBrush(isDay: Boolean): Brush = if (isDay) {
    Brush.linearGradient(
        listOf(
            Color(0xDDF3F3FA),
            Color(0xE8FFFFFF),
            Color(0xDDE0ECFF),
        ),
    )
} else {
    Brush.linearGradient(
        listOf(
            Color(0x337BD1FA),
            Color(0x9E111318),
            Color(0x33EE7FFF),
        ),
    )
}

/**
 * Gradiente da cápsula superior da variante Glass Prisma (`prisma-nav-night` / `prisma-nav-day`).
 */
fun prismaNavBrush(isDay: Boolean): Brush = if (isDay) {
    Brush.horizontalGradient(
        listOf(
            Color(0x7AC0E8FF),
            Color(0x6BFFFFFF),
            Color(0x7AFFD6FF),
        ),
    )
} else {
    Brush.horizontalGradient(
        listOf(
            Color(0x2E7BD1FA),
            Color(0x73111318),
            Color(0x2EEE7FFF),
        ),
    )
}
