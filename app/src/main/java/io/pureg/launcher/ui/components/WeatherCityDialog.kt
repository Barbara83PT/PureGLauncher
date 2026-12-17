package io.pureg.launcher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.feature.wallpaper.data.DynamicWallpaperRepository
import io.pureg.launcher.feature.wallpaper.data.OpenMeteoClient
import io.pureg.launcher.ui.glass.PureGSideSheet
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.themes.nothing.NothingOverlayCardShell

/**
 * Painel lateral estilo TV para pesquisar e fixar a cidade de meteorologia,
 * com foco inicial direto no campo de pesquisa e resultados verticais limpos (sem lat/lon).
 */
@Composable
fun WeatherCityDialog(
    currentCity: String,
    searchResults: List<OpenMeteoClient.GeocodingCity>,
    isSearching: Boolean,
    searchError: String? = null,
    onSearch: (String) -> Unit,
    onSelectCity: (OpenMeteoClient.GeocodingCity) -> Unit,
    onClearCity: () -> Unit,
    onDismiss: () -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    fun close() {
        onDismiss()
        runCatching { onClosedFocusRequester?.requestFocus() }
    }

    val scheme = LocalPureGVisualScheme.current
    var query by remember(currentCity) { mutableStateOf(currentCity) }
    var hasSearched by remember { mutableStateOf(false) }
    val inputFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { inputFocusRequester.requestFocus() }
    }

    val weatherCityContent: @Composable ColumnScope.() -> Unit = {
        PureGTvTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = stringResource(R.string.weather_dialog_input_placeholder),
            onImeDone = {
                if (query.trim().length >= 2) {
                    hasSearched = true
                    onSearch(query.trim())
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(inputFocusRequester),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PureGFilterChip(
                label = stringResource(R.string.dw_city_dialog_search),
                selected = true,
                onClick = {
                    if (query.trim().length >= 2) {
                        hasSearched = true
                        onSearch(query.trim())
                    }
                },
                modifier = Modifier.weight(1f),
            )
            PureGFilterChip(
                label = stringResource(R.string.weather_dialog_clear),
                selected = false,
                onClick = {
                    onClearCity()
                    close()
                },
                modifier = Modifier.weight(1f),
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
        ) {
            if (isSearching) {
                item(key = "city_searching") {
                    PureGLoadingRow(
                        title = stringResource(R.string.dw_city_dialog_searching),
                        description = query,
                    )
                }
            } else if (searchResults.isNotEmpty()) {
                item(key = "city_results_header") {
                    Text(
                        text = stringResource(R.string.dw_city_dialog_results),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                items(
                    items = searchResults,
                    key = { "${it.name}_${it.latitude}_${it.longitude}" },
                ) { city ->
                    val locationSubtitle = listOfNotNull(
                        city.admin1?.takeIf { it.isNotBlank() },
                        city.country?.takeIf { it.isNotBlank() },
                    ).joinToString(" · ")
                    PureGActionRowCard(
                        title = city.displayLabel(),
                        subtitle = locationSubtitle,
                        onClick = { onSelectCity(city) },
                    )
                }
            } else if (searchError != null) {
                item(key = "city_search_error") {
                    val errorDesc = when (searchError) {
                        DynamicWallpaperRepository.ERROR_OFFLINE ->
                            stringResource(R.string.dw_settings_sync_error_offline)
                        DynamicWallpaperRepository.ERROR_TIMEOUT ->
                            stringResource(R.string.dw_settings_sync_error_timeout)
                        else -> stringResource(R.string.dw_settings_sync_error)
                    }
                    PureGSectionCard(
                        title = stringResource(R.string.dw_settings_sync_error),
                        description = errorDesc,
                        iconRes = R.drawable.ic_dns,
                        accentColor = scheme.error,
                    )
                }
            } else if (hasSearched) {
                item(key = "city_no_results") {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Text(
                            text = stringResource(R.string.dw_city_dialog_no_results_title),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (scheme.profile.isNothing) {
        // Lote 2B — Nothing (Dot-Matrix Modular): side-sheet técnico à direita (Noite e Dia).
        NothingOverlayCardShell(
            title = stringResource(R.string.dw_city_dialog_title),
            subtitle = stringResource(R.string.dw_city_dialog_subtitle),
            onDismiss = { close() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
        ) {
            weatherCityContent()
        }
        return
    }

    PureGSideSheet(
        title = stringResource(R.string.dw_city_dialog_title),
        subtitle = stringResource(R.string.dw_city_dialog_subtitle),
        onDismiss = { close() },
        fillMaxSafeHeight = true,
        onClosedFocusRequester = onClosedFocusRequester,
    ) {
        weatherCityContent()
    }
}
