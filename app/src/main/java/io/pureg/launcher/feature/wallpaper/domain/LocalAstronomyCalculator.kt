package io.pureg.launcher.feature.wallpaper.domain

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin

/**
 * Resultado astronómico contínuo calculado localmente a partir da hora (bloco de 10 min),
 * data e coordenadas geográficas, garantindo que o Sol, a Lua, a fase lunar e a paleta do céu
 * avançam de forma autónoma mesmo com meteorologia em cache ou sem ligação à rede.
 */
data class LocalAstronomySnapshot(
    val solarElevationDeg: Float,
    val isSolarAfternoon: Boolean,
    val sunArcProgress: Float,
    val moonArcProgress: Float,
    val moonPhaseFraction: Float,
    val sunriseMinutesOfDay: Double,
    val sunsetMinutesOfDay: Double,
    val orbitBucketMillis: Long,
    val isPolarDay: Boolean = false,
    val isPolarNight: Boolean = false,
)

/**
 * Motor astronómico local leve (puro Kotlin/JVM, zero chamadas de rede) para o modo Só Céu.
 * Calcula declinação solar, equação do tempo, nascer/pôr do sol locais, elevação solar contínua
 * e arcos suaves esquerda→direita para o Sol e para a Lua.
 */
object LocalAstronomyCalculator {

    const val TEN_MINUTE_BUCKET_MILLIS: Long = 600_000L
    const val DEFAULT_LONGITUDE: Double = -9.1393

    private const val MINUTES_PER_DAY = 1440.0
    private const val TWILIGHT_EXTENSION_MINUTES = 45.0
    private const val SUNRISE_ZENITH_ELEVATION_DEG = -0.833

    fun quantizeToTenMinuteBucket(epochMillis: Long): Long {
        if (epochMillis <= 0L) return 0L
        return (epochMillis / TEN_MINUTE_BUCKET_MILLIS) * TEN_MINUTE_BUCKET_MILLIS
    }

    /**
     * Calcula o estado astronómico contínuo para [nowInstant] (ou [overrideMinutesOfDay] em preview QA).
     */
    fun calculate(
        nowInstant: Instant,
        zoneId: ZoneId,
        latitude: Double,
        longitude: Double?,
        sunriseMinutesOverride: Double? = null,
        sunsetMinutesOverride: Double? = null,
        overrideMinutesOfDay: Double? = null,
        moonPhaseOverride: MoonPhaseInfo? = null,
        isDayHint: Boolean? = null,
    ): LocalAstronomySnapshot {
        val bucketMillis = quantizeToTenMinuteBucket(nowInstant.toEpochMilli())
        val effectiveInstant = if (overrideMinutesOfDay != null || bucketMillis <= 0L) {
            nowInstant
        } else {
            Instant.ofEpochMilli(bucketMillis)
        }
        val localNow: ZonedDateTime = effectiveInstant.atZone(zoneId)
        val dayOfYear = localNow.dayOfYear.coerceIn(1, 366)
        val zoneOffsetMinutes = localNow.offset.totalSeconds / 60.0
        val effectiveLongitude = longitude ?: (zoneOffsetMinutes / 4.0)
        val clampedLat = latitude.coerceIn(-89.5, 89.5)

        val nowMinutes = normalizeMinutes(
            overrideMinutesOfDay
                ?: (localNow.hour * 60.0 + localNow.minute + localNow.second / 60.0),
        )

        val (declRad, eqTimeMinutes) = computeSolarDeclinationAndEqTime(dayOfYear, nowMinutes)
        val latRad = Math.toRadians(clampedLat)
        val rawCosH0 = computeRawCosHourAngle(latRad = latRad, declRad = declRad)
        val computedSolarNoon = normalizeMinutes(720.0 - 4.0 * effectiveLongitude - eqTimeMinutes + zoneOffsetMinutes)

        val overrideSpan = if (sunriseMinutesOverride != null && sunsetMinutesOverride != null) {
            val rawDiff = sunsetMinutesOverride - sunriseMinutesOverride
            if (rawDiff > 0.0) rawDiff else rawDiff + MINUTES_PER_DAY
        } else {
            0.0
        }
        val useOverrideBounds = sunriseMinutesOverride != null &&
            sunsetMinutesOverride != null &&
            overrideSpan in 60.0..(MINUTES_PER_DAY - 1.0)

        val moonPhase = moonPhaseOverride ?: MoonPhaseCalculator.calculate(effectiveInstant)
        val moonPhaseFraction = (moonPhase.moonAgeDays / MoonPhaseCalculator.SYNODIC_MONTH_DAYS)
            .toFloat()
            .coerceIn(0f, 1f)

        // Regime polar (|cosH0| >= 1.0 sem janela diurna/noturna finita em override):
        // respeita snapshot.isDay quando disponível; offline usa o sinal astronómico de rawCosH0.
        if (!useOverrideBounds && abs(rawCosH0) >= 1.0) {
            val isPolarDay = when (isDayHint) {
                true -> true
                false -> false
                null -> rawCosH0 <= -1.0
            }
            val solarMidnightMin = normalizeMinutes(computedSolarNoon + MINUTES_PER_DAY / 2.0)
            val isSolarAfternoon = isMinuteBetween(
                minute = nowMinutes,
                startInclusive = computedSolarNoon,
                endExclusive = solarMidnightMin,
            )
            val hourAngleRad = Math.toRadians((nowMinutes - computedSolarNoon) / 4.0)
            val sinElev = (sin(latRad) * sin(declRad) + cos(latRad) * cos(declRad) * cos(hourAngleRad))
                .coerceIn(-1.0, 1.0)
            val trueElevDeg = Math.toDegrees(asin(sinElev))

            if (isPolarDay) {
                val polarElevDeg = trueElevDeg.coerceAtLeast(1.5).toFloat()
                val elapsedSinceSolarMidnight = circularSpan(solarMidnightMin, nowMinutes)
                val sunArc = (elapsedSinceSolarMidnight / MINUTES_PER_DAY).toFloat().coerceIn(0.05f, 0.95f)
                return LocalAstronomySnapshot(
                    solarElevationDeg = polarElevDeg,
                    isSolarAfternoon = isSolarAfternoon,
                    sunArcProgress = sunArc,
                    moonArcProgress = 0.50f,
                    moonPhaseFraction = moonPhaseFraction,
                    sunriseMinutesOfDay = 0.0,
                    sunsetMinutesOfDay = MINUTES_PER_DAY,
                    orbitBucketMillis = bucketMillis,
                    isPolarDay = true,
                    isPolarNight = false,
                )
            } else {
                val polarNightElevDeg = trueElevDeg.coerceAtMost(-0.5).toFloat()
                val elapsedSinceSolarNoon = circularSpan(computedSolarNoon, nowMinutes)
                val moonArc = (elapsedSinceSolarNoon / MINUTES_PER_DAY).toFloat().coerceIn(0.02f, 0.98f)
                return LocalAstronomySnapshot(
                    solarElevationDeg = polarNightElevDeg,
                    isSolarAfternoon = isSolarAfternoon,
                    sunArcProgress = if (isSolarAfternoon) 1.12f else -0.12f,
                    moonArcProgress = moonArc,
                    moonPhaseFraction = moonPhaseFraction,
                    sunriseMinutesOfDay = computedSolarNoon,
                    sunsetMinutesOfDay = computedSolarNoon,
                    orbitBucketMillis = bucketMillis,
                    isPolarDay = false,
                    isPolarNight = true,
                )
            }
        }

        val computedBounds = computeLocalSunBoundsMinutes(
            latitudeDeg = clampedLat,
            longitudeDeg = effectiveLongitude,
            zoneOffsetMinutes = zoneOffsetMinutes,
            declRad = declRad,
            eqTimeMinutes = eqTimeMinutes,
        )

        val sunriseMin: Double
        val sunsetMin: Double
        if (useOverrideBounds) {
            sunriseMin = normalizeMinutes(sunriseMinutesOverride!!)
            sunsetMin = sunriseMin + overrideSpan
        } else {
            sunriseMin = computedBounds.first
            sunsetMin = computedBounds.second
        }
        val daySpan = (sunsetMin - sunriseMin).coerceIn(60.0, MINUTES_PER_DAY - 1.0)
        val nightSpan = (MINUTES_PER_DAY - daySpan).coerceAtLeast(1.0)

        val declDeg = Math.toDegrees(declRad)
        val maxElevDeg = (90.0 - abs(clampedLat - declDeg)).coerceIn(3.0, 88.0)
        val minElevDeg = (-90.0 + abs(clampedLat + declDeg)).coerceIn(-85.0, -3.0)

        val solarNoonMin = normalizeMinutes(sunriseMin + daySpan / 2.0)
        val solarMidnightMin = normalizeMinutes(solarNoonMin + MINUTES_PER_DAY / 2.0)

        val solarElevationDeg: Float
        val sunArcProgress: Float
        val elapsedSinceSunrise = circularSpan(sunriseMin, nowMinutes)
        val isDayArc = elapsedSinceSunrise <= daySpan

        if (isDayArc) {
            val dayProgress = (elapsedSinceSunrise / daySpan).coerceIn(0.0, 1.0)
            solarElevationDeg = (sin(dayProgress * PI) * maxElevDeg).toFloat()
            sunArcProgress = dayProgress.toFloat()
        } else {
            val elapsedNight = circularSpan(sunsetMin, nowMinutes)
            val nightProgress = (elapsedNight / nightSpan).coerceIn(0.0, 1.0)
            solarElevationDeg = (-sin(nightProgress * PI) * abs(minElevDeg)).toFloat()

            // Extensão suave do progresso solar no crepúsculo para orientar o brilho do horizonte
            val minsBeforeSunrise = circularSpan(nowMinutes, sunriseMin)
            val minsAfterSunset = elapsedNight
            sunArcProgress = when {
                minsBeforeSunrise <= TWILIGHT_EXTENSION_MINUTES -> {
                    (-(minsBeforeSunrise / TWILIGHT_EXTENSION_MINUTES) * 0.12).toFloat()
                }
                minsAfterSunset <= TWILIGHT_EXTENSION_MINUTES -> {
                    (1.0 + (minsAfterSunset / TWILIGHT_EXTENSION_MINUTES) * 0.12).toFloat()
                }
                minsBeforeSunrise < minsAfterSunset -> -0.12f
                else -> 1.12f
            }
        }

        // Metade descendente do ciclo (meio-dia solar -> meia-noite solar) distingue pôr do sol de amanhecer
        val isSolarAfternoon = isMinuteBetween(
            minute = nowMinutes,
            startInclusive = solarNoonMin,
            endExclusive = solarMidnightMin,
        )

        // Arco noturno contínuo da Lua (esquerda -> direita desde 30 min antes do pôr do sol até 30 min após o nascer)
        val moonNightStart = normalizeMinutes(sunsetMin - 30.0)
        val moonNightEnd = normalizeMinutes(sunriseMin + 30.0)
        val totalMoonNightSpan = circularSpan(moonNightStart, moonNightEnd).coerceAtLeast(60.0)
        val inMoonNight = isMinuteBetween(nowMinutes, moonNightStart, moonNightEnd)
        val moonArcProgress = if (inMoonNight) {
            val elapsed = circularSpan(moonNightStart, nowMinutes)
            (elapsed / totalMoonNightSpan).toFloat().coerceIn(0.02f, 0.98f)
        } else {
            0.50f
        }

        return LocalAstronomySnapshot(
            solarElevationDeg = solarElevationDeg,
            isSolarAfternoon = isSolarAfternoon,
            sunArcProgress = sunArcProgress,
            moonArcProgress = moonArcProgress,
            moonPhaseFraction = moonPhaseFraction,
            sunriseMinutesOfDay = sunriseMin,
            sunsetMinutesOfDay = sunsetMin,
            orbitBucketMillis = bucketMillis,
            isPolarDay = false,
            isPolarNight = false,
        )
    }

    /**
     * Calcula declinação solar (radianos) e equação do tempo (minutos) via série de Spencer/NOAA.
     */
    internal fun computeSolarDeclinationAndEqTime(
        dayOfYear: Int,
        minutesOfDay: Double,
    ): Pair<Double, Double> {
        val gamma = (2.0 * PI / 365.0) * (dayOfYear - 1 + (minutesOfDay / 60.0 - 12.0) / 24.0)
        val decl = 0.006918 -
            0.399912 * cos(gamma) +
            0.070257 * sin(gamma) -
            0.006758 * cos(2.0 * gamma) +
            0.000907 * sin(2.0 * gamma) -
            0.002697 * cos(3.0 * gamma) +
            0.00148 * sin(3.0 * gamma)
        val eqTime = 229.18 * (
            0.000075 +
                0.001868 * cos(gamma) -
                0.032077 * sin(gamma) -
                0.014615 * cos(2.0 * gamma) -
                0.040849 * sin(2.0 * gamma)
            )
        return decl to eqTime
    }

    internal fun computeRawCosHourAngle(
        latRad: Double,
        declRad: Double,
    ): Double {
        val zenithSin = sin(Math.toRadians(SUNRISE_ZENITH_ELEVATION_DEG))
        val denom = (cos(latRad) * cos(declRad)).let { if (abs(it) < 1e-6) 1e-6 else it }
        return (zenithSin - sin(latRad) * sin(declRad)) / denom
    }

    internal fun computeLocalSunBoundsMinutes(
        latitudeDeg: Double,
        longitudeDeg: Double,
        zoneOffsetMinutes: Double,
        declRad: Double,
        eqTimeMinutes: Double,
    ): Pair<Double, Double> {
        val latRad = Math.toRadians(latitudeDeg.coerceIn(-89.5, 89.5))
        val cosH0 = computeRawCosHourAngle(latRad = latRad, declRad = declRad)
            .coerceIn(-0.999, 0.999)
        val hourAngleDeg = Math.toDegrees(acos(cosH0))
        val halfDayMinutes = (hourAngleDeg * 4.0).coerceIn(30.0, 715.0)
        val solarNoon = normalizeMinutes(720.0 - 4.0 * longitudeDeg - eqTimeMinutes + zoneOffsetMinutes)
        val sunrise = normalizeMinutes(solarNoon - halfDayMinutes)
        val sunset = sunrise + (halfDayMinutes * 2.0)
        return sunrise to sunset
    }

    private fun normalizeMinutes(minutes: Double): Double {
        val mod = minutes % MINUTES_PER_DAY
        return if (mod < 0.0) mod + MINUTES_PER_DAY else mod
    }

    private fun circularSpan(start: Double, end: Double): Double {
        val diff = normalizeMinutes(end) - normalizeMinutes(start)
        return if (diff >= 0.0) diff else diff + MINUTES_PER_DAY
    }

    private fun isMinuteBetween(
        minute: Double,
        startInclusive: Double,
        endExclusive: Double,
    ): Boolean {
        val m = normalizeMinutes(minute)
        val s = normalizeMinutes(startInclusive)
        val e = normalizeMinutes(endExclusive)
        return if (s <= e) {
            m >= s && m < e
        } else {
            m >= s || m < e
        }
    }
}
