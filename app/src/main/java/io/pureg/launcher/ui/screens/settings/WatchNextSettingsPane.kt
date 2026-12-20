package io.pureg.launcher.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.R
import io.pureg.launcher.feature.watchnext.SimklPlaybackTarget
import io.pureg.launcher.feature.watchnext.WatchNextCardFormat
import io.pureg.launcher.feature.watchnext.WatchNextPermissionSource
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.SimklManualSyncState
import io.pureg.launcher.ui.screens.LocalSettingsTopBarFocusRequester
import io.pureg.launcher.ui.screens.SettingsActionCard
import io.pureg.launcher.ui.screens.SettingsChipSelectorRow
import io.pureg.launcher.ui.screens.SettingsInfoCard
import io.pureg.launcher.ui.screens.SettingsSectionGroup
import io.pureg.launcher.ui.screens.SettingsServiceToggleCard
import io.pureg.launcher.ui.screens.SettingsToggleCard
import io.pureg.launcher.ui.screens.settingsRightPanelItemFocus
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Painel modular **Continuar a Ver** (`WATCH_NEXT`):
 * Hero & Formato → Simkl → Acesso READ_TV_LISTINGS & Serviços (ícones distintos por linha)
 * → sub-secção colapsável «Avançado» no fundo para Token TMDB e enriquecimento.
 */
@Composable
internal fun WatchNextSettingsPane(
    uiState: LauncherUiState,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    onFirstItemPlaced: () -> Unit,
    onContinueWatchingHeroToggle: (Boolean) -> Unit,
    onWatchNextBackdropEdgeToEdgeToggle: (Boolean) -> Unit,
    onWatchNextCardFormatChange: (WatchNextCardFormat) -> Unit,
    onSimklDisconnect: () -> Unit,
    onOpenSimklPinDialog: () -> Unit,
    onSimklSyncNow: () -> Unit,
    onSimklPlaybackTargetChange: (SimklPlaybackTarget) -> Unit,
    onActionUnavailable: () -> Unit,
    onWatchNextRequestPermission: () -> Unit,
    onWatchNextIncludeAppChannelsToggle: (Boolean) -> Unit,
    onWatchNextServiceToggle: (String, Boolean) -> Unit,
    onOpenTmdbTokenDialog: () -> Unit,
    onTmdbEnrichmentEnabled: (Boolean) -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val dummyFirstRequester = remember { FocusRequester() }
    var showTmdbAdvanced by remember { mutableStateOf(false) }

    // 1. Hero & Formato Visual
    SettingsSectionGroup(
        title = stringResource(R.string.settings_acc_wn_hero_title),
        showTopDivider = false,
    ) {
        SettingsToggleCard(
            title = stringResource(R.string.settings_watch_next_hero_title),
            subtitle = stringResource(R.string.settings_watch_next_hero_desc),
            checked = uiState.continueWatchingHeroEnabled,
            onCheckedChange = onContinueWatchingHeroToggle,
            iconRes = R.drawable.ic_auto_awesome,
            modifier = Modifier.settingsRightPanelItemFocus(
                isFirstItem = true,
                isLastItem = false,
                rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                activeCategoryRequester = activeCategoryRequester,
                onFirstItemPlaced = onFirstItemPlaced,
            ),
        )
        CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
            SettingsToggleCard(
                title = stringResource(R.string.settings_watch_next_backdrop_edge_to_edge_title),
                subtitle = stringResource(R.string.settings_watch_next_backdrop_edge_to_edge_desc),
                checked = uiState.watchNextBackdropEdgeToEdge,
                onCheckedChange = onWatchNextBackdropEdgeToEdgeToggle,
                iconRes = R.drawable.ic_wallpaper,
            )
            SettingsChipSelectorRow(
                title = stringResource(R.string.settings_watch_next_card_format_title),
                options = WatchNextCardFormat.entries,
                selectedOption = uiState.watchNextCardFormat,
                keySelector = { it.storedValue },
                labelProvider = { format ->
                    when (format) {
                        WatchNextCardFormat.LANDSCAPE ->
                            stringResource(R.string.settings_watch_next_card_format_landscape)
                        WatchNextCardFormat.POSTER ->
                            stringResource(R.string.settings_watch_next_card_format_poster)
                    }
                },
                onSelect = onWatchNextCardFormatChange,
                isFirstRow = false,
                isLastRow = false,
                rightPanelFirstItemRequester = dummyFirstRequester,
                activeCategoryRequester = activeCategoryRequester,
            )
        }
    }

    // 2. Simkl
    SettingsSectionGroup(title = stringResource(R.string.settings_acc_wn_simkl_title)) {
        CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
            val hasClientId = BuildConfig.SIMKL_CLIENT_ID.isNotBlank()
            val isConnected = uiState.isSimklConnected
            val isSimklSyncing = uiState.simklManualSyncState is SimklManualSyncState.Syncing
            SettingsActionCard(
                title = if (isConnected) {
                    stringResource(R.string.settings_simkl_disconnect_title)
                } else {
                    stringResource(R.string.settings_simkl_connect_title)
                },
                subtitle = when {
                    !hasClientId -> stringResource(R.string.settings_simkl_missing_client_id)
                    isConnected -> stringResource(R.string.settings_simkl_connected_desc)
                    else -> stringResource(R.string.settings_simkl_connect_desc)
                },
                iconRes = R.drawable.ic_play_circle,
                accentColor = if (isConnected) scheme.secondary else scheme.primary,
                trailingBadge = if (isConnected) stringResource(R.string.common_active) else null,
                onClick = {
                    when {
                        !hasClientId -> onActionUnavailable()
                        isConnected -> onSimklDisconnect()
                        else -> onOpenSimklPinDialog()
                    }
                },
            )
            if (isConnected) {
                SettingsActionCard(
                    title = if (isSimklSyncing) {
                        stringResource(R.string.settings_simkl_syncing)
                    } else {
                        stringResource(R.string.settings_simkl_sync_now)
                    },
                    subtitle = stringResource(R.string.settings_simkl_sync_desc),
                    iconRes = R.drawable.ic_refresh,
                    accentColor = if (isSimklSyncing) scheme.secondary else scheme.primary,
                    trailingBadge = if (isSimklSyncing) {
                        stringResource(R.string.settings_simkl_syncing)
                    } else {
                        null
                    },
                    onClick = {
                        if (!isSimklSyncing) {
                            onSimklSyncNow()
                        }
                    },
                )
                SettingsChipSelectorRow(
                    title = stringResource(R.string.settings_simkl_playback_target_title),
                    options = SimklPlaybackTarget.entries,
                    selectedOption = uiState.simklPlaybackTarget,
                    keySelector = { it.name },
                    labelProvider = { target ->
                        when (target) {
                            SimklPlaybackTarget.AUTO ->
                                stringResource(R.string.settings_simkl_target_auto)
                            SimklPlaybackTarget.STREMIO -> "Stremio"
                            SimklPlaybackTarget.JELLYFIN -> "Jellyfin"
                            SimklPlaybackTarget.KODI -> "Kodi"
                            SimklPlaybackTarget.ANDROID_TV_SEARCH ->
                                stringResource(R.string.settings_simkl_target_search)
                        }
                    },
                    onSelect = onSimklPlaybackTargetChange,
                    isFirstRow = false,
                    isLastRow = false,
                    rightPanelFirstItemRequester = dummyFirstRequester,
                    activeCategoryRequester = activeCategoryRequester,
                )
            }
        }
    }

    // 3. Acesso READ_TV_LISTINGS & Serviços de Streaming
    val watchNext = uiState.watchNextData
    SettingsSectionGroup(title = stringResource(R.string.settings_watch_next_services_title)) {
        CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
            val isStandardOemRestricted = !watchNext.hasListingPermission &&
                watchNext.isOemPermissionRestricted &&
                !uiState.debloatCapability.isCompanionReady
            val watchNextSubtitle = when {
                watchNext.permissionSource == WatchNextPermissionSource.ADB ->
                    stringResource(R.string.settings_watch_next_access_desc_adb)
                watchNext.hasListingPermission ->
                    stringResource(R.string.settings_watch_next_access_desc_system)
                isStandardOemRestricted ->
                    stringResource(R.string.settings_watch_next_access_desc_oem_restricted)
                else ->
                    stringResource(R.string.settings_watch_next_access_desc_disabled)
            }
            SettingsActionCard(
                title = stringResource(R.string.settings_watch_next_access_title),
                subtitle = watchNextSubtitle,
                iconRes = R.drawable.ic_verified_user,
                accentColor = if (watchNext.hasListingPermission) scheme.secondary else scheme.primary,
                trailingBadge = when {
                    watchNext.hasListingPermission ->
                        stringResource(R.string.common_active)
                    isStandardOemRestricted ->
                        stringResource(R.string.settings_watch_next_status_restricted)
                    else ->
                        stringResource(R.string.settings_watch_next_status_pending)
                },
                onClick = onWatchNextRequestPermission,
            )
            SettingsToggleCard(
                title = stringResource(R.string.settings_watch_next_channels_title),
                subtitle = stringResource(R.string.settings_watch_next_channels_desc),
                checked = uiState.watchNextIncludeAppChannels,
                onCheckedChange = onWatchNextIncludeAppChannelsToggle,
                iconRes = R.drawable.ic_tv,
            )
            if (uiState.watchNextServices.isEmpty()) {
                SettingsInfoCard(
                    title = stringResource(R.string.settings_watch_next_services_title),
                    description = stringResource(R.string.watch_next_services_empty),
                    iconRes = R.drawable.ic_tv,
                )
            } else {
                uiState.watchNextServices.forEach { service ->
                    SettingsServiceToggleCard(
                        service = service,
                        onCheckedChange = { enabled ->
                            onWatchNextServiceToggle(service.packageName, enabled)
                        },
                    )
                }
            }
        }
    }

    // 4. Sub-secção Avançado (Token TMDB & Enriquecimento)
    SettingsSectionGroup(title = stringResource(R.string.settings_section_advanced_title)) {
        CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
            val hasToken = uiState.tmdbReadAccessToken.isNotBlank()
            SettingsActionCard(
                title = stringResource(R.string.settings_section_advanced_title),
                subtitle = stringResource(R.string.settings_tmdb_token_title),
                iconRes = R.drawable.ic_tune,
                accentColor = if (uiState.tmdbAuthRejected) scheme.error else scheme.primary,
                trailingBadge = if (hasToken) stringResource(R.string.common_active) else null,
                onClick = { showTmdbAdvanced = !showTmdbAdvanced },
                modifier = Modifier.settingsRightPanelItemFocus(
                    isFirstItem = false,
                    isLastItem = !showTmdbAdvanced,
                    rightPanelFirstItemRequester = dummyFirstRequester,
                    activeCategoryRequester = activeCategoryRequester,
                ),
            )
            if (showTmdbAdvanced) {
                SettingsActionCard(
                    title = stringResource(R.string.settings_tmdb_token_title),
                    subtitle = when {
                        uiState.tmdbAuthRejected ->
                            stringResource(R.string.settings_tmdb_token_rejected_desc)
                        hasToken -> stringResource(R.string.settings_tmdb_token_desc_configured)
                        else -> stringResource(R.string.settings_tmdb_token_desc_unset)
                    },
                    iconRes = R.drawable.ic_tune,
                    accentColor = if (uiState.tmdbAuthRejected) scheme.error else if (hasToken) scheme.secondary else scheme.primary,
                    trailingBadge = when {
                        uiState.tmdbAuthRejected -> stringResource(R.string.settings_tmdb_token_rejected_badge)
                        hasToken -> stringResource(R.string.common_active)
                        else -> null
                    },
                    onClick = onOpenTmdbTokenDialog,
                )
                SettingsToggleCard(
                    title = stringResource(R.string.settings_tmdb_enrichment_title),
                    subtitle = stringResource(R.string.settings_tmdb_enrichment_desc),
                    checked = uiState.tmdbEnrichmentEnabled,
                    onCheckedChange = onTmdbEnrichmentEnabled,
                    iconRes = R.drawable.ic_layers,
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
