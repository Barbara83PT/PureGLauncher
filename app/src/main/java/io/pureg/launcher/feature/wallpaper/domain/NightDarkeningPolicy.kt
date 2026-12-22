package io.pureg.launcher.feature.wallpaper.domain

import androidx.compose.runtime.Immutable
import kotlin.math.max

/**
 * Parâmetros puros de escurecimento noturno seletivo aplicados durante a pré-composição
 * (bake único em background) do wallpaper dinâmico:
 * - Reduz mais os canais verde/azul (`greenGain`, `blueGain`) e aplica um gradiente noturno
 *   profundo no céu/paisagem (`skyScrimAlpha`), garantindo noite fechada real sob nuvens ou Lua Nova;
 * - Preserva relativamente o canal vermelho (`redGain`) e suaviza o scrim na zona inferior
 *   (`warmZoneScrimAlpha`) para manter o brilho quente das luzes da casa, escadas e fogueira.
 */
@Immutable
data class NightDarkeningProfile(
    val darkness: Float,
    val redGain: Float,
    val greenGain: Float,
    val blueGain: Float,
    val greenOffset: Float,
    val blueOffset: Float,
    val skyScrimAlpha: Float,
    val midScrimAlpha: Float,
    val warmZoneScrimAlpha: Float,
) {
    val isActive: Boolean
        get() = darkness > 0.01f

    companion object {
        val NONE = NightDarkeningProfile(
            darkness = 0f,
            redGain = 1f,
            greenGain = 1f,
            blueGain = 1f,
            greenOffset = 0f,
            blueOffset = 0f,
            skyScrimAlpha = 0f,
            midScrimAlpha = 0f,
            warmZoneScrimAlpha = 0f,
        )
    }
}

/**
 * Política pura e testável de escurecimento noturno realista modulada por meteorologia,
 * cobertura de nuvens e percentagem de iluminação lunar.
 */
object NightDarkeningPolicy {

    fun calculate(
        isNight: Boolean,
        condition: WeatherCondition,
        cloudCoverPercent: Int,
        moonIlluminationPercent: Int,
    ): NightDarkeningProfile {
        if (!isNight) return NightDarkeningProfile.NONE

        val weatherDarkFactor = when (condition) {
            WeatherCondition.STORM_WET,
            WeatherCondition.STORM_DRY,
            -> 0.95f
            WeatherCondition.RAIN,
            WeatherCondition.FOG,
            -> 0.90f
            WeatherCondition.CLOUDY -> 0.85f
            WeatherCondition.SNOW -> 0.78f
            WeatherCondition.PARTLY_CLOUDY -> 0.48f
            WeatherCondition.CLEAR -> 0.24f
        }
        val cloudNorm = cloudCoverPercent.coerceIn(0, 100) / 100f
        val effectiveCover = max(weatherDarkFactor, cloudNorm * 0.90f).coerceIn(0f, 1f)

        val moonNorm = moonIlluminationPercent.coerceIn(0, 100) / 100f
        // Quando o céu está nublado/tapado, a luz lunar praticamente não ilumina o ambiente.
        val moonContribution = moonNorm * (1f - effectiveCover) * 0.35f

        val darkness = (0.38f + 0.56f * effectiveCover - moonContribution).coerceIn(0.26f, 0.96f)

        // Atenuação calibrada para manter a noite genuinamente escura preservando o brilho
        // prateado da lua original entre nuvens e o seu reflexo natural na baía.
        val redGain = (1f - 0.28f * darkness).coerceIn(0.68f, 1f)
        val greenGain = (1f - 0.38f * darkness).coerceIn(0.58f, 1f)
        val blueGain = (1f - 0.44f * darkness).coerceIn(0.52f, 1f)
        val greenOffset = -5f * darkness
        val blueOffset = -8f * darkness

        val skyScrimAlpha = (0.54f * darkness).coerceIn(0f, 0.54f)
        val midScrimAlpha = (skyScrimAlpha * 0.52f).coerceIn(0f, 0.30f)
        val warmZoneScrimAlpha = (skyScrimAlpha * 0.16f).coerceIn(0f, 0.10f)

        return NightDarkeningProfile(
            darkness = darkness,
            redGain = redGain,
            greenGain = greenGain,
            blueGain = blueGain,
            greenOffset = greenOffset,
            blueOffset = blueOffset,
            skyScrimAlpha = skyScrimAlpha,
            midScrimAlpha = midScrimAlpha,
            warmZoneScrimAlpha = warmZoneScrimAlpha,
        )
    }
}
