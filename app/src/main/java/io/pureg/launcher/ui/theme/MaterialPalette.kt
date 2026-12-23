package io.pureg.launcher.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod

/**
 * Paleta e tokens geométricos/interativos completos do tema **PureG Material** (Tonal)
 * para ambos os modos de luminosidade ([DayPeriod.DAY] e [DayPeriod.NIGHT] / [DayPeriod.SUNRISE] / [DayPeriod.SUNSET]).
 */
@Immutable
data class MaterialPalette(
    val variant: MaterialVariant,
    val dayPeriod: DayPeriod,
    // Fundo e malha ambiente
    val bgCanvas: Color,
    val bgMesh1: Color,
    val bgMesh2: Color,
    val bgMesh3: Color,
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
    val accentSecondary: Color,
    val accentOnPrimary: Color,
    val accentContainer: Color,
    val accentOnContainer: Color,
    // Bordas
    val borderSoft: Color,
    val borderStrong: Color,
    // Foco D-Pad
    val focusRingColor: Color,
    val focusRingWidth: Dp,
    val focusBg: Color,
    val chipFocusBg: Color,
    val chipFocusContent: Color,
    val useActionGradientOnChipFocus: Boolean,
    // Raios de canto
    val radiusCard: Dp,
    val radiusSection: Dp,
    val radiusTile: Dp,
    // HUD & Scrim
    val hudScrimTop: Color,
    val scrim: Color,
    // Controlos Switch
    val switchOnTrack: Color,
    val switchOnThumb: Color,
    val switchOffTrack: Color,
) {
    val isNight: Boolean get() = dayPeriod != DayPeriod.DAY

    companion object {
        val TonalNightFallback: MaterialPalette
            get() = resolveMaterialPalette(
                variant = MaterialVariant.TONAL,
                period = DayPeriod.NIGHT,
            )
    }
}

val LocalMaterialPalette = staticCompositionLocalOf { MaterialPalette.TonalNightFallback }

/**
 * Resolve a [MaterialPalette] (Tonal) para o período indicado.
 * [DayPeriod.SUNRISE] e [DayPeriod.SUNSET] usam o acabamento noturno para conforto visual em sala.
 */
fun resolveMaterialPalette(
    variant: MaterialVariant = MaterialVariant.TONAL,
    period: DayPeriod,
): MaterialPalette = if (period == DayPeriod.DAY) TonalDayPalette else TonalNightPalette

private val TonalNightPalette = MaterialPalette(
    variant = MaterialVariant.TONAL,
    dayPeriod = DayPeriod.NIGHT,
    bgCanvas = Color(0xFF131314),
    bgMesh1 = Color(0x29004A77),
    bgMesh2 = Color(0x1FA8C7FA),
    bgMesh3 = Color(0x1F062E6F),
    surfacePanel = Color(0xF21E1F20),
    surfaceCard = Color(0xFF282A2C),
    surfaceElevated = Color(0xFF333537),
    surfaceHighest = Color(0xFF444746),
    surfaceTopbar = Color(0xD91E1F20),
    surfaceSelected = Color(0xFF004A77),
    surfaceChip = Color(0xF2333537),
    surfaceChipSelected = Color(0xFF004A77),
    textPrimary = Color(0xFFE3E3E3),
    textIce = Color(0xFFC2E7FF),
    textSecondary = Color(0xFFC4C7C5),
    textMuted = Color(0xFF8E918F),
    accentPrimary = Color(0xFFA8C7FA),
    accentSecondary = Color(0xFFC4C7C5),
    accentOnPrimary = Color(0xFF062E6F),
    accentContainer = Color(0xFF004A77),
    accentOnContainer = Color(0xFFC2E7FF),
    borderSoft = Color(0xFF444746),
    borderStrong = Color(0xFF8E918F),
    focusRingColor = Color(0xFFFFFFFF),
    focusRingWidth = 2.5.dp,
    focusBg = Color(0xFFA8C7FA),
    chipFocusBg = Color(0xFFA8C7FA),
    chipFocusContent = Color(0xFF062E6F),
    useActionGradientOnChipFocus = false,
    radiusCard = 16.dp,
    radiusSection = 16.dp,
    radiusTile = 16.dp,
    hudScrimTop = Color(0xD9131314),
    scrim = Color(0xCC131314),
    switchOnTrack = Color(0xFFA8C7FA),
    switchOnThumb = Color(0xFF062E6F),
    switchOffTrack = Color(0xFF444746),
)

private val TonalDayPalette = MaterialPalette(
    variant = MaterialVariant.TONAL,
    dayPeriod = DayPeriod.DAY,
    bgCanvas = Color(0xFFF8F9FA),
    bgMesh1 = Color(0x1FD3E3FD),
    bgMesh2 = Color(0x1F0B57D0),
    bgMesh3 = Color(0x140B57D0),
    surfacePanel = Color(0xF2FFFFFF),
    surfaceCard = Color(0xFFF0F4F9),
    surfaceElevated = Color(0xFFE1E5EA),
    surfaceHighest = Color(0xFFD7DBE0),
    surfaceTopbar = Color(0xD9FFFFFF),
    surfaceSelected = Color(0xFFD3E3FD),
    surfaceChip = Color(0xF2E1E5EA),
    surfaceChipSelected = Color(0xFFD3E3FD),
    textPrimary = Color(0xFF1F1F1F),
    textIce = Color(0xFF041E49),
    textSecondary = Color(0xFF444746),
    textMuted = Color(0xFF555957), // ajustado para WCAG AA >= 4.5:1 sobre painéis claros (#747775 -> #555957)
    accentPrimary = Color(0xFF0B57D0),
    accentSecondary = Color(0xFF444746),
    accentOnPrimary = Color(0xFFFFFFFF),
    accentContainer = Color(0xFFD3E3FD),
    accentOnContainer = Color(0xFF041E49),
    borderSoft = Color(0xFFC4C7C5),
    borderStrong = Color(0xFF747775),
    focusRingColor = Color(0xFF0B57D0),
    focusRingWidth = 2.5.dp,
    focusBg = Color(0xFF0B57D0),
    chipFocusBg = Color(0xFF0B57D0),
    chipFocusContent = Color(0xFFFFFFFF),
    useActionGradientOnChipFocus = false,
    radiusCard = 16.dp,
    radiusSection = 16.dp,
    radiusTile = 16.dp,
    hudScrimTop = Color(0xE0F8F9FA),
    scrim = Color(0xB8F8F9FA),
    switchOnTrack = Color(0xFF0B57D0),
    switchOnThumb = Color(0xFFFFFFFF),
    switchOffTrack = Color(0xFFE1E5EA),
)
