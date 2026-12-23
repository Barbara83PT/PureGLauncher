package io.pureg.launcher.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import io.pureg.launcher.R
import io.pureg.launcher.feature.wallpaper.data.OpenMeteoClient
import io.pureg.launcher.ui.glass.PureGSideSheet
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.themes.glass.GlassOverlayCardShell
import io.pureg.launcher.ui.themes.nothing.NothingOverlayCardShell

/**
 * Painel lateral estilo TV para pesquisar e fixar a cidade de meteorologia
 * com sugestões automáticas em tempo real (sem geolocalização por IP nem permissões).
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
    onClearSearch: () -> Unit = {},
    onClosedFocusRequester: FocusRequester? = null,
) {
    fun close() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }

    val scheme = LocalPureGVisualScheme.current
    val inputFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { inputFocusRequester.requestFocus() }
    }

    val weatherCityContent: @Composable ColumnScope.() -> Unit = {
        CitySearchAutocompleteSection(
            currentCity = currentCity,
            searchResults = searchResults,
            isSearching = isSearching,
            searchError = searchError,
            onSearch = onSearch,
            onClearSearch = onClearSearch,
            onSelectCity = { city ->
                onSelectCity(city)
                close()
            },
            inputFocusRequester = inputFocusRequester,
            showClearCityButton = currentCity.isNotBlank(),
            onClearCity = {
                onClearCity()
                close()
            },
            modifier = Modifier.weight(1f).fillMaxSize(),
        )
    }

    when {
        scheme.profile.isNothing -> NothingOverlayCardShell(
            title = stringResource(R.string.dw_city_dialog_title),
            subtitle = stringResource(R.string.dw_city_dialog_subtitle),
            onDismiss = { close() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
            content = weatherCityContent,
        )
        scheme.profile.isGlass -> GlassOverlayCardShell(
            title = stringResource(R.string.dw_city_dialog_title),
            subtitle = stringResource(R.string.dw_city_dialog_subtitle),
            onDismiss = { close() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
            content = weatherCityContent,
        )
        else -> PureGSideSheet(
            title = stringResource(R.string.dw_city_dialog_title),
            subtitle = stringResource(R.string.dw_city_dialog_subtitle),
            onDismiss = { close() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
            content = weatherCityContent,
        )
    }
}
