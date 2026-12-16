package io.pureg.launcher.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod

/**
 * Os 3 perfis visuais oficiais e finais da PureG Launcher (1 identidade por família),
 * cada um com paletas completas Dia / Noite:
 * - [MATERIAL_TONAL]: **PureG Material**
 * - [GLASS_CRISTAL]: **PureG Glass**
 * - [NOTHING_DOT]: **PureG Nothing**
 */
enum class PureGDesignProfile {
    MATERIAL_TONAL,
    GLASS_CRISTAL,
    NOTHING_DOT,
    ;

    val isMaterial: Boolean
        get() = this == MATERIAL_TONAL

    val isGlass: Boolean
        get() = this == GLASS_CRISTAL

    val isNothing: Boolean
        get() = this == NOTHING_DOT
}

fun resolveDesignProfile(
    menuThemeMode: MenuThemeMode,
    @Suppress("UNUSED_PARAMETER") materialVariant: MaterialVariant = MaterialVariant.TONAL,
    @Suppress("UNUSED_PARAMETER") liquidGlassVariant: LiquidGlassVariant = LiquidGlassVariant.CLEAR_GLASS,
    @Suppress("UNUSED_PARAMETER") nothingVariant: NothingVariant = NothingVariant.DOT,
): PureGDesignProfile = when (menuThemeMode) {
    MenuThemeMode.GOOGLE_TV -> PureGDesignProfile.MATERIAL_TONAL
    MenuThemeMode.LIQUID_GLASS -> PureGDesignProfile.GLASS_CRISTAL
    MenuThemeMode.NOTHING_OS -> PureGDesignProfile.NOTHING_DOT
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
    val chipRadius: Dp = 12.dp,
    val pillRadius: Dp,
    val borderWidth: Dp,
    val activeAccent: Color,
    val onActiveAccent: Color,
    val backdropScrimAlpha: Float,
    // Estados D-Pad oficiais (Guia Visual D-Pad Selecionado vs. Focado + Quiet Until Focused)
    val itemNormalBg: Color = surfaceContainer,
    val itemNormalBorder: Color = Color.Transparent,
    val itemNormalText: Color = onSurfaceVariant,
    val itemSelectedBg: Color = primaryContainer,
    val itemSelectedBorder: Color = primary.copy(alpha = 0.50f),
    val itemSelectedText: Color = onPrimaryContainer,
    val itemFocusedBg: Color = activeAccent,
    val itemFocusedBorder: Color = Color.White,
    val itemFocusedText: Color = onActiveAccent,
    val focusSubtext: Color = onActiveAccent.copy(alpha = 0.82f),
    val settingsSelectedBg: Color = secondaryContainer,
    val settingsSelectedBorder: Color = primary,
    val settingsSelectedIcon: Color = onSecondaryContainer,
    val selectedBorderWidth: Dp = 1.dp,
    val focusBorderWidth: Dp = 2.5.dp,
    val focusScale: Float = 1.04f,
    val focusScaleLine: Float = 1.02f,
    val focusAnimationDurationMs: Int = 140,
    val dividerSubtle: Color = onSurface.copy(alpha = 0.12f),
    val scrim: Color = if (isDay) Color(0x47090C11) else Color(0xCC090C11),
    val surfacePanelScrim: Color = if (isDay) Color(0xF5F3F3FA) else Color(0xF5111318),
    val primaryFixed: Color = if (isDay) onPrimaryContainer else Color(0xFFEDF2FF),
    val tertiaryFixed: Color = if (isDay) onTertiaryContainer else Color(0xFFFFD8F0),
    val successContainer: Color = if (isDay) Color(0x24059669) else Color(0xFF123C2C),
    val onSuccessContainer: Color = if (isDay) Color(0xFF065F46) else Color(0xFFC9F2DF),
    val warning: Color = if (isDay) Color(0xFFC2410C) else Color(0xFFFA6E5F),
    val warningContainer: Color = if (isDay) Color(0x24C2410C) else Color(0xFF42221E),
    val switchOnTrack: Color = primary,
    val switchOnThumb: Color = onPrimary,
    val switchOnBorder: Color = primary,
    val switchOffTrack: Color = surfaceContainerHighest,
    val switchOffThumb: Color = if (isDay) Color(0xFF525B6B) else Color(0xFFD5DCEB),
    val switchOffBorder: Color = outline,
    val switchFocusedOnTrack: Color = switchOnTrack,
    val switchFocusedOnThumb: Color = switchOnThumb,
    val iconBadgeContainer: Color = primaryContainer,
    val iconBadgeBorder: Color = Color.Transparent,
    val iconBadgeTint: Color = onPrimaryContainer,
    val topBarFloatingBackground: Color = if (isDay) Color(0xE6FFFFFF) else Color(0xE6141C2B),
    val hudSurface: Color = if (isDay) Color(0xD9F3F3FA) else Color(0xC7141C2B),
    val hudSurfaceFocused: Color = if (isDay) Color(0xF2FFFFFF) else Color(0xEB192235),
    val hudBorder: Color = if (isDay) Color(0x29181818) else Color(0x26FFFFFF),
    val hudScrimTop: Color = if (isDay) Color(0xD9F3F3FA) else Color(0xD9090C11),
    val wallpaperText: Color = Color(0xFFFFFFFF),
    val wallpaperTextMuted: Color = Color(0xFFEDF2FF),
    val wallpaperTextShadowColor: Color = Color(0xE6080B14),
    val wallpaperTextShadow: Shadow = Shadow(color = wallpaperTextShadowColor, offset = Offset(0f, 2f), blurRadius = 8f),
    val focusedWallpaperText: Color = Color(0xFFFFFFFF),
    val sectionTitleBackdrop: Color = Color.Transparent,
    val readabilityScrim: Color = if (isDay) Color(0xFFF7F7F7) else Color(0xFF000000),
    val secondaryScreenScrimAlpha: Float = if (isDay) 0.22f else 0.36f,
    val radialGlow: Color = primary.copy(alpha = 0.22f),
    val shelfContainer: Color = Color.Transparent,
    val shelfSpecularBorder: Color = Color.Transparent,
    val accentBarBrush: Brush = Brush.horizontalGradient(listOf(primary, tertiary)),
    val switchOnTrackBrush: Brush = SolidColor(switchOnTrack),
    val focusChipBackgroundBrush: Brush = SolidColor(itemFocusedBg),
    // Brilho especular 1.dp no topo das superfícies Glass Cristal (Stitch) e badges semânticos
    val glassTopSpecular: Color = Color.Transparent,
    val debugBadgeBg: Color = Color(0xFFF59E0B),
    val debugBadgeFg: Color = Color(0xFF171C23),
    val notificationBadgeBg: Color = Color(0xFFDE3730),
    val notificationBadgeFg: Color = Color(0xFFFFFFFF),
) {
    /** Fundo recomendado para painéis/folhas principais alinhado às tabelas oficiais do Stitch. */
    val sheetSurface: Color
        get() = when {
            profile == PureGDesignProfile.GLASS_CRISTAL && !isDay -> Color(0x75121826)
            profile == PureGDesignProfile.GLASS_CRISTAL && isDay -> Color(0x9EFFFFFF)
            profile == PureGDesignProfile.NOTHING_DOT -> surfaceContainerLow.copy(alpha = 0.95f)
            else -> surfaceContainerLow.copy(alpha = 0.95f)
        }

    /** Fundo secundário para sub-cartões e superfícies em repouso (WCAG AA garantido). */
    val cardSurface: Color
        get() = when {
            profile.isGlass && !isDay -> Color(0x8A182030)
            profile.isGlass && isDay -> Color(0xDBECEEF3)
            else -> surfaceContainer
        }

    /** Borda subtil para folhas (Glass usa borda especular fina; Nothing usa hairline técnica 1.dp). */
    val sheetBorder: Color
        get() = when {
            profile == PureGDesignProfile.GLASS_CRISTAL && !isDay -> Color(0x24FFFFFF)
            profile == PureGDesignProfile.GLASS_CRISTAL && isDay -> Color(0xB8FFFFFF)
            profile == PureGDesignProfile.NOTHING_DOT -> outline
            else -> outlineVariant
        }

    /** Cor canónica do anel externo de foco D-Pad (`2.5.dp`) de acordo com as tabelas do Stitch. */
    val focusRingColor: Color
        get() = when (profile) {
            PureGDesignProfile.MATERIAL_TONAL -> if (isDay) Color(0xFF003543) else Color(0xFFF9FDFF)
            PureGDesignProfile.GLASS_CRISTAL -> if (isDay) Color(0xFF0284C7) else Color(0xFF7DD3FC)
            PureGDesignProfile.NOTHING_DOT -> Color(0xFFD71921)
        }
}

fun resolveVisualScheme(
    profile: PureGDesignProfile,
    dayPeriod: DayPeriod,
): PureGVisualScheme {
    val isDay = dayPeriod == DayPeriod.DAY
    val (displayFont, headlineFont, bodyFont, labelFont) = when (profile) {
        PureGDesignProfile.MATERIAL_TONAL -> listOf(
            PureGFonts.MaterialDisplay,
            PureGFonts.MaterialDisplay,
            PureGFonts.MaterialBody,
            PureGFonts.MaterialBody,
        )

        PureGDesignProfile.GLASS_CRISTAL -> listOf(
            PureGFonts.GlassDisplay,
            PureGFonts.GlassDisplay,
            PureGFonts.GlassBody,
            PureGFonts.GlassBody,
        )

        PureGDesignProfile.NOTHING_DOT -> listOf(
            PureGFonts.NothingDot,
            PureGFonts.NothingBody,
            PureGFonts.NothingBody,
            PureGFonts.NothingMono,
        )
    }

    val themed = when (profile) {
        PureGDesignProfile.MATERIAL_TONAL -> if (!isDay) {
            // PureG Material (Tonal) — Noite (Ardósia Limpa)
            PureGVisualScheme(
                profile = profile,
                isDay = false,
                surface = Color(0xFF0F141B),
                surfaceDim = Color(0xFF0F141B),
                surfaceContainerLowest = Color(0xFF0B1016),
                surfaceContainerLow = Color(0xFF171C23),
                surfaceContainer = Color(0xFF1B2027),
                surfaceContainerHigh = Color(0xFF252A32),
                surfaceContainerHighest = Color(0xFF30353D),
                onSurface = Color(0xFFDEE2EC),
                onSurfaceVariant = Color(0xFFBFC8CC),
                primary = Color(0xFF87D1EB),
                onPrimary = Color(0xFF003543),
                primaryContainer = Color(0xFF00657C),
                onPrimaryContainer = Color(0xFFDCF5FF),
                secondary = Color(0xFFAFCBD6),
                onSecondary = Color(0xFF19343D),
                secondaryContainer = Color(0xFF334D56),
                onSecondaryContainer = Color(0xFFDCF5FF),
                tertiary = Color(0xFFFFD09A),
                onTertiary = Color(0xFF472A00),
                tertiaryContainer = Color(0xFFF4AF55),
                onTertiaryContainer = Color(0xFF6C4300),
                error = Color(0xFFFFB4AB),
                onError = Color(0xFF690005),
                errorContainer = Color(0xFF93000A),
                onErrorContainer = Color(0xFFFFDAD6),
                outline = Color(0xFF899296),
                outlineVariant = Color(0xFF3F484C),
                success = Color(0xFF22C55E),
                accent = Color(0xFF87D1EB),
                displayFont = displayFont,
                headlineFont = headlineFont,
                bodyFont = bodyFont,
                labelFont = labelFont,
                cardRadius = 16.dp,
                chipRadius = 12.dp,
                pillRadius = 999.dp,
                borderWidth = 1.dp,
                activeAccent = Color(0xFF87D1EB),
                onActiveAccent = Color(0xFF003543),
                backdropScrimAlpha = 0.48f,
                itemNormalBg = Color(0xFF1B2027),
                itemNormalBorder = Color.Transparent,
                itemNormalText = Color(0xFFBFC8CC),
                itemSelectedBg = Color(0xFF00657C),
                itemSelectedBorder = Color(0x8087D1EB),
                itemSelectedText = Color(0xFFDCF5FF),
                itemFocusedBg = Color(0xFF87D1EB),
                itemFocusedBorder = Color(0xFFF9FDFF),
                itemFocusedText = Color(0xFF003543),
                focusSubtext = Color(0xFF004E60),
                settingsSelectedBg = Color(0xFF004E60),
                settingsSelectedBorder = Color(0xFF87D1EB),
                settingsSelectedIcon = Color(0xFFDCF5FF),
                debugBadgeBg = Color(0xFFF59E0B),
                debugBadgeFg = Color(0xFF171C23),
                notificationBadgeBg = Color(0xFFDE3730),
                notificationBadgeFg = Color(0xFFFFFFFF),
            )
        } else {
            // PureG Material (Tonal) — Dia (Porcelana Suave)
            PureGVisualScheme(
                profile = profile,
                isDay = true,
                surface = Color(0xFFF8F9FF),
                surfaceDim = Color(0xFFEAEEF8),
                surfaceContainerLowest = Color(0xFFF8F9FF),
                surfaceContainerLow = Color(0xFFF0F4FE),
                surfaceContainer = Color(0xFFEAEEF8),
                surfaceContainerHigh = Color(0xFFE4E8F2),
                surfaceContainerHighest = Color(0xFFDEE2EC),
                onSurface = Color(0xFF171C23),
                onSurfaceVariant = Color(0xFF3F484C),
                primary = Color(0xFF004C5D),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFF00657C),
                onPrimaryContainer = Color(0xFFDCF5FF),
                secondary = Color(0xFF48626C),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFCBE7F3),
                onSecondaryContainer = Color(0xFF19343D),
                tertiary = Color(0xFF855300),
                onTertiary = Color(0xFFFFFFFF),
                tertiaryContainer = Color(0xFFF4AF55),
                onTertiaryContainer = Color(0xFF6C4300),
                error = Color(0xFFBA1A1A),
                onError = Color(0xFFFFFFFF),
                errorContainer = Color(0xFFFFDAD6),
                onErrorContainer = Color(0xFF93000A),
                outline = Color(0xFF687176),
                outlineVariant = Color(0xFFBFC8CC),
                success = Color(0xFF22C55E),
                accent = Color(0xFF004C5D),
                displayFont = displayFont,
                headlineFont = headlineFont,
                bodyFont = bodyFont,
                labelFont = labelFont,
                cardRadius = 16.dp,
                chipRadius = 12.dp,
                pillRadius = 999.dp,
                borderWidth = 1.dp,
                activeAccent = Color(0xFF004C5D),
                onActiveAccent = Color(0xFFFFFFFF),
                backdropScrimAlpha = 0.18f,
                itemNormalBg = Color(0xFFEAEEF8),
                itemNormalBorder = Color.Transparent,
                itemNormalText = Color(0xFF3F484C),
                itemSelectedBg = Color(0xFFB6EBFF),
                itemSelectedBorder = Color(0x80004C5D),
                itemSelectedText = Color(0xFF001F28),
                itemFocusedBg = Color(0xFF004C5D),
                itemFocusedBorder = Color(0xFF003543),
                itemFocusedText = Color(0xFFFFFFFF),
                focusSubtext = Color(0xFFDCF5FF),
                settingsSelectedBg = Color(0xFFB6EBFF),
                settingsSelectedBorder = Color(0xFF004C5D),
                settingsSelectedIcon = Color(0xFF001F28),
                debugBadgeBg = Color(0xFFF59E0B),
                debugBadgeFg = Color(0xFF171C23),
                notificationBadgeBg = Color(0xFFDE3730),
                notificationBadgeFg = Color(0xFFFFFFFF),
            )
        }

        PureGDesignProfile.GLASS_CRISTAL -> if (!isDay) {
            // PureG Glass (Cristal) — Noite (Apple tvOS vidro fumado leve)
            PureGVisualScheme(
                profile = profile,
                isDay = false,
                surface = Color(0xFF101418),
                surfaceDim = Color(0xFF101418),
                surfaceContainerLowest = Color(0xFF101418),
                surfaceContainerLow = Color(0xFF191C20),
                surfaceContainer = Color(0xFF1D2024),
                surfaceContainerHigh = Color(0xFF272A2E),
                surfaceContainerHighest = Color(0xFF31353B),
                onSurface = Color(0xFFF8FAFC),
                onSurfaceVariant = Color(0xFFC0C7D1),
                primary = Color(0xFF99CBFF),
                onPrimary = Color(0xFF003354),
                primaryContainer = Color(0xFF0E6BA8),
                onPrimaryContainer = Color(0xFFD5E8FF),
                secondary = Color(0xFFB0C9E6),
                onSecondary = Color(0xFF193249),
                secondaryContainer = Color(0xFF334B63),
                onSecondaryContainer = Color(0xFFD5E8FF),
                tertiary = Color(0xFF7DD3FC),
                onTertiary = Color(0xFF003354),
                tertiaryContainer = Color(0xFF0E6BA8),
                onTertiaryContainer = Color(0xFFD5E8FF),
                error = Color(0xFFFFB4AB),
                onError = Color(0xFF690005),
                errorContainer = Color(0xFF93000A),
                onErrorContainer = Color(0xFFFFDAD6),
                outline = Color(0xFF8A919B),
                outlineVariant = Color(0xFF404750),
                success = Color(0xFF22C55E),
                accent = Color(0xFF7DD3FC),
                displayFont = displayFont,
                headlineFont = headlineFont,
                bodyFont = bodyFont,
                labelFont = labelFont,
                cardRadius = 22.dp,
                chipRadius = 999.dp,
                pillRadius = 999.dp,
                borderWidth = 1.dp,
                activeAccent = Color(0xFF99CBFF),
                onActiveAccent = Color(0xFF003354),
                backdropScrimAlpha = 0.36f,
                itemNormalBg = Color(0x52182030),
                itemNormalBorder = Color.Transparent,
                itemNormalText = Color(0xFFC0C7D1),
                itemSelectedBg = Color(0xFF99CBFF),
                itemSelectedBorder = Color(0x997DD3FC),
                itemSelectedText = Color(0xFF003354),
                itemFocusedBg = Color(0xAD1E2C44),
                itemFocusedBorder = Color(0xFF7DD3FC),
                itemFocusedText = Color(0xFFF8FAFC),
                focusSubtext = Color(0xFFC0C7D1),
                settingsSelectedBg = Color(0xFF0E6BA8),
                settingsSelectedBorder = Color(0xFF7DD3FC),
                settingsSelectedIcon = Color(0xFFD5E8FF),
                glassTopSpecular = Color(0x3DFFFFFF),
                debugBadgeBg = Color(0xFFEAB308),
                debugBadgeFg = Color(0xFF1C1917),
                notificationBadgeBg = Color(0xFFDC2626),
                notificationBadgeFg = Color(0xFFFFFFFF),
            )
        } else {
            // PureG Glass (Cristal) — Dia (Apple tvOS vidro translúcido claro)
            PureGVisualScheme(
                profile = profile,
                isDay = true,
                surface = Color(0xFFF7F9FF),
                surfaceDim = Color(0xFFECEEF3),
                surfaceContainerLowest = Color(0xFFFFFFFF),
                surfaceContainerLow = Color(0xFFF2F3F9),
                surfaceContainer = Color(0xFFECEEF3),
                surfaceContainerHigh = Color(0xFFE6E8EE),
                surfaceContainerHighest = Color(0xFFDEE3EB),
                onSurface = Color(0xFF191C20),
                onSurfaceVariant = Color(0xFF404750),
                primary = Color(0xFF005284),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFF0E6BA8),
                onPrimaryContainer = Color(0xFFD5E8FF),
                secondary = Color(0xFF48617A),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFC6DFFD),
                onSecondaryContainer = Color(0xFF193249),
                tertiary = Color(0xFF0284C7),
                onTertiary = Color(0xFFFFFFFF),
                tertiaryContainer = Color(0xFFC6DFFD),
                onTertiaryContainer = Color(0xFF193249),
                error = Color(0xFFDC2626),
                onError = Color(0xFFFFFFFF),
                errorContainer = Color(0xFFFFDAD6),
                onErrorContainer = Color(0xFF93000A),
                outline = Color(0xFF717881),
                outlineVariant = Color(0xFFC0C7D1),
                success = Color(0xFF22C55E),
                accent = Color(0xFF0284C7),
                displayFont = displayFont,
                headlineFont = headlineFont,
                bodyFont = bodyFont,
                labelFont = labelFont,
                cardRadius = 22.dp,
                chipRadius = 999.dp,
                pillRadius = 999.dp,
                borderWidth = 1.dp,
                activeAccent = Color(0xFF0E6BA8),
                onActiveAccent = Color(0xFFFFFFFF),
                backdropScrimAlpha = 0.08f,
                itemNormalBg = Color(0x70FFFFFF),
                itemNormalBorder = Color.Transparent,
                itemNormalText = Color(0xFF404750),
                itemSelectedBg = Color(0xFF0E6BA8),
                itemSelectedBorder = Color(0x990284C7),
                itemSelectedText = Color(0xFFFFFFFF),
                itemFocusedBg = Color(0xE0FFFFFF),
                itemFocusedBorder = Color(0xFF0284C7),
                itemFocusedText = Color(0xFF191C20),
                focusSubtext = Color(0xFF404750),
                settingsSelectedBg = Color(0xFF0E6BA8),
                settingsSelectedBorder = Color(0xFF0284C7),
                settingsSelectedIcon = Color(0xFFFFFFFF),
                glassTopSpecular = Color(0xE6FFFFFF),
                debugBadgeBg = Color(0xFFEAB308),
                debugBadgeFg = Color(0xFF1C1917),
                notificationBadgeBg = Color(0xFFDC2626),
                notificationBadgeFg = Color(0xFFFFFFFF),
            )
        }

        PureGDesignProfile.NOTHING_DOT -> if (!isDay) {
            // PureG Nothing (Dot) — Noite (Industrial minimalista com vermelho cirúrgico #D71921)
            PureGVisualScheme(
                profile = profile,
                isDay = false,
                surface = Color(0xFF0B0B0D),
                surfaceDim = Color(0xFF0B0B0D),
                surfaceContainerLowest = Color(0xFF0B0B0D),
                surfaceContainerLow = Color(0xFF121215),
                surfaceContainer = Color(0xFF1A1A1F),
                surfaceContainerHigh = Color(0xFF24242B),
                surfaceContainerHighest = Color(0xFF2E2E36),
                onSurface = Color(0xFFF4F4F6),
                onSurfaceVariant = Color(0xFFA1A1AA),
                primary = Color(0xFFD71921),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFF24242B),
                onPrimaryContainer = Color(0xFFF4F4F6),
                secondary = Color(0xFFA1A1AA),
                onSecondary = Color(0xFF0B0B0D),
                secondaryContainer = Color(0xFF24242B),
                onSecondaryContainer = Color(0xFFF4F4F6),
                tertiary = Color(0xFFD71921),
                onTertiary = Color(0xFFFFFFFF),
                tertiaryContainer = Color(0xFF24242B),
                onTertiaryContainer = Color(0xFFF4F4F6),
                error = Color(0xFFD71921),
                onError = Color(0xFFFFFFFF),
                errorContainer = Color(0xFF3F0D10),
                onErrorContainer = Color(0xFFFFDAD6),
                outline = Color(0xFF2E2E36),
                outlineVariant = Color(0xFF2E2E36),
                success = Color(0xFF22C55E),
                accent = Color(0xFFD71921),
                displayFont = displayFont,
                headlineFont = headlineFont,
                bodyFont = bodyFont,
                labelFont = labelFont,
                cardRadius = 12.dp,
                chipRadius = 8.dp,
                pillRadius = 8.dp,
                borderWidth = 1.dp,
                activeAccent = Color(0xFFD71921),
                onActiveAccent = Color(0xFFFFFFFF),
                backdropScrimAlpha = 0.65f,
                itemNormalBg = Color(0xFF1A1A1F),
                itemNormalBorder = Color.Transparent,
                itemNormalText = Color(0xFFA1A1AA),
                itemSelectedBg = Color(0xFF24242B),
                itemSelectedBorder = Color(0xFFD71921),
                itemSelectedText = Color(0xFFF4F4F6),
                itemFocusedBg = Color(0xFFD71921),
                itemFocusedBorder = Color(0xFFF4F4F6),
                itemFocusedText = Color(0xFFFFFFFF),
                focusSubtext = Color(0xFFF4F4F6),
                settingsSelectedBg = Color(0xFF24242B),
                settingsSelectedBorder = Color(0xFFD71921),
                settingsSelectedIcon = Color(0xFFD71921),
                debugBadgeBg = Color(0xFFF59E0B),
                debugBadgeFg = Color(0xFF0A0A0C),
                notificationBadgeBg = Color(0xFFD71921),
                notificationBadgeFg = Color(0xFFFFFFFF),
            )
        } else {
            // PureG Nothing (Dot) — Dia (Industrial off-white #F2F2F4 + vermelho cirúrgico #D71921)
            PureGVisualScheme(
                profile = profile,
                isDay = true,
                surface = Color(0xFFF2F2F4),
                surfaceDim = Color(0xFFE4E4E8),
                surfaceContainerLowest = Color(0xFFFFFFFF),
                surfaceContainerLow = Color(0xFFFAFAFC),
                surfaceContainer = Color(0xFFFFFFFF),
                surfaceContainerHigh = Color(0xFFE4E4E8),
                surfaceContainerHighest = Color(0xFFD4D4DC),
                onSurface = Color(0xFF111114),
                onSurfaceVariant = Color(0xFF52525B),
                primary = Color(0xFFD71921),
                onPrimary = Color(0xFFFFFFFF),
                primaryContainer = Color(0xFFE4E4E8),
                onPrimaryContainer = Color(0xFF111114),
                secondary = Color(0xFF52525B),
                onSecondary = Color(0xFFFFFFFF),
                secondaryContainer = Color(0xFFE4E4E8),
                onSecondaryContainer = Color(0xFF111114),
                tertiary = Color(0xFFD71921),
                onTertiary = Color(0xFFFFFFFF),
                tertiaryContainer = Color(0xFFE4E4E8),
                onTertiaryContainer = Color(0xFF111114),
                error = Color(0xFFD71921),
                onError = Color(0xFFFFFFFF),
                errorContainer = Color(0xFFFFDAD6),
                onErrorContainer = Color(0xFF93000A),
                outline = Color(0xFFD4D4DC),
                outlineVariant = Color(0xFFD4D4DC),
                success = Color(0xFF22C55E),
                accent = Color(0xFFD71921),
                displayFont = displayFont,
                headlineFont = headlineFont,
                bodyFont = bodyFont,
                labelFont = labelFont,
                cardRadius = 12.dp,
                chipRadius = 8.dp,
                pillRadius = 8.dp,
                borderWidth = 1.dp,
                activeAccent = Color(0xFFD71921),
                onActiveAccent = Color(0xFFFFFFFF),
                backdropScrimAlpha = 0.35f,
                itemNormalBg = Color(0xFFFFFFFF),
                itemNormalBorder = Color.Transparent,
                itemNormalText = Color(0xFF52525B),
                itemSelectedBg = Color(0xFFE4E4E8),
                itemSelectedBorder = Color(0xFFD71921),
                itemSelectedText = Color(0xFF111114),
                itemFocusedBg = Color(0xFFD71921),
                itemFocusedBorder = Color(0xFF111114),
                itemFocusedText = Color(0xFFFFFFFF),
                focusSubtext = Color(0xFFF4F4F6),
                settingsSelectedBg = Color(0xFFE4E4E8),
                settingsSelectedBorder = Color(0xFFD71921),
                settingsSelectedIcon = Color(0xFFD71921),
                debugBadgeBg = Color(0xFFF59E0B),
                debugBadgeFg = Color(0xFF0A0A0C),
                notificationBadgeBg = Color(0xFFD71921),
                notificationBadgeFg = Color(0xFFFFFFFF),
            )
        }
    }

    return enrichSchemeRuntimeTokens(themed)
}

private fun enrichSchemeRuntimeTokens(scheme: PureGVisualScheme): PureGVisualScheme {
    val isDay = scheme.isDay
    val profile = scheme.profile
    val isGlass = profile.isGlass
    val isNothing = profile.isNothing

    val resolvedSuccess = Color(0xFF22C55E)
    val resolvedSuccessContainer = if (isDay) Color(0x2422C55E) else Color(0xFF052E16)
    val resolvedOnSuccessContainer = if (isDay) Color(0xFF052E16) else Color(0xFFC9F2DF)
    val resolvedWarning = if (isDay) Color(0xFFC2410C) else Color(0xFFF59E0B)
    val resolvedWarningContainer = if (isDay) Color(0x24C2410C) else Color(0xFF42221E)
    val resolvedError = scheme.error
    val resolvedErrorContainer = scheme.errorContainer
    val resolvedOnError = scheme.onError
    val resolvedOnErrorContainer = scheme.onErrorContainer
    val resolvedPrimaryFixed = if (isDay) scheme.onPrimaryContainer else Color(0xFFDCF5FF)
    val resolvedTertiaryFixed = if (isDay) scheme.onTertiaryContainer else Color(0xFFFFD8F0)

    val switchOnTrack = when (profile) {
        PureGDesignProfile.NOTHING_DOT -> Color(0xFFD71921)
        PureGDesignProfile.GLASS_CRISTAL -> if (isDay) Color(0xFF0E6BA8) else Color(0xFF99CBFF)
        PureGDesignProfile.MATERIAL_TONAL -> scheme.primary
    }
    val switchOnThumb = when (profile) {
        PureGDesignProfile.NOTHING_DOT -> Color.White
        PureGDesignProfile.GLASS_CRISTAL -> if (isDay) Color.White else Color(0xFF003354)
        PureGDesignProfile.MATERIAL_TONAL -> scheme.onPrimary
    }
    val switchFocusedOnTrack = switchOnTrack
    val switchFocusedOnThumb = switchOnThumb
    val switchOffTrack = when {
        isGlass && isDay -> Color(0x3D191C20)
        isGlass -> Color(0x2EFFFFFF)
        else -> scheme.surfaceContainerHighest
    }
    val switchOffThumb = when {
        isNothing -> scheme.onSurfaceVariant
        isDay -> Color(0xFF404750)
        else -> Color(0xFFC0C7D1)
    }
    val switchOffBorder = scheme.outline

    val wallpaperText = when {
        isGlass && isDay -> Color(0xFF191C20)
        isNothing && isDay -> scheme.onSurface
        isGlass -> Color(0xFFF8FAFC)
        else -> Color(0xFFFFFFFF)
    }
    val wallpaperTextMuted = when {
        isGlass && isDay -> Color(0xFF404750)
        isNothing && isDay -> scheme.onSurfaceVariant
        isGlass -> Color(0xFFC0C7D1)
        else -> Color(0xFFDEE2EC)
    }
    val wallpaperTextShadowColor = when {
        isGlass && isDay -> Color(0xD9FFFFFF)
        isNothing && isDay -> Color(0x73FFFFFF)
        isGlass -> Color(0x7A000000)
        profile.isMaterial -> Color(0xCC0F141B)
        else -> Color(0xCC0B0B0D)
    }
    val wallpaperTextShadow = when {
        isGlass && isDay -> Shadow(color = Color(0xD9FFFFFF), offset = Offset(0f, 1f), blurRadius = 10f)
        isNothing && isDay -> Shadow(color = Color(0xB8FFFFFF), offset = Offset(0f, 1f), blurRadius = 6f)
        isGlass -> Shadow(color = Color(0x7A000000), offset = Offset(0f, 2f), blurRadius = 12f)
        else -> Shadow(color = wallpaperTextShadowColor, offset = Offset(0f, 2f), blurRadius = 8f)
    }
    val focusedWallpaperText = when {
        isGlass && isDay -> Color(0xFF191C20)
        isNothing && isDay -> scheme.onSurface
        isGlass -> Color(0xFFF8FAFC)
        else -> Color(0xFFFFFFFF)
    }
    val sectionTitleBackdrop = if (isDay && (isGlass || isNothing)) {
        Color(0xCCFFFFFF)
    } else {
        Color.Transparent
    }
    val readabilityScrim = when {
        isGlass -> Color(0xFF101418)
        isDay -> scheme.surface
        else -> scheme.surface
    }
    val scrim = when {
        isGlass && isDay -> Color(0x140F172A)
        isGlass -> Color(0x5C000000)
        isNothing && isDay -> Color(0x59111114)
        isNothing -> Color(0xA6000000)
        isDay -> Color(0x520F141B)
        else -> Color(0xCC0F141B)
    }
    val hudScrimTop = when {
        isGlass -> Color.Transparent
        isNothing && isDay -> Color(0xE6F2F2F4)
        isNothing -> Color(0xD90B0B0D)
        isDay -> Color(0xD9F8F9FF)
        else -> Color(0xD90F141B)
    }
    val hudSurface = when {
        isGlass -> scheme.cardSurface
        isNothing -> scheme.surfaceContainerLow
        isDay -> Color(0xD9F0F4FE)
        else -> Color(0xD9171C23)
    }
    val hudSurfaceFocused = when {
        isGlass -> scheme.itemFocusedBg
        isNothing -> scheme.itemFocusedBg
        isDay -> Color(0xFF004C5D)
        else -> Color(0xFF87D1EB)
    }
    val topBarFloatingBg = when {
        isGlass && isDay -> Color(0xB3FFFFFF)
        isGlass -> Color(0x75121826)
        isNothing && isDay -> Color(0xF2FAFAFC)
        isNothing -> Color(0xF2121215)
        isDay -> Color(0xD9F0F4FE)
        else -> Color(0xD9171C23)
    }
    val iconBadgeContainer = when {
        isNothing -> scheme.surfaceContainerHigh
        else -> scheme.primaryContainer
    }
    val iconBadgeTint = when {
        isNothing -> scheme.onSurface
        else -> scheme.onPrimaryContainer
    }

    val accentColors = when (profile) {
        PureGDesignProfile.NOTHING_DOT -> listOf(Color(0xFFD71921), Color(0xFFD71921))
        PureGDesignProfile.GLASS_CRISTAL -> if (isDay) {
            listOf(Color(0xFF005284), Color(0xFF0284C7))
        } else {
            listOf(Color(0xFF99CBFF), Color(0xFF7DD3FC))
        }
        PureGDesignProfile.MATERIAL_TONAL -> if (isDay) {
            listOf(Color(0xFF004C5D), Color(0xFF00657C))
        } else {
            listOf(Color(0xFF87D1EB), Color(0xFF00657C))
        }
    }
    val accentBarBrush = Brush.horizontalGradient(accentColors)
    val switchOnTrackBrush = SolidColor(switchOnTrack)
    val focusChipBackgroundBrush = SolidColor(scheme.itemFocusedBg)

    return scheme.copy(
        error = resolvedError,
        onError = resolvedOnError,
        errorContainer = resolvedErrorContainer,
        onErrorContainer = resolvedOnErrorContainer,
        success = resolvedSuccess,
        successContainer = resolvedSuccessContainer,
        onSuccessContainer = resolvedOnSuccessContainer,
        warning = resolvedWarning,
        warningContainer = resolvedWarningContainer,
        primaryFixed = resolvedPrimaryFixed,
        tertiaryFixed = resolvedTertiaryFixed,
        dividerSubtle = scheme.onSurface.copy(alpha = 0.12f),
        scrim = scrim,
        surfacePanelScrim = scheme.sheetSurface.copy(alpha = if (isGlass) 0.90f else 0.95f),
        switchOnTrack = switchOnTrack,
        switchOnThumb = switchOnThumb,
        switchOnBorder = switchOnTrack,
        switchOffTrack = switchOffTrack,
        switchOffThumb = switchOffThumb,
        switchOffBorder = switchOffBorder,
        switchFocusedOnTrack = switchFocusedOnTrack,
        switchFocusedOnThumb = switchFocusedOnThumb,
        iconBadgeContainer = iconBadgeContainer,
        iconBadgeBorder = Color.Transparent,
        iconBadgeTint = iconBadgeTint,
        topBarFloatingBackground = topBarFloatingBg,
        hudSurface = hudSurface,
        hudSurfaceFocused = hudSurfaceFocused,
        hudBorder = if (isGlass) scheme.sheetBorder else if (isDay) Color(0x24171C23) else Color(0x26FFFFFF),
        hudScrimTop = hudScrimTop,
        wallpaperText = wallpaperText,
        wallpaperTextMuted = wallpaperTextMuted,
        wallpaperTextShadowColor = wallpaperTextShadowColor,
        wallpaperTextShadow = wallpaperTextShadow,
        focusedWallpaperText = focusedWallpaperText,
        sectionTitleBackdrop = sectionTitleBackdrop,
        readabilityScrim = readabilityScrim,
        secondaryScreenScrimAlpha = if (isGlass && isDay) 0.28f else if (isDay) 0.22f else 0.36f,
        radialGlow = scheme.primary.copy(alpha = 0.24f),
        shelfContainer = if (isGlass) scheme.sheetSurface else Color.Transparent,
        shelfSpecularBorder = if (isGlass) scheme.sheetBorder else Color.Transparent,
        accentBarBrush = accentBarBrush,
        switchOnTrackBrush = switchOnTrackBrush,
        focusChipBackgroundBrush = focusChipBackgroundBrush,
    )
}

val LocalPureGVisualScheme = compositionLocalOf {
    resolveVisualScheme(
        profile = PureGDesignProfile.MATERIAL_TONAL,
        dayPeriod = DayPeriod.NIGHT,
    )
}

/**
 * Fundo técnico em grelha de pontos (para o tema Nothing Dot) sem alocações por frame (`drawWithCache`).
 * Alinhado à especificação Stitch (`8dp` de espaçamento, `6%` opacidade).
 */
fun Modifier.nothingDotMatrixBackground(
    scheme: PureGVisualScheme,
    spacingDp: Dp = 8.dp,
): Modifier = nothingDotMatrixBackground(
    enabled = scheme.profile == PureGDesignProfile.NOTHING_DOT,
    dotColor = scheme.onSurface.copy(alpha = 0.06f),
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
