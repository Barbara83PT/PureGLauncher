package io.pureg.launcher.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod

/**
 * Paleta central do tema Liquid Glass / tvOS.
 *
 * É resolvida de forma pura a partir da [LiquidGlassVariant] escolhida e do estado real
 * de Dia/Noite ([DayPeriod]) que a launcher já calcula para o wallpaper dinâmico, e é
 * fornecida à árvore Compose via [LocalLiquidGlassPalette]. Os tokens em [PureGTokens]
 * (ramo [MenuThemeMode.LIQUID_GLASS]) leem esta paleta, pelo que toda a app —
 * Ecrã Inicial, Ilha Dinâmica, prateleira, widgets, menus, diálogos, Definições e
 * protetor de ecrã — a aplica de forma consistente.
 *
 * Mapeamento Dia/Noite: [DayPeriod.DAY] usa o acabamento diurno; [DayPeriod.TWILIGHT]
 * e [DayPeriod.NIGHT] usam o acabamento noturno (cenas de transição são escuras na TV).
 */
@Immutable
data class LiquidGlassPalette(
    val dayPeriod: DayPeriod,
    // Fundos e painéis de vidro
    val background: Color,
    val panelGlass: Color,
    val panelScrim: Color,
    val cardGlass: Color,
    val cardFocusedGlass: Color,
    val elevatedGlass: Color,
    val surfaceSelected: Color,
    val surfaceContainerLowest: Color,
    val topBarFloatingBackground: Color,
    val radialGlow: Color,
    // Prateleira de apps
    val shelfContainer: Color,
    val shelfSpecularBorder: Color,
    // Conteúdo sobre vidro e sobre wallpaper
    val onGlass: Color,
    val onGlassSecondary: Color,
    val onGlassMuted: Color,
    val onWallpaper: Color,
    val onWallpaperMuted: Color,
    val wallpaperTextShadow: Color,
    // Foco em cápsula sólida
    val focusPill: Color,
    val onFocusPill: Color,
    // Bordas
    val borderSoft: Color,
    val borderStrong: Color,
    val borderSubtle: Color,
    val borderSelected: Color,
    val borderFocused: Color,
    // HUD desenhado sobre o wallpaper
    val hudSurface: Color,
    val hudSurfaceFocused: Color,
    val hudBorder: Color,
    val hudScrimTop: Color,
    val scrim: Color,
    // Badges de ícones
    val iconBadgeContainer: Color,
    val iconBadgeBorder: Color,
    val iconBadgeTint: Color,
    // Acentos e controlos
    val primary: Color,
    val primaryContainer: Color,
    val tertiary: Color,
    val tertiaryContainer: Color,
    val switchOnTrack: Color,
    val switchOnThumb: Color,
    val switchOffTrack: Color,
    val accentSequence: List<Color>,
) {
    val isNight: Boolean get() = dayPeriod != DayPeriod.DAY

    companion object {
        /**
         * Paleta usada por omissão fora de composição (ex.: pré-visualizações).
         * Getter (não propriedade inicializada) para evitar ciclos de inicialização
         * entre o companion e as instâncias top-level do mesmo ficheiro.
         */
        val NightFallback: LiquidGlassPalette
            get() = resolveLiquidGlassPalette(
                variant = LiquidGlassVariant.MONOCHROME_ADAPTIVE,
                period = DayPeriod.NIGHT,
            )
    }
}

/** CompositionLocal da paleta Liquid Glass ativa, fornecida por [PureGTheme]. */
val LocalLiquidGlassPalette = staticCompositionLocalOf { LiquidGlassPalette.NightFallback }

/**
 * Resolve a paleta para a variante e período solar indicados.
 * Função pura (testável na JVM e usável fora de composição, ex.: DreamService).
 */
fun resolveLiquidGlassPalette(
    variant: LiquidGlassVariant,
    period: DayPeriod,
): LiquidGlassPalette = when (variant) {
    LiquidGlassVariant.MONOCHROME_ADAPTIVE -> monochromeAdaptivePalette(period)
    LiquidGlassVariant.CLEAR_GLASS -> clearGlassPalette(period)
    LiquidGlassVariant.OBSIDIAN_ORIGINAL -> obsidianPalette(period)
}

/**
 * Política de Dia/Noite do tema Liquid Glass.
 * Segue o período real da cena do wallpaper dinâmico quando existe (incluindo o preview QA);
 * sem cena (wallpaper dinâmico desligado — o fundo estático por omissão é escuro), força
 * [DayPeriod.NIGHT] para garantir texto claro e legível sobre o fundo escuro.
 */
fun liquidGlassDayPeriod(scenePeriod: DayPeriod?): DayPeriod = scenePeriod ?: DayPeriod.NIGHT

/**
 * Cor de fundo da cápsula do relógio/data e da micro-pílula de meteorologia do DreamService
 * (e do overlay de pré-visualização) no tema Liquid Glass. Função pura para que o contraste
 * WCAG do Modo Dia seja verificado em teste JVM.
 *
 * Em [DayPeriod.DAY] usa um vidro branco leitoso quase opaco (`#E6F8FAFC` / `#F2FFFFFF`):
 * a cápsula domina qualquer céu claro/nublado para o texto antracite `#181818` continuar legível.
 * De noite mantém o vidro fumado da paleta, coerente com o texto branco.
 */
fun resolveDreamCapsuleSurface(palette: LiquidGlassPalette): Color =
    if (palette.isNight) palette.panelGlass else Color(0xF2F8FAFC)

/**
 * Overload para a nova paleta Glass (PureG Glass).
 */
fun resolveDreamCapsuleSurface(palette: GlassPalette): Color =
    if (palette.isNight) palette.panelGlass else Color(0xF2F8FAFC)

/**
 * Conjunto atómico de tokens para as cápsulas do DreamService e do overlay de pré-visualização.
 * Garante que qualquer cápsula clara diurna utiliza sempre tipografia e ícones em antracite
 * escuro (`#181818`, WCAG AAA >= 7:1) em todas as variantes (Monocromo, Cristal e Prisma).
 */
@Immutable
data class DreamCapsuleColors(
    val surface: Color,
    val contentPrimary: Color,
    val contentSecondary: Color,
    val border: Color,
    val iconBadgeContainer: Color,
    val iconBadgeBorder: Color,
    val iconBadgeTint: Color,
    val isLightSurface: Boolean,
)

/**
 * Resolve tokens para cápsulas do DreamService a partir da paleta LiquidGlass (legacy).
 * Mantém compatibilidade com código existente que usa LiquidGlassPalette.
 */
fun resolveDreamCapsuleColors(palette: LiquidGlassPalette): DreamCapsuleColors {
    val surface = resolveDreamCapsuleSurface(palette)
    return if (!palette.isNight) {
        val darkInk = Color(0xFF181818)
        DreamCapsuleColors(
            surface = surface,
            contentPrimary = darkInk,
            contentSecondary = Color(0xFF1F242D),
            border = Color(0x5C181818),
            iconBadgeContainer = Color(0x14181818),
            iconBadgeBorder = Color(0x33181818),
            iconBadgeTint = darkInk,
            isLightSurface = true,
        )
    } else {
        DreamCapsuleColors(
            surface = surface,
            contentPrimary = palette.onGlass,
            contentSecondary = palette.onGlassSecondary,
            border = palette.hudBorder,
            iconBadgeContainer = palette.iconBadgeContainer,
            iconBadgeBorder = palette.iconBadgeBorder,
            iconBadgeTint = palette.iconBadgeTint,
            isLightSurface = false,
        )
    }
}

/**
 * Resolve tokens para cápsulas do DreamService a partir da paleta Glass (nova arquitetura PureG Glass).
 * Nome distinto para evitar ambiguidade de overload com LiquidGlassPalette.
 */
fun resolveDreamCapsuleColorsGlass(palette: GlassPalette): DreamCapsuleColors {
    val surface = resolveDreamCapsuleSurface(palette)
    return if (!palette.isNight) {
        val darkInk = Color(0xFF181818)
        DreamCapsuleColors(
            surface = surface,
            contentPrimary = darkInk,
            contentSecondary = Color(0xFF1F242D),
            border = Color(0x5C181818),
            iconBadgeContainer = Color(0x14181818),
            iconBadgeBorder = Color(0x33181818),
            iconBadgeTint = darkInk,
            isLightSurface = true,
        )
    } else {
        DreamCapsuleColors(
            surface = surface,
            contentPrimary = palette.textPrimary,
            contentSecondary = palette.textSecondary,
            border = palette.borderStrong,
            iconBadgeContainer = palette.accentContainer,
            iconBadgeBorder = palette.borderSoft,
            iconBadgeTint = palette.textPrimary,
            isLightSurface = false,
        )
    }
}

// Instâncias pré-construídas: a resolução é apenas uma seleção, sem alocações por frame.
private val MonochromeDayPalette = buildMonochromePalette(period = DayPeriod.DAY, night = false)
private val MonochromeNightPalette = buildMonochromePalette(period = DayPeriod.NIGHT, night = true)
private val ClearGlassDayPalette = buildClearGlassPalette(period = DayPeriod.DAY, day = true)
private val ClearGlassNightPalette = buildClearGlassPalette(period = DayPeriod.NIGHT, day = false)
private val ObsidianDayPalette = buildObsidianPalette(period = DayPeriod.DAY)
private val ObsidianNightPalette = buildObsidianPalette(period = DayPeriod.NIGHT)

private fun monochromeAdaptivePalette(period: DayPeriod): LiquidGlassPalette =
    if (period == DayPeriod.DAY) MonochromeDayPalette else MonochromeNightPalette

private fun clearGlassPalette(period: DayPeriod): LiquidGlassPalette =
    if (period == DayPeriod.DAY) ClearGlassDayPalette else ClearGlassNightPalette

private fun obsidianPalette(period: DayPeriod): LiquidGlassPalette =
    if (period == DayPeriod.DAY) ObsidianDayPalette else ObsidianNightPalette

/**
 * Variante **Monocromo** (`MONOCHROME_ADAPTIVE`):
 * Vidro fosco limpo e uniforme em Dia e Noite, alinhado com `glass-lab.html` e sem qualquer
 * efeito espelhado/metálico nem gradiente na barra superior.
 */
private fun buildMonochromePalette(period: DayPeriod, night: Boolean): LiquidGlassPalette {
    val g = resolveGlassPalette(LiquidGlassVariant.MONOCHROME_ADAPTIVE, period)
    return LiquidGlassPalette(
        dayPeriod = period,
        background = if (night) Color(0xFF090C11) else Color(0xFFEAEAEA),
        panelGlass = g.panelGlass,
        panelScrim = if (night) Color(0xD914161A) else Color(0xE6F6F8FC),
        cardGlass = g.cardGlass,
        cardFocusedGlass = g.focusBg,
        elevatedGlass = g.elevatedGlass,
        surfaceSelected = g.tabSelectedBg,
        surfaceContainerLowest = if (night) Color(0x99090909) else Color(0x80FFFFFF),
        topBarFloatingBackground = g.topbarBg,
        radialGlow = if (night) Color(0xFF141820) else Color(0xFFF4F6FA),
        shelfContainer = g.panelGlass,
        shelfSpecularBorder = g.borderStrong,
        onGlass = g.textPrimary,
        onGlassSecondary = g.textSecondary,
        onGlassMuted = g.textMuted,
        onWallpaper = g.textOnWallpaper,
        onWallpaperMuted = Color(0xFFE5E7EB),
        wallpaperTextShadow = Color(0xB8000000),
        focusPill = g.focusBg,
        onFocusPill = g.focusText,
        borderSoft = g.borderSoft,
        borderStrong = g.borderStrong,
        borderSubtle = g.borderSoft,
        borderSelected = g.borderStrong,
        borderFocused = g.focusRingColor,
        hudSurface = g.panelGlass,
        hudSurfaceFocused = g.focusBg,
        hudBorder = g.borderStrong,
        hudScrimTop = Color.Transparent,
        scrim = g.scrimOverlay,
        iconBadgeContainer = g.accentContainer,
        iconBadgeBorder = g.borderSoft,
        iconBadgeTint = g.textPrimary,
        primary = g.accentPrimary,
        primaryContainer = g.accentContainer,
        tertiary = g.textSecondary,
        tertiaryContainer = g.chipBg,
        switchOnTrack = g.accentPrimary,
        switchOnThumb = g.accentOnPrimary,
        switchOffTrack = if (night) Color(0x2EFFFFFF) else Color(0x3D181818),
        accentSequence = if (night) {
            listOf(
                Color(0xFFFFFFFF),
                Color(0xFFD1D5DB),
                Color(0xFF9CA3AF),
                Color(0xFF6B7280),
            )
        } else {
            listOf(
                Color(0xFF181818),
                Color(0xFF374151),
                Color(0xFF525B6B),
                Color(0xFF9CA3AF),
            )
        },
    )
}
