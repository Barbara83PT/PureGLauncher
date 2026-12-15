package io.pureg.launcher.ui.screens.settings

import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.R
import io.pureg.launcher.core.system.LocaleHelper
import io.pureg.launcher.core.system.SystemIntentHelper
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.components.PureGSectionCard
import io.pureg.launcher.ui.screens.LocalSettingsTopBarFocusRequester
import io.pureg.launcher.ui.screens.SettingsActionCard
import io.pureg.launcher.ui.screens.SettingsSectionGroup
import io.pureg.launcher.ui.screens.SettingsToggleCard
import io.pureg.launcher.ui.screens.settingsRightPanelItemFocus
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Painel modular **Geral & Sistema** (`GENERAL_SYSTEM`):
 * Idioma logo no topo, Botão Home & Remapeamento de Teclas, Acesso a Notificações Multimédia,
 * Movimento / Escala de Foco, Definições Android e Repor Launcher.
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
    onExpressiveFocusScaleEnabled: (Boolean) -> Unit,
    onOpenRestoreStockDialog: () -> Unit,
    onActionUnavailable: () -> Unit,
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
            onClick = onOpenLanguageDialog,
            modifier = Modifier.settingsRightPanelItemFocus(
                isFirstItem = true,
                isLastItem = false,
                rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                activeCategoryRequester = activeCategoryRequester,
                onFirstItemPlaced = onFirstItemPlaced,
            ),
        )
    }

    // 2. Botão Home & Comando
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
                onClick = onOpenHomeButtonDialog,
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                BuildConfig.ENABLE_GITHUB_UPDATER &&
                !homeConfig.isServiceOperational &&
                !homeConfig.isResolvedAsDefaultHome
            ) {
                PureGSectionCard(
                    title = stringResource(R.string.home_button_restricted_tip_title),
                    description = stringResource(R.string.home_button_restricted_tip_desc_api33),
                    iconRes = R.drawable.ic_shield_clean,
                    accentColor = scheme.warning,
                    descriptionMaxLines = 3,
                )
                SettingsActionCard(
                    title = stringResource(R.string.home_button_open_app_details),
                    subtitle = stringResource(R.string.home_button_open_app_details_desc),
                    iconRes = R.drawable.ic_shield_clean,
                    accentColor = scheme.primary,
                    onClick = {
                        if (!SystemIntentHelper.openAppDetailsSettings(context)) {
                            onActionUnavailable()
                        }
                    },
                )
            }
            SettingsActionCard(
                title = stringResource(R.string.settings_remote_remap_title),
                subtitle = stringResource(R.string.settings_remote_remap_desc),
                iconRes = R.drawable.ic_remote,
                accentColor = scheme.primary,
                onClick = onOpenRemoteRemapDialog,
            )
        }
    }

    // 3. Notificações Multimédia & Sistema Android (retirado de Rede)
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
                onClick = {
                    if (!SystemIntentHelper.openNotificationListenerSettings(context)) {
                        onActionUnavailable()
                    }
                },
            )
            SettingsActionCard(
                title = stringResource(R.string.settings_system_settings_title),
                subtitle = stringResource(R.string.settings_system_settings_desc),
                iconVector = Icons.Rounded.Settings,
                onClick = {
                    if (!SystemIntentHelper.openSystemSettings(context)) {
                        onActionUnavailable()
                    }
                },
            )
        }
    }

    // 4. Movimento & Repor Launcher
    SettingsSectionGroup(title = stringResource(R.string.settings_acc_motion_title)) {
        CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
            SettingsToggleCard(
                title = stringResource(R.string.settings_expressive_focus_scale_title),
                subtitle = stringResource(R.string.settings_expressive_focus_scale_desc),
                checked = uiState.expressiveFocusScaleEnabled,
                onCheckedChange = onExpressiveFocusScaleEnabled,
                iconRes = R.drawable.ic_remote,
            )
            SettingsActionCard(
                title = stringResource(R.string.settings_restore_stock_title),
                subtitle = stringResource(R.string.settings_restore_stock_open_picker),
                iconRes = R.drawable.ic_restore,
                onClick = onOpenRestoreStockDialog,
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
