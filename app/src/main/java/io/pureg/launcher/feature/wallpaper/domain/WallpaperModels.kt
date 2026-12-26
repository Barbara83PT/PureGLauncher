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
 * Política de ativação do tema natalício no fundo dinâmico:
 * - AUTO: ativo de 1 de dezembro até ao Dia de Reis (6 de janeiro), inclusive.
 * - ON: sempre ativo.
 * - OFF: sempre desativado.
 */
enum class ChristmasWallpaperMode(val storedValue: String) {
    AUTO("AUTO"),
    ON("ON"),
    OFF("OFF"),
    ;

    fun isActive(date: java.time.LocalDate): Boolean = when (this) {
        AUTO -> SeasonCalculator.isChristmasPeriod(date)
        ON -> true
        OFF -> false
    }

    companion object {
        fun fromStored(raw: String?): ChristmasWallpaperMode =
            entries.firstOrNull { it.storedValue.equals(raw?.trim(), ignoreCase = true) } ?: AUTO
    }
}

/**
 * Origem do fundo dinâmico no ecrã principal:
 * - DYNAMIC_SCENIC: paisagens dinâmicas sazonais com Sol/Lua e meteorologia.
 * - MINIMAL_SKY: céu dinâmico minimalista em tempo real sem paisagem terrestre.
 * - CUSTOM_PHOTO: foto personalizada do utilizador com camada meteorológica subtil.
 */
enum class WallpaperSourceMode(val storedValue: String) {
    DYNAMIC_SCENIC("DYNAMIC_SCENIC"),
    MINIMAL_SKY("MINIMAL_SKY"),
    CUSTOM_PHOTO("CUSTOM_PHOTO"),
    ;

    companion object {
        fun fromStored(raw: String?): WallpaperSourceMode =
            entries.firstOrNull { it.storedValue.equals(raw?.trim(), ignoreCase = true) }
                ?: DYNAMIC_SCENIC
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
 * Patamares discretos da trajetória diária do Sol e da Lua sobre o arco celeste.
 * Cada patamar ocupa uma faixa fixa do progresso diurno (`sunrise..sunset`) ou noturno
 * (`sunset..sunrise`) e um slot de posição fixo, eliminando a deriva contínua por minutos:
 * a cena visual só muda quando o patamar muda.
 */
enum class CelestialStage(val minProgress: Float, val maxProgress: Float) {
    RISE(0.00f, 0.18f),
    EARLY(0.18f, 0.40f),
    ZENITH(0.40f, 0.60f),
    LATE(0.60f, 0.82f),
    SET(0.82f, 1.00f),
    ;

    companion object {
        /**
         * Mapeia de forma determinística um progresso contínuo (0..1) para o patamar fixo
         * correspondente; valores fora do intervalo são presos em [RISE] / [SET].
         */
        fun fromProgress(progress: Float): CelestialStage {
            val clamped = progress.coerceIn(0f, 1f)
            return entries.firstOrNull { clamped < it.maxProgress } ?: SET
        }
    }
}

/**
 * Período solar diário que determina a iluminação principal da paisagem.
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
 * Posição normalizada, opacidade e temperatura de cor do Sol sobre o arco celeste.
 * A posição (`x`, `y`) corresponde ao slot fixo do patamar [stage]; `progress` mantém
 * o progresso contínuo do dia para leitura informativa (simulador/definições).
 */
@Immutable
data class SunPosition(
    val x: Float,
    val y: Float,
    val alpha: Float,
    val colorArgb: Long,
    val progress: Float,
    val stage: CelestialStage,
    val isVisible: Boolean,
)

/**
 * Posição normalizada, fase e opacidade da Lua. A rotação é fixa em 0° e a posição
 * (`x`, `y`) corresponde ao slot fixo do patamar [stage] durante a noite.
 */
@Immutable
data class MoonPosition(
    val x: Float,
    val y: Float,
    val rotationDeg: Float,
    val alpha: Float,
    val phaseIndex: Int,
    val illuminationFraction: Float,
    val progress: Float,
    val stage: CelestialStage,
    val isVisible: Boolean,
)

/**
 * Estado combinado do Sol e da Lua no céu atual.
 */
@Immutable
data class CelestialState(
    val sun: SunPosition,
    val moon: MoonPosition,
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
 * Estado do simulador QA para testar estações, clima, hora (0..1439) e fase lunar ao vivo.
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
 * Cena imutável consumida diretamente pela camada visual em Compose e pelo DreamService.
 */
@Immutable
data class ResolvedWallpaperScene(
    val season: Season,
    val period: DayPeriod,
    val condition: WeatherCondition,
    val cloudCoverPercent: Int,
    val primaryImageUri: String,
    val flashImageUri: String?,
    val foregroundMaskUri: String?,
    val celestial: CelestialState,
    val showWaterReflection: Boolean,
    val reflectionX: Float,
    val reflectionAlpha: Float,
    val reflectionColorArgb: Long,
    val isStormActive: Boolean,
    val isPreviewMode: Boolean,
    val skyMaskUri: String? = null,
    val waterMaskUri: String? = null,
    val isFallbackAsset: Boolean = false,
    val isChristmasActive: Boolean = false,
    val activeCelestialStage: CelestialStage = CelestialStage.ZENITH,
)

/**
 * Contrato puro para resolução de URIs de assets locais/remotos sem acoplamento ao Context Android.
 */
interface WallpaperAssetLookup {
    fun resolvePrimaryUri(
        season: Season,
        period: DayPeriod,
        condition: WeatherCondition,
    ): String

    fun resolveFlashUri(
        season: Season,
        period: DayPeriod,
        condition: WeatherCondition,
    ): String?

    fun resolveForegroundMaskUri(season: Season): String?

    fun resolveSkyMaskUri(): String? = null

    fun resolveWaterMaskUri(): String? = null
}
