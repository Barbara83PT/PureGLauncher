package io.pureg.launcher.feature.weather

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import io.pureg.launcher.R
import io.pureg.launcher.core.wallpaper.WeatherCondition
import java.time.Instant
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * As 8 fases principais do ciclo sinódico lunar.
 */
enum class MoonPhase(
    val phaseIndex: Int,
    @StringRes val labelRes: Int,
) {
    NEW_MOON(0, R.string.dw_moon_new),
    WAXING_CRESCENT(1, R.string.dw_moon_waxing_crescent),
    FIRST_QUARTER(2, R.string.dw_moon_first_quarter),
    WAXING_GIBBOUS(3, R.string.dw_moon_waxing_gibbous),
    FULL_MOON(4, R.string.dw_moon_full),
    WANING_GIBBOUS(5, R.string.dw_moon_waning_gibbous),
    LAST_QUARTER(6, R.string.dw_moon_last_quarter),
    WANING_CRESCENT(7, R.string.dw_moon_waning_crescent),
    ;

    val isWaxing: Boolean
        get() = phaseIndex in 1..3

    val isWaning: Boolean
        get() = phaseIndex in 5..7

    companion object {
        fun fromIndex(index: Int): MoonPhase =
            entries.firstOrNull { it.phaseIndex == index.coerceIn(0, 7) } ?: NEW_MOON
    }
}

/**
 * Estado lunar calculado localmente (offline) a partir do instante UTC e da meteorologia atual.
 */
@Immutable
data class MoonWeatherInfo(
    val phase: MoonPhase,
    val illuminationPercent: Int,
    val isObscuredByClouds: Boolean,
    val moonAgeDays: Double,
) {
    val illuminationFraction: Float
        get() = (illuminationPercent.coerceIn(0, 100) / 100f)
}

/**
 * Motor astronómico offline das fases da Lua usando o mês sinódico médio (`29.53058867` dias)
 * a partir da Lua Nova de referência `2000-01-06T18:14:00Z`.
 */
object MoonPhaseCalculator {

    const val SYNODIC_MONTH_DAYS: Double = 29.53058867
    val REFERENCE_NEW_MOON: Instant = Instant.parse("2000-01-06T18:14:00Z")

    private const val MILLIS_PER_DAY = 86_400_000.0
    private const val OBSCURED_CLOUD_THRESHOLD_PERCENT = 75

    fun calculate(
        epochMillisUtc: Long,
        condition: WeatherCondition = WeatherCondition.CLEAR,
        cloudCoverPercent: Int? = null,
    ): MoonWeatherInfo {
        val refMillis = REFERENCE_NEW_MOON.toEpochMilli()
        val elapsedDays = (epochMillisUtc - refMillis).toDouble() / MILLIS_PER_DAY
        val moonAgeDays = ((elapsedDays % SYNODIC_MONTH_DAYS) + SYNODIC_MONTH_DAYS) % SYNODIC_MONTH_DAYS
        val phaseFraction = moonAgeDays / SYNODIC_MONTH_DAYS
        val illuminationFraction = ((1.0 - cos(2.0 * PI * phaseFraction)) / 2.0)
            .coerceIn(0.0, 1.0)
        val illuminationPercent = (illuminationFraction * 100.0)
            .roundToInt()
            .coerceIn(0, 100)
        val phaseIndex = floor(((phaseFraction + (1.0 / 16.0)) % 1.0) * 8.0)
            .toInt()
            .coerceIn(0, 7)
        return MoonWeatherInfo(
            phase = MoonPhase.fromIndex(phaseIndex),
            illuminationPercent = illuminationPercent,
            isObscuredByClouds = isObscuredByClouds(condition, cloudCoverPercent),
            moonAgeDays = moonAgeDays,
        )
    }

    fun calculate(
        instant: Instant,
        condition: WeatherCondition = WeatherCondition.CLEAR,
        cloudCoverPercent: Int? = null,
    ): MoonWeatherInfo = calculate(
        epochMillisUtc = instant.toEpochMilli(),
        condition = condition,
        cloudCoverPercent = cloudCoverPercent,
    )

    fun isObscuredByClouds(
        condition: WeatherCondition,
        cloudCoverPercent: Int? = null,
    ): Boolean {
        if (cloudCoverPercent != null && cloudCoverPercent >= OBSCURED_CLOUD_THRESHOLD_PERCENT) {
            return true
        }
        return when (condition) {
            WeatherCondition.CLOUDY,
            WeatherCondition.RAIN,
            WeatherCondition.SNOW,
            WeatherCondition.STORM,
            WeatherCondition.FOG,
            -> true
            WeatherCondition.CLEAR -> false
        }
    }
}
