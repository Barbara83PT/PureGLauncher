package io.pureg.launcher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.feature.wallpaper.data.OpenMeteoClient
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.glass.PureGTvDialog
import io.pureg.launcher.ui.theme.PureGColors
import java.util.Locale

/**
 * Seletor único e partilhado de cidade/localização via geocodificação Open-Meteo,
 * deteção automática ou sugestões rápidas — usado pelo Wallpaper Dinâmico e pelo Ecrã de Bloqueio.
 */
@Composable
fun WeatherCityDialog(
    currentCity: String,
    searchResults: List<OpenMeteoClient.GeocodingCity>,
    isSearching: Boolean,
    onSearch: (String) -> Unit,
    onSelectCity: (OpenMeteoClient.GeocodingCity) -> Unit,
    onSelectQuickCity: (String) -> Unit,
    onAutoDetect: () -> Unit,
    onClearCity: () -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember(currentCity) { mutableStateOf(currentCity) }
    val searchFocusRequester = remember { FocusRequester() }

    LaunchedEffect(query) {
        val trimmed = query.trim()
        if (trimmed.length >= 2 && !trimmed.equals(currentCity.trim(), ignoreCase = true)) {
            kotlinx.coroutines.delay(450L)
            onSearch(trimmed)
        }
    }

    val quickCities = listOf(
        stringResource(R.string.weather_quick_city_lisbon),
        stringResource(R.string.weather_quick_city_porto),
        stringResource(R.string.weather_quick_city_london),
        stringResource(R.string.weather_quick_city_madrid),
    )

    LaunchedEffect(Unit) {
        runCatching { searchFocusRequester.requestFocus() }
    }

    PureGTvDialog(onDismissRequest = onDismiss) {
        PureGGlassDialogSurface(
            modifier = Modifier.widthIn(min = 500.dp, max = 720.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = stringResource(R.string.dw_city_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = PureGColors.OnBackground,
                )
                Text(
                    text = stringResource(R.string.dw_city_dialog_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = PureGColors.OnSurfaceMuted,
                )

                PureGTvTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = stringResource(R.string.weather_dialog_input_placeholder),
                    onImeDone = { onSearch(query) },
                    modifier = Modifier.fillMaxWidth(),
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PureGFilterChip(
                        label = stringResource(R.string.dw_city_dialog_search),
                        selected = true,
                        onClick = { onSearch(query) },
                        modifier = Modifier.focusRequester(searchFocusRequester),
                    )
                    PureGFilterChip(
                        label = stringResource(R.string.dw_city_dialog_auto_detect),
                        selected = false,
                        onClick = onAutoDetect,
                    )
                    PureGFilterChip(
                        label = stringResource(R.string.weather_dialog_clear),
                        selected = false,
                        onClick = {
                            onClearCity()
                            onDismiss()
                        },
                    )
                    PureGFilterChip(
                        label = stringResource(R.string.app_menu_close),
                        selected = false,
                        onClick = onDismiss,
                    )
                }

                if (isSearching) {
                    PureGLoadingRow(
                        title = stringResource(R.string.dw_city_dialog_searching),
                        description = query,
                    )
                } else if (searchResults.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.dw_city_dialog_results),
                            style = MaterialTheme.typography.labelLarge,
                            color = PureGColors.OnSurfaceMuted,
                        )
                        searchResults.forEach { city ->
                            PureGActionRowCard(
                                title = city.displayLabel(),
                                subtitle = String.format(
                                    Locale.US,
                                    "%.2f, %.2f",
                                    city.latitude,
                                    city.longitude,
                                ),
                                onClick = { onSelectCity(city) },
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.weather_dialog_quick_cities),
                        style = MaterialTheme.typography.labelLarge,
                        color = PureGColors.OnSurfaceMuted,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        quickCities.forEach { cityName ->
                            PureGFilterChip(
                                label = cityName,
                                selected = currentCity.equals(cityName, ignoreCase = true),
                                onClick = { onSelectQuickCity(cityName) },
                            )
                        }
                    }
                }
            }
        }
    }
}
