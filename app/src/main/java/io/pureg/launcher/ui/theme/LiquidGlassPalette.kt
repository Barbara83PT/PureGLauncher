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
 * Em [DayPeriod.DAY] usa um vidro branco leitoso quase opaco (#F2FFFFFF): a cápsula tem de
 * dominar qualquer céu claro/nublado para o texto antracite continuar legível. De noite
 * mantém o vidro fumado da paleta, coerente com o texto branco.
 */
fun resolveDreamCapsuleSurface(palette: LiquidGlassPalette): Color =
    if (palette.isNight) palette.panelGlass else Color(0xF2FFFFFF)

/**
 * Conjunto atómico de tokens para as cápsulas do DreamService e do overlay de pré-visualização.
 * Garante que qualquer cápsula clara diurna (`#F2FFFFFF`) utiliza sempre tipografia e ícones
 * em antracite escuro (`#181818`, WCAG AAA >= 7:1) em todas as variantes (Monocromo, Cristal e Prisma).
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

fun resolveDreamCapsuleColors(palette: LiquidGlassPalette): DreamCapsuleColors {
    val surface = resolveDreamCapsuleSurface(palette)
    return if (!palette.isNight) {
        val darkInk = Color(0xFF181818)
        DreamCapsuleColors(
            surface = surface,
            contentPrimary = darkInk,
            contentSecondary = darkInk,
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
 * Variante "Branco & Preto" (MONOCHROME_ADAPTIVE), monocromática estrita:
 * Dia — painéis em vidro branco pérola translúcido (~90%), texto/ícones antracite,
 * foco em cápsula preta sólida com texto branco, prateleira em vidro claro leitoso
 * coerente com os rótulos escuros e borda especular fina.
 * Noite — inversão adaptada para TV: vidro antracite translúcido (~84–88%),
 * texto/ícones brancos, foco em cápsula branca sólida com texto preto e base dos
 * cartões escura com borda especular subtil.
 */
private fun buildMonochromePalette(period: DayPeriod, night: Boolean): LiquidGlassPalette {
    val onGlassStrong = if (night) Color(0xFFFFFFFF) else Color(0xFF1A1A1A)
    return LiquidGlassPalette(
        dayPeriod = period,
        background = if (night) Color(0xFF0A0A0A) else Color(0xFFEAEAEA),
        panelGlass = if (night) Color(0xE0161616) else Color(0xE6F8F8F8),
        panelScrim = if (night) Color(0xF0121212) else Color(0xF2FAFAFA),
        cardGlass = if (night) Color(0xC71D1D1D) else Color(0xD9FFFFFF),
        cardFocusedGlass = if (night) Color(0xFF242424) else Color(0xFFFFFFFF),
        elevatedGlass = if (night) Color(0xDB1B1B1B) else Color(0xF0FFFFFF),
        surfaceSelected = if (night) Color(0xFF2B2B2B) else Color(0xFFE6E6E6),
        surfaceContainerLowest = if (night) Color(0x99090909) else Color(0x66FFFFFF),
        topBarFloatingBackground = if (night) Color(0xD9161616) else Color(0xD9F8F8F8),
        radialGlow = if (night) Color(0xFF111111) else Color(0xFFF4F4F4),
        shelfContainer = if (night) Color(0x8C121212) else Color(0xCCF2F2F2),
        shelfSpecularBorder = if (night) Color(0x40FFFFFF) else Color(0x66FFFFFF),
        onGlass = onGlassStrong,
        // Secundário diurno bem escuro (#242424): subtítulos/data/meteorologia têm de cumprir
        // WCAG AA (>= 4.5:1) tanto sobre a cápsula branca leitosa como sobre o véu claro das
        // Definições; o cinzento médio anterior ficava em ~3:1.
        onGlassSecondary = if (night) Color(0xFFCCCCCC) else Color(0xFF242424),
        onGlassMuted = if (night) Color(0xFF909090) else Color(0xFF6A6A6A),
        onWallpaper = if (night) Color(0xFFF6F6F6) else Color(0xFF1C1C1C),
        // Legível sobre paisagem escura com o véu leitoso de Modo Dia e sobre céu claro.
        onWallpaperMuted = if (night) Color(0xFFD8D8D8) else Color(0xFF222222),
        wallpaperTextShadow = if (night) Color(0xE6080808) else Color(0x59FFFFFF),
        focusPill = if (night) Color(0xFFFFFFFF) else Color(0xFF111111),
        onFocusPill = if (night) Color(0xFF0B0B0B) else Color(0xFFFFFFFF),
        borderSoft = if (night) Color(0x2EFFFFFF) else Color(0x1F1A1A1A),
        borderStrong = if (night) Color(0x66FFFFFF) else Color(0x8C1A1A1A),
        borderSubtle = if (night) Color(0x47FFFFFF) else Color(0x2E1A1A1A),
        borderSelected = onGlassStrong,
        borderFocused = if (night) Color(0xFFFFFFFF) else Color(0xFF111111),
        hudSurface = if (night) Color(0x8C141414) else Color(0xE6F8F8F8),
        hudSurfaceFocused = if (night) Color(0xFFFFFFFF) else Color(0xFF111111),
        hudBorder = if (night) Color(0x66FFFFFF) else Color(0x5C1A1A1A),
        hudScrimTop = if (night) Color(0xB8080808) else Color(0x8CF8F8F8),
        scrim = if (night) Color(0xB3080808) else Color(0x99F4F4F4),
        iconBadgeContainer = if (night) Color(0x1AFFFFFF) else Color(0x14111111),
        iconBadgeBorder = if (night) Color(0x66FFFFFF) else Color(0x33111111),
        iconBadgeTint = onGlassStrong,
        primary = onGlassStrong,
        primaryContainer = if (night) Color(0x1AFFFFFF) else Color(0x1A111111),
        tertiary = if (night) Color(0xFFBCBCBC) else Color(0xFF5C5C5C),
        tertiaryContainer = if (night) Color(0x1AFFFFFF) else Color(0x1A111111),
        switchOnTrack = onGlassStrong,
        switchOnThumb = if (night) Color(0xFF0B0B0B) else Color(0xFFFFFFFF),
        switchOffTrack = if (night) Color(0x2EFFFFFF) else Color(0x3D1A1A1A),
        accentSequence = if (night) {
            listOf(
                Color(0xFFFFFFFF),
                Color(0xFFCCCCCC),
                Color(0xFF9A9A9A),
                Color(0xFF686868),
            )
        } else {
            listOf(
                Color(0xFF1A1A1A),
                Color(0xFF3D3D3D),
                Color(0xFF6E6E6E),
                Color(0xFFA0A0A0),
            )
        },
    )
}
