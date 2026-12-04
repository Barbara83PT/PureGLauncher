package io.pureg.launcher.ui.theme

import io.pureg.launcher.feature.wallpaper.domain.DayPeriod

/**
 * Variante de vidro do tema [MenuThemeMode.LIQUID_GLASS].
 *
 * As 3 variantes do seletor estão implementadas:
 * - [MONOCHROME_ADAPTIVE] "Branco & Preto" (Fase 1)
 * - [CLEAR_GLASS] "Ícone Transparente" (Fase 2)
 * - [OBSIDIAN_ORIGINAL] "Ícone Cor Original" (Fase 3)
 */
enum class LiquidGlassVariant(val storedValue: String) {
    /** Monocromático "Branco & Preto", adaptado ao Dia/Noite real da launcher. */
    MONOCHROME_ADAPTIVE("MONOCHROME_ADAPTIVE"),

    /** "Ícone Transparente": vidro fosco fumado sempre escuro, cartões quase transparentes. */
    CLEAR_GLASS("CLEAR_GLASS"),

    /** "Ícone Cor Original": obsidiana preta profunda com ícones nas cores originais. */
    OBSIDIAN_ORIGINAL("OBSIDIAN_ORIGINAL"),
    ;

    companion object {
        fun fromStored(raw: String?): LiquidGlassVariant =
            entries.firstOrNull { it.storedValue.equals(raw, ignoreCase = true) }
                ?: MONOCHROME_ADAPTIVE
    }
}

/**
 * Modo de iluminação do vidro Monocromo: Automático (horário solar), sempre Dia ou sempre Noite.
 */
enum class GlassDayNightMode(val storedValue: String) {
    AUTO("AUTO"),
    DAY("DAY"),
    NIGHT("NIGHT"),
    ;

    fun resolveDayPeriod(detected: DayPeriod): DayPeriod = when (this) {
        AUTO -> detected
        DAY -> DayPeriod.DAY
        NIGHT -> DayPeriod.NIGHT
    }

    companion object {
        fun fromStored(raw: String?): GlassDayNightMode =
            entries.firstOrNull { it.storedValue.equals(raw, ignoreCase = true) }
                ?: AUTO
    }
}
