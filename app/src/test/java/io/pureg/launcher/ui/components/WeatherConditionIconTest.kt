package io.pureg.launcher.ui.components

import io.pureg.launcher.core.wallpaper.WeatherCondition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class WeatherConditionIconTest {

    @Test
    fun `ceu limpo distingue sol de dia e lua a noite`() {
        assertEquals(
            WeatherGlyphKind.SUN,
            resolveWeatherGlyphKind(WeatherCondition.CLEAR, isNight = false),
        )
        assertEquals(
            WeatherGlyphKind.MOON,
            resolveWeatherGlyphKind(WeatherCondition.CLEAR, isNight = true),
        )
    }

    @Test
    fun `nublado e restantes condicoes nunca mostram sol nem de dia nem a noite`() {
        val expected = mapOf(
            WeatherCondition.CLOUDY to WeatherGlyphKind.CLOUD,
            WeatherCondition.FOG to WeatherGlyphKind.FOG,
            WeatherCondition.RAIN to WeatherGlyphKind.RAIN,
            WeatherCondition.SNOW to WeatherGlyphKind.SNOW,
            WeatherCondition.STORM to WeatherGlyphKind.STORM,
        )
        for ((condition, glyph) in expected) {
            for (isNight in listOf(false, true)) {
                val resolved = resolveWeatherGlyphKind(condition, isNight = isNight)
                assertEquals("Condição $condition (isNight=$isNight)", glyph, resolved)
                assertNotEquals(WeatherGlyphKind.SUN, resolved)
            }
        }
    }
}
