package io.pureg.launcher.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow

/**
 * Tokens semânticos unificados (`PureGTokens`) baseados na identidade oficial
 * **PureG Dev** (`pureg-brand`), adaptados reativamente ao tema escolhido pelo utilizador:
 * - [MenuThemeMode.GOOGLE_TV]: TV Material (Google TV)
 * - [MenuThemeMode.LIQUID_GLASS]: Liquid Glass / tvOS
 * - [MenuThemeMode.NOTHING_OS]: Nothing OS
 */
object PureGTokens {
    /** Tema ativo atualizado reativamente por [PureGTheme]. */
    var activeTheme by mutableStateOf(MenuThemeMode.GOOGLE_TV)

    // Paleta oficial da marca PG (pureg-brand)
    val BrandBlue = Color(0xFF3359D4)
    val BrandPurple = Color(0xFF4F118C)
    val BrandPink = Color(0xFFF420A6)
    val BrandCoral = Color(0xFFFA6E5F)
    val BrandCyan = Color(0xFF3BB8CC)

    val BrandGradient = Brush.linearGradient(
        colors = listOf(BrandBlue, BrandPurple, BrandPink, BrandCoral, BrandCyan),
    )
    val ActionGradient = Brush.horizontalGradient(
        colors = listOf(BrandBlue, BrandPurple, BrandPink),
    )
    val WarmGradient = Brush.horizontalGradient(
        colors = listOf(BrandPurple, BrandPink, BrandCoral),
    )

    /** Brush de destaque de foco adaptado ao tema escolhido. */
    val FocusBorderBrush: Brush
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Brush.linearGradient(
                colors = listOf(Color(0xFFFFFFFF), Color(0xFFEDF2FF)),
            )
            MenuThemeMode.LIQUID_GLASS -> Brush.linearGradient(
                colors = listOf(Color(0xFFFFFFFF), BrandCyan, Color(0xFFEDF2FF)),
            )
            MenuThemeMode.NOTHING_OS -> Brush.linearGradient(
                colors = listOf(Color(0xFFFFFFFF), Color(0xFFFFFFFF)),
            )
        }

    /** Brush de estado selecionado adaptado ao tema escolhido. */
    val SelectedBorderBrush: Brush
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Brush.linearGradient(
                colors = listOf(Color(0xFFEDF2FF), BrandCyan),
            )
            MenuThemeMode.LIQUID_GLASS -> Brush.linearGradient(
                colors = listOf(BrandCyan, Color(0xFFFFFFFF)),
            )
            MenuThemeMode.NOTHING_OS -> Brush.linearGradient(
                colors = listOf(BrandPink, BrandPink),
            )
        }

    /** Faixa de destaque decorativa adaptada ao tema escolhido. */
    val AccentBarBrush: Brush
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Brush.horizontalGradient(listOf(BrandBlue, BrandCyan))
            MenuThemeMode.LIQUID_GLASS -> BrandGradient
            MenuThemeMode.NOTHING_OS -> Brush.horizontalGradient(listOf(BrandPink, BrandPink))
        }

    /** Pista ativa dos interruptores adaptada ao tema escolhido. */
    val SwitchOnTrackBrush: Brush
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Brush.horizontalGradient(listOf(BrandBlue, BrandBlue))
            MenuThemeMode.LIQUID_GLASS -> Brush.horizontalGradient(listOf(BrandCyan, BrandBlue))
            MenuThemeMode.NOTHING_OS -> Brush.horizontalGradient(listOf(BrandPink, BrandPink))
        }

    /** Contentor de ícones de destaque adaptado ao tema escolhido. */
    val IconBadgeContainer: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF1D2C4D)
            MenuThemeMode.LIQUID_GLASS -> Color(0x801D3557)
            MenuThemeMode.NOTHING_OS -> Color(0xFF141820)
        }

    val IconBadgeBorder: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0x47EDF2FF)
            MenuThemeMode.LIQUID_GLASS -> Color(0x733BB8CC)
            MenuThemeMode.NOTHING_OS -> Color(0x66FFFFFF)
        }

    val IconBadgeTint: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFFEDF2FF)
            MenuThemeMode.LIQUID_GLASS -> Color(0xFFFFFFFF)
            MenuThemeMode.NOTHING_OS -> BrandPink
        }

    val QrDarkColor = Color(0xFF090C11)

    // Fundos e superfícies por tema
    val Background: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF07090D)
            MenuThemeMode.LIQUID_GLASS -> Color(0xFF060A12)
            MenuThemeMode.NOTHING_OS -> Color(0xFF040507)
        }

    val SurfacePanel: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF0F141E)
            MenuThemeMode.LIQUID_GLASS -> Color(0xCC0D1524)
            MenuThemeMode.NOTHING_OS -> Color(0xFF090B0F)
        }

    val SurfacePanelScrim: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xF20F141E)
            MenuThemeMode.LIQUID_GLASS -> Color(0xB80B1220)
            MenuThemeMode.NOTHING_OS -> Color(0xF5090B0F)
        }

    val SurfaceCard: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF141C2B)
            MenuThemeMode.LIQUID_GLASS -> Color(0x88152034)
            MenuThemeMode.NOTHING_OS -> Color(0xFF0D1016)
        }

    val SurfaceCardFocused: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF1E2A40)
            MenuThemeMode.LIQUID_GLASS -> Color(0xBD21324E)
            MenuThemeMode.NOTHING_OS -> Color(0xFF161B24)
        }

    val SurfaceElevated: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF192235)
            MenuThemeMode.LIQUID_GLASS -> Color(0x9C1A273D)
            MenuThemeMode.NOTHING_OS -> Color(0xFF11141B)
        }

    val SurfaceSelected: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF21304C)
            MenuThemeMode.LIQUID_GLASS -> Color(0xB3223857)
            MenuThemeMode.NOTHING_OS -> Color(0xFF1A1F2A)
        }

    val FocusSurface: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFFEDF2FF)
            MenuThemeMode.LIQUID_GLASS -> Color(0xF0EDF2FF)
            MenuThemeMode.NOTHING_OS -> Color(0xFFFFFFFF)
        }

    val FocusContent: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF090C11)
            MenuThemeMode.LIQUID_GLASS -> Color(0xFF090C11)
            MenuThemeMode.NOTHING_OS -> Color(0xFF05070A)
        }

    val BorderSoft: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0x1FFFFFFF)
            MenuThemeMode.LIQUID_GLASS -> Color(0x30FFFFFF)
            MenuThemeMode.NOTHING_OS -> Color(0x38FFFFFF)
        }

    val BorderStrong: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0x38FFFFFF)
            MenuThemeMode.LIQUID_GLASS -> Color(0x5CEBF4FF)
            MenuThemeMode.NOTHING_OS -> Color(0x70FFFFFF)
        }

    val BorderSubtle: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0x33FFFFFF)
            MenuThemeMode.LIQUID_GLASS -> Color(0x47E2EEFF)
            MenuThemeMode.NOTHING_OS -> Color(0x52FFFFFF)
        }

    val BorderSelected: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFFEDF2FF)
            MenuThemeMode.LIQUID_GLASS -> BrandCyan
            MenuThemeMode.NOTHING_OS -> BrandPink
        }

    val BorderFocused: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFFEDF2FF)
            MenuThemeMode.LIQUID_GLASS -> Color(0xFFFFFFFF)
            MenuThemeMode.NOTHING_OS -> Color(0xFFFFFFFF)
        }

    // Tipografia oficial PureG Dev
    val OnSurface: Color
        get() = Color(0xFFFFFFFF)

    val TextIce: Color
        get() = Color(0xFFEDF2FF)

    val OnSurfaceSecondary: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFFC5CEE0)
            MenuThemeMode.LIQUID_GLASS -> Color(0xFFD6E2F5)
            MenuThemeMode.NOTHING_OS -> Color(0xFFB6BCC8)
        }

    val TextSecondaryMuted: Color
        get() = Color(0xFFA8AAAF)

    val Primary: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFFEDF2FF)
            MenuThemeMode.LIQUID_GLASS -> BrandCyan
            MenuThemeMode.NOTHING_OS -> BrandPink
        }

    val PrimaryContainer: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF1D2C4D)
            MenuThemeMode.LIQUID_GLASS -> Color(0xA6193654)
            MenuThemeMode.NOTHING_OS -> Color(0xFF2B0E22)
        }

    val PrimaryFixed = Color(0xFFEDF2FF)

    val Success = Color(0xFF4ADE80)
    val SuccessContainer = Color(0xFF123C2C)
    val SuccessFixed = Color(0xFFC9F2DF)

    val Warning = BrandCoral
    val WarningContainer = Color(0xFF42221E)

    val Tertiary: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> BrandCyan
            MenuThemeMode.LIQUID_GLASS -> BrandPink
            MenuThemeMode.NOTHING_OS -> BrandPink
        }

    val TertiaryContainer: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF17314A)
            MenuThemeMode.LIQUID_GLASS -> Color(0xA63A134F)
            MenuThemeMode.NOTHING_OS -> Color(0xFF2B0E22)
        }

    val TertiaryFixed = Color(0xFFFFD8F0)

    val Error = Color(0xFFFF8A94)
    val ErrorContainer = Color(0xFF4C161D)
    val OnError = Color(0xFF3A070B)
    val OnErrorContainer = Color(0xFFFFDAD6)

    // Interruptores (Switch)
    val SwitchOnTrack: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> BrandBlue
            MenuThemeMode.LIQUID_GLASS -> BrandCyan
            MenuThemeMode.NOTHING_OS -> BrandPink
        }
    val SwitchOnThumb = Color(0xFFFFFFFF)
    val SwitchOnBorder: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFFEDF2FF)
            MenuThemeMode.LIQUID_GLASS -> Color(0xFFFFFFFF)
            MenuThemeMode.NOTHING_OS -> Color(0xFFFFFFFF)
        }
    val SwitchOffTrack: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF2C364D)
            MenuThemeMode.LIQUID_GLASS -> Color(0x9925344E)
            MenuThemeMode.NOTHING_OS -> Color(0xFF1A1E28)
        }
    val SwitchOffThumb = Color(0xFFD5DCEB)
    val SwitchOffBorder = Color(0x66FFFFFF)

    // HUD desenhado diretamente sobre o wallpaper
    val HudSurface: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xC2090C11)
            MenuThemeMode.LIQUID_GLASS -> Color(0x6B0F1A2C)
            MenuThemeMode.NOTHING_OS -> Color(0xE606080B)
        }

    val HudSurfaceFocused: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xEB141C2B)
            MenuThemeMode.LIQUID_GLASS -> Color(0xA81D2F4C)
            MenuThemeMode.NOTHING_OS -> Color(0xFF141820)
        }

    val HudBorder: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0x38EDF2FF)
            MenuThemeMode.LIQUID_GLASS -> Color(0x66FFFFFF)
            MenuThemeMode.NOTHING_OS -> Color(0x66FFFFFF)
        }

    val HudScrimTop = Color(0xB8090C11)

    // Legibilidade direta sobre fotografia/céu do wallpaper dinâmico
    val WallpaperText = Color(0xFFEDF2FF)
    val WallpaperTextMuted = Color(0xFFDDE5F5)
    val WallpaperTextShadow = Color(0xE6080B14)
    val TextShadow = Shadow(
        color = WallpaperTextShadow,
        offset = Offset(0f, 2f),
        blurRadius = 6f,
    )

    val Scrim: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xCC090C11)
            MenuThemeMode.LIQUID_GLASS -> Color(0x99060B14)
            MenuThemeMode.NOTHING_OS -> Color(0xE0040507)
        }
}

/**
 * Paleta derivada reativamente de [PureGTokens].
 */
object PureGColors {
    val Background get() = PureGTokens.Background

    val SurfaceLow get() = PureGTokens.SurfacePanel
    val Surface get() = SurfaceLow
    val SurfaceContainer get() = PureGTokens.SurfaceCard
    val SurfaceHigh get() = PureGTokens.SurfaceCardFocused
    val SurfaceElevated get() = PureGTokens.SurfaceElevated
    val SurfaceFocused get() = PureGTokens.FocusSurface
    val SurfaceSelected get() = PureGTokens.SurfaceSelected

    val OnBackground get() = PureGTokens.OnSurface
    val OnSurface get() = PureGTokens.OnSurface
    val OnSurfaceMuted get() = PureGTokens.OnSurfaceSecondary
    val OnPrimary get() = PureGTokens.FocusContent

    val Primary get() = PureGTokens.Primary
    val PrimaryContainer get() = PureGTokens.PrimaryContainer
    val PrimaryFixed get() = PureGTokens.PrimaryFixed
    val Secondary get() = PureGTokens.Success
    val SecondaryContainer get() = PureGTokens.SuccessContainer
    val SecondaryFixed get() = PureGTokens.SuccessFixed
    val Warning get() = PureGTokens.Warning
    val WarningContainer get() = PureGTokens.WarningContainer
    val Tertiary get() = PureGTokens.Tertiary
    val TertiaryContainer get() = PureGTokens.TertiaryContainer
    val TertiaryFixed get() = PureGTokens.TertiaryFixed
    val StatusPositive get() = PureGTokens.Success

    val Error get() = PureGTokens.Error
    val ErrorContainer get() = PureGTokens.ErrorContainer
    val OnError get() = PureGTokens.OnError
    val OnErrorContainer get() = PureGTokens.OnErrorContainer

    val SurfaceContainerLowest: Color
        get() = when (PureGTokens.activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF06090D)
            MenuThemeMode.LIQUID_GLASS -> Color(0x9908101C)
            MenuThemeMode.NOTHING_OS -> Color(0xFF030406)
        }
    val SurfaceContainerLow get() = PureGTokens.SurfacePanel
    val SurfaceContainerHighest get() = PureGTokens.SurfaceElevated

    val Outline get() = PureGTokens.BorderSubtle
    val OutlineVariant get() = PureGTokens.BorderSoft
    val InverseSurface get() = PureGTokens.FocusSurface
    val InverseOnSurface get() = PureGTokens.FocusContent
    val InversePrimary get() = PureGTokens.PrimaryContainer

    val BorderSubtle get() = PureGTokens.BorderSubtle
    val BorderSelected get() = PureGTokens.BorderSelected
    val BorderFocused get() = PureGTokens.BorderFocused
    val Scrim get() = PureGTokens.Scrim

    val TopBarFloatingBackground: Color
        get() = when (PureGTokens.activeTheme) {
            MenuThemeMode.GOOGLE_TV -> PureGTokens.SurfacePanel.copy(alpha = 0.92f)
            MenuThemeMode.LIQUID_GLASS -> Color(0x730E182B)
            MenuThemeMode.NOTHING_OS -> Color(0xF2090B0F)
        }
    val TopBarTabNormalText get() = PureGTokens.OnSurfaceSecondary
    val TopBarTabSelectedBackground get() = PureGTokens.SurfaceSelected
    val TopBarTabSelectedText get() = PureGTokens.OnSurface
    val TopBarTabFocusedBackground get() = PureGTokens.FocusSurface
    val TopBarTabFocusedText get() = PureGTokens.FocusContent
    val RadialGlow: Color
        get() = when (PureGTokens.activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF101520)
            MenuThemeMode.LIQUID_GLASS -> Color(0xFF112036)
            MenuThemeMode.NOTHING_OS -> Color(0xFF090B0F)
        }
}
