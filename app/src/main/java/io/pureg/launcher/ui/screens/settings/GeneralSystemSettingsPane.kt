package io.pureg.launcher.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.pureg.launcher.R
import io.pureg.launcher.core.system.LocaleHelper
import io.pureg.launcher.core.system.SystemIntentHelper
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.screens.LocalSettingsTopBarFocusRequester
import io.pureg.launcher.ui.screens.SettingsActionCard
import io.pureg.launcher.ui.screens.SettingsSectionGroup
import io.pureg.launcher.ui.screens.settingsRightPanelItemFocus
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Painel modular **Geral & Sistema** (`GENERAL_SYSTEM`):
 * Idioma logo no topo, Botão Home & Launcher Original (inclui Remapear teclas e Voltar à Launcher Stock),
 * e Acesso a Notificações Multimédia.
 */
@Composable
internal fun GeneralSystemSettingsPane(
    uiState: LauncherUiState,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    onFirstItemPlaced: () -> Unit,
    onOpenLanguageDialog: () -> Unit,
    onOpenHomeButtonDialog: () -> Unit,
    onOpenRemoteRemapDialog: () -> Unit,
    onOpenRestoreStockDialog: () -> Unit,
    onActionUnavailable: () -> Unit,
    languageAnchorFocusRequester: FocusRequester? = null,
    homeButtonAnchorFocusRequester: FocusRequester? = null,
    remoteRemapAnchorFocusRequester: FocusRequester? = null,
    restoreStockAnchorFocusRequester: FocusRequester? = null,
) {
    val context = LocalContext.current
    val scheme = LocalPureGVisualScheme.current
    val dummyFirstRequester = remember { FocusRequester() }

    val normalizedLanguageTag = LocaleHelper.normalizeSupportedLanguageTag(uiState.selectedLanguageTag)
    val automaticLabel = stringResource(R.string.device_mode_auto)
    val systemDefaultLabel = stringResource(R.string.settings_language_system)
    val languageSummary = remember(normalizedLanguageTag, automaticLabel, systemDefaultLabel) {
        LocaleHelper.formatSelectedLanguageSummary(
            languageTag = normalizedLanguageTag,
            automaticLabel = automaticLabel,
            systemDefaultLabel = systemDefaultLabel,
        )
    }

    // 1. Idioma logo no topo
    SettingsSectionGroup(
        title = stringResource(R.string.settings_language_title),
        showTopDivider = false,
    ) {
        SettingsActionCard(
            title = stringResource(R.string.settings_language_title),
            subtitle = languageSummary,
            iconRes = R.drawable.ic_language,
            showChevron = true,
            onClick = onOpenLanguageDialog,
            modifier = Modifier
                .then(
                    if (languageAnchorFocusRequester != null) {
                        Modifier.focusRequester(languageAnchorFocusRequester)
                    } else {
                        Modifier
                    },
                )
                .settingsRightPanelItemFocus(
                isFirstItem = true,
                isLastItem = false,
                rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                activeCategoryRequester = activeCategoryRequester,
                onFirstItemPlaced = onFirstItemPlaced,
            ),
        )
    }

    // 2. Botão Home & Launcher Original (inclui Remapear teclas e Voltar à Launcher Stock)
    val homeConfig = uiState.homeButtonConfig
    val hasCompanionAdb = uiState.debloatCapability.isCompanionReady
    val homeActive = homeConfig.isResolvedAsDefaultHome || homeConfig.isEffectivelyActive
    val homeSubtitle = when {
        hasCompanionAdb && homeConfig.isResolvedAsDefaultHome ->
            stringResource(R.string.settings_home_button_adb_active)
        homeConfig.isEffectivelyActive ->
            stringResource(R.string.home_button_status_active_title)
        homeConfig.isServiceEnabledInSystem && !homeConfig.isInterceptEnabled ->
            stringResource(R.string.home_button_status_paused_title)
        hasCompanionAdb ->
            stringResource(R.string.settings_home_button_adb_inactive)
        homeConfig.isResolvedAsDefaultHome ->
            stringResource(R.string.common_active)
        else ->
            stringResource(R.string.home_button_status_inactive_title)
    }

    SettingsSectionGroup(title = stringResource(R.string.settings_acc_launcher_title)) {
        CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
            SettingsActionCard(
                title = stringResource(R.string.settings_home_button_title),
                subtitle = homeSubtitle,
                iconRes = R.drawable.ic_remote,
                accentColor = if (homeActive) scheme.secondary else scheme.primary,
                trailingBadge = if (homeActive) stringResource(R.string.common_active) else null,
                showChevron = true,
                onClick = onOpenHomeButtonDialog,
                modifier = if (homeButtonAnchorFocusRequester != null) {
                    Modifier.focusRequester(homeButtonAnchorFocusRequester)
                } else {
                    Modifier
                },
            )
            SettingsActionCard(
                title = stringResource(R.string.settings_remote_remap_title),
                subtitle = stringResource(R.string.settings_remote_remap_desc),
                iconRes = R.drawable.ic_remote,
                accentColor = scheme.primary,
                showChevron = true,
                onClick = onOpenRemoteRemapDialog,
                modifier = if (remoteRemapAnchorFocusRequester != null) {
                    Modifier.focusRequester(remoteRemapAnchorFocusRequester)
                } else {
                    Modifier
                },
            )
            SettingsActionCard(
                title = stringResource(R.string.settings_restore_stock_title),
                subtitle = stringResource(R.string.settings_restore_stock_open_picker),
                iconRes = R.drawable.ic_restore,
                showChevron = true,
                onClick = onOpenRestoreStockDialog,
                modifier = if (restoreStockAnchorFocusRequester != null) {
                    Modifier.focusRequester(restoreStockAnchorFocusRequester)
                } else {
                    Modifier
                },
            )
        }
    }

    // 3. Notificações Multimédia
    SettingsSectionGroup(title = stringResource(R.string.settings_media_access_title)) {
        CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
            SettingsActionCard(
                title = stringResource(R.string.settings_media_access_title),
                subtitle = if (uiState.isMediaListenerEnabled) {
                    stringResource(R.string.settings_media_access_desc_enabled)
                } else {
                    stringResource(R.string.settings_media_access_desc_disabled)
                },
                iconRes = R.drawable.ic_music_note,
                accentColor = if (uiState.isMediaListenerEnabled) scheme.secondary else scheme.primary,
                trailingBadge = if (uiState.isMediaListenerEnabled) {
                    stringResource(R.string.common_active)
                } else {
                    null
                },
                showChevron = true,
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
