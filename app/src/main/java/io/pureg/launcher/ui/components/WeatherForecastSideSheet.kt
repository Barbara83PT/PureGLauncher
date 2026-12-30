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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import io.pureg.launcher.feature.weather.labelRes
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.themes.glass.GlassTvOsTokens
import io.pureg.launcher.ui.themes.glass.glassTvOsSurface
import io.pureg.launcher.ui.themes.glass.rememberGlassTvOsTokens
import io.pureg.launcher.ui.themes.nothing.DotIndicator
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
    val activeHourlyTarget = if (!isNothing && state.hourly.isNotEmpty()) visibleHourlyFocusRequester else null
    val todayLabel = stringResource(R.string.weather_forecast_today)
    val conditionLabel = stringResource(state.currentCondition.labelRes())
    val cityTitle = state.cityName.ifBlank { stringResource(R.string.widgets_weather_title_simple) }
    val moonInfo = remember(
        state.currentCondition,
        state.currentCloudCoverPercent,
    ) {
        MoonPhaseCalculator.calculate(
            epochMillisUtc = System.currentTimeMillis(),
            condition = state.currentCondition,
            cloudCoverPercent = state.currentCloudCoverPercent,
        )
    }

    fun dismissAndRestoreFocus() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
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

    val backdropScrimBrush = when {
        isGlass -> androidx.compose.ui.graphics.Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.48f to Color.Transparent,
            1.0f to scheme.surface.copy(alpha = if (scheme.isDay) 0.28f else 0.42f),
        )
        isNothing -> androidx.compose.ui.graphics.Brush.verticalGradient(
            colors = listOf(scheme.surface.copy(alpha = 0.94f), scheme.surface.copy(alpha = 0.94f)),
        )
        else -> androidx.compose.ui.graphics.Brush.verticalGradient(
            colors = listOf(
                scheme.surface.copy(alpha = if (scheme.isDay) 0.94f else 0.92f),
                scheme.surface.copy(alpha = if (scheme.isDay) 0.94f else 0.92f),
            ),
        )
    }

    if (isGlass) {
        // Glass (ideia2 · Painel Cinemático Inferior): topo do céu e Sol/Lua 100% livres;
        // toda a previsão e controlos vivem na dock larga inferior (48.dp H, ~250.dp altura, radius 28.dp).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .focusGroup()
                .background(backdropScrimBrush)
                .padding(horizontal = 48.dp, vertical = 27.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassTvOsSurface(
                        tokens = glassTokens,
                        cornerRadius = 28.dp,
                        ultraLight = ultraLight,
                        baseColor = glassTokens.glassBg,
                    )
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Linha superior dentro da dock: Cidade/Condição/Lua à esquerda + controlos à direita
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        WeatherConditionIcon(
                            condition = state.currentCondition,
                            isNight = state.isNight,
                            tint = scheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = cityTitle,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = scheme.displayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                            ),
                            color = glassTokens.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "· $conditionLabel",
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont),
                            color = glassTokens.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "·",
                            style = MaterialTheme.typography.bodyMedium,
                            color = glassTokens.textMuted,
                        )
                        MoonPhaseIcon(
                            phase = moonInfo.phase,
                            tint = scheme.primary,
                            isObscuredByClouds = moonInfo.isObscuredByClouds,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "${stringResource(moonInfo.phase.labelRes)} ${moonInfo.illuminationPercent}%",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = scheme.bodyFont,
                                fontFeatureSettings = "tnum",
                            ),
                            color = glassTokens.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ForecastHeaderButton(
                            label = stringResource(R.string.weather_forecast_change_location),
                            icon = Icons.Rounded.LocationOn,
                            onClick = { showCityPicker = true },
                            isGlass = true,
                            isNothing = false,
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
                                    if (activeHourlyTarget != null) down = activeHourlyTarget
                                },
                        )
                        ForecastHeaderButton(
                            label = stringResource(R.string.weather_forecast_refresh),
                            icon = Icons.Rounded.Refresh,
                            onClick = onRefresh,
                            isGlass = true,
                            isNothing = false,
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
                                    if (activeHourlyTarget != null) down = activeHourlyTarget
                                },
                        )
                    }
                }

                when {
                    state.isLoading && state.hourly.isEmpty() && state.daily.isEmpty() -> {
                        Text(
                            text = stringResource(R.string.weather_loading),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = scheme.bodyFont),
                            color = glassTokens.textMuted,
                            modifier = Modifier.padding(vertical = 32.dp),
                        )
                    }

                    state.hasError && state.hourly.isEmpty() && state.daily.isEmpty() -> {
                        Text(
                            text = stringResource(R.string.weather_error),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = scheme.bodyFont),
                            color = scheme.error,
                            modifier = Modifier.padding(vertical = 32.dp),
                        )
                    }

                    else -> {
                        // Temperatura grande à esquerda + 4 horas completas à direita
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = state.currentTempCelsius?.let { "$it°C" } ?: "--°C",
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = scheme.displayFont,
                                    fontSize = 58.sp,
                                    lineHeight = 60.sp,
                                    fontWeight = FontWeight.Light,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = glassTokens.text,
                                maxLines = 1,
                                softWrap = false,
                            )

                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                state.hourly.take(4).forEachIndexed { idx, hour ->
                                    HourlyForecastCard(
                                        item = hour,
                                        isGlass = true,
                                        isNothing = false,
                                        glassTokens = glassTokens,
                                        ultraLight = ultraLight,
                                        modifier = Modifier
                                            .weight(1f)
                                            .then(
                                                if (idx == 0) {
                                                    Modifier.focusRequester(visibleHourlyFocusRequester)
                                                } else {
                                                    Modifier
                                                },
                                            )
                                            .focusProperties {
                                                up = locationButtonFocusRequester
                                                down = FocusRequester.Cancel
                                                if (idx == 0) {
                                                    applyHorizontalFocus(
                                                        layoutDirection = layoutDirection,
                                                        start = FocusRequester.Cancel,
                                                    )
                                                }
                                                if (idx == state.hourly.take(4).lastIndex) {
                                                    applyHorizontalFocus(
                                                        layoutDirection = layoutDirection,
                                                        end = FocusRequester.Cancel,
                                                    )
                                                }
                                            },
                                    )
                                }
                            }
                        }

                        // 7 dias completos em linha horizontal sem corte de nomes
                        if (state.daily.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                state.daily.take(7).forEachIndexed { idx, day ->
                                    val dayLabel = if (idx == 0) {
                                        todayLabel
                                    } else {
                                        runCatching {
                                            LocalDate.parse(day.dateIso)
                                                .dayOfWeek
                                                .getDisplayName(TextStyle.SHORT, Locale.getDefault())
                                                .replace(".", "")
                                                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
                                        }.getOrDefault(day.dateIso)
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .background(glassTokens.cardRest, RoundedCornerShape(14.dp))
                                            .border(1.dp, glassTokens.border, RoundedCornerShape(14.dp))
                                            .padding(horizontal = 8.dp, vertical = 7.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(3.dp),
                                    ) {
                                        Text(
                                            text = dayLabel,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = scheme.bodyFont,
                                                fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Medium,
                                            ),
                                            color = if (idx == 0) glassTokens.text else glassTokens.textMuted,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                        Text(
                                            text = "${day.tempMinCelsius}° / ${day.tempMaxCelsius}°",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = scheme.displayFont,
                                                fontWeight = FontWeight.SemiBold,
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = glassTokens.text,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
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
                currentCity = dynamicWallpaperUiState.cityName.ifBlank { state.cityName },
                searchResults = dynamicWallpaperUiState.citySearchResults,
                isSearching = dynamicWallpaperUiState.isSearchingCities,
                searchError = dynamicWallpaperUiState.citySearchError,
                onSearch = onSearchCities,
                onClearSearch = onClearCitySearch,
                onSelectCity = { city ->
                    onSelectCity(city)
                    onClearCitySearch()
                    showCityPicker = false
                },
                onClearCity = onClearSavedCity,
                onDismiss = {
                    onClearCitySearch()
                    showCityPicker = false
                },
                onClosedFocusRequester = locationButtonFocusRequester,
            )
        }
        return
    }

    val backdropScrimColor = when {
        isNothing -> scheme.surface.copy(alpha = 0.94f)
        else -> scheme.surface.copy(alpha = if (scheme.isDay) 0.94f else 0.92f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .focusGroup()
            .background(backdropScrimColor)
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
                            WeatherConditionIcon(
                                condition = state.currentCondition,
                                isNight = state.isNight,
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
                                    fontFamily = if (isNothing) scheme.headlineFont else scheme.displayFont,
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
                    if (!isNothing) {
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
                                tint = scheme.primary,
                                isObscuredByClouds = moonInfo.isObscuredByClouds,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = moonSummary,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = scheme.bodyFont,
                                    fontSize = 13.sp,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if (isGlass) glassTokens.textMuted else scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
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

                isGlass -> {
                    // Glass (ideia2 · Painel Cinemático Inferior): deixa todo o topo do céu e o Sol/Lua
                    // completamente visíveis; dock meteorológica larga nos ~48% inferiores (radius 28.dp).
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.Bottom,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .glassTvOsSurface(
                                    tokens = glassTokens,
                                    cornerRadius = 28.dp,
                                    ultraLight = ultraLight,
                                    baseColor = glassTokens.glassBg,
                                )
                                .padding(horizontal = 24.dp, vertical = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // Temperatura + Lua à esquerda
                                Column(
                                    modifier = Modifier.width(200.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = state.currentTempCelsius?.let { "$it°C" } ?: "--°C",
                                        style = MaterialTheme.typography.displaySmall.copy(
                                            fontFamily = scheme.displayFont,
                                            fontSize = 54.sp,
                                            lineHeight = 56.sp,
                                            fontWeight = FontWeight.Light,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = glassTokens.text,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = "${stringResource(moonInfo.phase.labelRes)} · ${moonInfo.illuminationPercent}%",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont),
                                        color = glassTokens.textMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                // Previsão horária em linha
                                androidx.compose.foundation.lazy.LazyRow(
                                    state = hourlyListState,
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    items(
                                        count = state.hourly.size,
                                        key = { idx -> "ghour_$idx" },
                                    ) { idx ->
                                        val hour = state.hourly[idx]
                                        HourlyForecastCard(
                                            item = hour,
                                            isGlass = true,
                                            isNothing = false,
                                            glassTokens = glassTokens,
                                            ultraLight = ultraLight,
                                            modifier = if (idx == activeHourlyAnchorIndex) {
                                                Modifier.focusRequester(visibleHourlyFocusRequester)
                                            } else {
                                                Modifier
                                            },
                                        )
                                    }
                                }
                            }

                            // 7 dias compactos em linha horizontal
                            if (state.daily.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    state.daily.take(7).forEachIndexed { idx, day ->
                                        val dayLabel = if (idx == 0) {
                                            todayLabel
                                        } else {
                                            runCatching {
                                                LocalDate.parse(day.dateIso)
                                                    .dayOfWeek
                                                    .getDisplayName(TextStyle.SHORT, Locale.getDefault())
                                            }.getOrDefault(day.dateIso)
                                        }
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .background(glassTokens.cardRest, RoundedCornerShape(14.dp))
                                                .border(1.dp, glassTokens.border, RoundedCornerShape(14.dp))
                                                .padding(horizontal = 8.dp, vertical = 7.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = dayLabel,
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = scheme.bodyFont),
                                                color = glassTokens.textMuted,
                                                maxLines = 1,
                                            )
                                            Text(
                                                text = "${day.tempMinCelsius}°/${day.tempMaxCelsius}°",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontFamily = scheme.displayFont,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontFeatureSettings = "tnum",
                                                ),
                                                color = glassTokens.text,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                isNothing -> {
                    // Nothing (ideia2 · Instrumento 3 Zonas): Agora & Lua | Horária | 7 Dias
                    // sem scroll vertical, divisórias secas 1.dp, zero dot-matrix.
                    val panelShape = nothingPanelShape(scheme)
                    val moonPhaseLabel = stringResource(moonInfo.phase.labelRes).uppercase()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(scheme.sheetSurface, panelShape)
                            .border(1.dp, scheme.sheetBorder, panelShape)
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        // Zona 01: Agora & Sol/Lua
                        Column(
                            modifier = Modifier
                                .weight(0.95f)
                                .fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    DotIndicator(color = nothingTokens.focusDot, sizeDp = 8.dp)
                                    Text(
                                        text = "01 ${stringResource(R.string.weather_forecast_today).uppercase()}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = scheme.labelFont,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.8.sp,
                                        ),
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = state.currentTempCelsius?.let { "$it°C" } ?: "--°C",
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontFamily = scheme.headlineFont,
                                        fontSize = 68.sp,
                                        lineHeight = 70.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                                Text(
                                    text = conditionLabel.uppercase(),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = scheme.labelFont,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(scheme.dividerSubtle),
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    MoonPhaseIcon(
                                        phase = moonInfo.phase,
                                        tint = nothingTokens.focusDot,
                                        isObscuredByClouds = moonInfo.isObscuredByClouds,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = moonPhaseLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = scheme.labelFont,
                                            fontWeight = FontWeight.Medium,
                                        ),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                                Text(
                                    text = stringResource(
                                        R.string.weather_moon_illumination_fmt,
                                        moonInfo.illuminationPercent,
                                    ).uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = scheme.labelFont,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxSize()
                                .background(scheme.dividerSubtle),
                        )

                        // Zona 02: Previsão Horária compacta (4 horas sem truncar nem scroll)
                        Column(
                            modifier = Modifier
                                .weight(1.1f)
                                .fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "02 ${stringResource(R.string.weather_forecast_hourly_title).uppercase()}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = scheme.labelFont,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                ),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            state.hourly.take(4).forEachIndexed { idx, hour ->
                                val isNow = idx == 0
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            if (isNow) scheme.surfaceContainerHigh else scheme.surfaceContainer,
                                            RoundedCornerShape(8.dp),
                                        )
                                        .border(
                                            1.dp,
                                            if (isNow) nothingTokens.focusDot else scheme.sheetBorder,
                                            RoundedCornerShape(8.dp),
                                        )
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = hour.timeLabel.uppercase(),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = scheme.labelFont,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = if (isNow) scheme.onSurface else scheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                    WeatherConditionIcon(
                                        condition = hour.condition,
                                        isNight = hour.isNight,
                                        tint = if (isNow) nothingTokens.focusDot else scheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = stringResource(hour.condition.labelRes()).uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = scheme.labelFont,
                                            fontSize = 11.sp,
                                        ),
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (hour.precipitationProbability > 0) {
                                        Text(
                                            text = "${hour.precipitationProbability}%",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = scheme.labelFont,
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = nothingTokens.focusDot,
                                            maxLines = 1,
                                        )
                                    }
                                    Text(
                                        text = "${hour.temperatureCelsius}°",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = scheme.labelFont,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxSize()
                                .background(scheme.dividerSubtle),
                        )

                        // Zona 03: Previsão 7 Dias (nomes completos sem truncagem nem scroll)
                        Column(
                            modifier = Modifier
                                .weight(1.15f)
                                .fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "03 ${stringResource(R.string.weather_forecast_daily_title).uppercase()}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = scheme.labelFont,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                ),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            state.daily.take(7).forEachIndexed { idx, day ->
                                val dayText = if (idx == 0) {
                                    todayLabel.uppercase()
                                } else {
                                    runCatching {
                                        LocalDate.parse(day.dateIso)
                                            .dayOfWeek
                                            .getDisplayName(TextStyle.FULL, Locale.getDefault())
                                            .uppercase()
                                    }.getOrDefault(day.dateIso)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(scheme.surfaceContainer, RoundedCornerShape(8.dp))
                                        .border(1.dp, scheme.sheetBorder, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    WeatherConditionIcon(
                                        condition = day.condition,
                                        isNight = false,
                                        tint = if (idx == 0) nothingTokens.focusDot else scheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = dayText,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = scheme.labelFont,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "${day.tempMinCelsius}° / ${day.tempMaxCelsius}°",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = scheme.labelFont,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }

                else -> {
                    // Material (ideia2 · Painel Largo 2 Colunas): split 52/48 sem scroll vertical
                    // (Agora/Lua/Horária à esquerda + 7 Dias à direita).
                    val panelShape = RoundedCornerShape(28.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(scheme.sheetSurface, panelShape)
                            .padding(24.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.52f)
                                .fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = state.currentTempCelsius?.let { "$it°C" } ?: "--°C",
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontFamily = scheme.displayFont,
                                        fontSize = 64.sp,
                                        lineHeight = 68.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = scheme.onSurface,
                                )
                                Text(
                                    text = "$conditionLabel · ${stringResource(moonInfo.phase.labelRes)} ${moonInfo.illuminationPercent}%",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = scheme.bodyFont),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            if (state.hourly.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = stringResource(R.string.weather_forecast_hourly_title),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = scheme.labelFont,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = scheme.onSurfaceVariant,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        state.hourly.take(4).forEachIndexed { idx, hour ->
                                            HourlyForecastCard(
                                                item = hour,
                                                isGlass = false,
                                                isNothing = false,
                                                glassTokens = glassTokens,
                                                ultraLight = ultraLight,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .then(
                                                        if (idx == 0) {
                                                            Modifier.focusRequester(visibleHourlyFocusRequester)
                                                        } else {
                                                            Modifier
                                                        },
                                                    )
                                                    .focusProperties {
                                                        up = locationButtonFocusRequester
                                                        down = FocusRequester.Cancel
                                                        if (idx == 0) {
                                                            applyHorizontalFocus(
                                                                layoutDirection = layoutDirection,
                                                                start = FocusRequester.Cancel,
                                                            )
                                                        }
                                                        if (idx == state.hourly.take(4).lastIndex) {
                                                            applyHorizontalFocus(
                                                                layoutDirection = layoutDirection,
                                                                end = FocusRequester.Cancel,
                                                            )
                                                        }
                                                    },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(0.48f)
                                .fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.weather_forecast_daily_title),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = scheme.labelFont,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = scheme.onSurfaceVariant,
                            )
                            val visibleDays = state.daily.take(7)
                            val globalMinTemp = visibleDays.minOfOrNull { it.tempMinCelsius } ?: 0
                            val globalMaxTemp = visibleDays.maxOfOrNull { it.tempMaxCelsius } ?: 1
                            val globalSpan = (globalMaxTemp - globalMinTemp).coerceAtLeast(1).toFloat()
                            visibleDays.forEachIndexed { idx, day ->
                                val dayLabel = if (idx == 0) {
                                    todayLabel
                                } else {
                                    runCatching {
                                        LocalDate.parse(day.dateIso)
                                            .dayOfWeek
                                            .getDisplayName(TextStyle.SHORT, Locale.getDefault())
                                    }.getOrDefault(day.dateIso)
                                }
                                val rangeStart = ((day.tempMinCelsius - globalMinTemp) / globalSpan).coerceIn(0f, 0.92f)
                                val rangeWidth = ((day.tempMaxCelsius - day.tempMinCelsius) / globalSpan).coerceIn(0.08f, 1f - rangeStart)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(scheme.surfaceContainer, RoundedCornerShape(16.dp))
                                        .padding(horizontal = 16.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = dayLabel.replaceFirstChar {
                                            if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
                                        },
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = scheme.headlineFont,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp,
                                        ),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(74.dp),
                                    )
                                    Text(
                                        text = stringResource(day.condition.labelRes()),
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont),
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    // Barra de amplitude térmica (fiel a .w-range-track / .w-range-fill do simulador)
                                    Box(
                                        modifier = Modifier
                                            .width(72.dp)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(scheme.surfaceContainerHigh),
                                    ) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val startPx = size.width * rangeStart
                                            val fillPx = (size.width * rangeWidth).coerceAtLeast(6.dp.toPx())
                                            drawLine(
                                                color = scheme.primary,
                                                start = Offset(startPx + size.height * 0.5f, size.height * 0.5f),
                                                end = Offset((startPx + fillPx - size.height * 0.5f).coerceAtLeast(startPx + size.height * 0.5f), size.height * 0.5f),
                                                strokeWidth = size.height,
                                                cap = StrokeCap.Round,
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${day.tempMinCelsius}° / ${day.tempMaxCelsius}°",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFamily = scheme.labelFont,
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = scheme.primary,
                                        maxLines = 1,
                                        modifier = Modifier.widthIn(min = 58.dp),
                                    )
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
                    fontFamily = scheme.labelFont,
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
            WeatherConditionIcon(
                condition = item.condition,
                isNight = item.isNight,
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
                text = if (item.precipitationProbability > 0) "${item.precipitationProbability}%" else "",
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
    val condLabel = stringResource(item.condition.labelRes())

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
                        fontFamily = scheme.bodyFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    ),
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(min = 96.dp, max = 148.dp),
                )
                WeatherConditionIcon(
                    condition = item.condition,
                    isNight = false,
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
                    modifier = Modifier.weight(1f),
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
