package io.pureg.launcher.feature.wallpaper.domain

import androidx.compose.runtime.Immutable

/**
 * Estações do ano utilizadas na seleção de packs visuais sazonais.
 */
enum class Season(val assetKey: String) {
    SPRING("spring"),
    SUMMER("summer"),
    AUTUMN("autumn"),
    WINTER("winter"),
}

/**
 * Origem do fundo dinâmico no ecrã principal:
 * - MINIMAL_SKY: céu dinâmico em tempo real (modo dinâmico padrão).
 * - CUSTOM_PHOTO: foto personalizada do utilizador com camada meteorológica subtil.
 *
 * Valores legados guardados (ex.: `DYNAMIC_SCENIC`) migram automaticamente para [MINIMAL_SKY].
 */
enum class WallpaperSourceMode(val storedValue: String) {
    MINIMAL_SKY("MINIMAL_SKY"),
    CUSTOM_PHOTO("CUSTOM_PHOTO"),
    ;

    companion object {
        private const val LEGACY_SCENIC_VALUE = "DYNAMIC_SCENIC"

        fun fromStored(raw: String?): WallpaperSourceMode {
            val normalized = raw?.trim() ?: return MINIMAL_SKY
            if (normalized.equals(LEGACY_SCENIC_VALUE, ignoreCase = true)) {
                return MINIMAL_SKY
            }
            return entries.firstOrNull { it.storedValue.equals(normalized, ignoreCase = true) }
                ?: MINIMAL_SKY
        }
    }
}

/**
 * Perfil de animação e resolução do motor fotográfico de wallpapers dinâmicos:
 * - [AUTO]: seleciona automaticamente Estático Otimizado (downscale 720p em memória, 0% GPU parada)
 *   em dispositivos `<= 2 GB RAM` / `isLowRamDevice`, ou Animado Fluido (1080p nativo, 30 FPS) em `> 2 GB RAM`.
 * - [ANIMATED]: força o perfil Animado Fluido (1080p nativo, 30 FPS).
 * - [STATIC]: força o perfil Estático Otimizado (downscale 720p em memória, zero loops contínuos).
 */
enum class SkyMotionMode(val storedValue: String) {
    AUTO("AUTO"),
    ANIMATED("ANIMATED"),
    STATIC("STATIC"),
    ;

    fun resolveEffectiveAnimated(
        totalRamBytes: Long,
        isSystemLowRam: Boolean,
    ): Boolean = when (this) {
        ANIMATED -> true
        STATIC -> false
        AUTO -> !isLowRamForSkyMotion(
            totalRamBytes = totalRamBytes,
            isSystemLowRam = isSystemLowRam,
        )
    }

    companion object {
        const val LOW_RAM_THRESHOLD_BYTES: Long = 2L * 1024L * 1024L * 1024L

        fun isLowRamForSkyMotion(
            totalRamBytes: Long,
            isSystemLowRam: Boolean,
        ): Boolean = isSystemLowRam || (totalRamBytes in 1L..LOW_RAM_THRESHOLD_BYTES)

        fun fromStored(raw: String?): SkyMotionMode =
            entries.firstOrNull { it.storedValue.equals(raw?.trim(), ignoreCase = true) } ?: AUTO
    }
}

/**
 * Intensidade da camada atmosférica sobre a foto personalizada.
 */
enum class CustomPhotoWeatherIntensity(val storedValue: String) {
    OFF("OFF"),
    SUBTLE("SUBTLE"),
    NORMAL("NORMAL"),
    ;

    companion object {
        fun fromStored(raw: String?): CustomPhotoWeatherIntensity =
            entries.firstOrNull { it.storedValue.equals(raw?.trim(), ignoreCase = true) }
                ?: SUBTLE
    }
}

/**
 * Período solar diário que determina a iluminação principal da cena.
 */
enum class DayPeriod(val assetKey: String) {
    SUNRISE("sunrise"),
    DAY("day"),
    SUNSET("sunset"),
    NIGHT("night"),
}

/**
 * Estados meteorológicos mapeados a partir da API Open-Meteo (WMO + nebulosidade + precipitação).
 */
enum class WeatherCondition(val assetKey: String) {
    CLEAR("clear"),
    PARTLY_CLOUDY("partly_cloudy"),
    CLOUDY("cloudy"),
    FOG("fog"),
    RAIN("rain"),
    SNOW("snow"),
    STORM_DRY("storm_dry"),
    STORM_WET("storm_wet"),
    ;

    val isStorm: Boolean
        get() = this == STORM_DRY || this == STORM_WET

    val isPrecipitation: Boolean
        get() = this == RAIN || this == SNOW || this == STORM_WET

    val occludesCelestials: Boolean
        get() = this == FOG ||
            this == RAIN ||
            this == SNOW ||
            this == STORM_DRY ||
            this == STORM_WET
}

/**
 * Informação astronómica sobre a fase lunar atual (idade sinódica, fração iluminada e índice 0..7).
 */
@Immutable
data class MoonPhaseInfo(
    val moonAgeDays: Double,
    val illuminationFraction: Float,
    val moonPhaseIndex: Int,
)

/**
 * Snapshot meteorológico completo obtido da Open-Meteo e persistido em cache local.
 */
@Immutable
data class WeatherSnapshot(
    val cityName: String,
    val latitude: Double,
    val longitude: Double,
    val wmoCode: Int,
    val cloudCoverPercent: Int,
    val precipitationMm: Double,
    val isDay: Boolean,
    val temperatureCelsius: Double,
    val sunriseEpochMillis: Long,
    val sunsetEpochMillis: Long,
    val timezoneId: String,
    val updatedAtMillis: Long,
)

/**
 * Estado opcional de simulação para testes unitários/internos de estação, clima, hora e fase lunar.
 */
@Immutable
data class WallpaperPreviewOverride(
    val enabled: Boolean = false,
    val season: Season = Season.SUMMER,
    val weatherCondition: WeatherCondition = WeatherCondition.CLEAR,
    val timeOfDayMinutes: Int = 12 * 60,
    val moonPhaseIndex: Int = 4,
    val lockMoonVisible: Boolean = true,
)

/**
 * Cena imutável consumida diretamente pelas camadas visuais (Modo A / Modo B),
 * pelo `WallpaperBackdropSampler` e pelo `PureGDreamService`.
 */
@Immutable
data class ResolvedWallpaperScene(
    val season: Season,
    val period: DayPeriod,
    val condition: WeatherCondition,
    val cloudCoverPercent: Int,
    val isStormActive: Boolean,
    val isPreviewMode: Boolean,
    val solarElevationDeg: Float = Float.NaN,
    val isSolarAfternoon: Boolean = false,
    val sunArcProgress: Float = Float.NaN,
    val moonArcProgress: Float = Float.NaN,
    val moonPhaseFraction: Float = Float.NaN,
    val moonPhaseIndex: Int = 0,
    val moonIlluminationFraction: Float = 0f,
    val orbitBucketMillis: Long = 0L,
    val isSouthernHemisphere: Boolean = false,
)
