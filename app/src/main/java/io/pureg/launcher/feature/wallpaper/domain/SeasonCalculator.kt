package io.pureg.launcher.feature.wallpaper.domain

import java.time.LocalDate
import java.time.MonthDay

/**
 * Calcula a estação astronómica do ano com base na data civil e no hemisfério da localização.
 */
object SeasonCalculator {

    private val SPRING_START = MonthDay.of(3, 20)
    private val SUMMER_START = MonthDay.of(6, 21)
    private val AUTUMN_START = MonthDay.of(9, 23)
    private val WINTER_START = MonthDay.of(12, 21)
    private val CHRISTMAS_START = MonthDay.of(12, 1)
    private val EPIPHANY_END = MonthDay.of(1, 6)

    /**
     * Devolve `true` durante a época natalícia configurada: de 1 de dezembro
     * até ao Dia de Reis (6 de janeiro), inclusive.
     */
    fun isChristmasPeriod(date: LocalDate): Boolean {
        val md = MonthDay.from(date)
        return !md.isBefore(CHRISTMAS_START) || !md.isAfter(EPIPHANY_END)
    }

    fun calculate(date: LocalDate, latitude: Double): Season {
        val md = MonthDay.from(date)
        val northernSeason = when {
            !md.isBefore(SPRING_START) && md.isBefore(SUMMER_START) -> Season.SPRING
            !md.isBefore(SUMMER_START) && md.isBefore(AUTUMN_START) -> Season.SUMMER
            !md.isBefore(AUTUMN_START) && md.isBefore(WINTER_START) -> Season.AUTUMN
            else -> Season.WINTER
        }
        if (latitude >= 0.0) {
            return northernSeason
        }
        return when (northernSeason) {
            Season.SPRING -> Season.AUTUMN
            Season.SUMMER -> Season.WINTER
            Season.AUTUMN -> Season.SPRING
            Season.WINTER -> Season.SUMMER
        }
    }
}
