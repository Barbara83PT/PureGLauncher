package io.pureg.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import io.pureg.launcher.core.wallpaper.WeatherCondition
import io.pureg.launcher.feature.wallpaper.data.OpenMeteoClient
import io.pureg.launcher.feature.wallpaper.ui.DynamicWallpaperUiState
import io.pureg.launcher.feature.weather.DailyForecastItem
import io.pureg.launcher.feature.weather.HourlyForecastItem
import io.pureg.launcher.feature.weather.MoonPhaseCalculator
import io.pureg.launcher.feature.weather.WeatherDetailUiState
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.themes.glass.GlassTvOsTokens
import io.pureg.launcher.ui.themes.glass.glassTvOsSurface
import io.pureg.launcher.ui.themes.glass.rememberGlassTvOsTokens
import io.pureg.launcher.ui.themes.nothing.DotIndicator
import io.pureg.launcher.ui.themes.nothing.nothingPanelDotGrid
import io.pureg.launcher.ui.themes.nothing.nothingPanelShape
import io.pureg.launcher.ui.themes.nothing.rememberNothingDotTokens
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun WeatherForecastSideSheet(
    state: WeatherDetailUiState,
    dynamicWallpaperUiState: DynamicWallpaperUiState,
    onRefresh: () -> Unit,
    onSearchCities: (String) -> Unit,
    onClearCitySearch: () -> Unit,
    onClearSavedCity: () -> Unit = {},
    onSelectCity: (OpenMeteoClient.GeocodingCity) -> Unit,
    onDismiss: () -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val glassTokens = rememberGlassTvOsTokens()
    val nothingTokens = rememberNothingDotTokens()
    val isGlass = scheme.profile.isGlass
    val isNothing = scheme.profile.isNothing

    var showCityPicker by remember { mutableStateOf(false) }
    val locationButtonFocusRequester = remember { FocusRequester() }
    val refreshButtonFocusRequester = remember { FocusRequester() }
    var lastFocusedHourlyIndex by remember(state.hourly.size) { mutableIntStateOf(0) }
    val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
    val hourlyListState = androidx.compose.foundation.lazy.rememberLazyListState()
    val visibleHourlyFocusRequester = remember { FocusRequester() }
    val activeHourlyAnchorIndex by remember(hourlyListState, state.hourly.size) {
        androidx.compose.runtime.derivedStateOf {
            val visibleIndices = hourlyListState.layoutInfo.visibleItemsInfo.map { it.index }
            when {
                lastFocusedHourlyIndex in visibleIndices -> lastFocusedHourlyIndex
                visibleIndices.isNotEmpty() -> visibleIndices.first()
                else -> hourlyListState.firstVisibleItemIndex.coerceIn(0, (state.hourly.lastIndex).coerceAtLeast(0))
            }
        }
    }
    val activeHourlyTarget = if (state.hourly.isNotEmpty()) visibleHourlyFocusRequester else null
    val todayLabel = stringResource(R.string.weather_forecast_today)
    val conditionLabel = stringResource(conditionLabelRes(state.currentCondition))
    val cityTitle = state.cityName.ifBlank { stringResource(R.string.widgets_weather_title_simple) }
    val moonInfo = remember(
        state.currentCondition,
        dynamicWallpaperUiState.scene?.cloudCoverPercent,
    ) {
        MoonPhaseCalculator.calculate(
            epochMillisUtc = System.currentTimeMillis(),
            condition = state.currentCondition,
            cloudCoverPercent = dynamicWallpaperUiState.scene?.cloudCoverPercent,
        )
    }

    fun dismissAndRestoreFocus() {
        onDismiss()
        runCatching { onClosedFocusRequester?.requestFocus() }
    }

    BackHandler(enabled = !showCityPicker) {
        dismissAndRestoreFocus()
    }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { locationButtonFocusRequester.requestFocus() }
    }

    // Recarrega automaticamente quando a localização é alterada no seletor de cidade
    var lastObservedCoords by remember {
        mutableStateOf(dynamicWallpaperUiState.latitude to dynamicWallpaperUiState.longitude)
    }
    LaunchedEffect(dynamicWallpaperUiState.latitude, dynamicWallpaperUiState.longitude) {
        val currentCoords = dynamicWallpaperUiState.latitude to dynamicWallpaperUiState.longitude
        if (currentCoords != lastObservedCoords) {
            lastObservedCoords = currentCoords
            if (currentCoords.first != null && currentCoords.second != null) {
                onRefresh()
            }
        }
    }

    val backdropScrimColor = when {
        isGlass -> scheme.surface.copy(alpha = if (scheme.isDay) 0.42f else 0.56f)
        isNothing -> scheme.surface.copy(alpha = 0.94f)
        else -> scheme.surface.copy(alpha = if (scheme.isDay) 0.94f else 0.92f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .focusGroup()
            .background(backdropScrimColor)
            .then(
                if (isNothing) {
                    Modifier.nothingPanelDotGrid(
                        ultraLightActive = ultraLight,
                        dotColor = scheme.onSurface.copy(alpha = 0.05f),
                    )
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 48.dp, vertical = 27.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Cabeçalho de ecrã inteiro adaptado ao tema ativo
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (isNothing) {
                            DotIndicator(color = nothingTokens.focusDot, sizeDp = 10.dp)
                        } else {
                            WeatherConditionGlyph(
                                condition = state.currentCondition,
                                tint = scheme.primary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Text(
                            text = if (isNothing) cityTitle.uppercase() else cityTitle,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = scheme.headlineFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 28.sp,
                                letterSpacing = if (isNothing) 1.sp else 0.sp,
                            ),
                            color = if (isGlass) glassTokens.text else scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (state.currentTempCelsius != null) {
                            Text(
                                text = "${state.currentTempCelsius}°C",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = scheme.displayFont,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if (isNothing) nothingTokens.focusDot else scheme.primary,
                            )
                        }
                        Text(
                            text = if (isNothing) conditionLabel.uppercase() else conditionLabel,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = scheme.bodyFont,
                                fontSize = 16.sp,
                            ),
                            color = if (isGlass) glassTokens.textMuted else scheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val moonPhaseLabel = stringResource(moonInfo.phase.labelRes)
                        val moonIllumLabel = stringResource(
                            R.string.weather_moon_illumination_fmt,
                            moonInfo.illuminationPercent,
                        )
                        val moonObscuredLabel = stringResource(R.string.weather_moon_obscured)
                        val moonSummary = buildString {
                            append(moonPhaseLabel)
                            append(" · ")
                            append(moonIllumLabel)
                            if (moonInfo.isObscuredByClouds) {
                                append(" · ")
                                append(moonObscuredLabel)
                            }
                        }
                        MoonPhaseIcon(
                            phase = moonInfo.phase,
                            tint = if (isNothing) nothingTokens.focusDot else scheme.primary,
                            isObscuredByClouds = moonInfo.isObscuredByClouds,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isNothing) moonSummary.uppercase() else moonSummary,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = if (isNothing) scheme.labelFont else scheme.bodyFont,
                                fontSize = 13.sp,
                                fontFeatureSettings = "tnum",
                                letterSpacing = if (isNothing) 0.6.sp else 0.sp,
                            ),
                            color = if (isGlass) glassTokens.textMuted else scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                val headerDownTarget = activeHourlyTarget
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ForecastHeaderButton(
                        label = stringResource(R.string.weather_forecast_change_location),
                        icon = Icons.Rounded.LocationOn,
                        onClick = { showCityPicker = true },
                        isGlass = isGlass,
                        isNothing = isNothing,
                        glassTokens = glassTokens,
                        ultraLight = ultraLight,
                        modifier = Modifier
                            .focusRequester(locationButtonFocusRequester)
                            .focusProperties {
                                up = FocusRequester.Cancel
                                applyHorizontalFocus(
                                    layoutDirection = layoutDirection,
                                    start = FocusRequester.Cancel,
                                    end = refreshButtonFocusRequester,
                                )
                                if (headerDownTarget != null) down = headerDownTarget
                            },
                    )
                    ForecastHeaderButton(
                        label = stringResource(R.string.weather_forecast_refresh),
                        icon = Icons.Rounded.Refresh,
                        onClick = onRefresh,
                        isGlass = isGlass,
                        isNothing = isNothing,
                        glassTokens = glassTokens,
                        ultraLight = ultraLight,
                        modifier = Modifier
                            .focusRequester(refreshButtonFocusRequester)
                            .focusProperties {
                                up = FocusRequester.Cancel
                                applyHorizontalFocus(
                                    layoutDirection = layoutDirection,
                                    start = locationButtonFocusRequester,
                                    end = FocusRequester.Cancel,
                                )
                                if (headerDownTarget != null) down = headerDownTarget
                            },
                    )
                }
            }

            // Corpo principal em ecrã inteiro
            when {
                state.isLoading && state.hourly.isEmpty() && state.daily.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.weather_loading),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = scheme.bodyFont),
                            color = if (isGlass) glassTokens.textMuted else scheme.onSurfaceVariant,
                        )
                    }
                }

                state.hasError && state.hourly.isEmpty() && state.daily.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.weather_error),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = scheme.bodyFont),
                            color = scheme.error,
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                    ) {
                        if (state.hourly.isNotEmpty()) {
                            item(key = "hourly_header") {
                                val titleText = stringResource(R.string.weather_forecast_hourly_title)
                                Text(
                                    text = if (isNothing) titleText.uppercase() else titleText,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = if (isNothing) scheme.displayFont else scheme.labelFont,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = if (isNothing) 0.9.sp else 0.sp,
                                    ),
                                    color = if (isGlass) glassTokens.textMuted else scheme.onSurfaceVariant,
                                )
                            }
                            item(key = "hourly_row") {
                                androidx.compose.foundation.lazy.LazyRow(
                                    state = hourlyListState,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    items(
                                        count = state.hourly.size,
                                        key = { idx -> "hour_$idx" },
                                    ) { idx ->
                                        val hour = state.hourly[idx]
                                        HourlyForecastCard(
                                            item = hour,
                                            isGlass = isGlass,
                                            isNothing = isNothing,
                                            glassTokens = glassTokens,
                                            ultraLight = ultraLight,
                                            modifier = Modifier
                                                .then(
                                                    if (idx == activeHourlyAnchorIndex) {
                                                        Modifier.focusRequester(visibleHourlyFocusRequester)
                                                    } else {
                                                        Modifier
                                                    },
                                                )
                                                .onFocusChanged { focusState ->
                                                    if (focusState.isFocused) {
                                                        lastFocusedHourlyIndex = idx
                                                    }
                                                }
                                                .focusProperties {
                                                    up = locationButtonFocusRequester
                                                    applyHorizontalFocus(
                                                        layoutDirection = layoutDirection,
                                                        start = if (idx == 0) FocusRequester.Cancel else null,
                                                        end = if (idx == state.hourly.lastIndex) FocusRequester.Cancel else null,
                                                    )
                                                },
                                        )
                                    }
                                }
                            }
                        }

                        if (state.daily.isNotEmpty()) {
                            item(key = "daily_header") {
                                val titleText = stringResource(R.string.weather_forecast_daily_title)
                                Text(
                                    text = if (isNothing) titleText.uppercase() else titleText,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = if (isNothing) scheme.displayFont else scheme.labelFont,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = if (isNothing) 0.9.sp else 0.sp,
                                    ),
                                    color = if (isGlass) glassTokens.textMuted else scheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }

                            val dayPairs = state.daily.chunked(2)
                            items(
                                count = dayPairs.size,
                                key = { idx -> "day_pair_$idx" },
                            ) { pairIdx ->
                                val pair = dayPairs[pairIdx]
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    pair.forEachIndexed { colIdx, day ->
                                        val globalDayIndex = pairIdx * 2 + colIdx
                                        DailyForecastCard(
                                            item = day,
                                            isToday = globalDayIndex == 0,
                                            todayLabel = todayLabel,
                                            isGlass = isGlass,
                                            isNothing = isNothing,
                                            glassTokens = glassTokens,
                                            ultraLight = ultraLight,
                                            modifier = Modifier
                                                .weight(1f)
                                                .focusProperties {
                                                    if (pairIdx == 0) {
                                                        up = activeHourlyTarget ?: locationButtonFocusRequester
                                                    }
                                                },
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showCityPicker) {
            WeatherCityDialog(
                currentCity = dynamicWallpaperUiState.cityName,
                searchResults = dynamicWallpaperUiState.citySearchResults,
                isSearching = dynamicWallpaperUiState.isSearchingCities,
                searchError = dynamicWallpaperUiState.citySearchError,
                onSearch = onSearchCities,
                onClearSearch = onClearCitySearch,
                onSelectCity = { city ->
                    onSelectCity(city)
                    showCityPicker = false
                    runCatching { locationButtonFocusRequester.requestFocus() }
                },
                onClearCity = {
                    onClearSavedCity()
                    onClearCitySearch()
                    showCityPicker = false
                    dismissAndRestoreFocus()
                },
                onDismiss = { showCityPicker = false },
                onClosedFocusRequester = locationButtonFocusRequester,
            )
        }
    }
}

@Composable
private fun ForecastHeaderButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    isGlass: Boolean,
    isNothing: Boolean,
    glassTokens: GlassTvOsTokens,
    ultraLight: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val nothingTokens = rememberNothingDotTokens()
    var isFocused by remember { mutableStateOf(false) }
    val shape = if (isNothing) nothingPanelShape(scheme) else RoundedCornerShape(scheme.chipRadius)
    val restContainer = when {
        isGlass -> Color.Transparent
        isNothing -> scheme.cardSurface
        else -> scheme.surfaceContainerHigh
    }
    val focusBg = when {
        isGlass -> glassTokens.focusBg
        isNothing -> nothingTokens.focusSurface
        else -> scheme.itemFocusedBg
    }
    val focusFg = when {
        isGlass -> glassTokens.focusText
        isNothing -> nothingTokens.focusContent
        else -> scheme.itemFocusedText
    }
    val restFg = if (isGlass) glassTokens.text else scheme.onSurface
    val fg = if (isFocused) focusFg else restFg

    Surface(
        onClick = onClick,
        modifier = modifier
            .height(44.dp)
            .then(
                if (isGlass && !isFocused) {
                    Modifier.glassTvOsSurface(
                        tokens = glassTokens,
                        cornerRadius = scheme.chipRadius,
                        ultraLight = ultraLight,
                        baseColor = glassTokens.pillBg,
                    )
                } else {
                    Modifier
                },
            )
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = restContainer,
            contentColor = restFg,
            focusedContainerColor = focusBg,
            focusedContentColor = focusFg,
            pressedContainerColor = focusBg,
            pressedContentColor = focusFg,
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (isNothing) {
                Border(BorderStroke(1.dp, scheme.sheetBorder), shape = shape)
            } else {
                Border.None
            },
            focusedBorder = if (isGlass) {
                Border.None
            } else {
                Border(
                    BorderStroke(scheme.focusBorderWidth, if (isNothing) nothingTokens.focusRing else scheme.itemFocusedBorder),
                    shape = shape,
                )
            },
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = if (ultraLight) 1.0f else scheme.focusScale),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = if (isNothing) label.uppercase() else label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = if (isNothing) scheme.displayFont else scheme.labelFont,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = fg,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun HourlyForecastCard(
    item: HourlyForecastItem,
    isGlass: Boolean,
    isNothing: Boolean,
    glassTokens: GlassTvOsTokens,
    ultraLight: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val nothingTokens = rememberNothingDotTokens()
    var isFocused by remember { mutableStateOf(false) }
    val shape = if (isNothing) nothingPanelShape(scheme) else RoundedCornerShape(scheme.cardRadius)
    val restContainer = when {
        isGlass -> Color.Transparent
        isNothing -> scheme.cardSurface
        else -> scheme.surfaceContainerHigh
    }
    val focusBg = when {
        isGlass -> glassTokens.focusBg
        isNothing -> nothingTokens.focusSurface
        else -> scheme.itemFocusedBg
    }
    val focusFg = when {
        isGlass -> glassTokens.focusText
        isNothing -> nothingTokens.focusContent
        else -> scheme.itemFocusedText
    }
    val restFg = if (isGlass) glassTokens.text else scheme.onSurface
    val restSub = if (isGlass) glassTokens.textMuted else scheme.onSurfaceVariant
    val fg = if (isFocused) focusFg else restFg
    val sub = if (isFocused) focusFg.copy(alpha = 0.78f) else restSub

    Surface(
        onClick = {},
        modifier = modifier
            .width(108.dp)
            .then(
                if (isGlass && !isFocused) {
                    Modifier.glassTvOsSurface(
                        tokens = glassTokens,
                        cornerRadius = scheme.cardRadius,
                        ultraLight = ultraLight,
                        baseColor = glassTokens.cardRest,
                    )
                } else {
                    Modifier
                },
            )
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = restContainer,
            contentColor = restFg,
            focusedContainerColor = focusBg,
            focusedContentColor = focusFg,
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (isNothing) {
                Border(BorderStroke(1.dp, scheme.sheetBorder), shape = shape)
            } else {
                Border.None
            },
            focusedBorder = if (isGlass) {
                Border.None
            } else {
                Border(
                    BorderStroke(scheme.focusBorderWidth, if (isNothing) nothingTokens.focusRing else scheme.itemFocusedBorder),
                    shape = shape,
                )
            },
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = if (ultraLight) 1.0f else scheme.focusScale),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = item.timeLabel,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = if (isNothing) scheme.displayFont else scheme.labelFont,
                    fontSize = 14.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = sub,
                maxLines = 1,
            )
            WeatherConditionGlyph(
                condition = item.condition,
                tint = if (isFocused) fg else if (isNothing) nothingTokens.focusDot else scheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = "${item.temperatureCelsius}°",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = scheme.displayFont,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = fg,
                maxLines = 1,
            )
            Text(
                text = if (item.precipitationProbability > 0) "${item.precipitationProbability}%" else "—",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = scheme.labelFont,
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = sub,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun DailyForecastCard(
    item: DailyForecastItem,
    isToday: Boolean,
    todayLabel: String,
    isGlass: Boolean,
    isNothing: Boolean,
    glassTokens: GlassTvOsTokens,
    ultraLight: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val nothingTokens = rememberNothingDotTokens()
    var isFocused by remember { mutableStateOf(false) }
    val shape = if (isNothing) nothingPanelShape(scheme) else RoundedCornerShape(scheme.cardRadius)
    val restContainer = when {
        isGlass -> Color.Transparent
        isNothing -> scheme.cardSurface
        else -> scheme.surfaceContainerHigh
    }
    val focusBg = when {
        isGlass -> glassTokens.focusBg
        isNothing -> nothingTokens.focusSurface
        else -> scheme.itemFocusedBg
    }
    val focusFg = when {
        isGlass -> glassTokens.focusText
        isNothing -> nothingTokens.focusContent
        else -> scheme.itemFocusedText
    }
    val restFg = if (isGlass) glassTokens.text else scheme.onSurface
    val restSub = if (isGlass) glassTokens.textMuted else scheme.onSurfaceVariant
    val fg = if (isFocused) focusFg else restFg
    val sub = if (isFocused) focusFg.copy(alpha = 0.78f) else restSub

    val dayLabel = remember(item.dateIso, isToday, todayLabel) {
        if (isToday) {
            todayLabel
        } else {
            runCatching {
                val parsed = LocalDate.parse(item.dateIso)
                parsed.dayOfWeek
                    .getDisplayName(TextStyle.FULL, Locale.getDefault())
                    .replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString() }
            }.getOrDefault(item.dateIso)
        }
    }
    val condLabel = stringResource(conditionLabelRes(item.condition))

    Surface(
        onClick = {},
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isGlass && !isFocused) {
                    Modifier.glassTvOsSurface(
                        tokens = glassTokens,
                        cornerRadius = scheme.cardRadius,
                        ultraLight = ultraLight,
                        baseColor = glassTokens.cardRest,
                    )
                } else {
                    Modifier
                },
            )
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = restContainer,
            contentColor = restFg,
            focusedContainerColor = focusBg,
            focusedContentColor = focusFg,
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (isNothing) {
                Border(BorderStroke(1.dp, scheme.sheetBorder), shape = shape)
            } else {
                Border.None
            },
            focusedBorder = if (isGlass) {
                Border.None
            } else {
                Border(
                    BorderStroke(scheme.focusBorderWidth, if (isNothing) nothingTokens.focusRing else scheme.itemFocusedBorder),
                    shape = shape,
                )
            },
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = if (ultraLight) 1.0f else scheme.focusScaleLine),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = if (isNothing) dayLabel.uppercase() else dayLabel,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = if (isNothing) scheme.displayFont else scheme.bodyFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    ),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(120.dp),
                )
                WeatherConditionGlyph(
                    condition = item.condition,
                    tint = if (isFocused) fg else if (isNothing) nothingTokens.focusDot else scheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = condLabel,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = scheme.bodyFont,
                        fontSize = 14.sp,
                    ),
                    color = sub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (item.precipitationProbabilityMax > 0) {
                    Text(
                        text = "${item.precipitationProbabilityMax}%",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = scheme.labelFont,
                            fontSize = 13.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = if (isFocused) fg else if (isNothing) nothingTokens.focusDot else scheme.primary,
                    )
                }
                Text(
                    text = "${item.tempMinCelsius}° / ${item.tempMaxCelsius}°",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.displayFont,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = fg,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun conditionLabelRes(condition: WeatherCondition): Int = when (condition) {
    WeatherCondition.CLEAR -> R.string.weather_condition_clear
    WeatherCondition.CLOUDY -> R.string.weather_condition_cloudy
    WeatherCondition.RAIN -> R.string.weather_condition_rain
    WeatherCondition.SNOW -> R.string.weather_condition_snow
    WeatherCondition.STORM -> R.string.weather_condition_storm
    WeatherCondition.FOG -> R.string.weather_condition_fog
}

@Composable
private fun WeatherConditionGlyph(
    condition: WeatherCondition,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    if (condition == WeatherCondition.CLEAR) {
        Icon(
            painter = painterResource(id = R.drawable.ic_weather),
            contentDescription = null,
            tint = tint,
            modifier = modifier,
        )
        return
    }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = (w * 0.10f).coerceAtLeast(1.8f)

        fun drawCloud(yOffset: Float) {
            drawCircle(color = tint, radius = w * 0.19f, center = Offset(w * 0.34f, yOffset + h * 0.08f))
            drawCircle(color = tint, radius = w * 0.24f, center = Offset(w * 0.54f, yOffset))
            drawCircle(color = tint, radius = w * 0.17f, center = Offset(w * 0.72f, yOffset + h * 0.10f))
            drawLine(
                color = tint,
                start = Offset(w * 0.30f, yOffset + h * 0.22f),
                end = Offset(w * 0.74f, yOffset + h * 0.22f),
                strokeWidth = w * 0.16f,
                cap = StrokeCap.Round,
            )
        }

        when (condition) {
            WeatherCondition.CLOUDY -> drawCloud(h * 0.44f)
            WeatherCondition.RAIN -> {
                drawCloud(h * 0.34f)
                for (xFrac in listOf(0.32f, 0.52f, 0.70f)) {
                    drawLine(
                        color = tint,
                        start = Offset(w * xFrac, h * 0.68f),
                        end = Offset(w * (xFrac - 0.06f), h * 0.88f),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
            }
            WeatherCondition.STORM -> {
                drawCloud(h * 0.32f)
                drawLine(
                    color = tint,
                    start = Offset(w * 0.54f, h * 0.62f),
                    end = Offset(w * 0.44f, h * 0.78f),
                    strokeWidth = stroke * 1.15f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.44f, h * 0.78f),
                    end = Offset(w * 0.56f, h * 0.78f),
                    strokeWidth = stroke * 1.15f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.56f, h * 0.78f),
                    end = Offset(w * 0.46f, h * 0.94f),
                    strokeWidth = stroke * 1.15f,
                    cap = StrokeCap.Round,
                )
            }
            WeatherCondition.SNOW -> {
                drawCloud(h * 0.34f)
                for (xFrac in listOf(0.32f, 0.52f, 0.72f)) {
                    drawCircle(color = tint, radius = stroke * 0.85f, center = Offset(w * xFrac, h * 0.78f))
                }
            }
            WeatherCondition.FOG -> {
                for (yFrac in listOf(0.30f, 0.52f, 0.74f)) {
                    drawLine(
                        color = tint,
                        start = Offset(w * 0.16f, h * yFrac),
                        end = Offset(w * 0.84f, h * yFrac),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
            }
            WeatherCondition.CLEAR -> Unit
        }
    }
}
