package io.pureg.launcher.feature.weather

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import io.pureg.launcher.R
import io.pureg.launcher.core.wallpaper.WeatherCondition
import io.pureg.launcher.feature.wallpaper.domain.MoonPhaseCalculator as AstronomicalMoonPhaseCalculator
import io.pureg.launcher.feature.wallpaper.domain.WallpaperStateResolver
import java.time.Instant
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
 * Adaptador meteorológico das fases da Lua: delega o cálculo astronómico único para
 * [AstronomicalMoonPhaseCalculator] e aplica a regra de oclusão por nuvens usando
 * [WallpaperStateResolver.CLOUD_COVER_MOON_OBSCURED_MIN_PERCENT].
 */
object MoonPhaseCalculator {

    const val SYNODIC_MONTH_DAYS: Double = AstronomicalMoonPhaseCalculator.SYNODIC_MONTH_DAYS
    val REFERENCE_NEW_MOON: Instant = AstronomicalMoonPhaseCalculator.REFERENCE_NEW_MOON

    fun calculate(
        epochMillisUtc: Long,
        condition: WeatherCondition = WeatherCondition.CLEAR,
        cloudCoverPercent: Int? = null,
    ): MoonWeatherInfo = calculate(
        instant = Instant.ofEpochMilli(epochMillisUtc),
        condition = condition,
        cloudCoverPercent = cloudCoverPercent,
    )

    fun calculate(
        instant: Instant,
        condition: WeatherCondition = WeatherCondition.CLEAR,
        cloudCoverPercent: Int? = null,
    ): MoonWeatherInfo {
        val astro = AstronomicalMoonPhaseCalculator.calculate(instant)
        val illuminationPercent = (astro.illuminationFraction * 100.0)
            .roundToInt()
            .coerceIn(0, 100)
        return MoonWeatherInfo(
            phase = MoonPhase.fromIndex(astro.moonPhaseIndex),
            illuminationPercent = illuminationPercent,
            isObscuredByClouds = isObscuredByClouds(condition, cloudCoverPercent),
            moonAgeDays = astro.moonAgeDays,
        )
    }

    fun isObscuredByClouds(
        condition: WeatherCondition,
        cloudCoverPercent: Int? = null,
    ): Boolean {
        if (
            cloudCoverPercent != null &&
            cloudCoverPercent >= WallpaperStateResolver.CLOUD_COVER_MOON_OBSCURED_MIN_PERCENT
        ) {
            return true
        }
        return when (condition) {
            WeatherCondition.CLOUDY,
            WeatherCondition.RAIN,
            WeatherCondition.SNOW,
            WeatherCondition.STORM,
            WeatherCondition.FOG,
            -> true
            WeatherCondition.CLEAR,
            WeatherCondition.PARTLY_CLOUDY,
            -> false
        }
    }
}
