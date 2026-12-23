package io.pureg.launcher.ui.theme

import io.pureg.launcher.feature.wallpaper.domain.DayPeriod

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
