package io.pureg.launcher.ui.theme

import androidx.annotation.StringRes
import io.pureg.launcher.R

/**
 * Variantes visuais do tema **PureG Nothing** ([MenuThemeMode.NOTHING_OS]),
 * portadas do protótipo `nothing-lab.html`:
 * - [DOT]: estética clássica Nothing OS, dot-matrix e acento cirúrgico `#D71921`.
 * - [GLYPH]: grafite técnica com anel de foco luminoso estilo LED Glyph.
 * - [MONO]: 100% monocromático (preto, branco e cinzas neutros), reservando cor apenas ao escudo VPN.
 */
enum class NothingVariant(val storedValue: String) {
    DOT("DOT"),
    GLYPH("GLYPH"),
    MONO("MONO"),
    ;

    companion object {
        fun fromStored(raw: String?): NothingVariant =
            entries.firstOrNull { it.storedValue.equals(raw, ignoreCase = true) } ?: DOT
    }
}

/**
 * Densidade do padrão técnico dot-matrix / grelha no tema **PureG Nothing**.
 * Em hardware <= 2 GB RAM ou Modo Ultra-Leve o padrão é simplificado/desativado automaticamente.
 */
enum class NothingDotDensity(
    val storedValue: String,
    @StringRes val labelRes: Int,
    val spacingDp: Float,
    val dotRadiusDp: Float,
    val alphaMultiplier: Float,
) {
    FINE("FINE", R.string.settings_nothing_density_fine, spacingDp = 16f, dotRadiusDp = 1.1f, alphaMultiplier = 1.0f),
    BALANCED("BALANCED", R.string.settings_nothing_density_balanced, spacingDp = 22f, dotRadiusDp = 1.35f, alphaMultiplier = 0.88f),
    COMPACT("COMPACT", R.string.settings_nothing_density_compact, spacingDp = 11f, dotRadiusDp = 0.95f, alphaMultiplier = 0.78f),
    ;

    companion object {
        fun fromStored(raw: String?): NothingDotDensity =
            entries.firstOrNull { it.storedValue.equals(raw, ignoreCase = true) } ?: FINE
    }
}
