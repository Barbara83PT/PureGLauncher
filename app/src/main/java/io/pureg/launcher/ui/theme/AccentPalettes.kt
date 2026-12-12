package io.pureg.launcher.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Paletas de acento reais por variante (protótipos Stitch), persistidas em DataStore
 * e aplicadas pelo [resolveVisualScheme] em toda a app quando a variante está ativa.
 * Cada paleta define primary/secondary/tertiary/accent e o par de foco correspondente.
 */
enum class ExpressiveAccentPalette(
    val storedValue: String,
    val nightPrimary: Color,
    val nightSecondary: Color,
    val nightTertiary: Color,
    val nightAccent: Color,
    val dayPrimary: Color,
    val daySecondary: Color,
    val dayTertiary: Color,
    val dayAccent: Color,
) {
    PUREG(
        storedValue = "PUREG",
        nightPrimary = Color(0xFF7BD1FA),
        nightSecondary = Color(0xFFA9C8FB),
        nightTertiary = Color(0xFFEE7FFF),
        nightAccent = Color(0xFFF8ACFF),
        dayPrimary = Color(0xFF006686),
        daySecondary = Color(0xFF405F8C),
        dayTertiary = Color(0xFF972CAB),
        dayAccent = Color(0xFF972CAB),
    ),
    GLACIAL(
        storedValue = "GLACIAL",
        nightPrimary = Color(0xFF2DD4BF),
        nightSecondary = Color(0xFF3BB8CC),
        nightTertiary = Color(0xFF0F4C5C),
        nightAccent = Color(0xFF2DD4BF),
        dayPrimary = Color(0xFF0E7490),
        daySecondary = Color(0xFF0891B2),
        dayTertiary = Color(0xFF083344),
        dayAccent = Color(0xFF0891B2),
    ),
    CORAL(
        storedValue = "CORAL",
        nightPrimary = Color(0xFFFA6E5F),
        nightSecondary = Color(0xFFFBBF24),
        nightTertiary = Color(0xFF8B5CF6),
        nightAccent = Color(0xFFF59E0B),
        dayPrimary = Color(0xFFC2410C),
        daySecondary = Color(0xFFD97706),
        dayTertiary = Color(0xFFEA580C),
        dayAccent = Color(0xFFD97706),
    ),
    ;

    companion object {
        fun fromStored(raw: String?): ExpressiveAccentPalette =
            entries.firstOrNull { it.storedValue.equals(raw, ignoreCase = true) } ?: PUREG
    }
}

enum class PrismaAccentPalette(
    val storedValue: String,
    val nightPrimary: Color,
    val nightSecondary: Color,
    val nightTertiary: Color,
    val nightAccent: Color,
    val dayPrimary: Color,
    val daySecondary: Color,
    val dayTertiary: Color,
    val dayAccent: Color,
) {
    AURORA_PG(
        storedValue = "AURORA_PG",
        nightPrimary = Color(0xFF7BD1FA),
        nightSecondary = Color(0xFFA9C8FB),
        nightTertiary = Color(0xFFEE7FFF),
        nightAccent = Color(0xFFF8ACFF),
        dayPrimary = Color(0xFF006686),
        daySecondary = Color(0xFF405F8C),
        dayTertiary = Color(0xFF972CAB),
        dayAccent = Color(0xFF972CAB),
    ),
    ESMERALDA(
        storedValue = "ESMERALDA",
        nightPrimary = Color(0xFF10B981),
        nightSecondary = Color(0xFF06B6D4),
        nightTertiary = Color(0xFF3B82F6),
        nightAccent = Color(0xFF10B981),
        dayPrimary = Color(0xFF059669),
        daySecondary = Color(0xFF0891B2),
        dayTertiary = Color(0xFF2563EB),
        dayAccent = Color(0xFF059669),
    ),
    OCASO(
        storedValue = "OCASO",
        nightPrimary = Color(0xFFFA6E5F),
        nightSecondary = Color(0xFFFBBF24),
        nightTertiary = Color(0xFF8B5CF6),
        nightAccent = Color(0xFFF59E0B),
        dayPrimary = Color(0xFFEA580C),
        daySecondary = Color(0xFFD97706),
        dayTertiary = Color(0xFF7C3AED),
        dayAccent = Color(0xFFEA580C),
    ),
    ;

    companion object {
        fun fromStored(raw: String?): PrismaAccentPalette =
            entries.firstOrNull { it.storedValue.equals(raw, ignoreCase = true) } ?: AURORA_PG
    }
}

enum class GlyphAccentPalette(
    val storedValue: String,
    val nightPrimary: Color,
    val nightSecondary: Color,
    val nightTertiary: Color,
    val nightAccent: Color,
    val dayPrimary: Color,
    val daySecondary: Color,
    val dayTertiary: Color,
    val dayAccent: Color,
) {
    CLASSICO(
        storedValue = "CLASSICO",
        nightPrimary = Color(0xFFE2E2E9),
        nightSecondary = Color(0xFFBEC8CE),
        nightTertiary = Color(0xFF282A2F),
        nightAccent = Color(0xFFFFFFFF),
        dayPrimary = Color(0xFF1A1B21),
        daySecondary = Color(0xFF3F484E),
        dayTertiary = Color(0xFFE8E7EF),
        dayAccent = Color(0xFF1A1B21),
    ),
    CIANO_PUREG(
        storedValue = "CIANO_PUREG",
        nightPrimary = Color(0xFF3BB8CC),
        nightSecondary = Color(0xFF3359D4),
        nightTertiary = Color(0xFF0F3642),
        nightAccent = Color(0xFF3BB8CC),
        dayPrimary = Color(0xFF0891B2),
        daySecondary = Color(0xFF3359D4),
        dayTertiary = Color(0xFFCFFAFE),
        dayAccent = Color(0xFF0891B2),
    ),
    CARMESIM(
        storedValue = "CARMESIM",
        nightPrimary = Color(0xFFEF4444),
        nightSecondary = Color(0xFFFFFFFF),
        nightTertiary = Color(0xFF450A0A),
        nightAccent = Color(0xFFEF4444),
        dayPrimary = Color(0xFFDC2626),
        daySecondary = Color(0xFF1A1B21),
        dayTertiary = Color(0xFFFFDAD6),
        dayAccent = Color(0xFFDC2626),
    ),
    ;

    companion object {
        fun fromStored(raw: String?): GlyphAccentPalette =
            entries.firstOrNull { it.storedValue.equals(raw, ignoreCase = true) } ?: CLASSICO
    }
}

/** Paleta de acento ativa resolvida para o perfil (null nas variantes sem paleta própria). */
data class AccentPaletteSelection(
    val expressive: ExpressiveAccentPalette = ExpressiveAccentPalette.PUREG,
    val prisma: PrismaAccentPalette = PrismaAccentPalette.AURORA_PG,
    val glyph: GlyphAccentPalette = GlyphAccentPalette.CLASSICO,
)
