package io.pureg.launcher.feature.wallpaper.domain

import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Calcula a trajetória parabólica diária do Sol e da Lua, temperatura cromática,
 * atraso orbital lunar, rotação paralática Norte/Sul e atenuação por nebulosidade.
 */
object CelestialPositionCalculator {

    // Alinhado ao horizonte oceânico (y≈0.422) e às colinas da cena costeira em sky_mask.webp
    const val DEFAULT_HORIZON_Y: Float = 0.422f
    const val DEFAULT_SUN_ARC_HEIGHT: Float = 0.28f
    const val DEFAULT_MOON_ARC_HEIGHT: Float = 0.26f
    const val ARC_MIN_X: Float = 0.26f
    const val ARC_MAX_X: Float = 0.78f

    private const val COLOR_HORIZON_WARM = 0xFFFF9E44L
    private const val COLOR_LOW_SUN = 0xFFFFB35CL
    private const val COLOR_ZENITH_WHITE = 0xFFFFFDF2L

    fun calculate(
        nowMinutesOfDay: Double,
        sunriseMinutesOfDay: Double,
        sunsetMinutesOfDay: Double,
        latitude: Double,
        moonPhase: MoonPhaseInfo,
        condition: WeatherCondition,
        cloudCoverPercent: Int,
        horizonY: Float = DEFAULT_HORIZON_Y,
        sunArcHeight: Float = DEFAULT_SUN_ARC_HEIGHT,
        moonArcHeight: Float = DEFAULT_MOON_ARC_HEIGHT,
        useFixedNightArcForMoon: Boolean = false,
    ): CelestialState {
        val weatherFactor = computeWeatherTransmission(condition, cloudCoverPercent)

        val daySpan = (sunsetMinutesOfDay - sunriseMinutesOfDay).coerceAtLeast(60.0)
        val sunProgress = ((nowMinutesOfDay - sunriseMinutesOfDay) / daySpan).toFloat()
        var sunAltitude = 0f

        val sun = if (sunProgress in 0f..1f) {
            val sunX = lerp(ARC_MIN_X, ARC_MAX_X, sunProgress)
            val altitude = sin(sunProgress * PI).toFloat().coerceIn(0f, 1f)
            sunAltitude = altitude
            val sunY = horizonY - altitude * sunArcHeight
            val edgeFade = (altitude / 0.05f).coerceIn(0.20f, 1f)
            val sunAlpha = (weatherFactor * edgeFade).coerceIn(0f, 1f)
            SunPosition(
                x = sunX,
                y = sunY,
                alpha = sunAlpha,
                colorArgb = computeSunColor(altitude),
                progress = sunProgress,
                isVisible = sunAlpha > 0.005f,
            )
        } else {
            SunPosition(
                x = if (sunProgress < 0f) ARC_MIN_X else ARC_MAX_X,
                y = horizonY,
                alpha = 0f,
                colorArgb = COLOR_HORIZON_WARM,
                progress = sunProgress.coerceIn(0f, 1f),
                isVisible = false,
            )
        }

        val moonProgress = if (useFixedNightArcForMoon) {
            val nightStart = sunsetMinutesOfDay - 30.0
            val nightEnd = sunriseMinutesOfDay + 30.0
            val totalNightSpan = ((24 * 60.0 - nightStart) + nightEnd).coerceAtLeast(120.0)
            val normNow = ((nowMinutesOfDay % 1440.0) + 1440.0) % 1440.0
            val inNight = normNow >= nightStart || normNow <= nightEnd
            if (!inNight) {
                -1f
            } else {
                val elapsed = if (normNow >= nightStart) {
                    normNow - nightStart
                } else {
                    (24 * 60.0 - nightStart) + normNow
                }
                (elapsed / totalNightSpan).toFloat().coerceIn(0.02f, 0.98f)
            }
        } else {
            val moonLagHours = (moonPhase.moonAgeDays / MoonPhaseCalculator.SYNODIC_MONTH_DAYS) * 24.0
            val moonRiseHours = ((sunriseMinutesOfDay / 60.0) + moonLagHours) % 24.0
            val nowHours = ((nowMinutesOfDay / 60.0) % 24.0 + 24.0) % 24.0
            val hoursSinceMoonRise = ((nowHours - moonRiseHours) % 24.0 + 24.0) % 24.0
            (hoursSinceMoonRise / 12.0).toFloat()
        }

        val moon = if (moonProgress in 0f..1f) {
            val moonX = lerp(ARC_MIN_X, ARC_MAX_X, moonProgress)
            val moonAlt = sin(moonProgress * PI).toFloat().coerceIn(0f, 1f)
            val moonY = horizonY - moonAlt * moonArcHeight
            // Eixo de rotação fixo em 0° para as fases lunares ficarem sempre verticais e naturais na TV
            val rotationDeg = 0f

            val moonAlpha = if (condition.occludesCelestials || moonPhase.moonPhaseIndex == 0) {
                0f
            } else {
                val daylightAttenuation = when {
                    !sun.isVisible -> 1.0f
                    sunAltitude < 0.25f -> 0.65f
                    else -> 0.30f
                }
                val edgeFade = (moonAlt / 0.05f).coerceIn(0.25f, 1f)
                (weatherFactor * daylightAttenuation * edgeFade).coerceIn(0f, 1f)
            }
            MoonPosition(
                x = moonX,
                y = moonY,
                rotationDeg = rotationDeg,
                alpha = moonAlpha,
                phaseIndex = moonPhase.moonPhaseIndex,
                illuminationFraction = moonPhase.illuminationFraction,
                progress = moonProgress,
                isVisible = moonAlpha > 0.005f,
            )
        } else {
            MoonPosition(
                x = ARC_MIN_X,
                y = horizonY,
                rotationDeg = 0f,
                alpha = 0f,
                phaseIndex = moonPhase.moonPhaseIndex,
                illuminationFraction = moonPhase.illuminationFraction,
                progress = 0f,
                isVisible = false,
            )
        }

        return CelestialState(sun = sun, moon = moon)
    }

    internal fun computeWeatherTransmission(condition: WeatherCondition, cloudCoverPercent: Int): Float {
        if (condition.occludesCelestials) return 0f
        return when (condition) {
            WeatherCondition.CLEAR -> lerp(1.0f, 0.85f, cloudCoverPercent.coerceIn(0, 25) / 25f)
            WeatherCondition.PARTLY_CLOUDY -> lerp(0.70f, 0.40f, (cloudCoverPercent - 25).coerceIn(0, 45) / 45f)
            WeatherCondition.CLOUDY -> lerp(0.18f, 0.08f, (cloudCoverPercent - 70).coerceIn(0, 30) / 30f)
            else -> 0f
        }
    }

    internal fun computeSunColor(altitude: Float): Long {
        val alt = altitude.coerceIn(0f, 1f)
        return if (alt <= 0.28f) {
            val t = (alt / 0.28f).coerceIn(0f, 1f)
            lerpArgb(COLOR_HORIZON_WARM, COLOR_LOW_SUN, t)
        } else {
            val t = ((alt - 0.28f) / 0.72f).coerceIn(0f, 1f)
            lerpArgb(COLOR_LOW_SUN, COLOR_ZENITH_WHITE, t)
        }
    }

    private fun lerp(start: Float, end: Float, t: Float): Float = start + (end - start) * t

    private fun lerpArgb(startArgb: Long, endArgb: Long, t: Float): Long {
        val sr = (startArgb shr 16) and 0xFF
        val sg = (startArgb shr 8) and 0xFF
        val sb = startArgb and 0xFF
        val er = (endArgb shr 16) and 0xFF
        val eg = (endArgb shr 8) and 0xFF
        val eb = endArgb and 0xFF

        val r = (sr + (er - sr) * t).roundToInt().coerceIn(0, 255).toLong()
        val g = (sg + (eg - sg) * t).roundToInt().coerceIn(0, 255).toLong()
        val b = (sb + (eb - sb) * t).roundToInt().coerceIn(0, 255).toLong()
        return (0xFFL shl 24) or (r shl 16) or (g shl 8) or b
    }
}
