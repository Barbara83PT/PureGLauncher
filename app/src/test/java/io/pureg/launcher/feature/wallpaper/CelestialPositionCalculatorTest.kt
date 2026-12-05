package io.pureg.launcher.feature.wallpaper.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CelestialPositionCalculatorTest {

    private val fullMoon = MoonPhaseCalculator.infoForPhaseIndex(4)
    private val newMoon = MoonPhaseCalculator.infoForPhaseIndex(0)

    @Test
    fun `arco solar segue parábola entre nascer e pôr-do-sol com temperatura de cor dinâmica`() {
        val sunrise = 6 * 60.0
        val sunset = 18 * 60.0

        val atSunrise = CelestialPositionCalculator.calculate(
            nowMinutesOfDay = sunrise,
            sunriseMinutesOfDay = sunrise,
            sunsetMinutesOfDay = sunset,
            latitude = 38.7,
            moonPhase = fullMoon,
            condition = WeatherCondition.CLEAR,
            cloudCoverPercent = 0,
        )
        assertTrue(atSunrise.sun.isVisible)
        assertEquals(CelestialPositionCalculator.ARC_MIN_X, atSunrise.sun.x, 0.001f)
        assertEquals(CelestialPositionCalculator.DEFAULT_HORIZON_Y, atSunrise.sun.y, 0.001f)
        assertEquals(0xFFFF9E44L, atSunrise.sun.colorArgb)

        val atNoon = CelestialPositionCalculator.calculate(
            nowMinutesOfDay = 12 * 60.0,
            sunriseMinutesOfDay = sunrise,
            sunsetMinutesOfDay = sunset,
            latitude = 38.7,
            moonPhase = fullMoon,
            condition = WeatherCondition.CLEAR,
            cloudCoverPercent = 0,
        )
        assertEquals(0.52f, atNoon.sun.x, 0.001f)
        assertEquals(
            CelestialPositionCalculator.DEFAULT_HORIZON_Y - CelestialPositionCalculator.DEFAULT_SUN_ARC_HEIGHT,
            atNoon.sun.y,
            0.001f,
        )
        assertEquals(0xFFFFFDF2L, atNoon.sun.colorArgb)

        val atNight = CelestialPositionCalculator.calculate(
            nowMinutesOfDay = 22 * 60.0,
            sunriseMinutesOfDay = sunrise,
            sunsetMinutesOfDay = sunset,
            latitude = 38.7,
            moonPhase = fullMoon,
            condition = WeatherCondition.CLEAR,
            cloudCoverPercent = 0,
        )
        assertFalse(atNight.sun.isVisible)
        assertEquals(0f, atNight.sun.alpha, 0.0001f)
    }

    @Test
    fun `sol e lua atenuam por nuvens e ficam ocultos com chuva, nevoeiro, neve e trovoada`() {
        val clear = CelestialPositionCalculator.calculate(
            nowMinutesOfDay = 12 * 60.0,
            sunriseMinutesOfDay = 360.0,
            sunsetMinutesOfDay = 1080.0,
            latitude = 38.7,
            moonPhase = fullMoon,
            condition = WeatherCondition.CLEAR,
            cloudCoverPercent = 0,
        )
        val partlyCloudy = CelestialPositionCalculator.calculate(
            nowMinutesOfDay = 12 * 60.0,
            sunriseMinutesOfDay = 360.0,
            sunsetMinutesOfDay = 1080.0,
            latitude = 38.7,
            moonPhase = fullMoon,
            condition = WeatherCondition.PARTLY_CLOUDY,
            cloudCoverPercent = 47,
        )
        val cloudy = CelestialPositionCalculator.calculate(
            nowMinutesOfDay = 12 * 60.0,
            sunriseMinutesOfDay = 360.0,
            sunsetMinutesOfDay = 1080.0,
            latitude = 38.7,
            moonPhase = fullMoon,
            condition = WeatherCondition.CLOUDY,
            cloudCoverPercent = 88,
        )

        assertEquals(1.0f, clear.sun.alpha, 0.01f)
        assertEquals(0.55f, partlyCloudy.sun.alpha, 0.05f)
        assertEquals(0.12f, cloudy.sun.alpha, 0.03f)

        val occludedConditions = listOf(
            WeatherCondition.FOG,
            WeatherCondition.RAIN,
            WeatherCondition.SNOW,
            WeatherCondition.STORM_DRY,
            WeatherCondition.STORM_WET,
        )
        for (cond in occludedConditions) {
            val dayResult = CelestialPositionCalculator.calculate(
                nowMinutesOfDay = 720.0,
                sunriseMinutesOfDay = 360.0,
                sunsetMinutesOfDay = 1080.0,
                latitude = 38.7,
                moonPhase = fullMoon,
                condition = cond,
                cloudCoverPercent = 90,
            )
            assertFalse("Sol devia estar oculto em $cond", dayResult.sun.isVisible)
            assertEquals(0f, dayResult.sun.alpha, 0.0001f)

            val nightResult = CelestialPositionCalculator.calculate(
                nowMinutesOfDay = 23 * 60.0,
                sunriseMinutesOfDay = 360.0,
                sunsetMinutesOfDay = 1080.0,
                latitude = 38.7,
                moonPhase = fullMoon,
                condition = cond,
                cloudCoverPercent = 90,
            )
            assertFalse("Lua devia estar oculta em $cond", nightResult.moon.isVisible)
            assertEquals(0f, nightResult.moon.alpha, 0.0001f)
        }
    }

    @Test
    fun `lua aplica atraso orbital, rotação paralática invertida entre hemisférios e oculta na Lua Nova`() {
        // Lua Cheia (~14.765d -> lag ~12h após o nascer do sol das 06:00 = nasce às 18:00 e atinge apogeu às 00:00)
        // Às 20:00 (progress ~0.167) -> rotação negativa no Norte, positiva no Sul; às 04:00 (progress ~0.833) -> invertido
        val northEarly = CelestialPositionCalculator.calculate(
            nowMinutesOfDay = 20 * 60.0,
            sunriseMinutesOfDay = 360.0,
            sunsetMinutesOfDay = 1080.0,
            latitude = 38.7,
            moonPhase = fullMoon,
            condition = WeatherCondition.CLEAR,
            cloudCoverPercent = 0,
        )
        val southEarly = CelestialPositionCalculator.calculate(
            nowMinutesOfDay = 20 * 60.0,
            sunriseMinutesOfDay = 360.0,
            sunsetMinutesOfDay = 1080.0,
            latitude = -23.5,
            moonPhase = fullMoon,
            condition = WeatherCondition.CLEAR,
            cloudCoverPercent = 0,
        )
        assertTrue(northEarly.moon.isVisible)
        assertEquals(northEarly.moon.x, southEarly.moon.x, 0.001f)
        assertEquals(0f, northEarly.moon.rotationDeg, 0.001f)
        assertEquals(0f, southEarly.moon.rotationDeg, 0.001f)

        val northLate = CelestialPositionCalculator.calculate(
            nowMinutesOfDay = 4 * 60.0,
            sunriseMinutesOfDay = 360.0,
            sunsetMinutesOfDay = 1080.0,
            latitude = 38.7,
            moonPhase = fullMoon,
            condition = WeatherCondition.CLEAR,
            cloudCoverPercent = 0,
        )
        assertTrue(northLate.moon.isVisible)
        assertEquals(0f, northLate.moon.rotationDeg, 0.001f)

        // Lua Nova oculta mesmo sob céu limpo
        val newMoonAtNoon = CelestialPositionCalculator.calculate(
            nowMinutesOfDay = 12 * 60.0,
            sunriseMinutesOfDay = 360.0,
            sunsetMinutesOfDay = 1080.0,
            latitude = 38.7,
            moonPhase = newMoon,
            condition = WeatherCondition.CLEAR,
            cloudCoverPercent = 0,
        )
        assertFalse(newMoonAtNoon.moon.isVisible)
        assertEquals(0f, newMoonAtNoon.moon.alpha, 0.0001f)
    }

    @Test
    fun `modo QA garante visibilidade de todas as fases 1 a 7 à noite e mantém Lua Nova oculta`() {
        for (phaseIdx in 1..7) {
            val info = MoonPhaseCalculator.infoForPhaseIndex(phaseIdx)
            val nightQa = CelestialPositionCalculator.calculate(
                nowMinutesOfDay = 22.5 * 60.0,
                sunriseMinutesOfDay = 360.0,
                sunsetMinutesOfDay = 1080.0,
                latitude = 38.7,
                moonPhase = info,
                condition = WeatherCondition.CLEAR,
                cloudCoverPercent = 0,
                useFixedNightArcForMoon = true,
            )
            assertTrue("Fase $phaseIdx devia estar visível à noite em modo QA", nightQa.moon.isVisible)
            assertTrue("Fase $phaseIdx devia ter alpha > 0.5", nightQa.moon.alpha > 0.5f)
            assertTrue(
                "Lua deve permanecer no arco entre colinas (${CelestialPositionCalculator.ARC_MIN_X}..${CelestialPositionCalculator.ARC_MAX_X})",
                nightQa.moon.x in CelestialPositionCalculator.ARC_MIN_X..CelestialPositionCalculator.ARC_MAX_X,
            )
        }

        val qaNewMoon = CelestialPositionCalculator.calculate(
            nowMinutesOfDay = 22.5 * 60.0,
            sunriseMinutesOfDay = 360.0,
            sunsetMinutesOfDay = 1080.0,
            latitude = 38.7,
            moonPhase = newMoon,
            condition = WeatherCondition.CLEAR,
            cloudCoverPercent = 0,
            useFixedNightArcForMoon = true,
        )
        assertFalse(qaNewMoon.moon.isVisible)
        assertEquals(0f, qaNewMoon.moon.alpha, 0.0001f)
    }

    @Test
    fun `arco celeste nasce e poe-se exatamente sobre o horizonte e colinas da paisagem`() {
        assertEquals(0.26f, CelestialPositionCalculator.ARC_MIN_X, 0.0001f)
        assertEquals(0.78f, CelestialPositionCalculator.ARC_MAX_X, 0.0001f)
        assertEquals(0.422f, CelestialPositionCalculator.DEFAULT_HORIZON_Y, 0.0001f)
        assertEquals(0.28f, CelestialPositionCalculator.DEFAULT_SUN_ARC_HEIGHT, 0.0001f)
        assertEquals(0.26f, CelestialPositionCalculator.DEFAULT_MOON_ARC_HEIGHT, 0.0001f)

        val atSunset = CelestialPositionCalculator.calculate(
            nowMinutesOfDay = 18 * 60.0,
            sunriseMinutesOfDay = 6 * 60.0,
            sunsetMinutesOfDay = 18 * 60.0,
            latitude = 38.7,
            moonPhase = fullMoon,
            condition = WeatherCondition.CLEAR,
            cloudCoverPercent = 0,
        )
        assertEquals(0.78f, atSunset.sun.x, 0.001f)
        assertEquals(0.422f, atSunset.sun.y, 0.001f)

        val fixedMoonAtMidnight = CelestialPositionCalculator.calculate(
            nowMinutesOfDay = 0.0,
            sunriseMinutesOfDay = 6 * 60.0,
            sunsetMinutesOfDay = 18 * 60.0,
            latitude = 38.7,
            moonPhase = MoonPhaseCalculator.infoForPhaseIndex(6),
            condition = WeatherCondition.CLEAR,
            cloudCoverPercent = 0,
            useFixedNightArcForMoon = true,
        )
        assertTrue(fixedMoonAtMidnight.moon.isVisible)
        assertEquals(0.52f, fixedMoonAtMidnight.moon.x, 0.01f)
        assertEquals(0.162f, fixedMoonAtMidnight.moon.y, 0.01f)
    }
}
