package io.pureg.launcher.feature.wallpaper.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Resolve o estado meteorológico, período solar e cena final do wallpaper dinâmico
 * tanto a partir de dados reais Open-Meteo como do modo de pré-visualização QA.
 */
object WallpaperStateResolver {

    const val DEFAULT_LATITUDE: Double = 38.7223
    const val DEFAULT_SUNRISE_MINUTES: Double = 6 * 60 + 45.0
    const val DEFAULT_SUNSET_MINUTES: Double = 19 * 60 + 15.0
    private const val MINUTES_PER_DAY: Double = 1440.0

    fun mapWeatherCondition(
        wmoCode: Int,
        cloudCoverPercent: Int,
        precipitationMm: Double,
    ): WeatherCondition {
        val clouds = cloudCoverPercent.coerceIn(0, 100)
        return when (wmoCode) {
            96, 99 -> WeatherCondition.STORM_WET
            95 -> if (precipitationMm > 0.0) WeatherCondition.STORM_WET else WeatherCondition.STORM_DRY
            in 71..77, 85, 86 -> WeatherCondition.SNOW
            in 51..67, in 80..82 -> WeatherCondition.RAIN
            45, 48 -> WeatherCondition.FOG
            0 -> WeatherCondition.CLEAR
            1 -> when {
                clouds < 25 -> WeatherCondition.CLEAR
                clouds <= 70 -> WeatherCondition.PARTLY_CLOUDY
                else -> WeatherCondition.CLOUDY
            }
            2 -> if (clouds > 70) WeatherCondition.CLOUDY else WeatherCondition.PARTLY_CLOUDY
            3 -> WeatherCondition.CLOUDY
            else -> when {
                clouds < 25 -> WeatherCondition.CLEAR
                clouds <= 70 -> WeatherCondition.PARTLY_CLOUDY
                else -> WeatherCondition.CLOUDY
            }
        }
    }

    fun resolveDayPeriod(
        nowMinutesOfDay: Double,
        sunriseMinutesOfDay: Double,
        sunsetMinutesOfDay: Double,
    ): DayPeriod {
        val now = normalizeMinutesOfDay(nowMinutesOfDay)
        val dawnStart = sunriseMinutesOfDay - 30.0
        val dawnEnd = sunriseMinutesOfDay + 45.0
        val duskStart = sunsetMinutesOfDay - 45.0
        val duskEnd = sunsetMinutesOfDay + 30.0

        return when {
            isInCircularRange(now, dawnStart, dawnEnd, inclusiveEnd = true) ||
                isInCircularRange(now, duskStart, duskEnd, inclusiveEnd = true) -> DayPeriod.TWILIGHT
            isInCircularRange(now, dawnEnd, duskStart, inclusiveEnd = false) -> DayPeriod.DAY
            else -> DayPeriod.NIGHT
        }
    }

    private fun normalizeMinutesOfDay(minutes: Double): Double {
        val mod = minutes % MINUTES_PER_DAY
        return if (mod < 0.0) mod + MINUTES_PER_DAY else mod
    }

    private fun isInCircularRange(
        normalizedValue: Double,
        start: Double,
        end: Double,
        inclusiveEnd: Boolean,
    ): Boolean {
        val s = normalizeMinutesOfDay(start)
        val e = normalizeMinutesOfDay(end)
        return if (s <= e) {
            if (inclusiveEnd) normalizedValue in s..e else (normalizedValue > s && normalizedValue < e)
        } else {
            // Intervalo atravessa a meia-noite (ex.: [1425.0 .. 60.0])
            if (inclusiveEnd) (normalizedValue >= s || normalizedValue <= e) else (normalizedValue > s || normalizedValue < e)
        }
    }

    fun resolveScene(
        snapshot: WeatherSnapshot?,
        nowInstant: Instant,
        fallbackZoneId: ZoneId,
        previewOverride: WallpaperPreviewOverride,
        assetLookup: WallpaperAssetLookup,
        christmasMode: ChristmasWallpaperMode = ChristmasWallpaperMode.AUTO,
    ): ResolvedWallpaperScene {
        val zoneId = snapshot?.timezoneId
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { ZoneId.of(it) }.getOrNull() }
            ?: fallbackZoneId

        val localNow: ZonedDateTime = Instant.ofEpochMilli(nowInstant.toEpochMilli()).atZone(zoneId)
        val latitude = snapshot?.latitude ?: DEFAULT_LATITUDE

        val (sunriseMin, sunsetMin) = resolveSunBoundsMinutes(snapshot, zoneId)
        val nowMinutesOfDay: Double
        val season: Season
        val condition: WeatherCondition
        val cloudCover: Int
        val moonPhase: MoonPhaseInfo

        if (previewOverride.enabled) {
            nowMinutesOfDay = previewOverride.timeOfDayMinutes.coerceIn(0, 1439).toDouble()
            season = previewOverride.season
            condition = previewOverride.weatherCondition
            cloudCover = defaultCloudCoverFor(condition)
            moonPhase = MoonPhaseCalculator.infoForPhaseIndex(previewOverride.moonPhaseIndex)
        } else {
            nowMinutesOfDay = localNow.hour * 60.0 + localNow.minute + (localNow.second / 60.0)
            season = SeasonCalculator.calculate(LocalDate.from(localNow), latitude)
            condition = if (snapshot != null) {
                mapWeatherCondition(
                    wmoCode = snapshot.wmoCode,
                    cloudCoverPercent = snapshot.cloudCoverPercent,
                    precipitationMm = snapshot.precipitationMm,
                )
            } else {
                WeatherCondition.CLEAR
            }
            cloudCover = snapshot?.cloudCoverPercent?.coerceIn(0, 100) ?: 10
            moonPhase = MoonPhaseCalculator.calculate(nowInstant)
        }

        val period = resolveDayPeriod(
            nowMinutesOfDay = nowMinutesOfDay,
            sunriseMinutesOfDay = sunriseMin,
            sunsetMinutesOfDay = sunsetMin,
        )

        val useFixedNightArc = !previewOverride.enabled || previewOverride.lockMoonVisible
        val celestial = CelestialPositionCalculator.calculate(
            nowMinutesOfDay = nowMinutesOfDay,
            sunriseMinutesOfDay = sunriseMin,
            sunsetMinutesOfDay = sunsetMin,
            latitude = latitude,
            moonPhase = moonPhase,
            condition = condition,
            cloudCoverPercent = cloudCover,
            useFixedNightArcForMoon = useFixedNightArc,
        )

        val sunDominant = celestial.sun.isVisible && celestial.sun.alpha >= celestial.moon.alpha
        val hasVisibleCelestial = celestial.sun.isVisible || celestial.moon.isVisible
        val showWaterReflection = cloudCover <= 60 && !condition.occludesCelestials && hasVisibleCelestial

        val cloudAttenuation = if (cloudCover <= 20) {
            1f
        } else {
            1f - ((cloudCover - 20).coerceIn(0, 40) / 40f) * 0.65f
        }
        val reflectionX = if (sunDominant) celestial.sun.x else celestial.moon.x
        val reflectionAlpha = if (showWaterReflection) {
            val baseAlpha = if (sunDominant) {
                celestial.sun.alpha * 0.48f
            } else {
                celestial.moon.alpha * (0.28f + 0.34f * celestial.moon.illuminationFraction)
            }
            (baseAlpha * cloudAttenuation).coerceIn(0f, 0.62f)
        } else {
            0f
        }
        val reflectionColorArgb = if (sunDominant) celestial.sun.colorArgb else 0xFFDCEBFFL

        val localDate = LocalDate.from(localNow)
        val isChristmasActive = christmasMode.isActive(localDate)
        val christmasUri = if (isChristmasActive) {
            assetLookup.resolveChristmasUri(period, condition)
        } else {
            null
        }
        val primaryUri = christmasUri ?: assetLookup.resolvePrimaryUri(season, period, condition)
        val expectedExactFile = if (christmasUri != null) {
            null
        } else {
            WallpaperFallbackPlanner.fileNameForPrimary(season, period, condition)
                ?: WallpaperFallbackPlanner.buildPrimaryCandidates(season, period, condition).firstOrNull()?.second
        }
        val resolvedFileName = primaryUri.substringAfterLast('/')
        val isFallbackAsset = expectedExactFile != null && !resolvedFileName.equals(expectedExactFile, ignoreCase = true)

        // No Modo Natal não substituímos o fundo com árvore por um *_flash.webp normal;
        // devolvendo null a UI desenha o relâmpago atmosférico recortado pela sky_mask/water_mask.
        val flashUri = if (condition.isStorm && christmasUri == null) {
            assetLookup.resolveFlashUri(season, period, condition)
        } else {
            null
        }
        val maskUri = assetLookup.resolveForegroundMaskUri(season)
        val skyMaskUri = assetLookup.resolveSkyMaskUri()
        val waterMaskUri = assetLookup.resolveWaterMaskUri()
        val moonUri = if (celestial.moon.isVisible) {
            assetLookup.resolveMoonSpriteUri(celestial.moon.phaseIndex)
        } else {
            null
        }

        return ResolvedWallpaperScene(
            season = season,
            period = period,
            condition = condition,
            cloudCoverPercent = cloudCover,
            primaryImageUri = primaryUri,
            flashImageUri = flashUri,
            foregroundMaskUri = maskUri,
            moonSpriteUri = moonUri,
            celestial = celestial,
            showWaterReflection = showWaterReflection,
            reflectionX = reflectionX,
            reflectionAlpha = reflectionAlpha,
            reflectionColorArgb = reflectionColorArgb,
            isStormActive = condition.isStorm,
            isPreviewMode = previewOverride.enabled,
            skyMaskUri = skyMaskUri,
            waterMaskUri = waterMaskUri,
            isFallbackAsset = isFallbackAsset,
            isChristmasActive = christmasUri != null,
        )
    }

    private fun resolveSunBoundsMinutes(
        snapshot: WeatherSnapshot?,
        zoneId: ZoneId,
    ): Pair<Double, Double> {
        if (snapshot == null || snapshot.sunriseEpochMillis <= 0L || snapshot.sunsetEpochMillis <= 0L) {
            return DEFAULT_SUNRISE_MINUTES to DEFAULT_SUNSET_MINUTES
        }
        val sunriseLocal = Instant.ofEpochMilli(snapshot.sunriseEpochMillis).atZone(zoneId)
        val sunsetLocal = Instant.ofEpochMilli(snapshot.sunsetEpochMillis).atZone(zoneId)
        val riseMin = sunriseLocal.hour * 60.0 + sunriseLocal.minute
        val setMin = sunsetLocal.hour * 60.0 + sunsetLocal.minute
        return if (setMin - riseMin >= 60.0) {
            riseMin to setMin
        } else {
            DEFAULT_SUNRISE_MINUTES to DEFAULT_SUNSET_MINUTES
        }
    }

    private fun defaultCloudCoverFor(condition: WeatherCondition): Int = when (condition) {
        WeatherCondition.CLEAR -> 10
        WeatherCondition.PARTLY_CLOUDY -> 45
        WeatherCondition.CLOUDY -> 85
        WeatherCondition.FOG,
        WeatherCondition.RAIN,
        WeatherCondition.SNOW,
        WeatherCondition.STORM_DRY,
        WeatherCondition.STORM_WET,
        -> 95
    }
}
