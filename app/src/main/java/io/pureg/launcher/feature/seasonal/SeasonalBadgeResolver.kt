package io.pureg.launcher.feature.seasonal

import java.time.LocalDate
import java.time.Month
import java.util.Locale

/**
 * Os 15 detalhes sazonais 100% offline suportados no separador «Início» da barra superior.
 */
enum class SeasonalBadge {
    CHRISTMAS,
    NEW_YEAR,
    LUNAR_NEW_YEAR,
    EASTER,
    HALLOWEEN,
    VALENTINES,
    CARNIVAL,
    WOMENS_DAY,
    EARTH_DAY,
    MOON_DAY,
    PERSEIDS,
    SPRING,
    SUMMER,
    AUTUMN,
    WINTER,
}

/**
 * Motor sazonal 100% offline que resolve qual o detalhe discreto ativo para uma data,
 * latitude (hemisfério automático) e idioma/locale.
 */
object SeasonalBadgeResolver {

    private val LUNAR_NEW_YEAR_DATES: Map<Int, LocalDate> = mapOf(
        2026 to LocalDate.of(2026, Month.FEBRUARY, 17),
        2027 to LocalDate.of(2027, Month.FEBRUARY, 6),
        2028 to LocalDate.of(2028, Month.JANUARY, 26),
        2029 to LocalDate.of(2029, Month.FEBRUARY, 13),
        2030 to LocalDate.of(2030, Month.FEBRUARY, 3),
        2031 to LocalDate.of(2031, Month.JANUARY, 23),
        2032 to LocalDate.of(2032, Month.FEBRUARY, 11),
        2033 to LocalDate.of(2033, Month.JANUARY, 31),
        2034 to LocalDate.of(2034, Month.FEBRUARY, 19),
        2035 to LocalDate.of(2035, Month.FEBRUARY, 8),
        2036 to LocalDate.of(2036, Month.JANUARY, 28),
        2037 to LocalDate.of(2037, Month.FEBRUARY, 15),
        2038 to LocalDate.of(2038, Month.FEBRUARY, 4),
        2039 to LocalDate.of(2039, Month.JANUARY, 24),
        2040 to LocalDate.of(2040, Month.FEBRUARY, 12),
    )

    /**
     * Resolve o detalhe sazonal ativo para [date], [latitude] e [localeTag],
     * respeitando a ordem de prioridade e a inversão de estações no Hemisfério Sul.
     */
    fun resolve(
        date: LocalDate,
        latitude: Double? = null,
        localeTag: String = "",
    ): SeasonalBadge? {
        val month = date.month
        val day = date.dayOfMonth

        // 1. Natal: 15 – 26 Dez
        if (month == Month.DECEMBER && day in 15..26) {
            return SeasonalBadge.CHRISTMAS
        }

        // 2. Ano Novo: 31 Dez – 2 Jan
        if ((month == Month.DECEMBER && day == 31) || (month == Month.JANUARY && day in 1..2)) {
            return SeasonalBadge.NEW_YEAR
        }

        // 3. Ano Novo Lunar: dia da data + 2 dias seguintes, apenas em locales zh / ko / vi
        if (isLunarNewYearLocale(localeTag)) {
            val lnyStart = LUNAR_NEW_YEAR_DATES[date.year]
            if (lnyStart != null && !date.isBefore(lnyStart) && !date.isAfter(lnyStart.plusDays(2))) {
                return SeasonalBadge.LUNAR_NEW_YEAR
            }
        }

        val easterSunday = computeEasterSunday(date.year)

        // 4. Páscoa: Sexta-feira Santa até Domingo de Páscoa
        val goodFriday = easterSunday.minusDays(2)
        if (!date.isBefore(goodFriday) && !date.isAfter(easterSunday)) {
            return SeasonalBadge.EASTER
        }

        // 5. Halloween: 29 – 31 Out
        if (month == Month.OCTOBER && day in 29..31) {
            return SeasonalBadge.HALLOWEEN
        }

        // 6. Dia dos Namorados: 13 – 14 Fev
        if (month == Month.FEBRUARY && day in 13..14) {
            return SeasonalBadge.VALENTINES
        }

        // 7. Carnaval: Domingo a Terça-feira de Carnaval (49 a 47 dias antes da Páscoa)
        val carnivalStart = easterSunday.minusDays(49)
        val carnivalEnd = easterSunday.minusDays(47)
        if (!date.isBefore(carnivalStart) && !date.isAfter(carnivalEnd)) {
            return SeasonalBadge.CARNIVAL
        }

        // 8. Dia Internacional da Mulher: 8 Mar
        if (month == Month.MARCH && day == 8) {
            return SeasonalBadge.WOMENS_DAY
        }

        // 9. Dia da Terra: 22 Abr
        if (month == Month.APRIL && day == 22) {
            return SeasonalBadge.EARTH_DAY
        }

        // 10. Dia Internacional da Lua: 20 Jul
        if (month == Month.JULY && day == 20) {
            return SeasonalBadge.MOON_DAY
        }

        // 11. Perseidas: 12 – 13 Ago
        if (month == Month.AUGUST && day in 12..13) {
            return SeasonalBadge.PERSEIDS
        }

        // 12–15. Estações do Ano (com inversão automática para Hemisfério Sul)
        val isSouthernHemisphere = latitude != null && latitude < 0.0
        return when {
            month == Month.MARCH && day in 20..22 ->
                if (isSouthernHemisphere) SeasonalBadge.AUTUMN else SeasonalBadge.SPRING
            month == Month.JUNE && day in 21..23 ->
                if (isSouthernHemisphere) SeasonalBadge.WINTER else SeasonalBadge.SUMMER
            month == Month.SEPTEMBER && day in 22..24 ->
                if (isSouthernHemisphere) SeasonalBadge.SPRING else SeasonalBadge.AUTUMN
            month == Month.DECEMBER && day in 27..29 ->
                if (isSouthernHemisphere) SeasonalBadge.SUMMER else SeasonalBadge.WINTER
            else -> null
        }
    }

    /**
     * Algoritmo gregoriano anónimo (Meeus / Jones / Butcher) para o Domingo de Páscoa.
     */
    fun computeEasterSunday(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = ((h + l - 7 * m + 114) % 31) + 1
        return LocalDate.of(year, month, day)
    }

    fun isLunarNewYearLocale(localeTag: String): Boolean {
        val normalized = localeTag.trim().lowercase(Locale.ROOT)
        return normalized.startsWith("zh") ||
            normalized.startsWith("ko") ||
            normalized.startsWith("vi")
    }
}
