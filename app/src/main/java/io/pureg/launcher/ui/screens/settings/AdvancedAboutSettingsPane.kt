package io.pureg.launcher.ui.screens.settings

import android.app.Activity
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.MemoryProfileMode
import io.pureg.launcher.feature.debloat.resolveBridgeSubtitleRes
import io.pureg.launcher.feature.personalmessage.PersonalMessageUiState
import io.pureg.launcher.feature.updater.UpdaterUiNotice
import io.pureg.launcher.feature.updater.UpdaterVersionSummaryPolicy
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.about.CreditsConfig
import io.pureg.launcher.ui.components.PureGStatusPill
import io.pureg.launcher.ui.screens.LocalSettingsTopBarFocusRequester
import io.pureg.launcher.ui.screens.SettingsActionCard
import io.pureg.launcher.ui.screens.SettingsChipSelectorRow
import io.pureg.launcher.ui.screens.SettingsSectionGroup
import io.pureg.launcher.ui.screens.SettingsToggleCard
import io.pureg.launcher.ui.screens.settingsRightPanelItemFocus
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Painel modular **Avançado & Sobre** (`ADVANCED_ABOUT`) em 4 subcabeçalhos claros:
 * 1) Memória & Desempenho
 * 2) Integrações & Manutenção (Clean Bridge, Mensagem Diária, Limpar cache e reiniciar)
 * 3) Atualizações (GitHub)
 * 4) Sobre, Privacidade e Créditos
 */
@Composable
internal fun AdvancedAboutSettingsPane(
    uiState: LauncherUiState,
    personalMessageState: PersonalMessageUiState,
    editionLabel: String,
    updaterNotice: UpdaterUiNotice?,
    updaterSupported: Boolean,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    bridgeAnchorFocusRequester: FocusRequester,
    updaterAnchorFocusRequester: FocusRequester,
    aboutAnchorFocusRequester: FocusRequester,
    donationAnchorFocusRequester: FocusRequester,
    personalMessageUrlAnchorFocusRequester: FocusRequester? = null,
    onFirstItemPlaced: () -> Unit,
    onMemoryProfileModeChange: (MemoryProfileMode) -> Unit,
    onOpenDebloatSheet: () -> Unit,
    onPersonalMessageEnabledToggle: (Boolean) -> Unit,
    onOpenPersonalMessageUrlDialog: () -> Unit,
    onOpenUpdaterDialog: () -> Unit,
    onAutoCheckUpdatesOnStartupToggle: (Boolean) -> Unit,
    onAutoDownloadUpdatesToggle: (Boolean) -> Unit = {},
    onOpenDonationDialog: () -> Unit,
    onOpenPrivacyPolicyDialog: () -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val dummyFirstRequester = remember { FocusRequester() }
    val profile = uiState.memoryProfile

    // 1. MEMÓRIA & DESEMPENHO
    SettingsSectionGroup(
        title = stringResource(R.string.settings_acc_ram_title),
        showTopDivider = false,
    ) {
        SettingsChipSelectorRow(
            title = stringResource(R.string.settings_memory_profile_title),
            options = MemoryProfileMode.entries,
            selectedOption = profile.memoryMode,
            keySelector = { it.storedValue },
            labelProvider = { mode ->
                when (mode) {
                    MemoryProfileMode.AUTO -> stringResource(R.string.settings_memory_profile_auto)
                    MemoryProfileMode.BALANCED -> stringResource(R.string.settings_memory_profile_balanced)
                    MemoryProfileMode.ULTRA_LIGHT -> stringResource(R.string.settings_memory_profile_ultra_light)
                }
            },
            onSelect = onMemoryProfileModeChange,
            isFirstRow = true,
            isLastRow = false,
            rightPanelFirstItemRequester = rightPanelFirstItemRequester,
            activeCategoryRequester = activeCategoryRequester,
            onFirstItemPlaced = onFirstItemPlaced,
            segmented = true,
        )
    }

    // 2. INTEGRAÇÕES & MANUTENÇÃO (Ligação PureG Clean Bridge, Mensagem Diária, Limpar cache e reiniciar)
    val pmSubtitle = when {
        !personalMessageState.isEnabled ->
            stringResource(R.string.settings_personal_message_desc_disabled)
        personalMessageState.feedUrl.isBlank() ->
            stringResource(R.string.settings_personal_message_desc_unset)
        else ->
            stringResource(
                R.string.settings_personal_message_desc_configured,
                personalMessageState.stats.promptsCount,
                personalMessageState.stats.totalMessagesCount,
            )
    }
    SettingsSectionGroup(title = stringResource(R.string.settings_integrations_maintenance_title)) {
        CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
            if (BuildConfig.ENABLE_COMPANION_BRIDGE) {
                SettingsActionCard(
                    title = stringResource(R.string.settings_acc_debloat_title),
                    subtitle = stringResource(resolveBridgeSubtitleRes(uiState.debloatCapability)),
                    iconRes = R.drawable.ic_verified_user,
                    showChevron = true,
                    onClick = onOpenDebloatSheet,
                    modifier = Modifier.focusRequester(bridgeAnchorFocusRequester),
                )
            }
            SettingsToggleCard(
                title = stringResource(R.string.settings_personal_message_title),
                subtitle = pmSubtitle,
                checked = personalMessageState.isEnabled,
                onCheckedChange = onPersonalMessageEnabledToggle,
                iconRes = R.drawable.ic_message_envelope,
            )
            if (personalMessageState.isEnabled) {
                val hasUrl = personalMessageState.feedUrl.isNotBlank()
                SettingsActionCard(
                    title = stringResource(R.string.settings_personal_message_url_title),
                    subtitle = if (hasUrl) {
                        stringResource(R.string.settings_personal_message_url_desc_set)
                    } else {
                        stringResource(R.string.settings_personal_message_url_desc_unset)
                    },
                    iconRes = R.drawable.ic_message_envelope,
                    accentColor = if (hasUrl) scheme.secondary else scheme.primary,
                    trailingBadge = if (hasUrl) stringResource(R.string.common_active) else null,
                    showChevron = true,
                    onClick = onOpenPersonalMessageUrlDialog,
                    modifier = if (personalMessageUrlAnchorFocusRequester != null) {
                        Modifier.focusRequester(personalMessageUrlAnchorFocusRequester)
                    } else {
                        Modifier
                    },
                )
            }
            val cacheContext = LocalContext.current
            val cacheScope = rememberCoroutineScope()
            val cacheClearedMsg = stringResource(R.string.settings_clear_cache_restart_done)
            SettingsActionCard(
                title = stringResource(R.string.settings_clear_cache_restart_title),
                subtitle = stringResource(R.string.settings_clear_cache_restart_desc),
                iconRes = R.drawable.ic_shield_clean,
                accentColor = if (scheme.profile.isNothing) scheme.onSurfaceVariant else scheme.tertiary,
                showChevron = false,
                onClick = {
                    cacheScope.launch {
                        withContext(Dispatchers.IO) {
                            runCatching {
                                val loader = coil3.SingletonImageLoader.get(cacheContext)
                                loader.memoryCache?.clear()
                                loader.diskCache?.clear()
                            }
                        }
                        Toast.makeText(cacheContext, cacheClearedMsg, Toast.LENGTH_SHORT).show()
                        (cacheContext as? Activity)?.recreate()
                    }
                },
            )
        }
    }

    // 3. ATUALIZAÇÕES (GitHub)
    if (BuildConfig.ENABLE_GITHUB_UPDATER && updaterSupported) {
        SettingsSectionGroup(title = stringResource(R.string.settings_updates_section_title)) {
            CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                val hasUpdate = updaterNotice?.isUpdateAvailable == true
                val targetVersion = updaterNotice?.targetVersionName ?: updaterNotice?.availableVersionTag
                val updateSubtitle = when {
                    updaterNotice?.isDownloading == true && !targetVersion.isNullOrBlank() ->
                        stringResource(
                            R.string.updater_card_downloading_summary,
                            targetVersion,
                            updaterNotice.downloadProgressPercent.coerceIn(0, 100),
                        )
                    updaterNotice?.isVerifying == true && !targetVersion.isNullOrBlank() ->
                        stringResource(R.string.updater_card_verifying_summary, targetVersion)
                    updaterNotice?.isWaitingInstaller == true && !targetVersion.isNullOrBlank() ->
                        stringResource(R.string.updater_card_waiting_installer_summary, targetVersion)
                    updaterNotice?.isReadyToInstall == true && !targetVersion.isNullOrBlank() ->
                        stringResource(R.string.updater_card_ready_summary, targetVersion)
                    updaterNotice?.isUpdateAvailable == true && !targetVersion.isNullOrBlank() ->
                        stringResource(R.string.updater_updating_to_version, targetVersion)
                    updaterNotice?.isChecking == true ->
                        stringResource(R.string.updater_status_checking)
                    UpdaterVersionSummaryPolicy.isDistinctVersionTransition(
                        fromVersion = updaterNotice?.lastUpdatedFromVersion,
                        toVersion = updaterNotice?.lastUpdatedToVersion,
                    ) ->
                        stringResource(
                            R.string.updater_post_update_confirmed,
                            updaterNotice?.lastUpdatedFromVersion.orEmpty(),
                            updaterNotice?.lastUpdatedToVersion.orEmpty(),
                        )
                    !updaterNotice?.lastUpdatedToVersion.isNullOrBlank() ->
                        stringResource(
                            R.string.updater_status_up_to_date,
                            updaterNotice?.lastUpdatedToVersion.orEmpty(),
                        )
                    else -> stringResource(R.string.settings_updater_desc)
                }
                val trailingBadge = when {
                    updaterNotice?.isDownloading == true ->
                        "${updaterNotice.downloadProgressPercent.coerceIn(0, 100)}%"
                    updaterNotice?.isVerifying == true ->
                        stringResource(R.string.updater_step_verify)
                    hasUpdate -> targetVersion
                    else -> null
                }
                SettingsActionCard(
                    title = stringResource(R.string.settings_updater_title),
                    subtitle = updateSubtitle,
                    iconRes = R.drawable.ic_refresh,
                    accentColor = if (hasUpdate) scheme.secondary else scheme.primary,
                    trailingBadge = trailingBadge,
                    showChevron = true,
                    onClick = onOpenUpdaterDialog,
                    modifier = Modifier.focusRequester(updaterAnchorFocusRequester),
                )
                SettingsToggleCard(
                    title = stringResource(R.string.settings_auto_update_check_title),
                    subtitle = stringResource(R.string.settings_auto_update_check_desc),
                    checked = uiState.autoCheckUpdatesOnStartup,
                    onCheckedChange = onAutoCheckUpdatesOnStartupToggle,
                    iconRes = R.drawable.ic_refresh,
                )
                SettingsToggleCard(
                    title = stringResource(R.string.settings_auto_download_updates_title),
                    subtitle = stringResource(R.string.settings_auto_download_updates_desc),
                    checked = uiState.autoDownloadUpdates,
                    onCheckedChange = onAutoDownloadUpdatesToggle,
                    iconRes = R.drawable.ic_refresh,
                )
            }
        }
    }

    // 4. SOBRE, PRIVACIDADE E CRÉDITOS
    SettingsSectionGroup(title = stringResource(R.string.settings_about_privacy_credits_title)) {
        CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = scheme.headlineFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.about_brand_tagline),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                PureGStatusPill(
                    text = stringResource(
                        R.string.app_version_badge_format,
                        editionLabel,
                        BuildConfig.VERSION_NAME,
                    ),
                    containerColor = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer,
                    modifier = Modifier.widthIn(max = 180.dp),
                )
            }

            if (BuildConfig.ENABLE_GITHUB_UPDATER && CreditsConfig.SHOW_DONATION_QR) {
                SettingsActionCard(
                    title = stringResource(R.string.donation_settings_title),
                    subtitle = stringResource(R.string.donation_settings_desc),
                    iconVector = Icons.Rounded.Favorite,
                    accentColor = if (scheme.profile.isNothing) scheme.onSurfaceVariant else scheme.accent,
                    trailingBadge = "€ / $",
                    showChevron = true,
                    onClick = onOpenDonationDialog,
                    modifier = Modifier
                        .focusRequester(donationAnchorFocusRequester)
                        .settingsRightPanelItemFocus(
                            isFirstItem = false,
                            isLastItem = false,
                            rightPanelFirstItemRequester = dummyFirstRequester,
                            activeCategoryRequester = activeCategoryRequester,
                        ),
                )
            }

            SettingsActionCard(
                title = stringResource(R.string.privacy_policy_title),
                subtitle = stringResource(R.string.about_privacy_policy_card_desc),
                iconVector = Icons.Rounded.Info,
                trailingBadge = stringResource(R.string.about_privacy_policy_open_badge),
                showChevron = true,
                onClick = onOpenPrivacyPolicyDialog,
                modifier = Modifier
                    .focusRequester(aboutAnchorFocusRequester)
                    .settingsRightPanelItemFocus(
                        isFirstItem = false,
                        isLastItem = true,
                        rightPanelFirstItemRequester = dummyFirstRequester,
                        activeCategoryRequester = activeCategoryRequester,
                    ),
            )

            Text(
                text = stringResource(R.string.about_tmdb_disclaimer),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                color = scheme.onSurfaceVariant.copy(alpha = 0.78f),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
    }
}
