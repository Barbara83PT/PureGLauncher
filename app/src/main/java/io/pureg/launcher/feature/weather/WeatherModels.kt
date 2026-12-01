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
