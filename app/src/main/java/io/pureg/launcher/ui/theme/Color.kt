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
 * - [MenuThemeMode.LIQUID_GLASS]: PureG Glass — cores vindas de [LiquidGlassPalette]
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
            MenuThemeMode.LIQUID_GLASS -> Brush.linearGradient(
                colors = listOf(Color(0xFFFFFFFF), Color(0xFFD9DCE2)),
            )
            MenuThemeMode.NOTHING_OS -> {
                val ring = activeNothingPalette().focusRingColor
                Brush.linearGradient(colors = listOf(ring, ring))
            }
        }

    /** Brush de fundo para chips/abas focados (gradiente vibrante na variante Material Expressive). */
    val FocusChipBackgroundBrush: Brush
        get() = if (activeTheme == MenuThemeMode.GOOGLE_TV &&
            activeMaterialPalette().useActionGradientOnChipFocus
        ) {
            ActionGradient
        } else {
            val bg = FocusSurface
            Brush.horizontalGradient(listOf(bg, bg))
        }

    /** Brush de estado selecionado adaptado ao tema escolhido. */
    val SelectedBorderBrush: Brush
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> {
                val p = activeMaterialPalette()
                Brush.linearGradient(colors = listOf(p.borderStrong, p.accentSecondary))
            }
            MenuThemeMode.LIQUID_GLASS -> Brush.linearGradient(
                colors = listOf(activeLiquidGlassPalette().borderSelected, activeLiquidGlassPalette().borderSelected),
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
                activeLiquidGlassPalette().accentSequence.take(2),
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
                listOf(activeLiquidGlassPalette().switchOnTrack, activeLiquidGlassPalette().switchOnTrack),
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
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().iconBadgeContainer
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().accentContainer
        }

    val IconBadgeBorder: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().borderSoft
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().iconBadgeBorder
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().borderSoft
        }

    val IconBadgeTint: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().accentOnContainer
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().iconBadgeTint
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().accentOnContainer
        }

    val QrDarkColor = Color(0xFF090C11)

    // Fundos e superfícies por tema
    val Background: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().bgCanvas
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().background
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().bgCanvas
        }

    val SurfacePanel: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().surfacePanel
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().panelGlass
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().surfacePanel
        }

    val SurfacePanelScrim: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().surfaceCard.copy(alpha = 0.96f)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().panelScrim
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().surfaceCard.copy(alpha = 0.96f)
        }

    val SurfaceCard: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().surfaceCard
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().cardGlass
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().surfaceCard
        }

    val SurfaceCardFocused: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().focusBg
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().cardFocusedGlass
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().focusBg
        }

    val SurfaceElevated: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().surfaceElevated
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().elevatedGlass
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().surfaceElevated
        }

    val SurfaceSelected: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().surfaceSelected
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().surfaceSelected
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().surfaceSelected
        }

    /** Cápsula de foco sólida (item focado) adaptada ao tema e ao Dia/Noite. */
    val FocusSurface: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().chipFocusBg
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().focusPill
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().focusBg
        }

    val FocusContent: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().chipFocusContent
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().onFocusPill
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().focusContent
        }

    val BorderSoft: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().borderSoft
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().borderSoft
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().borderSoft
        }

    val BorderStrong: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().borderStrong
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().borderStrong
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().borderStrong
        }

    val BorderSubtle: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().borderSoft
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().borderSubtle
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().borderSoft
        }

    val BorderSelected: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().accentPrimary
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().borderSelected
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().borderStrong
        }

    val BorderFocused: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().focusRingColor
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().borderFocused
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().focusRingColor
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
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().textPrimary
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().onGlass
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().textPrimary
        }

    val TextIce: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().textIce
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().onGlass
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().textIce
        }

    val OnSurfaceSecondary: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().textSecondary
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().onGlassSecondary
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().textSecondary
        }

    val TextSecondaryMuted: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().textMuted
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().textMuted
            else -> Color(0xFFA8AAAF)
        }

    val Primary: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().accentPrimary
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().primary
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().accentPrimary
        }

    val PrimaryContainer: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().accentContainer
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().primaryContainer
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().accentContainer
        }

    /**
     * Conteúdo de alto destaque sobre [PrimaryContainer].
     */
    val PrimaryFixed: Color
        get() = when {
            isMonochromeAdaptiveActive() -> activeLiquidGlassPalette().onGlass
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
            isMonochromeAdaptiveActive() -> activeLiquidGlassPalette().onGlass
            isNothingMonoActive() -> activeNothingPalette().textPrimary
            isMaterialDayActive() || isNothingDayActive() -> Color(0xFF15803D)
            else -> Color(0xFF4ADE80)
        }
    val SuccessContainer: Color
        get() = when {
            isMonochromeAdaptiveActive() -> activeLiquidGlassPalette().primaryContainer
            isNothingMonoActive() -> activeNothingPalette().accentContainer
            isMaterialDayActive() || isNothingDayActive() -> Color(0x2415803D)
            else -> Color(0xFF123C2C)
        }
    /** Conteúdo sobre [SuccessContainer]. */
    val SuccessFixed: Color
        get() = when {
            isMonochromeAdaptiveActive() -> activeLiquidGlassPalette().onGlass
            isNothingMonoActive() -> activeNothingPalette().accentOnContainer
            isMaterialDayActive() || isNothingDayActive() -> Color(0xFF14532D)
            else -> Color(0xFFC9F2DF)
        }

    val Warning: Color
        get() = when {
            isMonochromeAdaptiveActive() -> activeLiquidGlassPalette().onGlass
            isNothingMonoActive() -> activeNothingPalette().textPrimary
            isMaterialDayActive() || isNothingDayActive() -> Color(0xFFC2410C)
            else -> BrandCoral
        }
    val WarningContainer: Color
        get() = when {
            isMonochromeAdaptiveActive() -> activeLiquidGlassPalette().primaryContainer
            isNothingMonoActive() -> activeNothingPalette().accentContainer
            isMaterialDayActive() || isNothingDayActive() -> Color(0x24C2410C)
            else -> Color(0xFF42221E)
        }

    val Tertiary: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().accentSecondary
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().tertiary
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().accentPrimary
        }

    val TertiaryContainer: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().accentContainer
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().tertiaryContainer
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().accentContainer
        }

    val TertiaryFixed: Color
        get() = when {
            isMonochromeAdaptiveActive() -> activeLiquidGlassPalette().onGlass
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
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().switchOnTrack
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().switchOnTrack
        }
    val SwitchOnThumb: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().switchOnThumb
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().switchOnThumb
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().switchOnThumb
        }
    val SwitchOnBorder: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().switchOnTrack
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().switchOnTrack
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().switchOnTrack
        }
    val SwitchOffTrack: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().switchOffTrack
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().switchOffTrack
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().switchOffTrack
        }
    val SwitchOffThumb: Color
        get() = when {
            activeTheme == MenuThemeMode.NOTHING_OS -> activeNothingPalette().switchOffThumb
            isMaterialDayActive() -> Color(0xFF64748B)
            else -> Color(0xFFD5DCEB)
        }
    val SwitchOffBorder: Color
        get() = when {
            activeTheme == MenuThemeMode.NOTHING_OS -> activeNothingPalette().borderStrong
            isMaterialDayActive() -> activeMaterialPalette().borderStrong
            else -> Color(0x66FFFFFF)
        }

    // HUD desenhado diretamente sobre o wallpaper
    val HudSurface: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().surfaceTopbar
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().hudSurface
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().surfaceTopbar
        }

    val HudSurfaceFocused: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().chipFocusBg
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().hudSurfaceFocused
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().focusBg
        }

    val HudBorder: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().borderStrong
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().hudBorder
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().borderStrong
        }

    val HudScrimTop: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().hudScrimTop
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().hudScrimTop
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().hudScrimTop
        }

    // Legibilidade direta sobre fotografia/céu do wallpaper dinâmico ou fundo sólido
    val WallpaperText: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> if (isMaterialDayActive()) activeMaterialPalette().textPrimary else Color(0xFFEDF2FF)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().onWallpaper
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().textPrimary
        }
    val WallpaperTextMuted: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> if (isMaterialDayActive()) activeMaterialPalette().textSecondary else Color(0xFFDDE5F5)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().onWallpaperMuted
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().textSecondary
        }
    val WallpaperTextShadow: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> if (isMaterialDayActive()) Color(0x59FFFFFF) else Color(0xE6080B14)
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().wallpaperTextShadow
            MenuThemeMode.NOTHING_OS -> if (isNothingDayActive()) Color(0x59FFFFFF) else Color(0xE6000000)
        }
    /**
     * Sombra do texto desenhado sobre o wallpaper.
     */
    val TextShadow: Shadow
        get() = if ((isMonochromeAdaptiveActive() && activeGlassDayPeriod == DayPeriod.DAY) ||
            isMaterialDayActive() ||
            isNothingDayActive()
        ) {
            Shadow(color = Color(0x9AFFFFFF), offset = Offset(0f, 1f), blurRadius = 6f)
        } else {
            Shadow(color = WallpaperTextShadow, offset = Offset(0f, 2f), blurRadius = 0f)
        }

    /**
     * Cor do rótulo de uma app/pasta quando o cartão está focado.
     */
    val FocusedWallpaperText: Color
        get() = if ((isMonochromeAdaptiveActive() ||
                activeTheme == MenuThemeMode.GOOGLE_TV ||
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
            isMonochromeAdaptiveActive() -> activeLiquidGlassPalette().tertiary
            activeTheme == MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().accentSecondary
            activeTheme == MenuThemeMode.NOTHING_OS -> activeNothingPalette().accentPrimary
            else -> BrandCyan
        }

    /**
     * Véu de legibilidade das navegações que não o Início.
     */
    val SecondaryScreenScrimAlpha: Float
        get() = when {
            isMonochromeAdaptiveActive() && activeGlassDayPeriod == DayPeriod.DAY -> 0.24f
            isMaterialDayActive() || isNothingDayActive() -> 0.22f
            else -> 0.36f
        }

    /**
     * Halo de legibilidade atrás de títulos de secção desenhados diretamente sobre o wallpaper.
     */
    val SectionTitleBackdrop: Color
        get() = if ((isMonochromeAdaptiveActive() ||
                activeTheme == MenuThemeMode.GOOGLE_TV ||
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
        get() = if ((isMonochromeAdaptiveActive() ||
                activeTheme == MenuThemeMode.GOOGLE_TV ||
                activeTheme == MenuThemeMode.NOTHING_OS) &&
            activeGlassDayPeriod == DayPeriod.DAY
        ) {
            Color(0xFFF6F6F6)
        } else {
            WallpaperText
        }

    /** Variante muted de [TextOnDarkScrim]. */
    val TextOnDarkScrimMuted: Color
        get() = if ((isMonochromeAdaptiveActive() ||
                activeTheme == MenuThemeMode.GOOGLE_TV ||
                activeTheme == MenuThemeMode.NOTHING_OS) &&
            activeGlassDayPeriod == DayPeriod.DAY
        ) {
            Color(0xFFDCDCDC)
        } else {
            WallpaperTextMuted
        }

    /**
     * Cor base dos scrims de legibilidade compostos sobre o wallpaper dinâmico.
     */
    val ReadabilityScrim: Color
        get() = if ((isMonochromeAdaptiveActive() ||
                activeTheme == MenuThemeMode.GOOGLE_TV ||
                activeTheme == MenuThemeMode.NOTHING_OS) &&
            activeGlassDayPeriod == DayPeriod.DAY
        ) {
            Color(0xFFF7F7F7)
        } else {
            Color(0xFF000000)
        }

    val Scrim: Color
        get() = when (activeTheme) {
            MenuThemeMode.GOOGLE_TV -> activeMaterialPalette().scrim
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().scrim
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
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().surfaceContainerLowest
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
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().topBarFloatingBackground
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
            MenuThemeMode.LIQUID_GLASS -> activeLiquidGlassPalette().radialGlow
            MenuThemeMode.NOTHING_OS -> activeNothingPalette().surfaceElevated
        }
}
