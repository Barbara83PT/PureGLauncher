package io.pureg.launcher.feature.weather

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import io.pureg.launcher.R
import io.pureg.launcher.core.wallpaper.WeatherCondition

/**
 * Estado imutável da meteorologia apresentada no cabeçalho da página inicial e no protetor de ecrã.
 */
@Immutable
data class WeatherState(
    val cityName: String = "",
    val temperatureCelsius: Int? = null,
    val condition: WeatherCondition = WeatherCondition.CLEAR,
    val isNight: Boolean = false,
    val isLoading: Boolean = false,
    val hasError: Boolean = false,
    val updatedAtMillis: Long = 0L,
) {
    val isConfigured: Boolean
        get() = cityName.isNotBlank()

    /** Verdadeiro quando os dados vêm de cache antiga (sem sync recente). */
    val isStale: Boolean
        get() = updatedAtMillis > 0L && (System.currentTimeMillis() - updatedAtMillis) > STALE_THRESHOLD_MILLIS

    /** Verdadeiro quando a cidade mostrada é apenas a predefinição de reserva. */
    val isFallbackCity: Boolean
        get() = cityName.equals(FALLBACK_CITY, ignoreCase = true)

    companion object {
        const val STALE_THRESHOLD_MILLIS: Long = 3L * 60L * 60L * 1000L
        /** Nome de cidade de reserva legado (mantido apenas para compatibilidade de dados antigos). */
        const val FALLBACK_CITY: String = "Lisbon"
    }

    @StringRes
    fun conditionLabelRes(): Int = when (condition) {
        WeatherCondition.CLEAR -> R.string.weather_condition_clear
        WeatherCondition.CLOUDY -> R.string.weather_condition_cloudy
        WeatherCondition.RAIN -> R.string.weather_condition_rain
        WeatherCondition.SNOW -> R.string.weather_condition_snow
        WeatherCondition.STORM -> R.string.weather_condition_storm
        WeatherCondition.FOG -> R.string.weather_condition_fog
    }
}

@Immutable
data class HourlyForecastItem(
    val timeLabel: String,
    val temperatureCelsius: Int,
    val condition: WeatherCondition,
    val isNight: Boolean,
    val precipitationProbability: Int,
)

@Immutable
data class DailyForecastItem(
    val dateIso: String,
    val tempMinCelsius: Int,
    val tempMaxCelsius: Int,
    val condition: WeatherCondition,
    val precipitationProbabilityMax: Int,
)

@Immutable
data class WeatherDetailUiState(
    val isOpen: Boolean = false,
    val isLoading: Boolean = false,
    val hasError: Boolean = false,
    val cityName: String = "",
    val currentTempCelsius: Int? = null,
    val currentCondition: WeatherCondition = WeatherCondition.CLEAR,
    val hourly: List<HourlyForecastItem> = emptyList(),
    val daily: List<DailyForecastItem> = emptyList(),
)
