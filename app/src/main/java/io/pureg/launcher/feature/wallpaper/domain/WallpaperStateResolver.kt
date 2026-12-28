package io.pureg.launcher.feature.wallpaper.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Resolve o estado meteorológico, período solar, estação do ano e astronomia local
 * para o wallpaper dinâmico e o protetor de ecrã.
 */
object WallpaperStateResolver {

    const val DEFAULT_LATITUDE: Double = 38.7223
    const val DEFAULT_SOUTHERN_LATITUDE: Double = -28.0
    const val DEFAULT_SUNRISE_MINUTES: Double = 6 * 60 + 45.0
    const val DEFAULT_SUNSET_MINUTES: Double = 19 * 60 + 15.0
    const val CLOUD_COVER_CLEAR_MAX_EXCLUSIVE: Int = 25
    const val CLOUD_COVER_PARTLY_CLOUDY_MAX_PERCENT: Int = 70
    const val CLOUD_COVER_MOON_OBSCURED_MIN_PERCENT: Int = 75
    private const val MINUTES_PER_DAY: Double = 1440.0

    private val SOUTHERN_ZONE_PREFIXES = listOf(
        "Australia/",
        "Antarctica/",
        "America/Argentina/",
        "Brazil/",
        "Chile/",
    )

    private val SOUTHERN_ZONE_EXACT = setOf(
        "NZ",
        "NZ-CHAT",
        "America/Sao_Paulo",
        "America/Fortaleza",
        "America/Recife",
        "America/Bahia",
        "America/Belem",
        "America/Manaus",
        "America/Cuiaba",
        "America/Campo_Grande",
        "America/Porto_Velho",
        "America/Rio_Branco",
        "America/Maceio",
        "America/Araguaina",
        "America/Santarem",
        "America/Noronha",
        "America/Buenos_Aires",
        "America/Catamarca",
        "America/Cordoba",
        "America/Jujuy",
        "America/Mendoza",
        "America/Rosario",
        "America/Montevideo",
        "America/Santiago",
        "America/Punta_Arenas",
        "America/Asuncion",
        "America/Lima",
        "America/La_Paz",
        "America/Guayaquil",
        "Pacific/Auckland",
        "Pacific/Chatham",
        "Pacific/Fiji",
        "Pacific/Tahiti",
        "Pacific/Tongatapu",
        "Pacific/Apia",
        "Pacific/Port_Moresby",
        "Pacific/Noumea",
        "Pacific/Guadalcanal",
        "Pacific/Efate",
        "Pacific/Rarotonga",
        "Pacific/Pago_Pago",
        "Pacific/Easter",
        "Pacific/Norfolk",
        "Africa/Johannesburg",
        "Africa/Maputo",
        "Africa/Harare",
        "Africa/Windhoek",
        "Africa/Gaborone",
        "Africa/Lusaka",
        "Africa/Luanda",
        "Africa/Kinshasa",
        "Africa/Lubumbashi",
        "Africa/Dar_es_Salaam",
        "Africa/Nairobi",
        "Africa/Blantyre",
        "Africa/Bujumbura",
        "Africa/Kigali",
        "Africa/Maseru",
        "Africa/Mbabane",
        "Indian/Antananarivo",
        "Indian/Mauritius",
        "Indian/Reunion",
        "Indian/Comoro",
        "Indian/Mayotte",
        "Indian/Mahe",
        "Indian/Cocos",
        "Indian/Christmas",
        "Indian/Kerguelen",
        "Atlantic/Stanley",
        "Atlantic/St_Helena",
        "Atlantic/South_Georgia",
        "Asia/Jakarta",
        "Asia/Makassar",
        "Asia/Jayapura",
        "Asia/Dili",
    )

    /**
     * Estima offline uma latitude representativa a partir do identificador IANA de [zoneId]
     * quando não existe cidade/coordenadas configuradas. Mantém [DEFAULT_LATITUDE] apenas
     * para o Hemisfério Norte ou fusos indeterminados (ex.: `UTC`, offsets fixos).
     */
    fun estimateLatitudeFromZoneId(zoneId: ZoneId): Double {
        val id = zoneId.id
        if (id.isBlank()) return DEFAULT_LATITUDE
        if (id in SOUTHERN_ZONE_EXACT || SOUTHERN_ZONE_PREFIXES.any { id.startsWith(it) }) {
            return when {
                id.startsWith("Antarctica/") -> -64.0
                id.startsWith("Australia/") || id == "Pacific/Auckland" || id == "NZ" || id == "NZ-CHAT" ||
                    id.startsWith("America/Argentina/") || id == "America/Buenos_Aires" ||
                    id == "America/Montevideo" || id == "America/Santiago" || id.startsWith("Chile/") -> -33.0
                id.startsWith("Asia/") -> -7.0
                else -> DEFAULT_SOUTHERN_LATITUDE
            }
        }
        return DEFAULT_LATITUDE
    }

    private fun classifyCloudCover(clouds: Int): WeatherCondition = when {
        clouds < CLOUD_COVER_CLEAR_MAX_EXCLUSIVE -> WeatherCondition.CLEAR
        clouds <= CLOUD_COVER_PARTLY_CLOUDY_MAX_PERCENT -> WeatherCondition.PARTLY_CLOUDY
        else -> WeatherCondition.OVERCAST
    }

    /**
     * Fonte única de verdade para mapear os 28 códigos WMO do Open-Meteo (e fallback seguro
     * para códigos desconhecidos) nos 10 climas visuais finais do domínio:
     * 1. CLEAR: WMO 0
     * 2. PARTLY_CLOUDY: WMO 1, 2
     * 3. OVERCAST: WMO 3
     * 4. FOG: WMO 45, 48
     * 5. LIGHT_RAIN: WMO 51, 53, 55, 56, 57, 61, 66
     * 6. HEAVY_RAIN: WMO 63, 65, 67
     * 7. SHOWERS: WMO 80, 81, 82
     * 8. SNOW: WMO 71, 73, 75, 77, 85, 86
     * 9. THUNDERSTORM: WMO 95
     * 10. THUNDERSTORM_HAIL: WMO 96, 99
     */
    fun mapWeatherConditionNullable(
        wmoCode: Int,
        cloudCoverPercent: Int?,
        @Suppress("UNUSED_PARAMETER")
        precipitationMm: Double = 0.0,
    ): WeatherCondition {
        val clouds = cloudCoverPercent?.coerceIn(0, 100)
        return when (wmoCode) {
            0 -> WeatherCondition.CLEAR
            1, 2 -> WeatherCondition.PARTLY_CLOUDY
            3 -> WeatherCondition.OVERCAST
            45, 48 -> WeatherCondition.FOG
            51, 53, 55, 56, 57, 61, 66 -> WeatherCondition.LIGHT_RAIN
            63, 65, 67 -> WeatherCondition.HEAVY_RAIN
            80, 81, 82 -> WeatherCondition.SHOWERS
            71, 73, 75, 77, 85, 86 -> WeatherCondition.SNOW
            95 -> WeatherCondition.THUNDERSTORM
            96, 99 -> WeatherCondition.THUNDERSTORM_HAIL
            else -> if (clouds != null) classifyCloudCover(clouds) else WeatherCondition.OVERCAST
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
        if (snapshot == null) return fallbackIsNight
        if (snapshot.sunriseEpochMillis <= 0L || snapshot.sunsetEpochMillis <= 0L) {
            return !snapshot.isDay
        }
        val durationMinutes = (snapshot.sunsetEpochMillis - snapshot.sunriseEpochMillis) / 60_000.0
        if (durationMinutes >= MINUTES_PER_DAY - 1.0) return false
        if (durationMinutes <= 0.0) return !snapshot.isDay

        val zoneId = snapshot.timezoneId
            .takeIf { it.isNotBlank() }
            ?.let { runCatching { ZoneId.of(it) }.getOrNull() }
            ?: fallbackZoneId
        val (sunriseMin, sunsetMin) = resolveSunBoundsMinutes(snapshot, zoneId)
        val daySpan = sunsetMin - sunriseMin
        if (daySpan >= MINUTES_PER_DAY - 1.0) return false
        val localNow = Instant.ofEpochMilli(nowInstant.toEpochMilli()).atZone(zoneId)
        val nowMinutes = localNow.hour * 60.0 + localNow.minute + (localNow.second / 60.0)
        val elapsedSinceSunrise = circularSpanMinutes(sunriseMin, nowMinutes)
        return elapsedSinceSunrise >= daySpan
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

    private fun circularSpanMinutes(start: Double, end: Double): Double {
        val diff = normalizeMinutesOfDay(end) - normalizeMinutesOfDay(start)
        return if (diff >= 0.0) diff else diff + MINUTES_PER_DAY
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
            if (inclusiveEnd) (normalizedValue >= s || normalizedValue <= e) else (normalizedValue > s || normalizedValue < e)
        }
    }

    fun resolveScene(
        snapshot: WeatherSnapshot?,
        nowInstant: Instant,
        fallbackZoneId: ZoneId,
        previewOverride: WallpaperPreviewOverride = WallpaperPreviewOverride(),
    ): ResolvedWallpaperScene {
        val zoneId = snapshot?.timezoneId
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { ZoneId.of(it) }.getOrNull() }
            ?: fallbackZoneId

        val localNow: ZonedDateTime = Instant.ofEpochMilli(nowInstant.toEpochMilli()).atZone(zoneId)
        val latitude = snapshot?.latitude ?: estimateLatitudeFromZoneId(zoneId)
        val longitude = snapshot?.longitude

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

        val hasSnapshotSunBounds = snapshot != null &&
            snapshot.sunriseEpochMillis > 0L &&
            snapshot.sunsetEpochMillis > 0L &&
            ((snapshot.sunsetEpochMillis - snapshot.sunriseEpochMillis) / 60_000.0) in 60.0..(MINUTES_PER_DAY - 1.0)
        val localAstronomy = LocalAstronomyCalculator.calculate(
            nowInstant = nowInstant,
            zoneId = zoneId,
            latitude = latitude,
            longitude = longitude,
            sunriseMinutesOverride = if (hasSnapshotSunBounds || previewOverride.enabled) sunriseMin else null,
            sunsetMinutesOverride = if (hasSnapshotSunBounds || previewOverride.enabled) sunsetMin else null,
            overrideMinutesOfDay = if (previewOverride.enabled) nowMinutesOfDay else null,
            moonPhaseOverride = moonPhase,
            isDayHint = if (previewOverride.enabled) null else snapshot?.isDay,
        )

        val period = when {
            !previewOverride.enabled && localAstronomy.isPolarDay -> DayPeriod.DAY
            !previewOverride.enabled && localAstronomy.isPolarNight -> DayPeriod.NIGHT
            else -> resolveDayPeriod(
                nowMinutesOfDay = nowMinutesOfDay,
                sunriseMinutesOfDay = sunriseMin,
                sunsetMinutesOfDay = sunsetMin,
            )
        }

        return ResolvedWallpaperScene(
            season = season,
            period = period,
            condition = condition,
            cloudCoverPercent = cloudCover,
            isStormActive = condition.isStorm,
            isPreviewMode = previewOverride.enabled,
            solarElevationDeg = localAstronomy.solarElevationDeg,
            isSolarAfternoon = localAstronomy.isSolarAfternoon,
            sunArcProgress = localAstronomy.sunArcProgress,
            moonArcProgress = localAstronomy.moonArcProgress,
            moonPhaseFraction = localAstronomy.moonPhaseFraction,
            moonPhaseIndex = moonPhase.moonPhaseIndex,
            moonIlluminationFraction = moonPhase.illuminationFraction,
            orbitBucketMillis = localAstronomy.orbitBucketMillis,
            isSouthernHemisphere = latitude < 0.0,
        )
    }

    internal fun resolveSunBoundsMinutes(
        snapshot: WeatherSnapshot?,
        zoneId: ZoneId,
    ): Pair<Double, Double> {
        if (snapshot == null || snapshot.sunriseEpochMillis <= 0L || snapshot.sunsetEpochMillis <= 0L) {
            return DEFAULT_SUNRISE_MINUTES to DEFAULT_SUNSET_MINUTES
        }
        val durationMinutes = (snapshot.sunsetEpochMillis - snapshot.sunriseEpochMillis) / 60_000.0
        if (durationMinutes !in 60.0..(MINUTES_PER_DAY - 1.0)) {
            return DEFAULT_SUNRISE_MINUTES to DEFAULT_SUNSET_MINUTES
        }
        val sunriseLocal = Instant.ofEpochMilli(snapshot.sunriseEpochMillis).atZone(zoneId)
        val riseMin = sunriseLocal.hour * 60.0 + sunriseLocal.minute + (sunriseLocal.second / 60.0)
        // Mantém sunset > 1440 quando o pôr do sol ocorre após a 00:00 local (ex.: Reiquiavique no verão).
        val setMin = riseMin + durationMinutes
        return riseMin to setMin
    }

    private fun defaultCloudCoverFor(condition: WeatherCondition): Int = when (condition) {
        WeatherCondition.CLEAR -> 8
        WeatherCondition.PARTLY_CLOUDY -> 45
        WeatherCondition.SHOWERS -> 70
        WeatherCondition.OVERCAST -> 88
        WeatherCondition.FOG,
        WeatherCondition.LIGHT_RAIN,
        WeatherCondition.HEAVY_RAIN,
        WeatherCondition.SNOW,
        WeatherCondition.THUNDERSTORM,
        WeatherCondition.THUNDERSTORM_HAIL,
        -> 95
    }
}
