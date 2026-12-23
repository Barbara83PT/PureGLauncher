package io.pureg.launcher.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.WallpaperStateResolver
import java.time.LocalTime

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
 * Mapeamento Dia/Noite: [DayPeriod.DAY] usa o acabamento diurno; [DayPeriod.SUNRISE],
 * [DayPeriod.SUNSET] e [DayPeriod.NIGHT] usam o acabamento noturno (cenas de transição são escuras na TV).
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
                variant = LiquidGlassVariant.CLEAR_GLASS,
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
    variant: LiquidGlassVariant = LiquidGlassVariant.CLEAR_GLASS,
    period: DayPeriod,
): LiquidGlassPalette = clearGlassPalette(period)

/**
 * Política de Dia/Noite do tema Liquid Glass.
 * Segue o período real da cena do wallpaper dinâmico quando existe (incluindo o preview QA);
 * sem cena (wallpaper dinâmico desligado), delega para a janela solar canónica de
 * [WallpaperStateResolver.resolveDefaultDayPeriod] (`DAY` entre 07:30 e 18:30; `SUNRISE`/`SUNSET`
 * com acabamento escuro na TV), em paridade com o `PureGDreamService`.
 */
fun liquidGlassDayPeriod(
    scenePeriod: DayPeriod?,
    hourOfDay: Int? = null,
    minuteOfHour: Int = 0,
): DayPeriod {
    if (scenePeriod != null) return scenePeriod
    val resolvedTime = if (hourOfDay == null) {
        LocalTime.now()
    } else {
        LocalTime.of(hourOfDay.coerceIn(0, 23), minuteOfHour.coerceIn(0, 59))
    }
    return WallpaperStateResolver.resolveDefaultDayPeriod(
        hourOfDay = resolvedTime.hour,
        minuteOfHour = resolvedTime.minute,
        secondOfMinute = resolvedTime.second,
    )
}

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
        val darkInk = Color(0xFF191C20)
        DreamCapsuleColors(
            surface = surface,
            contentPrimary = darkInk,
            contentSecondary = Color(0xFF404750),
            border = Color(0x5C191C20),
            iconBadgeContainer = Color(0x14191C20),
            iconBadgeBorder = Color(0x33191C20),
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
        val darkInk = Color(0xFF191C20)
        DreamCapsuleColors(
            surface = surface,
            contentPrimary = darkInk,
            contentSecondary = Color(0xFF404750),
            border = Color(0x5C191C20),
            iconBadgeContainer = Color(0x14191C20),
            iconBadgeBorder = Color(0x33191C20),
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
private val ClearGlassDayPalette = buildClearGlassPalette(period = DayPeriod.DAY, day = true)
private val ClearGlassNightPalette = buildClearGlassPalette(period = DayPeriod.NIGHT, day = false)

private fun clearGlassPalette(period: DayPeriod): LiquidGlassPalette =
    if (period == DayPeriod.DAY) ClearGlassDayPalette else ClearGlassNightPalette
