package io.pureg.launcher.feature.wallpaper.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.wallpaper.data.DynamicWallpaperRepository
import io.pureg.launcher.feature.wallpaper.domain.CustomPhotoWeatherIntensity
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.Season
import io.pureg.launcher.feature.wallpaper.domain.SkyMotionMode
import io.pureg.launcher.feature.wallpaper.domain.WallpaperSourceMode
import io.pureg.launcher.feature.wallpaper.domain.WeatherCondition
import io.pureg.launcher.ui.components.DpadRtlFocusResolver
import io.pureg.launcher.ui.components.PureGFilterChip
import io.pureg.launcher.ui.components.ResolvedHorizontalFocusTargets
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.components.verticalFadingEdges
import io.pureg.launcher.ui.screens.LocalSettingsTopBarFocusRequester
import io.pureg.launcher.ui.screens.SettingsActionCard
import io.pureg.launcher.ui.screens.SettingsToggleCard
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import java.util.Locale

/**
 * Política pura (testável em JVM) de navegação horizontal D-Pad nos controlos do painel
 * de Wallpaper Dinâmico: `start` regressa à barra lateral/categorias e `end` termina.
 */
internal object WallpaperSettingsFocusPolicy {
    fun <T> resolveCardHorizontalFocus(
        isRtl: Boolean,
        backToCategories: T,
        stopTarget: T,
    ): ResolvedHorizontalFocusTargets<T> = DpadRtlFocusResolver.resolveHorizontal(
        isRtl = isRtl,
        start = backToCategories,
        end = stopTarget,
    )

    fun <T> resolveChipHorizontalFocus(
        isRtl: Boolean,
        index: Int,
        lastIndex: Int,
        backToCategories: T,
        stopTarget: T,
    ): ResolvedHorizontalFocusTargets<T> = DpadRtlFocusResolver.resolveHorizontal(
        isRtl = isRtl,
        start = if (index == 0) backToCategories else null,
        end = if (index == lastIndex) stopTarget else null,
    )
}

/**
 * Painel de configuração e simulador QA 24h do Wallpaper Fotorrealista Dinâmico.
 * Totalmente navegável com comando TV (D-Pad).
 */
@Composable
fun WallpaperSettingsScreen(
    uiState: DynamicWallpaperUiState,
    firstItemFocusRequester: FocusRequester,
    backToLeftFocusRequester: FocusRequester,
    onToggleEnabled: (Boolean) -> Unit,
    onWallpaperSourceModeChange: (WallpaperSourceMode) -> Unit = {},
    onSkyMotionModeChange: (SkyMotionMode) -> Unit = {},
    onOpenCustomPhotoQrDialog: () -> Unit = {},
    onPickCustomPhotoLocal: () -> Unit = {},
    onCustomPhotoWeatherIntensityChange: (CustomPhotoWeatherIntensity) -> Unit = {},
    onCustomPhotoNightDimmingToggle: (Boolean) -> Unit = {},
    onRemoveCustomPhoto: () -> Unit = {},
    onOpenCityPicker: () -> Unit,
    onRefreshNow: () -> Unit,
    modifier: Modifier = Modifier,
    onFirstItemPlaced: () -> Unit = {},
    embedInParentScroll: Boolean = false,
    showWeatherSection: Boolean = true,
    staticWallpaperSlot: @Composable () -> Unit = {},
) {
    val layoutDirection = LocalLayoutDirection.current
    val scheme = LocalPureGVisualScheme.current
    val preview = uiState.previewOverride
    val activeScene = uiState.scene
    val activeModeSummary = if (activeScene != null) {
        if (preview.enabled) {
            stringResource(
                R.string.dw_qa_active_summary,
                stringResource(activeScene.season.labelRes()),
                stringResource(activeScene.condition.labelRes()),
                formatMinutesOfDay(preview.timeOfDayMinutes),
            )
        } else {
            listOf(
                stringResource(activeScene.season.labelRes()),
                stringResource(activeScene.period.labelRes()),
                stringResource(activeScene.condition.labelRes()),
            ).joinToString(" · ")
        }
    } else {
        stringResource(R.string.dw_qa_toggle_desc_off)
    }

    val topBarFocusRequester = LocalSettingsTopBarFocusRequester.current

    val renderWallpaperCards: @Composable () -> Unit = {
        // 1. Ativar / Desativar Wallpaper Dinâmico
        SettingsToggleCard(
            title = stringResource(R.string.dw_settings_enable_title),
            subtitle = if (uiState.isEnabled) {
                stringResource(R.string.dw_settings_enable_desc_on)
            } else {
                stringResource(R.string.dw_settings_enable_desc_off)
            },
            checked = uiState.isEnabled,
            onCheckedChange = onToggleEnabled,
            iconRes = R.drawable.ic_wallpaper,
            modifier = Modifier
                .focusRequester(firstItemFocusRequester)
                .onGloballyPositioned { coords ->
                    if (coords.isAttached) {
                        onFirstItemPlaced()
                    }
                }
                .focusProperties {
                    applyHorizontalFocus(
                        layoutDirection = layoutDirection,
                        start = backToLeftFocusRequester,
                        end = FocusRequester.Cancel,
                    )
                    if (topBarFocusRequester != null) {
                        up = topBarFocusRequester
                    } else if (embedInParentScroll) {
                        up = backToLeftFocusRequester
                    }
                },
        )

        // 1b. Estilo de fundo: Céu Dinâmico | Foto Personalizada
        var expandCustomPhotoPicker by remember(uiState.sourceMode) { mutableStateOf(false) }
        WallpaperChipRow(
            title = stringResource(R.string.dw_source_mode_title),
            options = WallpaperSourceMode.entries,
            selectedOption = uiState.sourceMode,
            labelProvider = { mode ->
                when (mode) {
                    WallpaperSourceMode.MINIMAL_SKY ->
                        stringResource(R.string.dw_source_mode_minimal_sky)
                    WallpaperSourceMode.CUSTOM_PHOTO ->
                        stringResource(R.string.dw_source_mode_custom_photo)
                }
            },
            onSelect = { selected ->
                if (selected == WallpaperSourceMode.CUSTOM_PHOTO && uiState.customPhotoUpdatedAt == 0L) {
                    expandCustomPhotoPicker = true
                    onOpenCustomPhotoQrDialog()
                } else {
                    expandCustomPhotoPicker = false
                    onWallpaperSourceModeChange(selected)
                }
            },
            backToLeftFocusRequester = backToLeftFocusRequester,
        )

        // Perfil de animação (Automático / Animado / Estático): aplica-se aos Modos A e B
        WallpaperChipRow(
            title = stringResource(R.string.dw_sky_motion_title),
            options = SkyMotionMode.entries,
            selectedOption = uiState.skyMotionMode,
            labelProvider = { mode ->
                when (mode) {
                    SkyMotionMode.AUTO -> stringResource(R.string.dw_sky_motion_auto)
                    SkyMotionMode.ANIMATED -> stringResource(R.string.dw_sky_motion_animated)
                    SkyMotionMode.STATIC -> stringResource(R.string.dw_sky_motion_static)
                }
            },
            onSelect = onSkyMotionModeChange,
            backToLeftFocusRequester = backToLeftFocusRequester,
        )

        // Controlos específicos de Foto Personalizada: visíveis apenas quando relevante
        // (modo Foto Personalizada ativo ou escolha inicial de foto), mantendo Céu Dinâmico limpo.
        val isCustomPhotoMode = uiState.sourceMode == WallpaperSourceMode.CUSTOM_PHOTO
        val showCustomPhotoControls = isCustomPhotoMode || expandCustomPhotoPicker
        if (showCustomPhotoControls) {
            SettingsActionCard(
                title = stringResource(R.string.dw_custom_photo_qr_title),
                subtitle = stringResource(R.string.dw_custom_photo_qr_desc),
                iconRes = R.drawable.ic_tv,
                accentColor = scheme.primary,
                onClick = onOpenCustomPhotoQrDialog,
                modifier = Modifier.focusProperties {
                    applyHorizontalFocus(
                        layoutDirection = layoutDirection,
                        start = backToLeftFocusRequester,
                        end = FocusRequester.Cancel,
                    )
                },
            )

            SettingsActionCard(
                title = stringResource(R.string.dw_custom_photo_local_title),
                subtitle = stringResource(R.string.dw_custom_photo_local_desc),
                iconRes = R.drawable.ic_wallpaper,
                onClick = onPickCustomPhotoLocal,
                modifier = Modifier.focusProperties {
                    applyHorizontalFocus(
                        layoutDirection = layoutDirection,
                        start = backToLeftFocusRequester,
                        end = FocusRequester.Cancel,
                    )
                },
            )

            val hasCustomPhoto = uiState.customPhotoUpdatedAt > 0L || isCustomPhotoMode
            if (hasCustomPhoto) {
                WallpaperChipRow(
                    title = stringResource(R.string.dw_custom_photo_weather_title),
                    options = CustomPhotoWeatherIntensity.entries,
                    selectedOption = uiState.customPhotoWeatherIntensity,
                    labelProvider = { intensity ->
                        when (intensity) {
                            CustomPhotoWeatherIntensity.OFF ->
                                stringResource(R.string.dw_custom_photo_weather_off)
                            CustomPhotoWeatherIntensity.SUBTLE ->
                                stringResource(R.string.dw_custom_photo_weather_subtle)
                            CustomPhotoWeatherIntensity.NORMAL ->
                                stringResource(R.string.dw_custom_photo_weather_normal)
                        }
                    },
                    onSelect = onCustomPhotoWeatherIntensityChange,
                    backToLeftFocusRequester = backToLeftFocusRequester,
                )

                SettingsToggleCard(
                    title = stringResource(R.string.dw_custom_photo_night_dimming_title),
                    subtitle = stringResource(R.string.dw_custom_photo_night_dimming_desc),
                    checked = uiState.customPhotoNightDimming,
                    onCheckedChange = onCustomPhotoNightDimmingToggle,
                    iconRes = R.drawable.ic_weather,
                    modifier = Modifier.focusProperties {
                        applyHorizontalFocus(
                            layoutDirection = layoutDirection,
                            start = backToLeftFocusRequester,
                            end = FocusRequester.Cancel,
                        )
                    },
                )

                SettingsActionCard(
                    title = stringResource(R.string.dw_custom_photo_remove_title),
                    subtitle = stringResource(R.string.dw_custom_photo_remove_desc),
                    iconVector = Icons.Rounded.Delete,
                    accentColor = scheme.error,
                    onClick = onRemoveCustomPhoto,
                    modifier = Modifier.focusProperties {
                        applyHorizontalFocus(
                            layoutDirection = layoutDirection,
                            start = backToLeftFocusRequester,
                            end = FocusRequester.Cancel,
                        )
                    },
                )
            }
        }

        // 1c. Fundo estático de base (visível apenas quando Wallpaper Dinâmico está desligado)
        if (!uiState.isEnabled) {
            staticWallpaperSlot()
        }

        if (showWeatherSection) {
            WallpaperWeatherCards(
                uiState = uiState,
                activeModeSummary = activeModeSummary,
                backToLeftFocusRequester = backToLeftFocusRequester,
                onOpenCityPicker = onOpenCityPicker,
                onRefreshNow = onRefreshNow,
                stopDownFocus = !embedInParentScroll,
            )
        }
    }

    if (embedInParentScroll) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            renderWallpaperCards()
        }
    } else {
        val ultraLight = LocalPerformanceProfile.current.ultraLightActive
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .verticalFadingEdges(enabled = !ultraLight),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "dw_cards_block") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    renderWallpaperCards()
                }
            }
        }
    }
}

@Composable
internal fun WallpaperWeatherCards(
    uiState: DynamicWallpaperUiState,
    backToLeftFocusRequester: FocusRequester,
    onOpenCityPicker: () -> Unit,
    onRefreshNow: () -> Unit,
    activeModeSummary: String? = null,
    stopDownFocus: Boolean = false,
) {
    val layoutDirection = LocalLayoutDirection.current
    val scheme = LocalPureGVisualScheme.current
    val preview = uiState.previewOverride
    val activeScene = uiState.scene
    val resolvedSummary = activeModeSummary ?: if (activeScene != null) {
        if (preview.enabled) {
            stringResource(
                R.string.dw_qa_active_summary,
                stringResource(activeScene.season.labelRes()),
                stringResource(activeScene.condition.labelRes()),
                formatMinutesOfDay(preview.timeOfDayMinutes),
            )
        } else {
            listOf(
                stringResource(activeScene.season.labelRes()),
                stringResource(activeScene.period.labelRes()),
                stringResource(activeScene.condition.labelRes()),
            ).joinToString(" · ")
        }
    } else {
        stringResource(R.string.dw_qa_toggle_desc_off)
    }

    val citySubtitle = if (uiState.cityName.isNotBlank()) {
        uiState.cityName
    } else {
        stringResource(R.string.dw_settings_city_unset)
    }
    SettingsActionCard(
        title = stringResource(R.string.dw_settings_city_title),
        subtitle = citySubtitle,
        iconRes = R.drawable.ic_weather,
        onClick = onOpenCityPicker,
        modifier = Modifier.focusProperties {
            applyHorizontalFocus(
                layoutDirection = layoutDirection,
                start = backToLeftFocusRequester,
                end = FocusRequester.Cancel,
            )
        },
    )

    val syncError = uiState.lastSyncError
    val syncSubtitle = when {
        uiState.isSyncing -> stringResource(R.string.dw_settings_sync_in_progress)
        syncError == DynamicWallpaperRepository.ERROR_OFFLINE ->
            stringResource(R.string.dw_settings_sync_error_offline)
        syncError == DynamicWallpaperRepository.ERROR_TIMEOUT ->
            stringResource(R.string.dw_settings_sync_error_timeout)
        syncError == DynamicWallpaperRepository.ERROR_CITY_NOT_FOUND ->
            stringResource(R.string.dw_settings_sync_error_city_not_found)
        syncError != null -> stringResource(R.string.dw_settings_sync_error)
        else -> resolvedSummary
    }
    SettingsActionCard(
        title = stringResource(R.string.dw_settings_sync_title),
        subtitle = syncSubtitle,
        iconVector = Icons.Rounded.Refresh,
        accentColor = if (uiState.lastSyncError != null) scheme.error else scheme.secondary,
        trailingBadge = if (uiState.isSyncing) {
            stringResource(R.string.dw_settings_sync_busy_badge)
        } else {
            stringResource(R.string.dw_settings_sync_now_badge)
        },
        onClick = { if (!uiState.isSyncing) onRefreshNow() },
        modifier = Modifier.focusProperties {
            applyHorizontalFocus(
                layoutDirection = layoutDirection,
                start = backToLeftFocusRequester,
                end = FocusRequester.Cancel,
            )
            if (stopDownFocus) {
                down = FocusRequester.Cancel
            }
        },
    )
}

@Composable
private fun <T> WallpaperChipRow(
    title: String,
    options: List<T>,
    selectedOption: T?,
    labelProvider: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    backToLeftFocusRequester: FocusRequester,
) {
    val scheme = LocalPureGVisualScheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .focusGroup(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
            ),
            color = scheme.onSurface,
            modifier = Modifier.padding(start = 4.dp),
        )
        val chipLayoutDirection = LocalLayoutDirection.current
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            options.forEachIndexed { index, option ->
                PureGFilterChip(
                    label = labelProvider(option),
                    selected = option == selectedOption,
                    onClick = { onSelect(option) },
                    modifier = Modifier.focusProperties {
                        applyHorizontalFocus(
                            layoutDirection = chipLayoutDirection,
                            start = if (index == 0) backToLeftFocusRequester else null,
                            end = if (index == options.lastIndex) FocusRequester.Cancel else null,
                        )
                    },
                )
            }
        }
    }
}

@StringRes
fun Season.labelRes(): Int = when (this) {
    Season.SPRING -> R.string.dw_season_spring
    Season.SUMMER -> R.string.dw_season_summer
    Season.AUTUMN -> R.string.dw_season_autumn
    Season.WINTER -> R.string.dw_season_winter
}

@StringRes
fun DayPeriod.labelRes(): Int = when (this) {
    DayPeriod.SUNRISE -> R.string.dw_period_sunrise
    DayPeriod.DAY -> R.string.dw_period_day
    DayPeriod.SUNSET -> R.string.dw_period_sunset
    DayPeriod.NIGHT -> R.string.dw_period_night
}

@StringRes
fun WeatherCondition.labelRes(): Int = when (this) {
    WeatherCondition.CLEAR -> R.string.weather_condition_clear
    WeatherCondition.PARTLY_CLOUDY -> R.string.dw_weather_partly_cloudy
    WeatherCondition.OVERCAST -> R.string.weather_condition_cloudy
    WeatherCondition.FOG -> R.string.weather_condition_fog
    WeatherCondition.LIGHT_RAIN -> R.string.dw_weather_light_rain
    WeatherCondition.HEAVY_RAIN -> R.string.dw_weather_heavy_rain
    WeatherCondition.SHOWERS -> R.string.dw_weather_showers
    WeatherCondition.SNOW -> R.string.weather_condition_snow
    WeatherCondition.THUNDERSTORM -> R.string.weather_condition_storm
    WeatherCondition.THUNDERSTORM_HAIL -> R.string.dw_weather_thunderstorm_hail
}

@StringRes
fun moonPhaseLabelRes(phaseIndex: Int): Int = when (phaseIndex.coerceIn(0, 7)) {
    0 -> R.string.dw_moon_new
    1 -> R.string.dw_moon_waxing_crescent
    2 -> R.string.dw_moon_first_quarter
    3 -> R.string.dw_moon_waxing_gibbous
    4 -> R.string.dw_moon_full
    5 -> R.string.dw_moon_waning_gibbous
    6 -> R.string.dw_moon_last_quarter
    else -> R.string.dw_moon_waning_crescent
}

fun formatMinutesOfDay(minutesOfDay: Int): String {
    val clamped = ((minutesOfDay % 1440) + 1440) % 1440
    val hh = clamped / 60
    val mm = clamped % 60
    return String.format(Locale.US, "%02d:%02d", hh, mm)
}

