package io.pureg.launcher.feature.wallpaper.ui

import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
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
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.feature.wallpaper.data.DynamicWallpaperRepository
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.Season
import io.pureg.launcher.feature.wallpaper.domain.WallpaperPreviewOverride
import io.pureg.launcher.feature.wallpaper.domain.WallpaperStateResolver
import io.pureg.launcher.feature.wallpaper.domain.WeatherCondition
import io.pureg.launcher.ui.components.PureGFilterChip
import io.pureg.launcher.ui.components.PureGStatusPill
import io.pureg.launcher.ui.components.PureGSwitch
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.TvFocusDefaults
import io.pureg.launcher.ui.screens.LocalSettingsTopBarFocusRequester
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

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
    onToggleSkyOnlyHome: (Boolean) -> Unit,
    onOpenCityPicker: () -> Unit,
    onRefreshNow: () -> Unit,
    onUpdatePreviewOverride: (WallpaperPreviewOverride) -> Unit,
    onResetPreviewOverride: () -> Unit,
    onEnterFullScreenPreview: () -> Unit,
    modifier: Modifier = Modifier,
    showQaControls: Boolean = false,
    onFirstItemPlaced: () -> Unit = {},
) {
    val context = LocalContext.current
    var qaExpanded by remember(uiState.previewOverride.enabled) {
        mutableStateOf(uiState.previewOverride.enabled)
    }

    val formattedLastSync = remember(uiState.lastSyncMillis, context) {
        if (uiState.lastSyncMillis <= 0L) {
            null
        } else {
            val date = Date(uiState.lastSyncMillis)
            val dateStr = DateFormat.getMediumDateFormat(context).format(date)
            val timeStr = DateFormat.getTimeFormat(context).format(date)
            "$dateStr · $timeStr"
        }
    }

    val preview = uiState.previewOverride
    val activeScene = uiState.scene
    val activeModeSummary = if (activeScene != null) {
        stringResource(
            R.string.dw_qa_active_summary,
            stringResource(activeScene.season.labelRes()),
            stringResource(activeScene.condition.labelRes()),
            formatMinutesOfDay(
                if (preview.enabled) preview.timeOfDayMinutes else currentMinutesEstimate(activeScene),
            ),
        )
    } else {
        stringResource(R.string.dw_qa_toggle_desc_off)
    }

    val topBarFocusRequester = LocalSettingsTopBarFocusRequester.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Ativar / Desativar Wallpaper Dinâmico
        item(key = "dw_enabled") {
            WallpaperToggleCard(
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
                        left = backToLeftFocusRequester
                        if (topBarFocusRequester != null) {
                            up = topBarFocusRequester
                        }
                    },
            )
        }

        // 1b. Modo Céu no Início → Paisagem Completa na Proteção de Ecrã
        item(key = "dw_sky_only_home") {
            WallpaperToggleCard(
                title = stringResource(R.string.dw_settings_sky_only_home_title),
                subtitle = if (uiState.skyOnlyHomeEnabled) {
                    stringResource(R.string.dw_settings_sky_only_home_desc_on)
                } else {
                    stringResource(R.string.dw_settings_sky_only_home_desc_off)
                },
                checked = uiState.skyOnlyHomeEnabled,
                onCheckedChange = onToggleSkyOnlyHome,
                iconRes = R.drawable.ic_screensaver,
                modifier = Modifier.focusProperties {
                    left = backToLeftFocusRequester
                },
            )
        }

        // 2. Cidade & Localização (Pesquisa Open-Meteo + Deteção automática)
        item(key = "dw_city") {
            val lat = uiState.latitude
            val lon = uiState.longitude
            val citySubtitle = if (uiState.cityName.isNotBlank() && lat != null && lon != null) {
                stringResource(
                    R.string.dw_settings_city_configured,
                    uiState.cityName,
                    String.format(Locale.US, "%.2f", lat),
                    String.format(Locale.US, "%.2f", lon),
                )
            } else {
                stringResource(R.string.dw_settings_city_unset)
            }
            WallpaperActionCard(
                title = stringResource(R.string.dw_settings_city_title),
                subtitle = citySubtitle,
                iconRes = R.drawable.ic_weather,
                trailingBadge = uiState.cityName.takeIf { it.isNotBlank() },
                onClick = onOpenCityPicker,
                modifier = Modifier.focusProperties { left = backToLeftFocusRequester },
            )
        }

        // 3. Última Sincronização + Atualizar agora
        item(key = "dw_sync") {
            val syncError = uiState.lastSyncError
            val syncSubtitle = when {
                uiState.isSyncing -> stringResource(R.string.dw_settings_sync_in_progress)
                syncError == DynamicWallpaperRepository.ERROR_OFFLINE ->
                    stringResource(R.string.dw_settings_sync_error_offline)
                syncError == DynamicWallpaperRepository.ERROR_TIMEOUT ->
                    stringResource(R.string.dw_settings_sync_error_timeout)
                syncError == DynamicWallpaperRepository.ERROR_CITY_NOT_FOUND ->
                    stringResource(R.string.dw_settings_sync_error_city_not_found)
                !syncError.isNullOrBlank() && syncError != DynamicWallpaperRepository.ERROR_REMOTE ->
                    stringResource(R.string.dw_settings_sync_error_detail, syncError)
                syncError != null -> stringResource(R.string.dw_settings_sync_error)
                formattedLastSync != null -> stringResource(
                    R.string.dw_settings_sync_last_time,
                    formattedLastSync,
                )
                else -> stringResource(R.string.dw_settings_sync_never)
            }
            WallpaperActionCard(
                title = stringResource(R.string.dw_settings_sync_title),
                subtitle = syncSubtitle,
                iconVector = Icons.Rounded.Refresh,
                accentColor = if (uiState.lastSyncError != null) PureGColors.Error else PureGColors.Secondary,
                trailingBadge = if (uiState.isSyncing) {
                    stringResource(R.string.dw_settings_sync_busy_badge)
                } else {
                    stringResource(R.string.dw_settings_sync_now_badge)
                },
                onClick = { if (!uiState.isSyncing) onRefreshNow() },
                modifier = Modifier.focusProperties {
                    left = backToLeftFocusRequester
                    if (!showQaControls) {
                        down = FocusRequester.Cancel
                    }
                },
            )
        }

        // 4. Simulador QA 24h (oculto na UI pública; movido para Laboratório Dev)
        if (showQaControls) {
            item(key = "dw_qa_expander") {
            WallpaperActionCard(
                title = stringResource(R.string.dw_qa_section_title),
                subtitle = if (preview.enabled) {
                    activeModeSummary
                } else {
                    stringResource(R.string.dw_qa_expander_desc_closed)
                },
                iconRes = R.drawable.ic_tv,
                accentColor = if (preview.enabled) PureGColors.Secondary else PureGColors.Primary,
                trailingBadge = stringResource(
                    if (qaExpanded) R.string.dw_qa_expander_badge_open else R.string.dw_qa_expander_badge_closed,
                ),
                onClick = { qaExpanded = !qaExpanded },
                modifier = Modifier.focusProperties {
                    left = backToLeftFocusRequester
                    if (!qaExpanded) {
                        down = FocusRequester.Cancel
                    }
                },
            )
        }

        if (qaExpanded) {
            // 5. Toggle Ativar Pré-Visualização (QA)
            item(key = "dw_qa_toggle") {
                WallpaperToggleCard(
                    title = stringResource(R.string.dw_qa_toggle_title),
                    subtitle = if (preview.enabled) activeModeSummary else stringResource(R.string.dw_qa_toggle_desc_off),
                    checked = preview.enabled,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            onUpdatePreviewOverride(preview.copy(enabled = true))
                        } else {
                            onResetPreviewOverride()
                        }
                    },
                    iconRes = R.drawable.ic_wallpaper,
                    modifier = Modifier.focusProperties { left = backToLeftFocusRequester },
                )
            }

            // 6. Seletor de Estação
            item(key = "dw_qa_season") {
                WallpaperChipRow(
                    title = stringResource(R.string.dw_qa_season_title),
                    options = Season.entries,
                    selectedOption = if (preview.enabled) preview.season else activeScene?.season,
                    labelProvider = { stringResource(it.labelRes()) },
                    onSelect = { season ->
                        onUpdatePreviewOverride(preview.copy(enabled = true, season = season))
                    },
                    backToLeftFocusRequester = backToLeftFocusRequester,
                )
            }

            // 7. Seletor de Clima (inclui Trovoada Seca e Trovoada c/ Chuva)
            item(key = "dw_qa_weather") {
                WallpaperChipRow(
                    title = stringResource(R.string.dw_qa_weather_title),
                    options = WeatherCondition.entries,
                    selectedOption = if (preview.enabled) preview.weatherCondition else activeScene?.condition,
                    labelProvider = { stringResource(it.labelRes()) },
                    onSelect = { cond ->
                        onUpdatePreviewOverride(preview.copy(enabled = true, weatherCondition = cond))
                    },
                    backToLeftFocusRequester = backToLeftFocusRequester,
                )
            }

            // 8. Slider de Hora 24h (00:00 .. 23:59) navegável por D-Pad
            item(key = "dw_qa_time") {
                DpadTimeSliderCard(
                    minutesOfDay = preview.timeOfDayMinutes,
                    isPreviewActive = preview.enabled,
                    backToLeftFocusRequester = backToLeftFocusRequester,
                    onTimeChange = { newMinutes ->
                        onUpdatePreviewOverride(
                            preview.copy(
                                enabled = true,
                                timeOfDayMinutes = newMinutes.coerceIn(0, 1439),
                            ),
                        )
                    },
                )
            }

            // 9. Seletor de Fase da Lua (0..7)
            item(key = "dw_qa_moon") {
                WallpaperChipRow(
                    title = stringResource(R.string.dw_qa_moon_title),
                    options = (0..7).toList(),
                    selectedOption = if (preview.enabled) {
                        preview.moonPhaseIndex
                    } else {
                        activeScene?.celestial?.moon?.phaseIndex
                    },
                    labelProvider = { index -> stringResource(moonPhaseLabelRes(index)) },
                    onSelect = { phaseIdx ->
                        val targetMinutes = if (phaseIdx > 0 && preview.timeOfDayMinutes in 451..1109) {
                            22 * 60 + 30
                        } else {
                            preview.timeOfDayMinutes
                        }
                        onUpdatePreviewOverride(
                            preview.copy(
                                enabled = true,
                                moonPhaseIndex = phaseIdx,
                                timeOfDayMinutes = targetMinutes,
                                lockMoonVisible = true,
                            ),
                        )
                    },
                    backToLeftFocusRequester = backToLeftFocusRequester,
                )
            }

            // 10. Botão Pré-visualizar em Ecrã Inteiro
            item(key = "dw_qa_fullscreen") {
                WallpaperActionCard(
                    title = stringResource(R.string.dw_qa_fullscreen_title),
                    subtitle = stringResource(R.string.dw_qa_fullscreen_desc),
                    iconRes = R.drawable.ic_tv,
                    accentColor = PureGColors.Primary,
                    onClick = {
                        if (!preview.enabled) {
                            onUpdatePreviewOverride(preview.copy(enabled = true))
                        }
                        onEnterFullScreenPreview()
                    },
                    modifier = Modifier.focusProperties {
                        left = backToLeftFocusRequester
                        if (!preview.enabled) {
                            down = FocusRequester.Cancel
                        }
                    },
                )
            }

            // 11. Repor modo Tempo Real (quando em QA)
            if (preview.enabled) {
                item(key = "dw_qa_reset") {
                    WallpaperActionCard(
                        title = stringResource(R.string.dw_qa_reset_title),
                        subtitle = stringResource(R.string.dw_qa_reset_desc),
                        iconVector = Icons.Rounded.Refresh,
                        accentColor = PureGColors.Secondary,
                        onClick = onResetPreviewOverride,
                        modifier = Modifier.focusProperties {
                            left = backToLeftFocusRequester
                            down = FocusRequester.Cancel
                        },
                    )
                }
            }
        }
        }
    }
}

/**
 * Bloco QA de simulação de Wallpaper (Estação, Clima, Hora 24h, Fase da Lua e Ecrã Inteiro),
 * movido para o menu privado Laboratório Dev.
 */
@Composable
fun WallpaperQaLabControls(
    uiState: DynamicWallpaperUiState,
    backToLeftFocusRequester: FocusRequester,
    onUpdatePreviewOverride: (WallpaperPreviewOverride) -> Unit,
    onResetPreviewOverride: () -> Unit,
    onEnterFullScreenPreview: () -> Unit,
) {
    val preview = uiState.previewOverride
    val activeScene = uiState.scene
    val activeModeSummary = if (activeScene != null) {
        stringResource(
            R.string.dw_qa_active_summary,
            stringResource(activeScene.season.labelRes()),
            stringResource(activeScene.condition.labelRes()),
            formatMinutesOfDay(
                if (preview.enabled) preview.timeOfDayMinutes else currentMinutesEstimate(activeScene),
            ),
        )
    } else {
        stringResource(R.string.dw_qa_toggle_desc_off)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        WallpaperToggleCard(
            title = stringResource(R.string.dw_qa_toggle_title),
            subtitle = if (preview.enabled) activeModeSummary else stringResource(R.string.dw_qa_toggle_desc_off),
            checked = preview.enabled,
            onCheckedChange = { enabled ->
                if (enabled) {
                    onUpdatePreviewOverride(preview.copy(enabled = true))
                } else {
                    onResetPreviewOverride()
                }
            },
            iconRes = R.drawable.ic_wallpaper,
            modifier = Modifier.focusProperties { left = backToLeftFocusRequester },
        )

        WallpaperChipRow(
            title = stringResource(R.string.dw_qa_season_title),
            options = Season.entries,
            selectedOption = if (preview.enabled) preview.season else activeScene?.season,
            labelProvider = { stringResource(it.labelRes()) },
            onSelect = { season ->
                onUpdatePreviewOverride(preview.copy(enabled = true, season = season))
            },
            backToLeftFocusRequester = backToLeftFocusRequester,
        )

        WallpaperChipRow(
            title = stringResource(R.string.dw_qa_weather_title),
            options = WeatherCondition.entries,
            selectedOption = if (preview.enabled) preview.weatherCondition else activeScene?.condition,
            labelProvider = { stringResource(it.labelRes()) },
            onSelect = { cond ->
                onUpdatePreviewOverride(preview.copy(enabled = true, weatherCondition = cond))
            },
            backToLeftFocusRequester = backToLeftFocusRequester,
        )

        DpadTimeSliderCard(
            minutesOfDay = preview.timeOfDayMinutes,
            isPreviewActive = preview.enabled,
            backToLeftFocusRequester = backToLeftFocusRequester,
            onTimeChange = { newMinutes ->
                onUpdatePreviewOverride(
                    preview.copy(
                        enabled = true,
                        timeOfDayMinutes = newMinutes.coerceIn(0, 1439),
                    ),
                )
            },
        )

        WallpaperChipRow(
            title = stringResource(R.string.dw_qa_moon_title),
            options = (0..7).toList(),
            selectedOption = if (preview.enabled) {
                preview.moonPhaseIndex
            } else {
                activeScene?.celestial?.moon?.phaseIndex
            },
            labelProvider = { index -> stringResource(moonPhaseLabelRes(index)) },
            onSelect = { phaseIdx ->
                val targetMinutes = if (phaseIdx > 0 && preview.timeOfDayMinutes in 451..1109) {
                    22 * 60 + 30
                } else {
                    preview.timeOfDayMinutes
                }
                onUpdatePreviewOverride(
                    preview.copy(
                        enabled = true,
                        moonPhaseIndex = phaseIdx,
                        timeOfDayMinutes = targetMinutes,
                        lockMoonVisible = true,
                    ),
                )
            },
            backToLeftFocusRequester = backToLeftFocusRequester,
        )

        WallpaperActionCard(
            title = stringResource(R.string.dw_qa_fullscreen_title),
            subtitle = stringResource(R.string.dw_qa_fullscreen_desc),
            iconRes = R.drawable.ic_tv,
            accentColor = PureGColors.Primary,
            onClick = {
                if (!preview.enabled) {
                    onUpdatePreviewOverride(preview.copy(enabled = true))
                }
                onEnterFullScreenPreview()
            },
            modifier = Modifier.focusProperties { left = backToLeftFocusRequester },
        )

        if (preview.enabled) {
            WallpaperActionCard(
                title = stringResource(R.string.dw_qa_reset_title),
                subtitle = stringResource(R.string.dw_qa_reset_desc),
                iconVector = Icons.Rounded.Refresh,
                accentColor = PureGColors.Secondary,
                onClick = onResetPreviewOverride,
                modifier = Modifier.focusProperties { left = backToLeftFocusRequester },
            )
        }
    }
}

@Composable
private fun DpadTimeSliderCard(
    minutesOfDay: Int,
    isPreviewActive: Boolean,
    backToLeftFocusRequester: FocusRequester,
    onTimeChange: (Int) -> Unit,
) {
    val clamped = minutesOfDay.coerceIn(0, 1439)
    val period = WallpaperStateResolver.resolveDayPeriod(
        nowMinutesOfDay = clamped.toDouble(),
        sunriseMinutesOfDay = WallpaperStateResolver.DEFAULT_SUNRISE_MINUTES,
        sunsetMinutesOfDay = WallpaperStateResolver.DEFAULT_SUNSET_MINUTES,
    )
    val cardShape = RoundedCornerShape(18.dp)

    Surface(
        onClick = {
            // Premir OK avança 60 minutos com volta após as 23:59
            onTimeChange((clamped + 60) % 1440)
        },
        modifier = Modifier
            .fillMaxWidth()
            .focusProperties {
                left = if (clamped == 0) backToLeftFocusRequester else FocusRequester.Default
            }
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (keyEvent.key) {
                    Key.DirectionLeft -> {
                        if (clamped > 0) {
                            onTimeChange((clamped - TIME_STEP_MINUTES).coerceAtLeast(0))
                            true
                        } else {
                            false
                        }
                    }
                    Key.DirectionRight -> {
                        onTimeChange((clamped + TIME_STEP_MINUTES).coerceAtMost(1439))
                        true
                    }
                    else -> false
                }
            },
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PureGColors.SurfaceContainer,
            focusedContainerColor = PureGColors.SurfaceHigh,
            pressedContainerColor = PureGColors.SurfaceHigh,
        ),
        border = TvFocusDefaults.cardBorder(shape = cardShape),
        scale = TvFocusDefaults.cardScale(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.dw_qa_time_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp,
                    ),
                    color = PureGColors.OnSurface,
                )
                PureGStatusPill(
                    text = "${formatMinutesOfDay(clamped)} · ${stringResource(period.labelRes())}",
                    containerColor = if (isPreviewActive) {
                        PureGColors.PrimaryContainer
                    } else {
                        PureGColors.SurfaceElevated
                    },
                    contentColor = if (isPreviewActive) PureGColors.PrimaryFixed else PureGColors.OnSurface,
                )
            }

            // Barra de progresso 24h com gradiente solar
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            brush = Brush.horizontalGradient(
                                0.00f to Color(0xFF14213D),
                                0.27f to Color(0xFFFF9E44),
                                0.50f to Color(0xFF7CC4FF),
                                0.78f to Color(0xFFFF884D),
                                1.00f to Color(0xFF0E172A),
                            ),
                        ),
                )
                val fraction = clamped / 1439f
                val maxTravelDp = (maxWidth - 18.dp).coerceAtLeast(0.dp)
                Box(
                    modifier = Modifier
                        .offset(x = maxTravelDp * fraction)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                )
            }

            Text(
                text = stringResource(R.string.dw_qa_time_hint),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = PureGColors.OnSurfaceMuted,
            )
        }
    }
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
                shadow = PureGTokens.TextShadow,
            ),
            color = PureGTokens.WallpaperText,
            modifier = Modifier.padding(start = 4.dp),
        )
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
                    modifier = if (index == 0) {
                        Modifier.focusProperties { left = backToLeftFocusRequester }
                    } else {
                        Modifier
                    },
                )
            }
        }
    }
}

@Composable
private fun WallpaperActionCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    iconVector: ImageVector? = null,
    accentColor: Color = PureGColors.Primary,
    trailingBadge: String? = null,
) {
    val cardShape = RoundedCornerShape(18.dp)
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PureGColors.SurfaceContainer,
            focusedContainerColor = PureGColors.SurfaceHigh,
            pressedContainerColor = PureGColors.SurfaceHigh,
        ),
        border = TvFocusDefaults.cardBorder(shape = cardShape),
        scale = TvFocusDefaults.cardScale(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(PureGColors.SurfaceLow, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (iconVector != null) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                } else if (iconRes != null) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp,
                    ),
                    color = PureGColors.OnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = PureGColors.OnSurfaceMuted,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (trailingBadge != null) {
                PureGStatusPill(
                    text = trailingBadge,
                    containerColor = accentColor.copy(alpha = 0.16f),
                    contentColor = accentColor,
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = PureGColors.OnSurfaceMuted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun WallpaperToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    @DrawableRes iconRes: Int,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(18.dp)
    Surface(
        onClick = { onCheckedChange(!checked) },
        modifier = modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PureGColors.SurfaceContainer,
            focusedContainerColor = PureGColors.SurfaceHigh,
            pressedContainerColor = PureGColors.SurfaceHigh,
        ),
        border = TvFocusDefaults.cardBorder(shape = cardShape),
        scale = TvFocusDefaults.cardScale(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(PureGColors.SurfaceLow, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = if (checked) PureGColors.Secondary else PureGColors.Primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp,
                    ),
                    color = PureGColors.OnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = PureGColors.OnSurfaceMuted,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            PureGSwitch(
                checked = checked,
                onCheckedChange = null,
            )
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
    DayPeriod.DAY -> R.string.dw_period_day
    DayPeriod.TWILIGHT -> R.string.dw_period_twilight
    DayPeriod.NIGHT -> R.string.dw_period_night
}

@StringRes
fun WeatherCondition.labelRes(): Int = when (this) {
    WeatherCondition.CLEAR -> R.string.weather_condition_clear
    WeatherCondition.PARTLY_CLOUDY -> R.string.dw_weather_partly_cloudy
    WeatherCondition.CLOUDY -> R.string.weather_condition_cloudy
    WeatherCondition.FOG -> R.string.weather_condition_fog
    WeatherCondition.RAIN -> R.string.weather_condition_rain
    WeatherCondition.SNOW -> R.string.weather_condition_snow
    WeatherCondition.STORM_DRY -> R.string.dw_weather_storm_dry
    WeatherCondition.STORM_WET -> R.string.dw_weather_storm_wet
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

private fun currentMinutesEstimate(scene: io.pureg.launcher.feature.wallpaper.domain.ResolvedWallpaperScene): Int {
    return when {
        scene.celestial.sun.isVisible -> {
            val mins = WallpaperStateResolver.DEFAULT_SUNRISE_MINUTES +
                scene.celestial.sun.progress *
                (WallpaperStateResolver.DEFAULT_SUNSET_MINUTES - WallpaperStateResolver.DEFAULT_SUNRISE_MINUTES)
            mins.roundToInt().coerceIn(0, 1439)
        }
        scene.period == DayPeriod.TWILIGHT -> 19 * 60 + 15
        else -> 22 * 60
    }
}

private const val TIME_STEP_MINUTES = 15
