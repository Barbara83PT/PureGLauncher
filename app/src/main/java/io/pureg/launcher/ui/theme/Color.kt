package io.pureg.launcher.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod

/** Paleta PureG Glass ativa (tokens de `glass-lab.html`); resolução sem alocação. */
private fun activeGlassPalette(): GlassPalette =
    resolveGlassPalette(PureGTokens.activeGlassVariant, PureGTokens.activeGlassDayPeriod)

/** Paleta PureG Material ativa (variante + Dia/Noite real); resolução sem alocação. */
private fun activeMaterialPalette(): MaterialPalette =
    resolveMaterialPalette(PureGTokens.activeMaterialVariant, PureGTokens.activeGlassDayPeriod)

/** Paleta PureG Nothing ativa (variante + Dia/Noite + inversão Mono); resolução sem alocação. */
private fun activeNothingPalette(): NothingPalette =
    resolveNothingPalette(
        variant = PureGTokens.activeNothingVariant,
        period = PureGTokens.activeGlassDayPeriod,
        monoDirectInversion = PureGTokens.activeNothingMonoDirectInversion,
    )

/**
 * Tokens semânticos unificados (`PureGTokens`) baseados na identidade oficial
 * **PureG Dev** (`pureg-brand`), adaptados reativamente ao tema escolhido pelo utilizador:
 * - [MenuThemeMode.GOOGLE_TV]: PureG Material (variantes Tonal, Expressive, OLED / Slate + Dia/Noite)
 * - [MenuThemeMode.LIQUID_GLASS]: PureG Glass — cores vindas de [GlassPalette]
 * - [MenuThemeMode.NOTHING_OS]: PureG Nothing (variantes Dot, Glyph, Mono + Dia/Noite)
 */
object PureGTokens {
    /** Tema ativo atualizado reativamente por [PureGTheme]. */
    var activeTheme by mutableStateOf(MenuThemeMode.GOOGLE_TV)

    /** Variante ativa do tema PureG Material, sincronizada por [PureGTheme]. */
    var activeMaterialVariant by mutableStateOf(MaterialVariant.TONAL)

    /** Variante ativa do tema PureG Nothing, sincronizada por [PureGTheme]. */
    var activeNothingVariant by mutableStateOf(NothingVariant.DOT)

    /** Densidade da matriz de pontos do tema PureG Nothing, sincronizada por [PureGTheme]. */
    var activeNothingDotDensity by mutableStateOf(NothingDotDensity.FINE)

    /** Inversão direta preto↔branco no foco da variante Mono, sincronizada por [PureGTheme]. */
    var activeNothingMonoDirectInversion by mutableStateOf(true)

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
            MenuThemeMode.GOOGLE_TV -> {
                val ring = activeMaterialPalette().focusRingColor
                Brush.linearGradient(colors = listOf(ring, ring))
            }
            MenuThemeMode.LIQUID_GLASS -> {
                val ring = activeGlassPalette().focusRingColor
                Brush.linearGradient(colors = listOf(ring, ring))
            }
            MenuThemeMode.NOTHING_OS -> {
                val ring = activeNothingPalette().focusRingColor
                Brush.linearGradient(colors = listOf(ring, ring))
            }
        }

    /** Brush de fundo para chips/abas focados (gradiente vibrante em Material Expressive e Glass Prisma). */
    val FocusChipBackgroundBrush: Brush
        get() = when {
            activeTheme == MenuThemeMode.GOOGLE_TV &&
                activeMaterialPalette().useActionGradientOnChipFocus -> ActionGradient
            activeTheme == MenuThemeMode.LIQUID_GLASS &&
                activeGlassPalette().usePrismaGradientFocus ->
                Brush.horizontalGradient(activeGlassPalette().focusGradientColors)
            else -> {
                val bg = FocusSurface
                Brush.horizontalGradient(listOf(bg, bg))
            }
        }

    /** Brush de estado selecionado adaptado ao tema escolhido. */
    val SelectedBorderBrush: Brush
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> {
                val p = activeMaterialPalette()
                Brush.linearGradient(colors = listOf(p.borderStrong, p.accentSecondary))
            }
            MenuThemeMode.LIQUID_GLASS -> Brush.linearGradient(
                colors = listOf(activeGlassPalette().borderSelected, activeGlassPalette().borderSelected),
            )
            MenuThemeMode.NOTHING_OS -> {
                val p = activeNothingPalette()
                Brush.linearGradient(colors = listOf(p.borderStrong, p.accentPrimary))
            }
        }

    /** Faixa de destaque decorativa adaptada ao tema escolhido. */
    val AccentBarBrush: Brush
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> {
                val p = activeMaterialPalette()
                Brush.horizontalGradient(listOf(p.accentPrimary, p.accentSecondary))
            }
            MenuThemeMode.LIQUID_GLASS -> Brush.horizontalGradient(
                activeGlassPalette().accentSequence.take(2),
            )
            MenuThemeMode.NOTHING_OS -> {
                val accent = activeNothingPalette().accentPrimary
                Brush.horizontalGradient(listOf(accent, accent))
            }
        }

    /** Pista ativa dos interruptores adaptada ao tema escolhido. */
    val SwitchOnTrackBrush: Brush
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> {
                val track = activeMaterialPalette().switchOnTrack
                Brush.horizontalGradient(listOf(track, track))
            }
            MenuThemeMode.LIQUID_GLASS -> Brush.horizontalGradient(
                listOf(activeGlassPalette().switchOnTrack, activeGlassPalette().switchOnTrack),
            )
            MenuThemeMode.NOTHING_OS -> {
                val track = activeNothingPalette().switchOnTrack
                Brush.horizontalGradient(listOf(track, track))
            }
        }

    /** Contentor de ícones de destaque adaptado ao tema escolhido. */
    val IconBadgeContainer: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().accentContainer
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().iconBadgeContainer
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().accentContainer
        }

    val IconBadgeBorder: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().borderSoft
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().iconBadgeBorder
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().borderSoft
        }

    val IconBadgeTint: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().accentOnContainer
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().iconBadgeTint
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().accentOnContainer
        }

    val QrDarkColor = Color(0xFF090C11)

    // Fundos e superfícies por tema
    val Background: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().bgCanvas
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().background
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().bgCanvas
        }

    val SurfacePanel: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().surfacePanel
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().panelGlass
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().surfacePanel
        }

    val SurfacePanelScrim: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().surfaceCard.copy(alpha = 0.96f)
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().panelScrim
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().surfaceCard.copy(alpha = 0.96f)
        }

    val SurfaceCard: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().surfaceCard
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().cardGlass
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().surfaceCard
        }

    val SurfaceCardFocused: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().focusBg
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().cardFocusedGlass
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().focusBg
        }

    val SurfaceElevated: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().surfaceElevated
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().elevatedGlass
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().surfaceElevated
        }

    val SurfaceSelected: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().surfaceSelected
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().surfaceSelected
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().surfaceSelected
        }

    /** Cápsula de foco sólida (item focado) adaptada ao tema e ao Dia/Noite. */
    val FocusSurface: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().chipFocusBg
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().focusPill
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().focusBg
        }

    val FocusContent: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().chipFocusContent
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().onFocusPill
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().focusContent
        }

    val BorderSoft: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().borderSoft
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().borderSoft
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().borderSoft
        }

    val BorderStrong: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().borderStrong
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().borderStrong
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().borderStrong
        }

    val BorderSubtle: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().borderSoft
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().borderSubtle
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().borderSoft
        }

    val BorderSelected: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().accentPrimary
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().borderSelected
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().borderStrong
        }

    val BorderFocused: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().focusRingColor
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().borderFocused
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().focusRingColor
        }

    /** Contentor de vidro fumado da prateleira de apps (invisível fora do Liquid Glass). */
    val ShelfContainer: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color.Transparent
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().shelfContainer
            MenuThemeMode.NOTHING_OS -> Color.Transparent
        }

    /** Borda especular fina da prateleira de apps (invisível fora do Liquid Glass). */
    val ShelfSpecularBorder: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> Color.Transparent
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().shelfSpecularBorder
            MenuThemeMode.NOTHING_OS -> Color.Transparent
        }

    // Tipografia oficial PureG Dev
    val OnSurface: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().textPrimary
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().onGlass
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().textPrimary
        }

    val TextIce: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().textIce
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().onGlass
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().textIce
        }

    val OnSurfaceSecondary: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().textSecondary
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().onGlassSecondary
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().textSecondary
        }

    val TextSecondaryMuted: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().textMuted
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().textMuted
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().textMuted
        }

    val Primary: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().accentPrimary
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().primary
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().accentPrimary
        }

    val PrimaryContainer: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().accentContainer
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().primaryContainer
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().accentContainer
        }

    /**
     * Conteúdo de alto destaque sobre [PrimaryContainer].
     */
    val PrimaryFixed: Color
        get() = when {
            isMonochromeAdaptiveActive() -> activeGlassPalette().onGlass
            activeTheme == MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().accentOnContainer
            activeTheme == MenuThemeMode.NOTHING_OS -> activeNothingPalette().accentOnContainer
            else -> Color(0xFFEDF2FF)
        }

    /**
     * Cor "positiva/ativa" (escudo ativo, estrelas de favoritos, badge "Ativo", ícones de
     * estado).
     */
    val Success: Color
        get() = when {
            isMonochromeAdaptiveActive() -> activeGlassPalette().onGlass
            isNothingMonoActive() -> activeNothingPalette().textPrimary
            isMaterialDayActive() || isNothingDayActive() -> Color(0xFF15803D)
            else -> Color(0xFF4ADE80)
        }
    val SuccessContainer: Color
        get() = when {
            isMonochromeAdaptiveActive() -> activeGlassPalette().primaryContainer
            isNothingMonoActive() -> activeNothingPalette().accentContainer
            isMaterialDayActive() || isNothingDayActive() -> Color(0x2415803D)
            else -> Color(0xFF123C2C)
        }
    /** Conteúdo sobre [SuccessContainer]. */
    val SuccessFixed: Color
        get() = when {
            isMonochromeAdaptiveActive() -> activeGlassPalette().onGlass
            isNothingMonoActive() -> activeNothingPalette().accentOnContainer
            isMaterialDayActive() || isNothingDayActive() -> Color(0xFF14532D)
            else -> Color(0xFFC9F2DF)
        }

    val Warning: Color
        get() = when {
            isMonochromeAdaptiveActive() -> activeGlassPalette().onGlass
            isNothingMonoActive() -> activeNothingPalette().textPrimary
            isMaterialDayActive() || isNothingDayActive() -> Color(0xFFC2410C)
            else -> BrandCoral
        }
    val WarningContainer: Color
        get() = when {
            isMonochromeAdaptiveActive() -> activeGlassPalette().primaryContainer
            isNothingMonoActive() -> activeNothingPalette().accentContainer
            isMaterialDayActive() || isNothingDayActive() -> Color(0x24C2410C)
            else -> Color(0xFF42221E)
        }

    val Tertiary: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().accentSecondary
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().tertiary
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().accentPrimary
        }

    val TertiaryContainer: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().accentContainer
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().tertiaryContainer
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().accentContainer
        }

    val TertiaryFixed: Color
        get() = when {
            isMonochromeAdaptiveActive() -> activeGlassPalette().onGlass
            activeTheme == MenuThemeMode.NOTHING_OS -> activeNothingPalette().accentOnContainer
            isMaterialDayActive() -> activeMaterialPalette().accentOnContainer
            else -> Color(0xFFFFD8F0)
        }

    val Error: Color
        get() = when {
            isNothingMonoActive() -> activeNothingPalette().textPrimary
            isMaterialDayActive() || isNothingDayActive() -> Color(0xFFDC2626)
            else -> Color(0xFFFF8A94)
        }
    val ErrorContainer: Color
        get() = when {
            isNothingMonoActive() -> activeNothingPalette().accentContainer
            isMaterialDayActive() || isNothingDayActive() -> Color(0x1FDC2626)
            else -> Color(0xFF4C161D)
        }
    val OnError: Color
        get() = when {
            isNothingMonoActive() -> activeNothingPalette().accentOnPrimary
            isMaterialDayActive() || isNothingDayActive() -> Color(0xFFFFFFFF)
            else -> Color(0xFF3A070B)
        }
    val OnErrorContainer: Color
        get() = when {
            isNothingMonoActive() -> activeNothingPalette().accentOnContainer
            isMaterialDayActive() || isNothingDayActive() -> Color(0xFF7F1D1D)
            else -> Color(0xFFFFDAD6)
        }

    // Interruptores (Switch)
    val SwitchOnTrack: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().switchOnTrack
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().switchOnTrack
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().switchOnTrack
        }
    val SwitchOnThumb: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().switchOnThumb
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().switchOnThumb
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().switchOnThumb
        }
    val SwitchOnBorder: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().switchOnTrack
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().switchOnTrack
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().switchOnTrack
        }
    val SwitchOffTrack: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().switchOffTrack
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().switchOffTrack
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().switchOffTrack
        }
    val SwitchOffThumb: Color
        get() = when {
            activeTheme == MenuThemeMode.NOTHING_OS -> activeNothingPalette().switchOffThumb
            activeTheme == MenuThemeMode.LIQUID_GLASS -> if (!activeGlassPalette().isNight) {
                Color(0xFF525B6B)
            } else {
                Color(0xFFD1D5DB)
            }
            isMaterialDayActive() -> Color(0xFF64748B)
            else -> Color(0xFFD5DCEB)
        }
    val SwitchOffBorder: Color
        get() = when {
            activeTheme == MenuThemeMode.NOTHING_OS -> activeNothingPalette().borderStrong
            activeTheme == MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().borderStrong
            isMaterialDayActive() -> activeMaterialPalette().borderStrong
            else -> Color(0x66FFFFFF)
        }

    // HUD desenhado diretamente sobre o wallpaper
    val HudSurface: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().surfaceTopbar
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().hudSurface
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().surfaceTopbar
        }

    val HudSurfaceFocused: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().chipFocusBg
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().hudSurfaceFocused
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().focusBg
        }

    val HudBorder: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().borderStrong
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().hudBorder
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().borderStrong
        }

    val HudScrimTop: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().hudScrimTop
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().hudScrimTop
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().hudScrimTop
        }

    // Legibilidade direta sobre fotografia/céu do wallpaper dinâmico ou fundo sólido
    val WallpaperText: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> if (isMaterialDayActive()) activeMaterialPalette().textPrimary else Color(0xFFEDF2FF)
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().onWallpaper
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().textPrimary
        }
    val WallpaperTextMuted: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> if (isMaterialDayActive()) activeMaterialPalette().textSecondary else Color(0xFFDDE5F5)
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().onWallpaperMuted
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().textSecondary
        }
    val WallpaperTextShadow: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> if (isMaterialDayActive()) Color(0x59FFFFFF) else Color(0xE6080B14)
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().wallpaperTextShadow
            MenuThemeMode.NOTHING_OS -> if (isNothingDayActive()) Color(0x59FFFFFF) else Color(0xE6000000)
        }
    /**
     * Sombra do texto desenhado sobre o wallpaper.
     */
    val TextShadow: Shadow
        get() = if (isMaterialDayActive() || isNothingDayActive()) {
            Shadow(color = Color(0x9AFFFFFF), offset = Offset(0f, 1f), blurRadius = 6f)
        } else {
            Shadow(color = WallpaperTextShadow, offset = Offset(0f, 2f), blurRadius = 4f)
        }

    /**
     * Cor do rótulo de uma app/pasta quando o cartão está focado diretamente sobre o wallpaper.
     */
    val FocusedWallpaperText: Color
        get() = if ((activeTheme == MenuThemeMode.GOOGLE_TV ||
                activeTheme == MenuThemeMode.NOTHING_OS) &&
            activeGlassDayPeriod == DayPeriod.DAY
        ) {
            when (activeTheme) {
                MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().textPrimary
                MenuThemeMode.NOTHING_OS -> activeNothingPalette().textPrimary
                else -> Color(0xFF111111)
            }
        } else {
            Color(0xFFFFFFFF)
        }

    /**
     * Acento informativo (contagens, marcas de seleção, ligações de destaque).
     */
    val Accent: Color
        get() = when {
            isMonochromeAdaptiveActive() -> activeGlassPalette().tertiary
            activeTheme == MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().accentSecondary
            activeTheme == MenuThemeMode.NOTHING_OS -> activeNothingPalette().accentPrimary
            activeTheme == MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().accentPrimary
            else -> BrandCyan
        }

    /**
     * Véu de legibilidade das navegações que não o Início.
     * Em PureG Glass Dia mantém o véu muito subtil para não lavar a paisagem fotográfica a branco.
     */
    val SecondaryScreenScrimAlpha: Float
        get() = when {
            activeTheme == MenuThemeMode.LIQUID_GLASS && activeGlassDayPeriod == DayPeriod.DAY -> 0.12f
            isMaterialDayActive() || isNothingDayActive() -> 0.22f
            else -> 0.36f
        }

    /**
     * Halo de legibilidade atrás de títulos de secção desenhados diretamente sobre o wallpaper.
     */
    val SectionTitleBackdrop: Color
        get() = if ((activeTheme == MenuThemeMode.GOOGLE_TV ||
                activeTheme == MenuThemeMode.NOTHING_OS) &&
            activeGlassDayPeriod == DayPeriod.DAY
        ) {
            Color(0xCCFFFFFF)
        } else {
            Color.Transparent
        }

    /**
     * Texto sobre superfícies que o próprio Hero escurece sempre (scrim preto em gradiente).
     */
    val TextOnDarkScrim: Color
        get() = Color(0xFFF6F6F6)

    /** Variante muted de [TextOnDarkScrim]. */
    val TextOnDarkScrimMuted: Color
        get() = Color(0xFFDCDCDC)

    /**
     * Cor base dos scrims de legibilidade compostos sobre o wallpaper dinâmico.
     * Em PureG Glass nunca usa branco leitoso para não lavar o wallpaper em Modo Dia.
     */
    val ReadabilityScrim: Color
        get() = when {
            activeTheme == MenuThemeMode.LIQUID_GLASS -> Color(0xFF0A101A)
            (isMaterialDayActive() || isNothingDayActive()) -> Color(0xFFF7F7F7)
            else -> Color(0xFF000000)
        }

    val Scrim: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().scrim
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().scrim
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().scrim
        }
}

/**
 * Verdadeiro quando o acabamento ativo é o monocromático "Branco & Preto"
 * ([LiquidGlassVariant.MONOCHROME_ADAPTIVE] no tema Liquid Glass).
 */
private fun isMonochromeAdaptiveActive(): Boolean =
    PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS &&
        PureGTokens.activeGlassVariant == LiquidGlassVariant.MONOCHROME_ADAPTIVE

/** Verdadeiro quando PureG Material está em modo Dia. */
private fun isMaterialDayActive(): Boolean =
    PureGTokens.activeTheme == MenuThemeMode.GOOGLE_TV &&
        PureGTokens.activeGlassDayPeriod == DayPeriod.DAY

/** Verdadeiro quando PureG Nothing está em modo Dia. */
private fun isNothingDayActive(): Boolean =
    PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS &&
        PureGTokens.activeGlassDayPeriod == DayPeriod.DAY

/** Verdadeiro quando PureG Nothing está na variante Mono (100% monocromática exceto VPN). */
private fun isNothingMonoActive(): Boolean =
    PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS &&
        PureGTokens.activeNothingVariant == NothingVariant.MONO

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
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().bgCanvas
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().surfaceContainerLowest
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().bgCanvas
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
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().surfaceTopbar
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().topBarFloatingBackground
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().surfaceTopbar
        }
    val TopBarTabNormalText get() = PureGTokens.OnSurfaceSecondary
    val TopBarTabSelectedBackground get() = PureGTokens.SurfaceSelected
    val TopBarTabSelectedText get() = PureGTokens.OnSurface
    val TopBarTabFocusedBackground get() = PureGTokens.FocusSurface
    val TopBarTabFocusedText get() = PureGTokens.FocusContent
    val RadialGlow: Color
        get() = when (PureGTokens.activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().bgMesh1
            MenuThemeMode.LIQUID_GLASS -> activeGlassPalette().radialGlow
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().surfaceElevated
        }
}
