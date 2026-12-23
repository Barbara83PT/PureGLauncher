package io.pureg.launcher.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod

/**
 * Paleta e tokens geométricos/técnicos completos do tema **PureG Nothing** (Dot)
 * para ambos os modos de luminosidade ([DayPeriod.DAY] e [DayPeriod.NIGHT] / [DayPeriod.SUNRISE] / [DayPeriod.SUNSET]).
 */
@Immutable
data class NothingPalette(
    val variant: NothingVariant,
    val dayPeriod: DayPeriod,
    // Fundo e padrão técnico
    val bgCanvas: Color,
    val patternColor: Color,
    val useTechnicalGridPattern: Boolean,
    // Superfícies
    val surfacePanel: Color,
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val surfaceHighest: Color,
    val surfaceTopbar: Color,
    val surfaceSelected: Color,
    val surfaceChip: Color,
    val surfaceChipSelected: Color,
    // Tipografia
    val textPrimary: Color,
    val textIce: Color,
    val textSecondary: Color,
    val textMuted: Color,
    // Acentos
    val accentPrimary: Color,
    val accentOnPrimary: Color,
    val accentContainer: Color,
    val accentOnContainer: Color,
    // Bordas
    val borderSoft: Color,
    val borderStrong: Color,
    // Foco D-Pad
    val focusBg: Color,
    val focusContent: Color,
    val focusSubtext: Color,
    val focusRingColor: Color,
    val focusRingWidth: Dp,
    // Badge "Telemóvel"
    val badgeMobileBg: Color,
    val badgeMobileFg: Color,
    val badgeMobileBorder: Color,
    val badgeMobileFocusedBg: Color,
    val badgeMobileFocusedFg: Color,
    val badgeMobileFocusedBorder: Color,
    // Relógio Dot-Matrix 5x7
    val clockDotOn: Color,
    val clockDotOff: Color,
    val clockDotColon: Color,
    // Raios de canto geométricos
    val radiusCard: Dp,
    val radiusSection: Dp,
    val radiusTile: Dp,
    val radiusChip: Dp,
    val radiusBadge: Dp,
    // HUD & Scrim
    val hudScrimTop: Color,
    val scrim: Color,
    // Switch técnico
    val switchOnTrack: Color,
    val switchOnThumb: Color,
    val switchOffTrack: Color,
    val switchOffThumb: Color,
    val switchFocusedOnTrack: Color,
    val switchFocusedOnThumb: Color,
) {
    val isNight: Boolean get() = dayPeriod != DayPeriod.DAY

    companion object {
        val DotNightFallback: NothingPalette
            get() = resolveNothingPalette(
                variant = NothingVariant.DOT,
                period = DayPeriod.NIGHT,
            )
    }
}

val LocalNothingPalette = staticCompositionLocalOf { NothingPalette.DotNightFallback }

/**
 * Resolve a [NothingPalette] (Dot) para o período solar indicado.
 * [DayPeriod.SUNRISE] e [DayPeriod.SUNSET] usam o acabamento noturno para conforto visual em sala.
 */
fun resolveNothingPalette(
    variant: NothingVariant = NothingVariant.DOT,
    period: DayPeriod,
): NothingPalette = if (period == DayPeriod.DAY) DotDayPalette else DotNightPalette

private val DotNightPalette = NothingPalette(
    variant = NothingVariant.DOT,
    dayPeriod = DayPeriod.NIGHT,
    bgCanvas = Color(0xFF0B0B0D),
    patternColor = Color(0x0FF4F4F6),
    useTechnicalGridPattern = false,
    surfacePanel = Color(0xF2121215),
    surfaceCard = Color(0xFF1A1A1F),
    surfaceElevated = Color(0xFF24242B),
    surfaceHighest = Color(0xFF2E2E36),
    surfaceTopbar = Color(0xF2121215),
    surfaceSelected = Color(0xFF24242B),
    surfaceChip = Color(0xFF1A1A1F),
    surfaceChipSelected = Color(0xFF24242B),
    textPrimary = Color(0xFFF4F4F6),
    textIce = Color(0xFFF4F4F6),
    textSecondary = Color(0xFFA6A6AD),
    textMuted = Color(0xFF9A9AA3), // ajustado para WCAG AA >= 4.5:1 sobre painéis escuros (#71717A -> #9A9AA3)
    accentPrimary = Color(0xFFD71921),
    accentOnPrimary = Color(0xFFFFFFFF),
    accentContainer = Color(0x38D71921),
    accentOnContainer = Color(0xFFF4F4F6),
    borderSoft = Color(0xFF2C2C34),
    borderStrong = Color(0xFFF4F4F6),
    focusBg = Color(0xFFF4F4F6),
    focusContent = Color(0xFF0B0B0D),
    focusSubtext = Color(0xFF0B0B0D),
    focusRingColor = Color(0xFFF4F4F6),
    focusRingWidth = 2.5.dp,
    badgeMobileBg = Color(0xFF24242B),
    badgeMobileFg = Color(0xFFF4F4F6),
    badgeMobileBorder = Color(0xFF2C2C34),
    badgeMobileFocusedBg = Color(0xFF0B0B0D),
    badgeMobileFocusedFg = Color(0xFFF4F4F6),
    badgeMobileFocusedBorder = Color(0xFFF4F4F6),
    clockDotOn = Color(0xFFF4F4F6),
    clockDotOff = Color(0x1AF4F4F6),
    clockDotColon = Color(0xFFD71921),
    radiusCard = 12.dp,
    radiusSection = 12.dp,
    radiusTile = 12.dp,
    radiusChip = 8.dp,
    radiusBadge = 8.dp,
    hudScrimTop = Color(0xD90B0B0D),
    scrim = Color(0xA6000000),
    switchOnTrack = Color(0xFFD71921),
    switchOnThumb = Color(0xFFFFFFFF),
    switchOffTrack = Color(0xFF24242B),
    switchOffThumb = Color(0xFFA6A6AD),
    switchFocusedOnTrack = Color(0xFFD71921),
    switchFocusedOnThumb = Color(0xFFFFFFFF),
)

private val DotDayPalette = NothingPalette(
    variant = NothingVariant.DOT,
    dayPeriod = DayPeriod.DAY,
    bgCanvas = Color(0xFFF2F2F4),
    patternColor = Color(0x12111114),
    useTechnicalGridPattern = false,
    surfacePanel = Color(0xF2FAFAFC),
    surfaceCard = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFE8E8EC),
    surfaceHighest = Color(0xFFD4D4DC),
    surfaceTopbar = Color(0xF2FAFAFC),
    surfaceSelected = Color(0xFFE8E8EC),
    surfaceChip = Color(0xFFFFFFFF),
    surfaceChipSelected = Color(0xFFE8E8EC),
    textPrimary = Color(0xFF111114),
    textIce = Color(0xFF111114),
    textSecondary = Color(0xFF5A5A62),
    textMuted = Color(0xFF5A5A62),
    accentPrimary = Color(0xFFD71921),
    accentOnPrimary = Color(0xFFFFFFFF),
    accentContainer = Color(0x21D71921),
    accentOnContainer = Color(0xFF111114),
    borderSoft = Color(0xFFD4D4DC),
    borderStrong = Color(0xFF111114),
    focusBg = Color(0xFF111114),
    focusContent = Color(0xFFF2F2F4),
    focusSubtext = Color(0xFFF2F2F4),
    focusRingColor = Color(0xFF111114),
    focusRingWidth = 2.5.dp,
    badgeMobileBg = Color(0xFF111114),
    badgeMobileFg = Color(0xFFFFFFFF),
    badgeMobileBorder = Color(0xFF111114),
    badgeMobileFocusedBg = Color(0xFFF2F2F4),
    badgeMobileFocusedFg = Color(0xFF111114),
    badgeMobileFocusedBorder = Color(0xFFF2F2F4),
    clockDotOn = Color(0xFF111114),
    clockDotOff = Color(0x1A111114),
    clockDotColon = Color(0xFFD71921),
    radiusCard = 12.dp,
    radiusSection = 12.dp,
    radiusTile = 12.dp,
    radiusChip = 8.dp,
    radiusBadge = 8.dp,
    hudScrimTop = Color(0xE6F2F2F4),
    scrim = Color(0x59111114),
    switchOnTrack = Color(0xFFD71921),
    switchOnThumb = Color(0xFFFFFFFF),
    switchOffTrack = Color(0xFFE8E8EC),
    switchOffThumb = Color(0xFF5A5A62),
    switchFocusedOnTrack = Color(0xFFD71921),
    switchFocusedOnThumb = Color(0xFFFFFFFF),
)
