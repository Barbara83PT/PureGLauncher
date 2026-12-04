package io.pureg.launcher.ui.theme

import io.pureg.launcher.feature.wallpaper.domain.DayPeriod

/**
 * Variante de vidro do tema [MenuThemeMode.LIQUID_GLASS] (**PureG Glass**):
 * - [MONOCHROME_ADAPTIVE] "Monocromo" — vidro fosco limpo e uniforme (sem efeito espelhado)
 * - [CLEAR_GLASS] "Cristal" — translucidez leve estilo tvOS com texto #181818 em cápsulas claras de Dia
 * - [OBSIDIAN_ORIGINAL] "Prisma" — reflexo cromático subtil nas arestas e contraste AAA
 */
enum class LiquidGlassVariant(val storedValue: String) {
    /** Monocromo: vidro fosco limpo e uniforme em Dia e Noite, sem reflexo metálico/espelhado. */
    MONOCHROME_ADAPTIVE("MONOCHROME_ADAPTIVE"),

    /** Cristal: translucidez leve estilo tvOS com borda luminosa 1.dp e texto #181818 em Dia. */
    CLEAR_GLASS("CLEAR_GLASS"),

    /** Prisma: vidro translúcido com reflexo cromático subtil PureG apenas nas arestas. */
    OBSIDIAN_ORIGINAL("OBSIDIAN_ORIGINAL"),
    ;

    companion object {
        fun fromStored(raw: String?): LiquidGlassVariant {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return MONOCHROME_ADAPTIVE
            entries.firstOrNull { it.storedValue.equals(trimmed, ignoreCase = true) }?.let {
                return it
            }
            return when (trimmed.uppercase()) {
                "MONOCROMO", "MONOCHROME" -> MONOCHROME_ADAPTIVE
                "CRISTAL", "CRYSTAL" -> CLEAR_GLASS
                "PRISMA", "PRISM" -> OBSIDIAN_ORIGINAL
                else -> MONOCHROME_ADAPTIVE
            }
        }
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
