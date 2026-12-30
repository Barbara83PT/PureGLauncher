package io.pureg.launcher.ui.screens.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.pureg.launcher.R
import io.pureg.launcher.core.system.SystemIntentHelper
import io.pureg.launcher.core.wallpaper.StaticWallpaperStyle
import io.pureg.launcher.feature.wallpaper.domain.CustomPhotoWeatherIntensity
import io.pureg.launcher.feature.wallpaper.domain.SkyMotionMode
import io.pureg.launcher.feature.wallpaper.domain.WallpaperSourceMode
import io.pureg.launcher.feature.wallpaper.ui.WallpaperSettingsScreen
import io.pureg.launcher.feature.wallpaper.ui.WallpaperWeatherCards
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.screens.LocalSettingsTopBarFocusRequester
import io.pureg.launcher.ui.screens.SettingsActionCard
import io.pureg.launcher.ui.screens.SettingsChipSelectorRow
import io.pureg.launcher.ui.screens.SettingsSectionGroup
import io.pureg.launcher.ui.screens.SettingsToggleCard
import io.pureg.launcher.ui.screens.settingsRightPanelItemFocus
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Painel modular **Fundo & Protetor de Ecrã** (`BACKGROUND_LOCK`):
 * reúne Wallpaper Dinâmico/Estático (estático visível apenas com dinâmico desligado),
 * subcabeçalho dedicado de Meteorologia e Protetor de Ecrã PureG com atalho direto do sistema.
 */
@Composable
internal fun WallpaperLockSettingsPane(
    uiState: LauncherUiState,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    onFirstItemPlaced: () -> Unit,
    onDynamicWallpaperEnabledToggle: (Boolean) -> Unit,
    onWallpaperSourceModeChange: (WallpaperSourceMode) -> Unit = {},
    onSkyMotionModeChange: (SkyMotionMode) -> Unit = {},
    onOpenCustomPhotoQrDialog: () -> Unit = {},
    onPickCustomPhotoLocal: () -> Unit = {},
    onCustomPhotoWeatherIntensityChange: (CustomPhotoWeatherIntensity) -> Unit = {},
    onCustomPhotoNightDimmingToggle: (Boolean) -> Unit = {},
    onRemoveCustomPhoto: () -> Unit = {},
    onOpenCityPicker: () -> Unit,
    onDynamicWallpaperRefreshNow: () -> Unit,
    onStaticWallpaperStyle: (StaticWallpaperStyle) -> Unit,
    onSetAsSystemDream: () -> Unit,
    onOpenScreensaverPreview: () -> Unit,
    onDreamClockToggle: (Boolean) -> Unit,
    onDreamWeekdayToggle: (Boolean) -> Unit,
    onDreamWeatherToggle: (Boolean) -> Unit,
    onDreamNowPlayingToggle: (Boolean) -> Unit,
    onActionUnavailable: () -> Unit = {},
    customPhotoQrAnchorFocusRequester: FocusRequester? = null,
    cityAnchorFocusRequester: FocusRequester? = null,
    screensaverPreviewAnchorFocusRequester: FocusRequester? = null,
) {
    val context = LocalContext.current
    val scheme = LocalPureGVisualScheme.current
    val dummyFirstRequester = remember { FocusRequester() }
    val dreamConfig = uiState.screensaverConfig
    val dreamSubtitle = if (dreamConfig.isSelectedInSystem) {
        stringResource(R.string.screensaver_status_selected, dreamConfig.enabledElementCount)
    } else {
        stringResource(R.string.screensaver_status_not_selected, dreamConfig.enabledElementCount)
    }

    // 1. Wallpaper Dinâmico & Estático (chips de fundo estático só com Wallpaper Dinâmico desligado)
    SettingsSectionGroup(
        title = stringResource(R.string.settings_nav_dynamic_wallpaper),
        showTopDivider = false,
    ) {
        CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
            WallpaperSettingsScreen(
                uiState = uiState.dynamicWallpaperUiState,
                firstItemFocusRequester = rightPanelFirstItemRequester,
                backToLeftFocusRequester = activeCategoryRequester,
                onToggleEnabled = onDynamicWallpaperEnabledToggle,
                onWallpaperSourceModeChange = onWallpaperSourceModeChange,
                onSkyMotionModeChange = onSkyMotionModeChange,
                onOpenCustomPhotoQrDialog = onOpenCustomPhotoQrDialog,
                onPickCustomPhotoLocal = onPickCustomPhotoLocal,
                onCustomPhotoWeatherIntensityChange = onCustomPhotoWeatherIntensityChange,
                onCustomPhotoNightDimmingToggle = onCustomPhotoNightDimmingToggle,
                onRemoveCustomPhoto = onRemoveCustomPhoto,
                onOpenCityPicker = onOpenCityPicker,
                onRefreshNow = onDynamicWallpaperRefreshNow,
                modifier = Modifier.fillMaxWidth(),
                onFirstItemPlaced = onFirstItemPlaced,
                embedInParentScroll = true,
                showWeatherSection = false,
                customPhotoQrAnchorFocusRequester = customPhotoQrAnchorFocusRequester,
                staticWallpaperSlot = {
                    SettingsChipSelectorRow(
                        title = stringResource(R.string.settings_static_wp_title),
                        options = StaticWallpaperStyle.entries,
                        selectedOption = uiState.staticWallpaperStyle,
                        keySelector = { it.storedValue },
                        labelProvider = { stringResource(it.labelRes) },
                        onSelect = onStaticWallpaperStyle,
                        isFirstRow = false,
                        isLastRow = false,
                        rightPanelFirstItemRequester = dummyFirstRequester,
                        activeCategoryRequester = activeCategoryRequester,
                    )
                },
            )
        }
    }

    // 2. Meteorologia (Cidade e Localização + Sincronização Meteorológica)
    SettingsSectionGroup(title = stringResource(R.string.settings_weather_section_title)) {
        CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
            WallpaperWeatherCards(
                uiState = uiState.dynamicWallpaperUiState,
                backToLeftFocusRequester = activeCategoryRequester,
                onOpenCityPicker = onOpenCityPicker,
                onRefreshNow = onDynamicWallpaperRefreshNow,
                cityAnchorFocusRequester = cityAnchorFocusRequester,
            )
        }
    }

    // 3. Proteção de Ecrã (PureG Dream)
    SettingsSectionGroup(title = stringResource(R.string.settings_acc_dream_title)) {
        CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
            SettingsActionCard(
                title = stringResource(R.string.screensaver_open_system_settings),
                subtitle = dreamSubtitle,
                iconRes = R.drawable.ic_screensaver,
                accentColor = if (dreamConfig.isSelectedInSystem) scheme.secondary else scheme.primary,
                trailingBadge = if (dreamConfig.isSelectedInSystem) {
                    stringResource(R.string.common_active)
                } else {
                    null
                },
                showChevron = true,
                onClick = {
                    if (!SystemIntentHelper.openDreamSettings(context)) {
                        onActionUnavailable()
                    }
                },
            )
            SettingsActionCard(
                title = stringResource(R.string.screensaver_preview),
                subtitle = stringResource(R.string.settings_screensaver_title),
                iconRes = R.drawable.ic_tv,
                showChevron = true,
                onClick = onOpenScreensaverPreview,
                modifier = if (screensaverPreviewAnchorFocusRequester != null) {
                    Modifier.focusRequester(screensaverPreviewAnchorFocusRequester)
                } else {
                    Modifier
                },
            )
            SettingsToggleCard(
                title = stringResource(R.string.screensaver_toggle_clock),
                subtitle = stringResource(R.string.screensaver_toggle_clock_desc),
                checked = dreamConfig.showClock,
                onCheckedChange = onDreamClockToggle,
                iconRes = R.drawable.ic_screensaver,
            )
            SettingsToggleCard(
                title = stringResource(R.string.screensaver_toggle_weekday),
                subtitle = stringResource(R.string.screensaver_toggle_weekday_desc),
                checked = dreamConfig.showWeekday,
                onCheckedChange = onDreamWeekdayToggle,
                iconRes = R.drawable.ic_screensaver,
            )
            SettingsToggleCard(
                title = stringResource(R.string.screensaver_toggle_weather),
                subtitle = stringResource(R.string.screensaver_toggle_weather_desc),
                checked = dreamConfig.showWeather,
                onCheckedChange = onDreamWeatherToggle,
                iconRes = R.drawable.ic_weather,
            )
            SettingsToggleCard(
                title = stringResource(R.string.screensaver_toggle_now_playing),
                subtitle = stringResource(R.string.screensaver_toggle_now_playing_desc),
                checked = dreamConfig.showNowPlaying,
                onCheckedChange = onDreamNowPlayingToggle,
                iconRes = R.drawable.ic_music_note,
                modifier = Modifier.settingsRightPanelItemFocus(
                    isFirstItem = false,
                    isLastItem = true,
                    rightPanelFirstItemRequester = dummyFirstRequester,
                    activeCategoryRequester = activeCategoryRequester,
                ),
            )
        }
    }
}
