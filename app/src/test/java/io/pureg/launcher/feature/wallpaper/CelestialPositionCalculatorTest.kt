package io.pureg.launcher.feature.wallpaper.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CelestialPositionCalculatorTest {

    private val fullMoon = MoonPhaseCalculator.infoForPhaseIndex(4)
    private val newMoon = MoonPhaseCalculator.infoForPhaseIndex(0)

    private fun calculateAt(
        nowMinutesOfDay: Double,
        sunriseMinutesOfDay: Double = 6 * 60.0,
        sunsetMinutesOfDay: Double = 18 * 60.0,
        latitude: Double = 38.7,
        moonPhase: MoonPhaseInfo = fullMoon,
        condition: WeatherCondition = WeatherCondition.CLEAR,
        cloudCoverPercent: Int = 0,
        useFixedNightArcForMoon: Boolean = false,
    ): CelestialState = CelestialPositionCalculator.calculate(
        nowMinutesOfDay = nowMinutesOfDay,
        sunriseMinutesOfDay = sunriseMinutesOfDay,
        sunsetMinutesOfDay = sunsetMinutesOfDay,
        latitude = latitude,
        moonPhase = moonPhase,
        condition = condition,
        cloudCoverPercent = cloudCoverPercent,
        useFixedNightArcForMoon = useFixedNightArcForMoon,
    )

    @Test
    fun `sol ocupa 5 patamares fixos discretos entre nascer e pôr-do-sol`() {
        val sunrise = 6 * 60.0
        val sunset = 18 * 60.0

        fun sunAt(progress: Double) = calculateAt(
            nowMinutesOfDay = sunrise + progress * (sunset - sunrise),
            sunriseMinutesOfDay = sunrise,
            sunsetMinutesOfDay = sunset,
        ).sun

        // 1. Nascer do sol (baixo-esquerda, luz dourada/âmbar rasante)
        val rise = sunAt(0.05)
        assertEquals(CelestialStage.RISE, rise.stage)
        assertEquals(CelestialPositionCalculator.ARC_MIN_X, rise.x, 0.001f)
        assertEquals(CelestialPositionCalculator.DEFAULT_HORIZON_Y, rise.y, 0.001f)
        assertEquals(0xFFFF9E44L, rise.colorArgb)
        assertTrue(rise.isVisible)

        // 2. Meio da manhã (subida média-esquerda, luz quente suave)
        val early = sunAt(0.25)
        assertEquals(CelestialStage.EARLY, early.stage)
        assertEquals(
            CelestialPositionCalculator.stageSlotX(CelestialStage.EARLY),
            early.x,
            0.001f,
        )
        assertEquals(
            CelestialPositionCalculator.stageSlotY(CelestialStage.EARLY, CelestialPositionCalculator.DEFAULT_SUN_ARC_HEIGHT),
            early.y,
            0.001f,
        )

        // 3. Meio-dia (alto-centro, luz solar brilhante e limpa)
        val zenith = sunAt(0.50)
        assertEquals(CelestialStage.ZENITH, zenith.stage)
        assertEquals(0.52f, zenith.x, 0.001f)
        assertEquals(
            CelestialPositionCalculator.DEFAULT_HORIZON_Y - CelestialPositionCalculator.DEFAULT_SUN_ARC_HEIGHT,
            zenith.y,
            0.001f,
        )
        assertTrue(zenith.y >= 0.220f)
        assertEquals(0xFFFFF5D6L, zenith.colorArgb)

        // 4. Meio da tarde (descida média-direita, luz dourada morna)
        val late = sunAt(0.75)
        assertEquals(CelestialStage.LATE, late.stage)
        assertEquals(
            CelestialPositionCalculator.stageSlotX(CelestialStage.LATE),
            late.x,
            0.001f,
        )
        assertEquals(
            CelestialPositionCalculator.stageSlotY(CelestialStage.LATE, CelestialPositionCalculator.DEFAULT_SUN_ARC_HEIGHT),
            late.y,
            0.001f,
        )

        // 5. Pôr do sol (baixo-direita, luz laranja/dourada intensa)
        val set = sunAt(0.95)
        assertEquals(CelestialStage.SET, set.stage)
        assertEquals(CelestialPositionCalculator.ARC_MAX_X, set.x, 0.001f)
        assertEquals(CelestialPositionCalculator.DEFAULT_HORIZON_Y, set.y, 0.001f)
    }

    @Test
    fun `dentro do mesmo patamar a posição é estável sem deriva contínua`() {
        val earlyA = calculateAt(nowMinutesOfDay = 9 * 60.0).sun // progress 0.25 -> EARLY
        val earlyB = calculateAt(nowMinutesOfDay = 10 * 60.0 + 24.0).sun // progress 0.3667 -> EARLY
        assertEquals(earlyA.stage, earlyB.stage)
        assertEquals(earlyA.x, earlyB.x, 0.0001f)
        assertEquals(earlyA.y, earlyB.y, 0.0001f)

        val zenithA = calculateAt(nowMinutesOfDay = 11 * 60.0).sun // progress 0.4167 -> ZENITH
        val zenithB = calculateAt(nowMinutesOfDay = 13 * 60.0).sun // progress 0.5833 -> ZENITH
        assertEquals(zenithA.stage, zenithB.stage)
        assertEquals(zenithA.x, zenithB.x, 0.0001f)
        assertEquals(zenithA.y, zenithB.y, 0.0001f)
    }

    @Test
    fun `mapeamento de patamar por progresso é determinístico nas fronteiras`() {
        assertEquals(CelestialStage.RISE, CelestialStage.fromProgress(0.0f))
        assertEquals(CelestialStage.RISE, CelestialStage.fromProgress(0.17f))
        assertEquals(CelestialStage.EARLY, CelestialStage.fromProgress(0.18f))
        assertEquals(CelestialStage.EARLY, CelestialStage.fromProgress(0.39f))
        assertEquals(CelestialStage.ZENITH, CelestialStage.fromProgress(0.40f))
        assertEquals(CelestialStage.LATE, CelestialStage.fromProgress(0.60f))
        assertEquals(CelestialStage.SET, CelestialStage.fromProgress(0.82f))
        assertEquals(CelestialStage.SET, CelestialStage.fromProgress(1.0f))
        assertEquals(CelestialStage.RISE, CelestialStage.fromProgress(-0.2f))
    }

    @Test
    fun `sol e lua atenuam por nuvens e ficam ocultos com chuva, nevoeiro, neve e trovoada`() {
        val clear = calculateAt(nowMinutesOfDay = 12 * 60.0, cloudCoverPercent = 0)
        val partlyCloudy = calculateAt(
            nowMinutesOfDay = 12 * 60.0,
            condition = WeatherCondition.PARTLY_CLOUDY,
            cloudCoverPercent = 47,
        )
        val cloudy = calculateAt(
            nowMinutesOfDay = 12 * 60.0,
            condition = WeatherCondition.CLOUDY,
            cloudCoverPercent = 88,
        )

        assertEquals(1.0f, clear.sun.alpha, 0.01f)
        assertEquals(0.688f, partlyCloudy.sun.alpha, 0.03f)
        assertEquals(0.22f, cloudy.sun.alpha, 0.03f)

        val occludedConditions = listOf(
            WeatherCondition.FOG,
            WeatherCondition.RAIN,
            WeatherCondition.SNOW,
            WeatherCondition.STORM_DRY,
            WeatherCondition.STORM_WET,
        )
        for (cond in occludedConditions) {
            val dayResult = calculateAt(
                nowMinutesOfDay = 720.0,
                condition = cond,
                cloudCoverPercent = 90,
            )
            assertFalse("Sol devia estar oculto em $cond", dayResult.sun.isVisible)
            assertEquals(0f, dayResult.sun.alpha, 0.0001f)

            val nightResult = calculateAt(
                nowMinutesOfDay = 23 * 60.0,
                condition = cond,
                cloudCoverPercent = 90,
            )
            assertFalse("Lua devia estar oculta em $cond", nightResult.moon.isVisible)
            assertEquals(0f, nightResult.moon.alpha, 0.0001f)
        }
    }

    @Test
    fun `lua ocupa 5 patamares fixos durante a noite preservando as fases reais`() {
        val sunrise = 6 * 60.0
        val sunset = 18 * 60.0

        fun moonAt(nowMinutes: Double, phaseIdx: Int) = calculateAt(
            nowMinutesOfDay = nowMinutes,
            sunriseMinutesOfDay = sunrise,
            sunsetMinutesOfDay = sunset,
            moonPhase = MoonPhaseCalculator.infoForPhaseIndex(phaseIdx),
            useFixedNightArcForMoon = true,
        ).moon

        val rise = moonAt(18 * 60.0 + 30.0, 4)
        assertEquals(CelestialStage.RISE, rise.stage)
        assertEquals(CelestialPositionCalculator.ARC_MIN_X, rise.x, 0.001f)
        assertEquals(CelestialPositionCalculator.DEFAULT_MOON_HORIZON_Y, rise.y, 0.001f)
        assertEquals(4, rise.phaseIndex)
        assertEquals(0.80f, rise.alpha, 0.001f)

        val early = moonAt(20 * 60.0, 3)
        assertEquals(CelestialStage.EARLY, early.stage)
        assertEquals(CelestialPositionCalculator.stageSlotX(CelestialStage.EARLY), early.x, 0.001f)
        assertEquals(
            CelestialPositionCalculator.stageSlotY(
                CelestialStage.EARLY,
                CelestialPositionCalculator.DEFAULT_MOON_ARC_HEIGHT,
                CelestialPositionCalculator.DEFAULT_MOON_HORIZON_Y,
            ),
            early.y,
            0.001f,
        )

        val zenith = moonAt(0.0, 4)
        assertEquals(CelestialStage.ZENITH, zenith.stage)
        assertEquals(0.52f, zenith.x, 0.001f)
        assertEquals(0.198f, zenith.y, 0.001f)
        assertTrue(zenith.y >= 0.195f)

        val late = moonAt(3 * 60.0, 6)
        assertEquals(CelestialStage.LATE, late.stage)
        assertEquals(CelestialPositionCalculator.stageSlotX(CelestialStage.LATE), late.x, 0.001f)
        assertEquals(0.224f, late.y, 0.001f)

        val setBeforeSunrise = moonAt(5 * 60.0, 5)
        assertEquals(CelestialStage.SET, setBeforeSunrise.stage)
        assertEquals(CelestialPositionCalculator.ARC_MAX_X, setBeforeSunrise.x, 0.001f)
        assertEquals(CelestialPositionCalculator.DEFAULT_MOON_HORIZON_Y, setBeforeSunrise.y, 0.001f)
        assertEquals(0.80f, setBeforeSunrise.alpha, 0.001f)

        val setAtSunrise = moonAt(6 * 60.0, 5)
        assertEquals(CelestialStage.SET, setAtSunrise.stage)
        assertEquals(0.52f, setAtSunrise.alpha, 0.001f) // 0.80f * 0.65f (Sol no horizonte)
    }

    @Test
    fun `lua mantém rotação fixa, simetria entre hemisférios e ocultação na Lua Nova`() {
        // Lua Cheia (~14.765d -> lag ~12h após o nascer do sol das 06:00 = nasce às 18:00)
        // Às 20:00 (progress ~0.167) -> patamar EARLY no Norte e no Sul; às 04:00 (progress ~0.833) -> SET
        val northEarly = calculateAt(nowMinutesOfDay = 20 * 60.0)
        val southEarly = calculateAt(nowMinutesOfDay = 20 * 60.0, latitude = -23.5)
        assertTrue(northEarly.moon.isVisible)
        assertEquals(northEarly.moon.x, southEarly.moon.x, 0.001f)
        assertEquals(0f, northEarly.moon.rotationDeg, 0.001f)
        assertEquals(0f, southEarly.moon.rotationDeg, 0.001f)

        val northLate = calculateAt(nowMinutesOfDay = 4 * 60.0)
        assertTrue(northLate.moon.isVisible)
        assertEquals(0f, northLate.moon.rotationDeg, 0.001f)

        // Lua Nova oculta mesmo sob céu limpo
        val newMoonAtNoon = calculateAt(nowMinutesOfDay = 12 * 60.0, moonPhase = newMoon)
        assertFalse(newMoonAtNoon.moon.isVisible)
        assertEquals(0f, newMoonAtNoon.moon.alpha, 0.0001f)
    }

    @Test
    fun `modo QA garante visibilidade de todas as fases 1 a 7 à noite e mantém Lua Nova oculta`() {
        for (phaseIdx in 1..7) {
            val info = MoonPhaseCalculator.infoForPhaseIndex(phaseIdx)
            val nightQa = calculateAt(
                nowMinutesOfDay = 22.5 * 60.0,
                moonPhase = info,
                useFixedNightArcForMoon = true,
            )
            assertTrue("Fase $phaseIdx devia estar visível à noite em modo QA", nightQa.moon.isVisible)
            assertTrue("Fase $phaseIdx devia ter alpha > 0.5", nightQa.moon.alpha > 0.5f)
            assertTrue(
                "Lua deve permanecer no arco entre colinas (${CelestialPositionCalculator.ARC_MIN_X}..${CelestialPositionCalculator.ARC_MAX_X})",
                nightQa.moon.x in CelestialPositionCalculator.ARC_MIN_X..CelestialPositionCalculator.ARC_MAX_X,
            )
        }

        val qaNewMoon = calculateAt(
            nowMinutesOfDay = 22.5 * 60.0,
            moonPhase = newMoon,
            useFixedNightArcForMoon = true,
        )
        assertFalse(qaNewMoon.moon.isVisible)
        assertEquals(0f, qaNewMoon.moon.alpha, 0.0001f)
    }

    @Test
    fun `arco celeste permanece totalmente livre no ceu da sky_mask com forma de arco natural`() {
        assertEquals(0.36f, CelestialPositionCalculator.ARC_MIN_X, 0.0001f)
        assertEquals(0.68f, CelestialPositionCalculator.ARC_MAX_X, 0.0001f)
        assertEquals(0.52f, CelestialPositionCalculator.ARC_CENTER_X, 0.0001f)
        assertEquals(0.44f, CelestialPositionCalculator.MID_STAGE_X, 0.0001f)
        assertEquals(0.260f, CelestialPositionCalculator.DEFAULT_HORIZON_Y, 0.0001f)
        assertEquals(0.250f, CelestialPositionCalculator.DEFAULT_MOON_HORIZON_Y, 0.0001f)
        assertEquals(0.040f, CelestialPositionCalculator.DEFAULT_SUN_ARC_HEIGHT, 0.0001f)
        assertEquals(0.052f, CelestialPositionCalculator.DEFAULT_MOON_ARC_HEIGHT, 0.0001f)

        // Slots fixos dos 5 patamares centrados no céu aberto entre a montanha e a cabana
        assertEquals(0.36f, CelestialPositionCalculator.stageSlotX(CelestialStage.RISE), 0.0001f)
        assertEquals(0.44f, CelestialPositionCalculator.stageSlotX(CelestialStage.EARLY), 0.0001f)
        assertEquals(0.52f, CelestialPositionCalculator.stageSlotX(CelestialStage.ZENITH), 0.0001f)
        assertEquals(0.60f, CelestialPositionCalculator.stageSlotX(CelestialStage.LATE), 0.0001f)
        assertEquals(0.68f, CelestialPositionCalculator.stageSlotX(CelestialStage.SET), 0.0001f)

        val atSunset = calculateAt(nowMinutesOfDay = 18 * 60.0)
        assertEquals(0.68f, atSunset.sun.x, 0.001f)
        assertEquals(0.260f, atSunset.sun.y, 0.001f)
        assertEquals(0.80f, atSunset.sun.alpha, 0.001f)

        val fixedMoonAtMidnight = calculateAt(
            nowMinutesOfDay = 0.0,
            moonPhase = MoonPhaseCalculator.infoForPhaseIndex(6),
            useFixedNightArcForMoon = true,
        )
        assertTrue(fixedMoonAtMidnight.moon.isVisible)
        assertEquals(0.52f, fixedMoonAtMidnight.moon.x, 0.01f)
        assertEquals(0.198f, fixedMoonAtMidnight.moon.y, 0.01f)
    }

    @Test
    fun `lua as 18h25 WET em Montijo fica visivel e nitida no patamar RISE`() {
        val clear = calculateAt(
            nowMinutesOfDay = 18 * 60.0 + 25.0,
            sunriseMinutesOfDay = 7 * 60.0 + 52.0,
            sunsetMinutesOfDay = 17 * 60.0 + 20.0,
            moonPhase = fullMoon,
            condition = WeatherCondition.CLEAR,
            cloudCoverPercent = 10,
            useFixedNightArcForMoon = true,
        )
        assertEquals(CelestialStage.RISE, clear.moon.stage)
        assertTrue(clear.moon.isVisible)
        assertEquals(0.36f, clear.moon.x, 0.001f)
        assertEquals(0.250f, clear.moon.y, 0.001f)
        assertEquals(0.752f, clear.moon.alpha, 0.002f)

        val partly = calculateAt(
            nowMinutesOfDay = 18 * 60.0 + 25.0,
            sunriseMinutesOfDay = 7 * 60.0 + 52.0,
            sunsetMinutesOfDay = 17 * 60.0 + 20.0,
            moonPhase = fullMoon,
            condition = WeatherCondition.PARTLY_CLOUDY,
            cloudCoverPercent = 45,
            useFixedNightArcForMoon = true,
        )
        assertEquals(CelestialStage.RISE, partly.moon.stage)
        assertTrue(partly.moon.isVisible)
        assertEquals(0.560f, partly.moon.alpha, 0.002f)
    }
}
