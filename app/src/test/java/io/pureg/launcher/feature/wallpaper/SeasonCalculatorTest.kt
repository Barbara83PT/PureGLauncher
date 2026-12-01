package io.pureg.launcher.feature.wallpaper.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class SeasonCalculatorTest {

    @Test
    fun `respeita datas astronómicas exatas no Hemisfério Norte incluindo equador`() {
        val latitudes = listOf(0.0, 38.7223, 64.1466)
        for (lat in latitudes) {
            assertEquals(Season.WINTER, SeasonCalculator.calculate(LocalDate.of(2026, 3, 19), lat))
            assertEquals(Season.SPRING, SeasonCalculator.calculate(LocalDate.of(2026, 3, 20), lat))
            assertEquals(Season.SPRING, SeasonCalculator.calculate(LocalDate.of(2026, 6, 20), lat))
            assertEquals(Season.SUMMER, SeasonCalculator.calculate(LocalDate.of(2026, 6, 21), lat))
            assertEquals(Season.SUMMER, SeasonCalculator.calculate(LocalDate.of(2026, 9, 22), lat))
            assertEquals(Season.AUTUMN, SeasonCalculator.calculate(LocalDate.of(2026, 9, 23), lat))
            assertEquals(Season.AUTUMN, SeasonCalculator.calculate(LocalDate.of(2026, 12, 20), lat))
            assertEquals(Season.WINTER, SeasonCalculator.calculate(LocalDate.of(2026, 12, 21), lat))
            assertEquals(Season.WINTER, SeasonCalculator.calculate(LocalDate.of(2026, 1, 15), lat))
        }
    }

    @Test
    fun `inverte estações corretamente no Hemisfério Sul`() {
        val lat = -23.5505
        assertEquals(Season.SUMMER, SeasonCalculator.calculate(LocalDate.of(2026, 3, 19), lat))
        assertEquals(Season.AUTUMN, SeasonCalculator.calculate(LocalDate.of(2026, 3, 20), lat))
        assertEquals(Season.AUTUMN, SeasonCalculator.calculate(LocalDate.of(2026, 6, 20), lat))
        assertEquals(Season.WINTER, SeasonCalculator.calculate(LocalDate.of(2026, 6, 21), lat))
        assertEquals(Season.WINTER, SeasonCalculator.calculate(LocalDate.of(2026, 9, 22), lat))
        assertEquals(Season.SPRING, SeasonCalculator.calculate(LocalDate.of(2026, 9, 23), lat))
        assertEquals(Season.SPRING, SeasonCalculator.calculate(LocalDate.of(2026, 12, 20), lat))
        assertEquals(Season.SUMMER, SeasonCalculator.calculate(LocalDate.of(2026, 12, 21), lat))
    }
}
