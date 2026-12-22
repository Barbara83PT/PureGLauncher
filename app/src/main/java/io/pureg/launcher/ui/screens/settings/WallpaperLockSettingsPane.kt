package io.pureg.launcher.ui.screens.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.pureg.launcher.R
import io.pureg.launcher.core.system.SystemIntentHelper
import io.pureg.launcher.core.wallpaper.StaticWallpaperStyle
import io.pureg.launcher.feature.wallpaper.domain.ChristmasWallpaperMode
import io.pureg.launcher.feature.wallpaper.domain.WallpaperPreviewOverride
import io.pureg.launcher.feature.wallpaper.ui.WallpaperSettingsScreen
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
 * reúne Wallpaper Dinâmico/Estático, cidade meteorológica simplificada,
 * pré-visualização e elementos do Protetor de Ecrã PureG + atalho único do sistema.
 */
@Composable
internal fun WallpaperLockSettingsPane(
    uiState: LauncherUiState,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    onFirstItemPlaced: () -> Unit,
    onDynamicWallpaperEnabledToggle: (Boolean) -> Unit,
    onDynamicWallpaperChristmasModeChange: (ChristmasWallpaperMode) -> Unit,
    onOpenCityPicker: () -> Unit,
    onDynamicWallpaperRefreshNow: () -> Unit,
    onDynamicWallpaperPreviewChange: (WallpaperPreviewOverride) -> Unit,
    onDynamicWallpaperResetPreview: () -> Unit,
    onDynamicWallpaperEnterFullScreen: () -> Unit,
    onStaticWallpaperStyle: (StaticWallpaperStyle) -> Unit,
    onSetAsSystemDream: () -> Unit,
    onOpenScreensaverPreview: () -> Unit,
    onDreamClockToggle: (Boolean) -> Unit,
    onDreamWeekdayToggle: (Boolean) -> Unit,
    onDreamWeatherToggle: (Boolean) -> Unit,
    onDreamNowPlayingToggle: (Boolean) -> Unit,
    onActionUnavailable: () -> Unit,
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

    // 1. Wallpaper Dinâmico & Estático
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
                onChristmasModeChange = onDynamicWallpaperChristmasModeChange,
                onOpenCityPicker = onOpenCityPicker,
                onRefreshNow = onDynamicWallpaperRefreshNow,
                onUpdatePreviewOverride = onDynamicWallpaperPreviewChange,
                onResetPreviewOverride = onDynamicWallpaperResetPreview,
                onEnterFullScreenPreview = onDynamicWallpaperEnterFullScreen,
                modifier = Modifier.fillMaxWidth(),
                onFirstItemPlaced = onFirstItemPlaced,
                embedInParentScroll = true,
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

    // 2. Protetor de Ecrã PureG & Ecrã de Bloqueio
    SettingsSectionGroup(title = stringResource(R.string.settings_acc_dream_title)) {
        CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
            val showSetDefaultDream = !dreamConfig.isSelectedInSystem
            if (showSetDefaultDream) {
                SettingsActionCard(
                    title = stringResource(R.string.screensaver_set_default_now),
                    subtitle = dreamSubtitle,
                    iconRes = R.drawable.ic_screensaver,
                    accentColor = scheme.secondary,
                    onClick = onSetAsSystemDream,
                )
            }
            SettingsActionCard(
                title = stringResource(R.string.screensaver_preview),
                subtitle = stringResource(R.string.settings_screensaver_title),
                iconRes = R.drawable.ic_tv,
                onClick = onOpenScreensaverPreview,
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
            val showMediaPermissionAction = !uiState.isMediaListenerEnabled
            SettingsToggleCard(
                title = stringResource(R.string.screensaver_toggle_now_playing),
                subtitle = stringResource(R.string.screensaver_toggle_now_playing_desc),
                checked = dreamConfig.showNowPlaying,
                onCheckedChange = onDreamNowPlayingToggle,
                iconRes = R.drawable.ic_music_note,
                modifier = if (showMediaPermissionAction) {
                    Modifier
                } else {
                    Modifier.settingsRightPanelItemFocus(
                        isFirstItem = false,
                        isLastItem = true,
                        rightPanelFirstItemRequester = dummyFirstRequester,
                        activeCategoryRequester = activeCategoryRequester,
                    )
                },
            )
            if (showMediaPermissionAction) {
                SettingsActionCard(
                    title = stringResource(R.string.settings_media_access_title),
                    subtitle = stringResource(R.string.settings_media_access_desc_disabled),
                    iconRes = R.drawable.ic_music_note,
                    accentColor = scheme.warning,
                    onClick = {
                        if (!SystemIntentHelper.openNotificationListenerSettings(context)) {
                            onActionUnavailable()
                        }
                    },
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
}
