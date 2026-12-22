package io.pureg.launcher.feature.wallpaper.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NightDarkeningPolicyTest {

    @Test
    fun `durante o dia nao aplica qualquer escurecimento noturno`() {
        val day = NightDarkeningPolicy.calculate(
            isNight = false,
            condition = WeatherCondition.CLOUDY,
            cloudCoverPercent = 95,
            moonIlluminationPercent = 0,
        )
        assertFalse(day.isActive)
        assertEquals(0f, day.darkness, 0.0001f)
        assertEquals(1f, day.redGain, 0.0001f)
        assertEquals(1f, day.greenGain, 0.0001f)
        assertEquals(1f, day.blueGain, 0.0001f)
        assertEquals(0f, day.skyScrimAlpha, 0.0001f)
    }

    @Test
    fun `noite nublada ou lua nova e significativamente mais escura que noite limpa de lua cheia`() {
        val clearFullMoon = NightDarkeningPolicy.calculate(
            isNight = true,
            condition = WeatherCondition.CLEAR,
            cloudCoverPercent = 10,
            moonIlluminationPercent = 100,
        )
        val clearNewMoon = NightDarkeningPolicy.calculate(
            isNight = true,
            condition = WeatherCondition.CLEAR,
            cloudCoverPercent = 10,
            moonIlluminationPercent = 0,
        )
        val cloudyNight = NightDarkeningPolicy.calculate(
            isNight = true,
            condition = WeatherCondition.CLOUDY,
            cloudCoverPercent = 90,
            moonIlluminationPercent = 100,
        )
        val rainNight = NightDarkeningPolicy.calculate(
            isNight = true,
            condition = WeatherCondition.RAIN,
            cloudCoverPercent = 95,
            moonIlluminationPercent = 50,
        )

        assertTrue(clearFullMoon.isActive)
        assertTrue(
            "Lua Nova limpa deve ser mais escura que Lua Cheia limpa",
            clearNewMoon.darkness > clearFullMoon.darkness + 0.15f,
        )
        assertTrue(
            "Noite nublada (lua tapada) deve ser muito mais escura que Lua Cheia limpa",
            cloudyNight.darkness > clearFullMoon.darkness + 0.45f,
        )
        assertTrue(
            "Noite nublada deve manter skyScrimAlpha entre 0.40 e 0.48 para preservar a lua original",
            cloudyNight.skyScrimAlpha in 0.40f..0.48f,
        )
        assertTrue(
            "Noite de chuva deve atingir escurecimento profundo sem esmagar o reflexo prateado",
            rainNight.darkness >= 0.85f && rainNight.skyScrimAlpha in 0.44f..0.52f,
        )
        assertTrue(
            "Offsets negativos de G/B devem permanecer suaves em noites nubladas",
            cloudyNight.greenOffset >= -6f && cloudyNight.blueOffset >= -8f,
        )
    }

    @Test
    fun `escurecimento preserva canal vermelho e suaviza scrim na zona inferior das luzes quentes`() {
        val overcastNight = NightDarkeningPolicy.calculate(
            isNight = true,
            condition = WeatherCondition.CLOUDY,
            cloudCoverPercent = 90,
            moonIlluminationPercent = 20,
        )
        assertTrue("Canal vermelho preservado acima do verde", overcastNight.redGain > overcastNight.greenGain)
        assertTrue("Canal verde preservado acima do azul", overcastNight.greenGain > overcastNight.blueGain)
        assertTrue(
            "Topo/céu muito mais escuro que a zona inferior das luzes quentes",
            overcastNight.skyScrimAlpha > overcastNight.warmZoneScrimAlpha * 3f,
        )
    }
}
