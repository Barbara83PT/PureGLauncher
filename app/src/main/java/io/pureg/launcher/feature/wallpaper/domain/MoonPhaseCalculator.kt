package io.pureg.launcher.feature.wallpaper.domain

import java.time.Instant
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor

/**
 * Cálculo astronómico local das fases da Lua usando o mês sinódico médio.
 */
object MoonPhaseCalculator {

    const val SYNODIC_MONTH_DAYS: Double = 29.53058867
    val REFERENCE_NEW_MOON: Instant = Instant.parse("2000-01-06T18:14:00Z")

    private const val SECONDS_PER_DAY = 86_400.0
    private const val NANOS_PER_SECOND = 1_000_000_000.0

    fun calculate(instant: Instant): MoonPhaseInfo {
        val deltaSeconds = (instant.epochSecond - REFERENCE_NEW_MOON.epochSecond).toDouble() +
            (instant.nano - REFERENCE_NEW_MOON.nano).toDouble() / NANOS_PER_SECOND
        val elapsedDays = deltaSeconds / SECONDS_PER_DAY
        val moonAgeDays = ((elapsedDays % SYNODIC_MONTH_DAYS) + SYNODIC_MONTH_DAYS) % SYNODIC_MONTH_DAYS
        val phaseFraction = moonAgeDays / SYNODIC_MONTH_DAYS
        val illumination = ((1.0 - cos(2.0 * PI * phaseFraction)) / 2.0)
            .toFloat()
            .coerceIn(0f, 1f)
        val phaseIndex = floor(((phaseFraction + (1.0 / 16.0)) % 1.0) * 8.0)
            .toInt()
            .coerceIn(0, 7)
        return MoonPhaseInfo(
            moonAgeDays = moonAgeDays,
            illuminationFraction = illumination,
            moonPhaseIndex = phaseIndex,
        )
    }

    /**
     * Gera um [MoonPhaseInfo] determinístico para um índice discreto (0..7) no simulador QA.
     */
    fun infoForPhaseIndex(phaseIndex: Int): MoonPhaseInfo {
        val clamped = phaseIndex.coerceIn(0, 7)
        val fraction = clamped / 8.0
        val moonAgeDays = fraction * SYNODIC_MONTH_DAYS
        val illumination = ((1.0 - cos(2.0 * PI * fraction)) / 2.0)
            .toFloat()
            .coerceIn(0f, 1f)
        return MoonPhaseInfo(
            moonAgeDays = moonAgeDays,
            illuminationFraction = illumination,
            moonPhaseIndex = clamped,
        )
    }
}
