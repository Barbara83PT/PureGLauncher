package io.pureg.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.wallpaper.data.DynamicWallpaperRepository
import io.pureg.launcher.feature.wallpaper.data.OpenMeteoClient
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.TvFocusDefaults
import io.pureg.launcher.ui.themes.nothing.DotIndicator
import io.pureg.launcher.ui.themes.nothing.rememberNothingDotTokens
import kotlinx.coroutines.delay

internal const val CITY_AUTOCOMPLETE_DEBOUNCE_MS = 350L
internal const val CITY_AUTOCOMPLETE_MIN_CHARS = 2

/**
 * Componente reutilizável de pesquisa de cidade com sugestões automáticas em tempo real
 * sobre a Open-Meteo Geocoding API, adaptado aos 3 temas (Material, Glass e Nothing — Dia/Noite).
 *
 * Utilizado tanto em [WeatherCityDialog] como no Passo 3 do Assistente Inicial.
 */
@Composable
fun CitySearchAutocompleteSection(
    currentCity: String,
    searchResults: List<OpenMeteoClient.GeocodingCity>,
    isSearching: Boolean,
    searchError: String? = null,
    onSearch: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSelectCity: (OpenMeteoClient.GeocodingCity) -> Unit,
    modifier: Modifier = Modifier,
    inputFocusRequester: FocusRequester = remember { FocusRequester() },
    downTargetFocusRequester: FocusRequester? = null,
    showClearCityButton: Boolean = false,
    onClearCity: (() -> Unit)? = null,
    resultsListMaxHeight: Dp? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val isNothing = scheme.profile.isNothing
    val isGlass = scheme.profile.isGlass
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val nothingTokens = rememberNothingDotTokens()

    var query by remember(currentCity) { mutableStateOf(currentCity) }
    var lastTriggeredQuery by remember { mutableStateOf("") }
    val firstResultFocusRequester = remember { FocusRequester() }
    val clearButtonFocusRequester = remember { FocusRequester() }

    val suggestions = remember(searchResults) {
        OpenMeteoClient.deduplicateCities(
            cities = searchResults,
            limit = OpenMeteoClient.MAX_CITY_SUGGESTIONS,
        )
    }

    // Debounce automático de 350 ms a partir de 2 caracteres (cancela pesquisa anterior ao mudar query)
    LaunchedEffect(query) {
        val trimmed = query.trim()
        if (trimmed.length < CITY_AUTOCOMPLETE_MIN_CHARS) {
            lastTriggeredQuery = ""
            onClearSearch()
            return@LaunchedEffect
        }
        delay(CITY_AUTOCOMPLETE_DEBOUNCE_MS)
        lastTriggeredQuery = trimmed
        onSearch(trimmed)
    }

    val trimmedQuery = query.trim()
    val hasActiveQuery = trimmedQuery.length >= CITY_AUTOCOMPLETE_MIN_CHARS
    val hasSearchedCurrentQuery = hasActiveQuery && lastTriggeredQuery == trimmedQuery
    val canShowClear = showClearCityButton && currentCity.isNotBlank() && onClearCity != null

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PureGTvTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = stringResource(R.string.weather_dialog_input_placeholder),
            onImeDone = {
                if (suggestions.isNotEmpty()) {
                    runCatching { firstResultFocusRequester.requestFocus() }
                } else if (trimmedQuery.length >= CITY_AUTOCOMPLETE_MIN_CHARS) {
                    lastTriggeredQuery = trimmedQuery
                    onSearch(trimmedQuery)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(inputFocusRequester)
                .focusProperties {
                    when {
                        canShowClear -> down = clearButtonFocusRequester
                        suggestions.isNotEmpty() -> down = firstResultFocusRequester
                        downTargetFocusRequester != null -> down = downTargetFocusRequester
                    }
                },
        )

        if (canShowClear) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    if (isNothing) {
                        DotIndicator(color = nothingTokens.focusDot, sizeDp = 6.dp)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Text(
                        text = if (isNothing) currentCity.uppercase() else currentCity,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = scheme.labelFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                PureGFilterChip(
                    label = if (isNothing) {
                        stringResource(R.string.weather_dialog_clear).uppercase()
                    } else {
                        stringResource(R.string.weather_dialog_clear)
                    },
                    selected = false,
                    onClick = { onClearCity?.invoke() },
                    modifier = Modifier
                        .focusRequester(clearButtonFocusRequester)
                        .focusProperties {
                            up = inputFocusRequester
                            if (suggestions.isNotEmpty()) {
                                down = firstResultFocusRequester
                            } else if (downTargetFocusRequester != null) {
                                down = downTargetFocusRequester
                            }
                        },
                )
            }
        }

        // Indicador discreto de pesquisa em curso (nunca bloqueia o teclado)
        if (isSearching) {
            PureGLoadingRow(
                title = stringResource(R.string.dw_city_dialog_searching),
                description = trimmedQuery,
            )
        }

        val listModifier = if (resultsListMaxHeight != null) {
            Modifier
                .fillMaxWidth()
                .heightIn(max = resultsListMaxHeight)
        } else {
            Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
        }

        when {
            suggestions.isNotEmpty() -> {
                val resultsHeader = stringResource(R.string.dw_city_dialog_results)
                Text(
                    text = if (isNothing) resultsHeader.uppercase() else resultsHeader,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = if (isNothing) scheme.displayFont else scheme.labelFont,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = if (isNothing) 0.9.sp else 0.sp,
                    ),
                    color = scheme.onSurfaceVariant,
                )

                val suggestionsListState = rememberLazyListState()
                LazyColumn(
                    state = suggestionsListState,
                    modifier = listModifier.verticalFadingEdges(
                        topHeight = if (suggestionsListState.canScrollBackward) 12.dp else 0.dp,
                        bottomHeight = if (suggestionsListState.canScrollForward) 16.dp else 0.dp,
                        enabled = !ultraLight,
                    ),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                ) {
                    itemsIndexed(
                        items = suggestions,
                        key = { idx, city -> "${city.name}_${city.admin1}_${city.country}_$idx" },
                        contentType = { _, _ -> "city_suggestion_row" },
                    ) { idx, city ->
                        val isSelectedCurrent = currentCity.isNotBlank() &&
                            city.name.equals(currentCity.trim(), ignoreCase = true)
                        CitySuggestionRow(
                            city = city,
                            isCurrent = isSelectedCurrent,
                            isNothing = isNothing,
                            isGlass = isGlass,
                            ultraLight = ultraLight,
                            onClick = { onSelectCity(city) },
                            modifier = Modifier
                                .then(
                                    if (idx == 0) {
                                        Modifier.focusRequester(firstResultFocusRequester)
                                    } else {
                                        Modifier
                                    },
                                )
                                .focusProperties {
                                    if (idx == 0) {
                                        up = if (canShowClear) clearButtonFocusRequester else inputFocusRequester
                                    }
                                    if (idx == suggestions.lastIndex && downTargetFocusRequester != null) {
                                        down = downTargetFocusRequester
                                    }
                                },
                        )
                    }
                }
            }

            !isSearching && searchError != null && hasActiveQuery -> {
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
                    iconRes = R.drawable.ic_weather,
                    accentColor = scheme.error,
                )
            }

            !isSearching && hasSearchedCurrentQuery && suggestions.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.dw_city_dialog_no_results_title),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = scheme.bodyFont,
                            fontSize = 14.sp,
                        ),
                        color = scheme.onSurfaceVariant,
                    )
                }
            }

            !isSearching && !hasActiveQuery -> {
                Text(
                    text = stringResource(R.string.weather_city_autocomplete_hint),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = scheme.bodyFont,
                        fontSize = 13.sp,
                    ),
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CitySuggestionRow(
    city: OpenMeteoClient.GeocodingCity,
    isCurrent: Boolean,
    isNothing: Boolean,
    isGlass: Boolean,
    ultraLight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val nothingTokens = rememberNothingDotTokens()
    val shape = RoundedCornerShape(scheme.chipRadius)
    var isFocused by remember { mutableStateOf(false) }

    val restBg = when {
        isCurrent -> scheme.itemSelectedBg
        isGlass && scheme.isDay -> scheme.cardSurface.copy(alpha = 0.88f)
        isGlass -> scheme.cardSurface.copy(alpha = 0.72f)
        else -> scheme.surfaceContainerHigh
    }
    val restFg = if (isCurrent) scheme.itemSelectedText else scheme.onSurface
    val subtitle = city.subtitleLabel()

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = restBg,
            contentColor = restFg,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (isCurrent) {
                Border(BorderStroke(scheme.selectedBorderWidth, scheme.itemSelectedBorder), shape = shape)
            } else if (isNothing) {
                Border(BorderStroke(1.dp, scheme.dividerSubtle), shape = shape)
            } else {
                Border(BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.45f)), shape = shape)
            },
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else scheme.focusScaleLine,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isNothing && isCurrent) {
                DotIndicator(color = nothingTokens.focusDot, sizeDp = 7.dp)
            } else {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = if (isFocused) scheme.itemFocusedText else scheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = if (isNothing) city.name.uppercase() else city.name,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = scheme.headlineFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        letterSpacing = if (isNothing) 0.5.sp else 0.sp,
                    ),
                    color = if (isFocused) scheme.itemFocusedText else restFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = if (isNothing) subtitle.uppercase() else subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = if (isNothing) scheme.labelFont else scheme.bodyFont,
                            fontSize = 12.sp,
                        ),
                        color = if (isFocused) {
                            scheme.itemFocusedText.copy(alpha = 0.80f)
                        } else if (isCurrent) {
                            scheme.itemSelectedText.copy(alpha = 0.80f)
                        } else {
                            scheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (isCurrent) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = if (isFocused) scheme.itemFocusedText else scheme.itemSelectedText,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
