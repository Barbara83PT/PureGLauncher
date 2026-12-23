package io.pureg.launcher.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.WallpaperStateResolver
import java.time.LocalTime

/**
 * Paleta central do tema Liquid Glass / tvOS.
 *
 * É resolvida de forma pura a partir do estado real de Dia/Noite ([DayPeriod]) que a launcher
 * já calcula para o wallpaper dinâmico. Os tokens em [PureGTokens] (ramo [MenuThemeMode.LIQUID_GLASS])
 * leem esta paleta, pelo que toda a app — Ecrã Inicial, Ilha Dinâmica, prateleira, widgets,
 * menus, diálogos, Definições e protetor de ecrã — a aplica de forma consistente.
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
            get() = resolveLiquidGlassPalette(period = DayPeriod.NIGHT)
    }
}

/**
 * Resolve a paleta para o período solar indicado.
 * Função pura (testável na JVM e usável fora de composição, ex.: DreamService).
 */
fun resolveLiquidGlassPalette(period: DayPeriod): LiquidGlassPalette =
    clearGlassPalette(period)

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

// Instâncias pré-construídas: a resolução é apenas uma seleção, sem alocações por frame.
private val ClearGlassDayPalette = buildClearGlassPalette(period = DayPeriod.DAY, day = true)
private val ClearGlassNightPalette = buildClearGlassPalette(period = DayPeriod.NIGHT, day = false)

private fun clearGlassPalette(period: DayPeriod): LiquidGlassPalette =
    if (period == DayPeriod.DAY) ClearGlassDayPalette else ClearGlassNightPalette
