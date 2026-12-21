package io.pureg.launcher.feature.weather

import io.pureg.launcher.core.wallpaper.WeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class MoonPhaseCalculatorTest {

    @Test
    fun `calcula corretamente Lua Nova, Quarto Crescente, Lua Cheia e Quarto Minguante`() {
        val synodicMillis = (MoonPhaseCalculator.SYNODIC_MONTH_DAYS * 86_400_000.0).toLong()
        val ref = MoonPhaseCalculator.REFERENCE_NEW_MOON.toEpochMilli()

        val newMoon = MoonPhaseCalculator.calculate(ref, WeatherCondition.CLEAR)
        assertEquals(MoonPhase.NEW_MOON, newMoon.phase)
        assertEquals(0, newMoon.illuminationPercent)
        assertFalse(newMoon.isObscuredByClouds)

        val firstQuarter = MoonPhaseCalculator.calculate(ref + synodicMillis / 4L, WeatherCondition.CLEAR)
        assertEquals(MoonPhase.FIRST_QUARTER, firstQuarter.phase)
        assertTrue("Quarto crescente deve rondar 50%", firstQuarter.illuminationPercent in 48..52)

        val fullMoon = MoonPhaseCalculator.calculate(ref + synodicMillis / 2L, WeatherCondition.CLEAR)
        assertEquals(MoonPhase.FULL_MOON, fullMoon.phase)
        assertEquals(100, fullMoon.illuminationPercent)

        val lastQuarter = MoonPhaseCalculator.calculate(ref + (synodicMillis * 3L) / 4L, WeatherCondition.CLEAR)
        assertEquals(MoonPhase.LAST_QUARTER, lastQuarter.phase)
        assertTrue("Quarto minguante deve rondar 50%", lastQuarter.illuminationPercent in 48..52)
    }

    @Test
    fun `datas astronomicas reais recentes correspondem as fases esperadas`() {
        // Lua Nova real: 2024-01-11T11:57Z
        val jan2024New = MoonPhaseCalculator.calculate(Instant.parse("2024-01-11T12:00:00Z"))
        assertEquals(MoonPhase.NEW_MOON, jan2024New.phase)
        assertTrue(jan2024New.illuminationPercent <= 3)

        // Lua Cheia real: 2024-01-25T17:54Z
        val jan2024Full = MoonPhaseCalculator.calculate(Instant.parse("2024-01-25T18:00:00Z"))
        assertEquals(MoonPhase.FULL_MOON, jan2024Full.phase)
        assertTrue(jan2024Full.illuminationPercent >= 97)
    }

    @Test
    fun `iluminacao respeita limites 0 a 100 em todo o ciclo e datas anteriores a 2000`() {
        val base = Instant.parse("1995-03-10T00:00:00Z").toEpochMilli()
        val seenPhases = mutableSetOf<MoonPhase>()
        for (day in 0..30) {
            val info = MoonPhaseCalculator.calculate(base + day * 86_400_000L)
            assertTrue("illuminationPercent fora de 0..100", info.illuminationPercent in 0..100)
            assertTrue("moonAgeDays negativo", info.moonAgeDays >= 0.0)
            seenPhases += info.phase
        }
        assertEquals("Ciclo de 30 dias deve cobrir as 8 fases", 8, seenPhases.size)
    }

    @Test
    fun `deteta lua tapada por nuvens conforme meteorologia e nebulosidade`() {
        val now = Instant.parse("2024-01-25T18:00:00Z")
        assertFalse(MoonPhaseCalculator.calculate(now, WeatherCondition.CLEAR, cloudCoverPercent = 15).isObscuredByClouds)
        assertTrue(MoonPhaseCalculator.calculate(now, WeatherCondition.CLEAR, cloudCoverPercent = 85).isObscuredByClouds)
        assertTrue(MoonPhaseCalculator.calculate(now, WeatherCondition.CLOUDY).isObscuredByClouds)
        assertTrue(MoonPhaseCalculator.calculate(now, WeatherCondition.RAIN).isObscuredByClouds)
        assertTrue(MoonPhaseCalculator.calculate(now, WeatherCondition.FOG).isObscuredByClouds)
        assertTrue(MoonPhaseCalculator.calculate(now, WeatherCondition.STORM).isObscuredByClouds)
    }
}
