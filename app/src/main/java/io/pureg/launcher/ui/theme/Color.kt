package io.pureg.launcher.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod

/** Paleta Liquid Glass ativa (variante + Dia/Noite real); resolução sem alocação. */
private fun activeLiquidGlassPalette(): LiquidGlassPalette =
    resolveLiquidGlassPalette(PureGTokens.activeGlassVariant, PureGTokens.activeGlassDayPeriod)

/**
 * Tokens semânticos unificados (`PureGTokens`) baseados na identidade oficial
 * **PureG Dev** (`pureg-brand`), adaptados reativamente ao tema escolhido pelo utilizador:
 * - [MenuThemeMode.GOOGLE_TV]: TV Material (Google TV)
 * - [MenuThemeMode.LIQUID_GLASS]: Liquid Glass / tvOS — cores vindas de
 *   [LiquidGlassPalette], sensíveis à variante de vidro e ao Dia/Noite real
 * - [MenuThemeMode.NOTHING_OS]: Nothing OS
 */
object PureGTokens {
    /** Tema ativo atualizado reativamente por [PureGTheme]. */
    var activeTheme by mutableStateOf(MenuThemeMode.GOOGLE_TV)

    /** Variante de vidro ativa do tema Liquid Glass, sincronizada por [PureGTheme]. */
    var activeGlassVariant by mutableStateOf(LiquidGlassVariant.MONOCHROME_ADAPTIVE)

    /** Período solar ativo (Dia/Noite real do wallpaper dinâmico), sincronizado por [PureGTheme]. */
    var activeGlassDayPeriod by mutableStateOf(DayPeriod.DAY)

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
                colors = listOf(Color(0xFFFFFFFF), Color(0xFFD9DCE2)),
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
                colors = listOf(activeLiquidGlassPalette().borderSelected, activeLiquidGlassPalette().borderSelected),
            )
            MenuThemeMode.NOTHING_OS -> Brush.linearGradient(
                colors = listOf(BrandPink, BrandPink),
            )
        }

    /** Faixa de destaque decorativa adaptada ao tema escolhido. */
    val AccentBarBrush: Brush
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Brush.horizontalGradient(listOf(BrandBlue, BrandCyan))
            MenuThemeMode.LIQUID_GLASS -> Brush.horizontalGradient(
                activeLiquidGlassPalette().accentSequence.take(2),
            )
            MenuThemeMode.NOTHING_OS -> Brush.horizontalGradient(listOf(BrandPink, BrandPink))
        }

    /** Pista ativa dos interruptores adaptada ao tema escolhido. */
    val SwitchOnTrackBrush: Brush
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Brush.horizontalGradient(listOf(BrandBlue, BrandBlue))
            MenuThemeMode.LIQUID_GLASS -> Brush.horizontalGradient(
                listOf(activeLiquidGlassPalette().switchOnTrack, activeLiquidGlassPalette().switchOnTrack),
            )
            MenuThemeMode.NOTHING_OS -> Brush.horizontalGradient(listOf(BrandPink, BrandPink))
        }

    /** Contentor de ícones de destaque adaptado ao tema escolhido. */
    val IconBadgeContainer: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF1D2C4D)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().iconBadgeContainer
            MenuThemeMode.NOTHING_OS -> Color(0xFF141820)
        }

    val IconBadgeBorder: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0x47EDF2FF)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().iconBadgeBorder
            MenuThemeMode.NOTHING_OS -> Color(0x66FFFFFF)
        }

    val IconBadgeTint: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFFEDF2FF)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().iconBadgeTint
            MenuThemeMode.NOTHING_OS -> BrandPink
        }

    val QrDarkColor = Color(0xFF090C11)

    // Fundos e superfícies por tema
    val Background: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF07090D)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().background
            MenuThemeMode.NOTHING_OS -> Color(0xFF040507)
        }

    val SurfacePanel: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF0F141E)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().panelGlass
            MenuThemeMode.NOTHING_OS -> Color(0xFF090B0F)
        }

    val SurfacePanelScrim: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xF20F141E)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().panelScrim
            MenuThemeMode.NOTHING_OS -> Color(0xF5090B0F)
        }

    val SurfaceCard: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF141C2B)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().cardGlass
            MenuThemeMode.NOTHING_OS -> Color(0xFF0D1016)
        }

    val SurfaceCardFocused: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF1E2A40)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().cardFocusedGlass
            MenuThemeMode.NOTHING_OS -> Color(0xFF161B24)
        }

    val SurfaceElevated: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF192235)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().elevatedGlass
            MenuThemeMode.NOTHING_OS -> Color(0xFF11141B)
        }

    val SurfaceSelected: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF21304C)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().surfaceSelected
            MenuThemeMode.NOTHING_OS -> Color(0xFF1A1F2A)
        }

    /** Cápsula de foco sólida (item focado) adaptada ao tema e ao Dia/Noite. */
    val FocusSurface: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFFEDF2FF)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().focusPill
            MenuThemeMode.NOTHING_OS -> Color(0xFFFFFFFF)
        }

    val FocusContent: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF090C11)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().onFocusPill
            MenuThemeMode.NOTHING_OS -> Color(0xFF05070A)
        }

    val BorderSoft: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0x1FFFFFFF)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().borderSoft
            MenuThemeMode.NOTHING_OS -> Color(0x38FFFFFF)
        }

    val BorderStrong: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0x38FFFFFF)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().borderStrong
            MenuThemeMode.NOTHING_OS -> Color(0x70FFFFFF)
        }

    val BorderSubtle: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0x33FFFFFF)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().borderSubtle
            MenuThemeMode.NOTHING_OS -> Color(0x52FFFFFF)
        }

    val BorderSelected: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFFEDF2FF)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().borderSelected
            MenuThemeMode.NOTHING_OS -> BrandPink
        }

    val BorderFocused: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFFEDF2FF)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().borderFocused
            MenuThemeMode.NOTHING_OS -> Color(0xFFFFFFFF)
        }

    /** Contentor de vidro fumado da prateleira de apps (invisível fora do Liquid Glass). */
    val ShelfContainer: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color.Transparent
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().shelfContainer
            MenuThemeMode.NOTHING_OS -> Color.Transparent
        }

    /** Borda especular fina da prateleira de apps (invisível fora do Liquid Glass). */
    val ShelfSpecularBorder: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color.Transparent
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().shelfSpecularBorder
            MenuThemeMode.NOTHING_OS -> Color.Transparent
        }

    // Tipografia oficial PureG Dev
    val OnSurface: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFFFFFFFF)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().onGlass
            MenuThemeMode.NOTHING_OS -> Color(0xFFFFFFFF)
        }

    val TextIce: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFFEDF2FF)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().onGlass
            MenuThemeMode.NOTHING_OS -> Color(0xFFEDF2FF)
        }

    val OnSurfaceSecondary: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFFC5CEE0)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().onGlassSecondary
            MenuThemeMode.NOTHING_OS -> Color(0xFFB6BCC8)
        }

    val TextSecondaryMuted: Color
        get() = Color(0xFFA8AAAF)

    val Primary: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFFEDF2FF)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().primary
            MenuThemeMode.NOTHING_OS -> BrandPink
        }

    val PrimaryContainer: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF1D2C4D)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().primaryContainer
            MenuThemeMode.NOTHING_OS -> Color(0xFF2B0E22)
        }

    /**
     * Conteúdo de alto destaque sobre [PrimaryContainer]. No MONOCHROME_ADAPTIVE segue a
     * paleta (antracite de dia / branco de noite) em vez do branco-azulado fixo.
     */
    val PrimaryFixed: Color
        get() = if (isMonochromeAdaptiveActive()) {
            activeLiquidGlassPalette().onGlass
        } else {
            Color(0xFFEDF2FF)
        }

    /**
     * Cor "positiva/ativa" (escudo ativo, estrelas de favoritos, badge "Ativo", ícones de
     * estado). No acabamento monocromático "Branco & Preto" (MONOCHROME_ADAPTIVE) passa para
     * a paleta de alto contraste (antracite de dia / branco de noite); nos restantes temas
     * mantém o verde original.
     */
    val Success: Color
        get() = if (isMonochromeAdaptiveActive()) {
            activeLiquidGlassPalette().onGlass
        } else {
            Color(0xFF4ADE80)
        }
    val SuccessContainer: Color
        get() = if (isMonochromeAdaptiveActive()) {
            activeLiquidGlassPalette().primaryContainer
        } else {
            Color(0xFF123C2C)
        }
    /** Conteúdo sobre [SuccessContainer]: monocromático no acabamento "Branco & Preto". */
    val SuccessFixed: Color
        get() = if (isMonochromeAdaptiveActive()) {
            activeLiquidGlassPalette().onGlass
        } else {
            Color(0xFFC9F2DF)
        }

    val Warning: Color
        get() = if (isMonochromeAdaptiveActive()) {
            activeLiquidGlassPalette().onGlass
        } else {
            BrandCoral
        }
    val WarningContainer: Color
        get() = if (isMonochromeAdaptiveActive()) {
            activeLiquidGlassPalette().primaryContainer
        } else {
            Color(0xFF42221E)
        }

    val Tertiary: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> BrandCyan
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().tertiary
            MenuThemeMode.NOTHING_OS -> BrandPink
        }

    val TertiaryContainer: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF17314A)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().tertiaryContainer
            MenuThemeMode.NOTHING_OS -> Color(0xFF2B0E22)
        }

    val TertiaryFixed: Color
        get() = if (isMonochromeAdaptiveActive()) {
            activeLiquidGlassPalette().onGlass
        } else {
            Color(0xFFFFD8F0)
        }

    val Error = Color(0xFFFF8A94)
    val ErrorContainer = Color(0xFF4C161D)
    val OnError = Color(0xFF3A070B)
    val OnErrorContainer = Color(0xFFFFDAD6)

    // Interruptores (Switch)
    val SwitchOnTrack: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> BrandBlue
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().switchOnTrack
            MenuThemeMode.NOTHING_OS -> BrandPink
        }
    val SwitchOnThumb: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFFFFFFFF)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().switchOnThumb
            MenuThemeMode.NOTHING_OS -> Color(0xFFFFFFFF)
        }
    val SwitchOnBorder: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFFEDF2FF)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().switchOnTrack
            MenuThemeMode.NOTHING_OS -> Color(0xFFFFFFFF)
        }
    val SwitchOffTrack: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFF2C364D)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().switchOffTrack
            MenuThemeMode.NOTHING_OS -> Color(0xFF1A1E28)
        }
    val SwitchOffThumb = Color(0xFFD5DCEB)
    val SwitchOffBorder = Color(0x66FFFFFF)

    // HUD desenhado diretamente sobre o wallpaper
    val HudSurface: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xC2090C11)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().hudSurface
            MenuThemeMode.NOTHING_OS -> Color(0xE606080B)
        }

    val HudSurfaceFocused: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xEB141C2B)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().hudSurfaceFocused
            MenuThemeMode.NOTHING_OS -> Color(0xFF141820)
        }

    val HudBorder: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0x38EDF2FF)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().hudBorder
            MenuThemeMode.NOTHING_OS -> Color(0x66FFFFFF)
        }

    val HudScrimTop: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xB8090C11)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().hudScrimTop
            MenuThemeMode.NOTHING_OS -> Color(0xB8090C11)
        }

    // Legibilidade direta sobre fotografia/céu do wallpaper dinâmico
    val WallpaperText: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFFEDF2FF)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().onWallpaper
            MenuThemeMode.NOTHING_OS -> Color(0xFFEDF2FF)
        }
    val WallpaperTextMuted: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xFFDDE5F5)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().onWallpaperMuted
            MenuThemeMode.NOTHING_OS -> Color(0xFFDDE5F5)
        }
    val WallpaperTextShadow: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xE6080B14)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().wallpaperTextShadow
            MenuThemeMode.NOTHING_OS -> Color(0xE6080B14)
        }
    /**
     * Sombra do texto desenhado sobre o wallpaper. No MONOCHROME_ADAPTIVE de Dia o texto
     * antracite ganha um halo branco suave (subtítulo/títulos de secção sobre zonas
     * escuras da paisagem); nos restantes casos mantém a sombra dura original.
     */
    val TextShadow: Shadow
        get() = if (isMonochromeAdaptiveActive() && activeGlassDayPeriod == DayPeriod.DAY) {
            Shadow(color = Color(0x9AFFFFFF), offset = Offset(0f, 1f), blurRadius = 6f)
        } else {
            Shadow(color = WallpaperTextShadow, offset = Offset(0f, 2f), blurRadius = 0f)
        }

    /**
     * Cor do rótulo de uma app/pasta quando o cartão está focado. No MONOCHROME_ADAPTIVE de
     * Dia o rótulo vive sobre a prateleira de vidro claro: usa antracite ainda mais escuro em
     * vez de branco (branco sobre vidro claro ficaria ilegível); nos restantes temas mantém
     * o branco de destaque original.
     */
    val FocusedWallpaperText: Color
        get() = if (isMonochromeAdaptiveActive() && activeGlassDayPeriod == DayPeriod.DAY) {
            Color(0xFF111111)
        } else {
            Color(0xFFFFFFFF)
        }

    /**
     * Acento informativo (contagens, marcas de seleção, ligações de destaque). No
     * MONOCHROME_ADAPTIVE passa para o terciário monocromático da paleta — nunca ciano de
     * marca; nos restantes temas mantém o ciano oficial.
     */
    val Accent: Color
        get() = if (isMonochromeAdaptiveActive()) {
            activeLiquidGlassPalette().tertiary
        } else {
            BrandCyan
        }

    /**
     * Véu de legibilidade das navegações que não o Início (Definições, Aplicações, Widgets).
     * No MONOCHROME_ADAPTIVE de Dia o véu claro tem de dominar a paisagem escura para que
     * títulos e subtítulos antracite fora dos cartões continuem com contraste WCAG; nos
     * restantes casos mantém o scrim escuro original de 0,36.
     */
    val SecondaryScreenScrimAlpha: Float
        get() = if (isMonochromeAdaptiveActive() && activeGlassDayPeriod == DayPeriod.DAY) {
            0.86f
        } else {
            0.36f
        }

    /**
     * Halo de legibilidade atrás de títulos de secção desenhados diretamente sobre o wallpaper
     * (ex.: "Aplicações Favoritas" e "Continuar a Ver" no Início). Transparente em todos os
     * temas exceto no MONOCHROME_ADAPTIVE de Dia, onde o título antracite precisa de uma
     * almofada clara para manter contraste mesmo sobre zonas escuras da paisagem.
     */
    val SectionTitleBackdrop: Color
        get() = if (isMonochromeAdaptiveActive() && activeGlassDayPeriod == DayPeriod.DAY) {
            Color(0xCCFFFFFF)
        } else {
            Color.Transparent
        }

    /**
     * Texto sobre superfícies que o próprio Hero escurece sempre (scrim preto em gradiente
     * sobre o backdrop do filme). Ao contrário de [WallpaperText], mantém-se claro no
     * MONOCHROME_ADAPTIVE de Dia: ali o fundo é preto fixo independentemente da paleta, e
     * antracite sobre preto seria ilegível.
     */
    val TextOnDarkScrim: Color
        get() = if (isMonochromeAdaptiveActive() && activeGlassDayPeriod == DayPeriod.DAY) {
            Color(0xFFF6F6F6)
        } else {
            WallpaperText
        }

    /** Variante muted de [TextOnDarkScrim] (sinopse, géneros, subtítulo do Hero). */
    val TextOnDarkScrimMuted: Color
        get() = if (isMonochromeAdaptiveActive() && activeGlassDayPeriod == DayPeriod.DAY) {
            Color(0xFFDCDCDC)
        } else {
            WallpaperTextMuted
        }

    /**
     * Cor base dos scrims de legibilidade compostos sobre o wallpaper dinâmico (gradientes
     * topo/base e scrim extra das navegações que não o Início). No MONOCHROME_ADAPTIVE de
     * Dia é um véu claro "leitoso" para que o texto antracite mantenha contraste WCAG sobre
     * o fundo escurecido/desfocado; nos restantes temas mantém preto (estética inalterada).
     */
    val ReadabilityScrim: Color
        get() = if (isMonochromeAdaptiveActive() && activeGlassDayPeriod == DayPeriod.DAY) {
            Color(0xFFF7F7F7)
        } else {
            Color(0xFF000000)
        }

    val Scrim: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color(0xCC090C11)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().scrim
            MenuThemeMode.NOTHING_OS -> Color(0xE0040507)
        }
}

/**
 * Verdadeiro quando o acabamento ativo é o monocromático "Branco & Preto"
 * ([LiquidGlassVariant.MONOCHROME_ADAPTIVE] no tema Liquid Glass).
 */
private fun isMonochromeAdaptiveActive(): Boolean =
    PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS &&
        PureGTokens.activeGlassVariant == LiquidGlassVariant.MONOCHROME_ADAPTIVE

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
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().surfaceContainerLowest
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
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().topBarFloatingBackground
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
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().radialGlow
            MenuThemeMode.NOTHING_OS -> Color(0xFF090B0F)
        }
}
