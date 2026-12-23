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
    const val CLOUD_COVER_CLEAR_MAX_EXCLUSIVE: Int = 25
    const val CLOUD_COVER_REFLECTION_ATTENUATION_START_PERCENT: Int = 20
    const val CLOUD_COVER_REFLECTION_MAX_PERCENT: Int = 60
    const val CLOUD_COVER_PARTLY_CLOUDY_MAX_PERCENT: Int = 70
    const val CLOUD_COVER_MOON_OBSCURED_MIN_PERCENT: Int = 75
    private const val MINUTES_PER_DAY: Double = 1440.0

    private fun classifyCloudCover(clouds: Int): WeatherCondition = when {
        clouds < CLOUD_COVER_CLEAR_MAX_EXCLUSIVE -> WeatherCondition.CLEAR
        clouds <= CLOUD_COVER_PARTLY_CLOUDY_MAX_PERCENT -> WeatherCondition.PARTLY_CLOUDY
        else -> WeatherCondition.CLOUDY
    }

    /**
     * Fonte única de verdade para mapear código WMO + nebulosidade opcional + precipitação
     * para a condição meteorológica do domínio.
     *
     * Quando [cloudCoverPercent] é fornecido, `wmoCode == 1`, `wmoCode == 2` e códigos
     * desconhecidos (`else`) partilham exatamente os mesmos limiares de nebulosidade.
     * Quando [cloudCoverPercent] é `null`, `wmoCode == 1` mantém-se `CLEAR`, `wmoCode == 2`
     * mantém-se `PARTLY_CLOUDY` e `else` cai de forma conservadora para `CLOUDY`.
     */
    fun mapWeatherConditionNullable(
        wmoCode: Int,
        cloudCoverPercent: Int?,
        precipitationMm: Double = 0.0,
    ): WeatherCondition {
        val clouds = cloudCoverPercent?.coerceIn(0, 100)
        return when (wmoCode) {
            96, 99 -> WeatherCondition.STORM_WET
            95 -> if (precipitationMm > 0.0) WeatherCondition.STORM_WET else WeatherCondition.STORM_DRY
            in 71..77, 85, 86 -> WeatherCondition.SNOW
            in 51..67, in 80..82 -> WeatherCondition.RAIN
            45, 48 -> WeatherCondition.FOG
            0 -> WeatherCondition.CLEAR
            1 -> if (clouds == null) WeatherCondition.CLEAR else classifyCloudCover(clouds)
            2 -> if (clouds != null && clouds > CLOUD_COVER_PARTLY_CLOUDY_MAX_PERCENT) {
                WeatherCondition.CLOUDY
            } else {
                WeatherCondition.PARTLY_CLOUDY
            }
            3 -> WeatherCondition.CLOUDY
            else -> if (clouds != null) classifyCloudCover(clouds) else WeatherCondition.CLOUDY
        }
    }

    fun mapWeatherCondition(
        wmoCode: Int,
        cloudCoverPercent: Int,
        precipitationMm: Double,
    ): WeatherCondition = mapWeatherConditionNullable(
        wmoCode = wmoCode,
        cloudCoverPercent = cloudCoverPercent,
        precipitationMm = precipitationMm,
    )

    /**
     * Janela horária canónica de fallback Dia/Noite quando não existe cena de wallpaper dinâmico,
     * partilhada entre o Launcher (`liquidGlassDayPeriod(null)`) e o `PureGDreamService`.
     */
    fun resolveDefaultDayPeriod(
        hourOfDay: Int,
        minuteOfHour: Int = 0,
        secondOfMinute: Int = 0,
    ): DayPeriod {
        val minutesOfDay = hourOfDay * 60.0 + minuteOfHour + (secondOfMinute / 60.0)
        return resolveDayPeriod(
            nowMinutesOfDay = minutesOfDay,
            sunriseMinutesOfDay = DEFAULT_SUNRISE_MINUTES,
            sunsetMinutesOfDay = DEFAULT_SUNSET_MINUTES,
        )
    }

    /**
     * Determina se o instante atual corresponde à noite astronómica real (antes do nascer do sol
     * ou após o pôr do sol no fuso horário da cidade), independentemente do tema visual escuro
     * em `SUNRISE`/`SUNSET` e sem sofrer contaminação de `previewOverride`.
     */
    fun resolveAstronomicalIsNight(
        snapshot: WeatherSnapshot?,
        nowInstant: Instant,
        fallbackZoneId: ZoneId = ZoneId.systemDefault(),
        fallbackIsNight: Boolean = false,
    ): Boolean {
        if (snapshot == null || snapshot.sunriseEpochMillis <= 0L || snapshot.sunsetEpochMillis <= 0L) {
            return fallbackIsNight
        }
        val zoneId = snapshot.timezoneId
            .takeIf { it.isNotBlank() }
            ?.let { runCatching { ZoneId.of(it) }.getOrNull() }
            ?: fallbackZoneId
        val (sunriseMin, sunsetMin) = resolveSunBoundsMinutes(snapshot, zoneId)
        val localNow = Instant.ofEpochMilli(nowInstant.toEpochMilli()).atZone(zoneId)
        val nowMinutes = localNow.hour * 60.0 + localNow.minute + (localNow.second / 60.0)
        return nowMinutes < sunriseMin || nowMinutes >= sunsetMin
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
            isInCircularRange(now, dawnStart, dawnEnd, inclusiveEnd = true) -> DayPeriod.SUNRISE
            isInCircularRange(now, duskStart, duskEnd, inclusiveEnd = true) -> DayPeriod.SUNSET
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
        val rawCelestial = CelestialPositionCalculator.calculate(
            nowMinutesOfDay = nowMinutesOfDay,
            sunriseMinutesOfDay = sunriseMin,
            sunsetMinutesOfDay = sunsetMin,
            latitude = latitude,
            moonPhase = moonPhase,
            condition = condition,
            cloudCoverPercent = cloudCover,
            useFixedNightArcForMoon = useFixedNightArc,
        )

        // Lua dinâmica seletiva: ativa exclusivamente em noites sem lua na fotografia
        // (CLEAR e PARTLY_CLOUDY). Em CLOUDY (as 4 fotos já têm lua atrás das nuvens) e
        // em condições ocluídas (FOG, RAIN, SNOW, STORM_*), mantém isVisible = false para
        // nunca duplicar a lua nem invadir cenários encobertos.
        val allowSyntheticMoon = period == DayPeriod.NIGHT &&
            (condition == WeatherCondition.CLEAR || condition == WeatherCondition.PARTLY_CLOUDY)
        val celestial = if (allowSyntheticMoon) {
            rawCelestial
        } else {
            rawCelestial.copy(
                moon = rawCelestial.moon.copy(
                    alpha = 0f,
                    isVisible = false,
                ),
            )
        }

        val sunDominant = celestial.sun.isVisible && celestial.sun.alpha >= celestial.moon.alpha
        val hasVisibleMoon = allowSyntheticMoon &&
            celestial.moon.isVisible &&
            celestial.moon.alpha > 0.005f &&
            celestial.moon.phaseIndex > 0
        val showWaterReflection = cloudCover <= CLOUD_COVER_REFLECTION_MAX_PERCENT &&
            !condition.occludesCelestials &&
            (
                (period != DayPeriod.NIGHT && celestial.sun.isVisible) ||
                    hasVisibleMoon
                )

        val attenuationSpan =
            (CLOUD_COVER_REFLECTION_MAX_PERCENT - CLOUD_COVER_REFLECTION_ATTENUATION_START_PERCENT).toFloat()
        val cloudAttenuation = if (cloudCover <= CLOUD_COVER_REFLECTION_ATTENUATION_START_PERCENT) {
            1f
        } else {
            1f - ((cloudCover - CLOUD_COVER_REFLECTION_ATTENUATION_START_PERCENT).coerceIn(0, attenuationSpan.toInt()) / attenuationSpan) * 0.65f
        }
        val reflectionX = if (period != DayPeriod.NIGHT && celestial.sun.isVisible) {
            celestial.sun.x
        } else {
            celestial.moon.x
        }
        val reflectionAlpha = if (showWaterReflection) {
            if (period != DayPeriod.NIGHT && celestial.sun.isVisible) {
                (celestial.sun.alpha * 0.48f * cloudAttenuation).coerceIn(0f, 0.62f)
            } else {
                val moonIllum = celestial.moon.illuminationFraction.coerceAtLeast(0.25f)
                (celestial.moon.alpha * 0.24f * moonIllum * cloudAttenuation).coerceIn(0f, 0.26f)
            }
        } else {
            0f
        }
        val reflectionColorArgb = if (period != DayPeriod.NIGHT && celestial.sun.isVisible) {
            celestial.sun.colorArgb
        } else {
            0xFFDCEBFFL
        }

        val localDate = LocalDate.from(localNow)
        // O Modo Natal é apenas uma camada de efeitos festivos por cima da paisagem real:
        // a imagem de fundo resolve SEMPRE a estação + período + meteorologia ativa.
        val isChristmasActive = christmasMode.isActive(localDate)
        val primaryUri = assetLookup.resolvePrimaryUri(season, period, condition)
        val expectedExactFile = WallpaperFallbackPlanner.fileNameForPrimary(season, period, condition)
        val resolvedFileName = primaryUri.substringAfterLast('/')
        val isFallbackAsset = !resolvedFileName.equals(expectedExactFile, ignoreCase = true)

        // O clarão de tormenta funciona normalmente mesmo com Natal ativo.
        val flashUri = if (condition.isStorm) {
            assetLookup.resolveFlashUri(season, period, condition)
        } else {
            null
        }
        val maskUri = assetLookup.resolveForegroundMaskUri(season)
        val skyMaskUri = assetLookup.resolveSkyMaskUri()
        val waterMaskUri = assetLookup.resolveWaterMaskUri()

        return ResolvedWallpaperScene(
            season = season,
            period = period,
            condition = condition,
            cloudCoverPercent = cloudCover,
            primaryImageUri = primaryUri,
            flashImageUri = flashUri,
            foregroundMaskUri = maskUri,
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
            isChristmasActive = isChristmasActive,
            activeCelestialStage = when {
                sunDominant -> celestial.sun.stage
                celestial.moon.isVisible -> celestial.moon.stage
                else -> celestial.sun.stage
            },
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
