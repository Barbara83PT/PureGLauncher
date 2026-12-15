package io.pureg.launcher.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.MemoryProfileMode
import io.pureg.launcher.feature.dns.PrivateDnsMode
import io.pureg.launcher.feature.updater.UpdaterUiNotice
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
 * Painel modular **Avançado & Sobre** (`ADVANCED_ABOUT`):
 * RAM/Desempenho, DNS Privado, ferramentas exclusivas `github` (Debloat, Atualizações, Laboratório Dev),
 * e Sobre / Política de Privacidade / Créditos integrados diretamente (sem modal gigante de 640 dp).
 */
@Composable
internal fun AdvancedAboutSettingsPane(
    uiState: LauncherUiState,
    editionLabel: String,
    dnsSubtitle: String,
    updaterNotice: UpdaterUiNotice?,
    updaterSupported: Boolean,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    aboutAnchorFocusRequester: FocusRequester,
    onFirstItemPlaced: () -> Unit,
    onMemoryProfileModeChange: (MemoryProfileMode) -> Unit,
    onOpenPrivateDnsDialog: () -> Unit,
    onOpenDebloatSheet: () -> Unit,
    onOpenUpdaterDialog: () -> Unit,
    onAutoCheckUpdatesOnStartupToggle: (Boolean) -> Unit,
    onOpenDevLabSheet: () -> Unit,
    onOpenPrivacyPolicyDialog: () -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val dummyFirstRequester = remember { FocusRequester() }
    val profile = uiState.memoryProfile

    // 1. RAM & Desempenho (título limpo sem métricas cruas de MB)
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

    // 2. Rede & Privacidade
    val dnsState = uiState.privateDnsState
    SettingsSectionGroup(title = stringResource(R.string.settings_acc_network_title)) {
        CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
            SettingsActionCard(
                title = stringResource(R.string.settings_private_dns_title),
                subtitle = dnsSubtitle,
                iconRes = R.drawable.ic_dns,
                accentColor = if (dnsState.isSystemHostnameActive || (dnsState.isLocalVpnSupported && dnsState.isLocalVpnActive)) {
                    scheme.secondary
                } else {
                    scheme.primary
                },
                trailingBadge = when (dnsState.configuredMode) {
                    PrivateDnsMode.OFF -> null
                    else -> if (dnsState.isSystemHostnameActive || dnsState.isLocalVpnActive) {
                        stringResource(R.string.common_active)
                    } else {
                        null
                    }
                },
                onClick = onOpenPrivateDnsDialog,
            )
        }
    }

    // 3. Ferramentas `github` (ocultas completamente em playStore)
    if (BuildConfig.ENABLE_COMPANION_BRIDGE || BuildConfig.ENABLE_GITHUB_UPDATER || BuildConfig.ENABLE_DEV_LAB) {
        SettingsSectionGroup(title = stringResource(R.string.settings_section_advanced_title)) {
            CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                if (BuildConfig.ENABLE_COMPANION_BRIDGE) {
                    SettingsActionCard(
                        title = stringResource(R.string.settings_acc_debloat_title),
                        subtitle = stringResource(R.string.settings_summary_bridge_ready),
                        iconRes = R.drawable.ic_verified_user,
                        onClick = onOpenDebloatSheet,
                    )
                }
                if (BuildConfig.ENABLE_GITHUB_UPDATER && updaterSupported) {
                    val hasUpdate = updaterNotice?.isUpdateAvailable == true
                    val updateSubtitle = updaterNotice?.availableVersionTag?.let { tag ->
                        stringResource(R.string.updater_status_available, tag, "")
                    } ?: stringResource(R.string.settings_updater_desc)
                    SettingsActionCard(
                        title = stringResource(R.string.settings_updater_title),
                        subtitle = updateSubtitle,
                        iconRes = R.drawable.ic_refresh,
                        accentColor = if (hasUpdate) scheme.secondary else scheme.primary,
                        trailingBadge = updaterNotice?.availableVersionTag?.takeIf { hasUpdate },
                        onClick = onOpenUpdaterDialog,
                    )
                    SettingsToggleCard(
                        title = stringResource(R.string.settings_auto_update_check_title),
                        subtitle = stringResource(R.string.settings_auto_update_check_desc),
                        checked = uiState.autoCheckUpdatesOnStartup,
                        onCheckedChange = onAutoCheckUpdatesOnStartupToggle,
                        iconRes = R.drawable.ic_refresh,
                    )
                }
                if (BuildConfig.ENABLE_DEV_LAB) {
                    SettingsActionCard(
                        title = stringResource(R.string.settings_nav_dev_lab),
                        subtitle = stringResource(R.string.settings_dev_lab_banner_desc),
                        iconRes = R.drawable.ic_science,
                        onClick = onOpenDevLabSheet,
                    )
                }
            }
        }
    }

    // 4. Sobre, Privacidade & Créditos integrados diretamente (sem modal de 640 dp)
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
                )
            }

            SettingsActionCard(
                title = stringResource(R.string.privacy_policy_title),
                subtitle = stringResource(R.string.about_privacy_policy_card_desc),
                iconVector = Icons.Rounded.Info,
                trailingBadge = stringResource(R.string.about_privacy_policy_open_badge),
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
                text = stringResource(R.string.about_tmdb_disclaimer) +
                    if (BuildConfig.ENABLE_GITHUB_UPDATER && !CreditsConfig.IS_PLACEHOLDER_QR) {
                        " · ${CreditsConfig.DONATION_URL}"
                    } else {
                        ""
                    },
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                color = scheme.onSurfaceVariant.copy(alpha = 0.78f),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
    }
}
