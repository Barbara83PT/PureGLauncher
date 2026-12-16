package io.pureg.launcher.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod

/**
 * Paleta e tokens geométricos/interativos completos do tema **PureG Material** (Tonal)
 * para ambos os modos de luminosidade ([DayPeriod.DAY] e [DayPeriod.NIGHT] / [DayPeriod.TWILIGHT]).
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
 * [DayPeriod.TWILIGHT] usa o acabamento noturno para conforto visual em sala.
 */
fun resolveMaterialPalette(
    variant: MaterialVariant = MaterialVariant.TONAL,
    period: DayPeriod,
): MaterialPalette = if (period == DayPeriod.DAY) TonalDayPalette else TonalNightPalette

private val TonalNightPalette = MaterialPalette(
    variant = MaterialVariant.TONAL,
    dayPeriod = DayPeriod.NIGHT,
    bgCanvas = Color(0xFF0F141B),
    bgMesh1 = Color(0x2900657C),
    bgMesh2 = Color(0x1F87D1EB),
    bgMesh3 = Color(0x1F004E60),
    surfacePanel = Color(0xF2171C23),
    surfaceCard = Color(0xFF1B2027),
    surfaceElevated = Color(0xFF252A32),
    surfaceHighest = Color(0xFF30353D),
    surfaceTopbar = Color(0xD9171C23),
    surfaceSelected = Color(0xFF00657C),
    surfaceChip = Color(0xF2252A32),
    surfaceChipSelected = Color(0xFF00657C),
    textPrimary = Color(0xFFDEE2EC),
    textIce = Color(0xFFDCF5FF),
    textSecondary = Color(0xFFBFC8CC),
    textMuted = Color(0xFF899296),
    accentPrimary = Color(0xFF87D1EB),
    accentSecondary = Color(0xFFAFCBD6),
    accentOnPrimary = Color(0xFF003543),
    accentContainer = Color(0xFF00657C),
    accentOnContainer = Color(0xFFDCF5FF),
    borderSoft = Color(0xFF3F484C),
    borderStrong = Color(0xFF899296),
    focusRingColor = Color(0xFFF9FDFF),
    focusRingWidth = 2.5.dp,
    focusBg = Color(0xFF87D1EB),
    chipFocusBg = Color(0xFF87D1EB),
    chipFocusContent = Color(0xFF003543),
    useActionGradientOnChipFocus = false,
    radiusCard = 16.dp,
    radiusSection = 16.dp,
    radiusTile = 16.dp,
    hudScrimTop = Color(0xD90F141B),
    scrim = Color(0xCC0F141B),
    switchOnTrack = Color(0xFF87D1EB),
    switchOnThumb = Color(0xFF003543),
    switchOffTrack = Color(0xFF30353D),
)

private val TonalDayPalette = MaterialPalette(
    variant = MaterialVariant.TONAL,
    dayPeriod = DayPeriod.DAY,
    bgCanvas = Color(0xFFF8F9FF),
    bgMesh1 = Color(0x1F00657C),
    bgMesh2 = Color(0x1FB6EBFF),
    bgMesh3 = Color(0x14004C5D),
    surfacePanel = Color(0xF2F0F4FE),
    surfaceCard = Color(0xFFEAEEF8),
    surfaceElevated = Color(0xFFE4E8F2),
    surfaceHighest = Color(0xFFDEE2EC),
    surfaceTopbar = Color(0xD9F0F4FE),
    surfaceSelected = Color(0xFFB6EBFF),
    surfaceChip = Color(0xF2E4E8F2),
    surfaceChipSelected = Color(0xFFB6EBFF),
    textPrimary = Color(0xFF171C23),
    textIce = Color(0xFF001F28),
    textSecondary = Color(0xFF3F484C),
    textMuted = Color(0xFF687176),
    accentPrimary = Color(0xFF004C5D),
    accentSecondary = Color(0xFF48626C),
    accentOnPrimary = Color(0xFFFFFFFF),
    accentContainer = Color(0xFF00657C),
    accentOnContainer = Color(0xFFDCF5FF),
    borderSoft = Color(0xFFBFC8CC),
    borderStrong = Color(0xFF687176),
    focusRingColor = Color(0xFF003543),
    focusRingWidth = 2.5.dp,
    focusBg = Color(0xFF004C5D),
    chipFocusBg = Color(0xFF004C5D),
    chipFocusContent = Color(0xFFFFFFFF),
    useActionGradientOnChipFocus = false,
    radiusCard = 16.dp,
    radiusSection = 16.dp,
    radiusTile = 16.dp,
    hudScrimTop = Color(0xE0F8F9FF),
    scrim = Color(0xB8F8F9FF),
    switchOnTrack = Color(0xFF004C5D),
    switchOnThumb = Color(0xFFFFFFFF),
    switchOffTrack = Color(0xFFDEE2EC),
)
