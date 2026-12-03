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

/**
 * Variante "Ícone Transparente" (CLEAR_GLASS): vidro fosco fumado translúcido, sempre escuro
 * (nunca inverte para fundo branco), com texto/ícones em branco puro e secundário em cinzento
 * claro. Item focado em cápsula branca sólida (#F4F5F7) com conteúdo antracite (#141619).
 * Cartões de apps com preenchimento quase transparente (~8–14%) e contorno especular fino.
 * Adaptação Dia/Noite: no modo Dia o scrim fumado fica ligeiramente mais denso para manter
 * o texto branco legível sobre céus claros — a estética de vidro escuro mantém-se.
 */
private fun buildClearGlassPalette(period: DayPeriod, day: Boolean): LiquidGlassPalette =
    LiquidGlassPalette(
        dayPeriod = period,
        background = Color(0xFF07080B),
        panelGlass = if (day) Color(0xB3101318) else Color(0x99101318),
        panelScrim = if (day) Color(0xD9121418) else Color(0xCC121418),
        cardGlass = if (day) Color(0x240A0C10) else Color(0x1A0A0C10),
        cardFocusedGlass = if (day) Color(0x3314181F) else Color(0x2E141820),
        elevatedGlass = if (day) Color(0xB314161B) else Color(0xA614161B),
        surfaceSelected = if (day) Color(0x2EFFFFFF) else Color(0x29FFFFFF),
        surfaceContainerLowest = if (day) Color(0x590A0C10) else Color(0x4D0A0C10),
        topBarFloatingBackground = if (day) Color(0xB3101318) else Color(0x99101318),
        radialGlow = Color(0xFF0F1114),
        shelfContainer = if (day) Color(0x8C101318) else Color(0x73101318),
        shelfSpecularBorder = if (day) Color(0x59FFFFFF) else Color(0x47FFFFFF),
        onGlass = Color(0xFFFFFFFF),
        onGlassSecondary = Color(0xFFC6CAD2),
        onGlassMuted = Color(0xFF8E939D),
        onWallpaper = Color(0xFFF7F8FA),
        onWallpaperMuted = Color(0xFFD6D9DF),
        wallpaperTextShadow = if (day) Color(0xE608090C) else Color(0xCC08090C),
        focusPill = Color(0xFFF4F5F7),
        onFocusPill = Color(0xFF141619),
        borderSoft = if (day) Color(0x24FFFFFF) else Color(0x1FFFFFFF),
        borderStrong = if (day) Color(0x66FFFFFF) else Color(0x59FFFFFF),
        borderSubtle = if (day) Color(0x33FFFFFF) else Color(0x2EFFFFFF),
        borderSelected = Color(0xFFFFFFFF),
        borderFocused = Color(0xFFFFFFFF),
        hudSurface = if (day) Color(0xA6101318) else Color(0x8C101318),
        hudSurfaceFocused = Color(0xFFF4F5F7),
        hudBorder = if (day) Color(0x59FFFFFF) else Color(0x47FFFFFF),
        hudScrimTop = if (day) Color(0xA6101318) else Color(0x8C101318),
        scrim = if (day) Color(0xB30A0C10) else Color(0x990A0C10),
        iconBadgeContainer = Color(0x1FFFFFFF),
        iconBadgeBorder = Color(0x4DFFFFFF),
        iconBadgeTint = Color(0xFFFFFFFF),
        primary = Color(0xFFFFFFFF),
        primaryContainer = Color(0x1FFFFFFF),
        tertiary = Color(0xFFD5D8DE),
        tertiaryContainer = Color(0x1FFFFFFF),
        switchOnTrack = Color(0xFFFFFFFF),
        switchOnThumb = Color(0xFF141619),
        switchOffTrack = Color(0x2EFFFFFF),
        accentSequence = listOf(
            Color(0xFFFFFFFF),
            Color(0xFFE8EAEE),
            Color(0xFFC9CDD6),
            Color(0xFF9EA3AD),
        ),
    )

/**
 * Variante "Ícone Cor Original" (OBSIDIAN_ORIGINAL): obsidiana preta profunda de alta
 * opacidade (~90–94%, #0A0B0E) com contorno especular fino translúcido, texto/ícones em
 * branco puro (#F5F7FA) e secundário em cinzento suave (#9AA3B2). Foco em cápsula branca
 * sólida (#F5F7FA) com conteúdo preto puro (#0A0B0E). Cartões das apps em preto profundo
 * (#08090C, ~94–96%) para que os ícones brilhem nas suas cores originais, sem qualquer
 * filtro monocromático. A estética preta profunda mantém-se de dia e de noite para
 * preservar sempre o contraste máximo das cores originais.
 */
private fun buildObsidianPalette(period: DayPeriod): LiquidGlassPalette =
    LiquidGlassPalette(
        dayPeriod = period,
        background = Color(0xFF060709),
        panelGlass = Color(0xF00A0B0E),
        panelScrim = Color(0xF70A0B0E),
        cardGlass = Color(0xF208090C),
        cardFocusedGlass = Color(0xFF0D0E12),
        elevatedGlass = Color(0xF20C0D11),
        surfaceSelected = Color(0xFF15171C),
        surfaceContainerLowest = Color(0xE6060709),
        topBarFloatingBackground = Color(0xF00A0B0E),
        radialGlow = Color(0xFF0A0B0E),
        shelfContainer = Color(0x8C121419),
        shelfSpecularBorder = Color(0x4DFFFFFF),
        onGlass = Color(0xFFF5F7FA),
        onGlassSecondary = Color(0xFF9AA3B2),
        onGlassMuted = Color(0xFF737C8A),
        onWallpaper = Color(0xFFF5F7FA),
        onWallpaperMuted = Color(0xFFC3C9D4),
        wallpaperTextShadow = Color(0xE608090C),
        focusPill = Color(0xFFF5F7FA),
        onFocusPill = Color(0xFF0A0B0E),
        borderSoft = Color(0x26FFFFFF),
        borderStrong = Color(0x59FFFFFF),
        borderSubtle = Color(0x33FFFFFF),
        borderSelected = Color(0xFFF5F7FA),
        borderFocused = Color(0xFFFFFFFF),
        hudSurface = Color(0xE60A0B0E),
        hudSurfaceFocused = Color(0xFFF5F7FA),
        hudBorder = Color(0x4DFFFFFF),
        hudScrimTop = Color(0xE60A0B0E),
        scrim = Color(0xCC060709),
        iconBadgeContainer = Color(0x1FFFFFFF),
        iconBadgeBorder = Color(0x4DFFFFFF),
        iconBadgeTint = Color(0xFFF5F7FA),
        primary = Color(0xFFF5F7FA),
        primaryContainer = Color(0x1FFFFFFF),
        tertiary = Color(0xFFB9C0CC),
        tertiaryContainer = Color(0x1FFFFFFF),
        switchOnTrack = Color(0xFFF5F7FA),
        switchOnThumb = Color(0xFF0A0B0E),
        switchOffTrack = Color(0x2EFFFFFF),
        accentSequence = listOf(
            Color(0xFFFFFFFF),
            Color(0xFFE6EAF0),
            Color(0xFFC3C9D4),
            Color(0xFF9AA3B2),
        ),
    )
