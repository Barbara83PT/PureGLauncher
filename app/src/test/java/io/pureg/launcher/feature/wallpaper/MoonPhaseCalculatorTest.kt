package io.pureg.launcher.feature.wallpaper.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import kotlin.math.roundToLong

class MoonPhaseCalculatorTest {

    @Test
    fun `calcula corretamente Lua Nova de referência, quartos e Lua Cheia`() {
        val ref = MoonPhaseCalculator.REFERENCE_NEW_MOON
        val newMoon = MoonPhaseCalculator.calculate(ref)
        assertEquals(0.0, newMoon.moonAgeDays, 0.001)
        assertEquals(0f, newMoon.illuminationFraction, 0.001f)
        assertEquals(0, newMoon.moonPhaseIndex)

        val quarterSeconds = ((MoonPhaseCalculator.SYNODIC_MONTH_DAYS / 4.0) * 86_400.0).roundToLong()
        val firstQuarter = MoonPhaseCalculator.calculate(ref.plusSeconds(quarterSeconds))
        assertEquals(2, firstQuarter.moonPhaseIndex)
        assertEquals(0.5f, firstQuarter.illuminationFraction, 0.02f)

        val fullSeconds = ((MoonPhaseCalculator.SYNODIC_MONTH_DAYS / 2.0) * 86_400.0).roundToLong()
        val fullMoon = MoonPhaseCalculator.calculate(ref.plusSeconds(fullSeconds))
        assertEquals(4, fullMoon.moonPhaseIndex)
        assertEquals(1.0f, fullMoon.illuminationFraction, 0.01f)

        val thirdQuarterSeconds = ((MoonPhaseCalculator.SYNODIC_MONTH_DAYS * 0.75) * 86_400.0).roundToLong()
        val lastQuarter = MoonPhaseCalculator.calculate(ref.plusSeconds(thirdQuarterSeconds))
        assertEquals(6, lastQuarter.moonPhaseIndex)
        assertEquals(0.5f, lastQuarter.illuminationFraction, 0.02f)
    }

    @Test
    fun `normaliza corretamente datas anteriores à Lua Nova de referência`() {
        val older = Instant.parse("1995-04-12T10:00:00Z")
        val info = MoonPhaseCalculator.calculate(older)
        assertTrue(info.moonAgeDays >= 0.0)
        assertTrue(info.moonAgeDays < MoonPhaseCalculator.SYNODIC_MONTH_DAYS)
        assertTrue(info.moonPhaseIndex in 0..7)
        assertTrue(info.illuminationFraction in 0f..1f)
    }

    @Test
    fun `infoForPhaseIndex gera índices discretos e iluminação coerentes`() {
        assertEquals(0f, MoonPhaseCalculator.infoForPhaseIndex(0).illuminationFraction, 0.001f)
        assertEquals(1f, MoonPhaseCalculator.infoForPhaseIndex(4).illuminationFraction, 0.001f)
        assertEquals(0.5f, MoonPhaseCalculator.infoForPhaseIndex(2).illuminationFraction, 0.01f)
        assertEquals(7, MoonPhaseCalculator.infoForPhaseIndex(99).moonPhaseIndex)
        assertEquals(0, MoonPhaseCalculator.infoForPhaseIndex(-5).moonPhaseIndex)
    }
}
