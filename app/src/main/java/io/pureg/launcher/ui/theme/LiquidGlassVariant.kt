package io.pureg.launcher.ui.theme

import io.pureg.launcher.feature.wallpaper.domain.DayPeriod

/**
 * Variante visual única e oficial do tema [MenuThemeMode.LIQUID_GLASS] (**PureG Glass**):
 * - [CLEAR_GLASS] "Cristal" — translucidez leve estilo tvOS com texto `#181818` em cápsulas claras de Dia.
 */
enum class LiquidGlassVariant(val storedValue: String) {
    /** Cristal: translucidez leve estilo tvOS com borda luminosa 1.dp e texto #181818 em Dia. */
    CLEAR_GLASS("CLEAR_GLASS"),
    ;

    companion object {
        /**
         * Normaliza valores guardados (incluindo antigos `MONOCHROME_ADAPTIVE`, `OBSIDIAN_ORIGINAL`,
         * `PRISMA`, `MONOCHROME`, etc.) para a única variante ativa [CLEAR_GLASS].
         */
        fun fromStored(raw: String?): LiquidGlassVariant = CLEAR_GLASS
    }
}

/**
 * Modo de iluminação do tema PureG Glass / Dia e Noite: Automático (horário solar), sempre Dia ou sempre Noite.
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
