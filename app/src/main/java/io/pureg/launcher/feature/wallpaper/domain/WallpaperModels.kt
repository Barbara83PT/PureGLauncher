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
 * 10 estados meteorológicos visuais mapeados a partir dos 28 códigos WMO da API Open-Meteo.
 */
enum class WeatherCondition(val assetKey: String) {
    CLEAR("clear"),
    PARTLY_CLOUDY("partly_cloudy"),
    OVERCAST("overcast"),
    FOG("fog"),
    LIGHT_RAIN("light_rain"),
    HEAVY_RAIN("heavy_rain"),
    SHOWERS("showers"),
    SNOW("snow"),
    THUNDERSTORM("thunderstorm"),
    THUNDERSTORM_HAIL("thunderstorm_hail"),
    ;

    val isStorm: Boolean
        get() = this == THUNDERSTORM || this == THUNDERSTORM_HAIL

    val hasHail: Boolean
        get() = this == THUNDERSTORM_HAIL

    val isPrecipitation: Boolean
        get() = this == LIGHT_RAIN ||
            this == HEAVY_RAIN ||
            this == SHOWERS ||
            this == SNOW ||
            this == THUNDERSTORM ||
            this == THUNDERSTORM_HAIL

    val occludesCelestials: Boolean
        get() = this == OVERCAST ||
            this == FOG ||
            this == LIGHT_RAIN ||
            this == HEAVY_RAIN ||
            this == SNOW ||
            this == THUNDERSTORM ||
            this == THUNDERSTORM_HAIL

    val allowsStars: Boolean
        get() = this == CLEAR || this == PARTLY_CLOUDY

    companion object {
        /**
         * Resolve valores guardados no DataStore/preferências mantendo retrocompatibilidade
         * com os nomes legados (`CLOUDY`, `RAIN`, `STORM_DRY`, `STORM_WET`, `STORM`).
         */
        fun fromStored(raw: String?): WeatherCondition {
            val normalized = raw?.trim()?.uppercase() ?: return CLEAR
            return when (normalized) {
                "CLOUDY" -> OVERCAST
                "RAIN" -> LIGHT_RAIN
                "STORM", "STORM_DRY", "STORM_WET" -> THUNDERSTORM
                else -> entries.firstOrNull {
                    it.name.equals(normalized, ignoreCase = true) ||
                        it.assetKey.equals(normalized, ignoreCase = true)
                } ?: CLEAR
            }
        }
    }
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
