package io.pureg.launcher.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import io.pureg.launcher.R
import io.pureg.launcher.feature.watchnext.WatchNextCardFormat
import io.pureg.launcher.feature.watchnext.WatchNextPermissionSource
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.screens.LocalSettingsTopBarFocusRequester
import io.pureg.launcher.ui.screens.SettingsActionCard
import io.pureg.launcher.ui.screens.SettingsChipSelectorRow
import io.pureg.launcher.ui.screens.SettingsInfoCard
import io.pureg.launcher.ui.screens.SettingsSectionGroup
import io.pureg.launcher.ui.screens.SettingsServiceToggleCard
import io.pureg.launcher.ui.screens.SettingsToggleCard
import io.pureg.launcher.ui.screens.settingsRightPanelItemFocus
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGDesignProfile

/**
 * Política pura (testável em JVM) do cartão «Acesso a Continuar a Ver»:
 * só exibe chevron (`>`) quando o toque abre efetivamente um pedido ou ecrã de permissões
 * (nunca nos estados `Ativo` nem `Restrita`, onde não abre navegação).
 */
internal object WatchNextAccessCardPolicy {
    fun shouldShowChevron(
        hasListingPermission: Boolean,
        isStandardOemRestricted: Boolean,
        canRequestRuntimePermission: Boolean,
    ): Boolean = !hasListingPermission && !isStandardOemRestricted && canRequestRuntimePermission

    fun shouldShowHeroSetting(profile: PureGDesignProfile): Boolean =
        profile == PureGDesignProfile.GLASS_CRISTAL
}

/**
 * Painel modular **Continuar a Ver** (`WATCH_NEXT`):
 * Apresentação e Cartões → Acesso READ_TV_LISTINGS & Serviços → Metadados (Token TMDB opcional).
 */
@Composable
internal fun WatchNextSettingsPane(
    uiState: LauncherUiState,
    rightPanelFirstItemRequester: FocusRequester,
    activeCategoryRequester: FocusRequester,
    onFirstItemPlaced: () -> Unit,
    onContinueWatchingHeroToggle: (Boolean) -> Unit,
    onWatchNextCardFormatChange: (WatchNextCardFormat) -> Unit,
    onWatchNextRequestPermission: () -> Unit,
    onWatchNextIncludeAppChannelsToggle: (Boolean) -> Unit,
    onWatchNextServiceToggle: (String, Boolean) -> Unit,
    onOpenTmdbTokenDialog: () -> Unit,
    onTmdbEnrichmentEnabled: (Boolean) -> Unit,
    tmdbAnchorFocusRequester: FocusRequester? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val dummyFirstRequester = remember { FocusRequester() }
    val showHeroSetting = WatchNextAccessCardPolicy.shouldShowHeroSetting(scheme.profile)

    // 1. Apresentação e Cartões (Cinema Hero exclusivo do tema Glass)
    SettingsSectionGroup(
        title = stringResource(R.string.settings_acc_wn_hero_title),
        showTopDivider = false,
    ) {
        if (showHeroSetting) {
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
        } else {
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
                isFirstRow = true,
                isLastRow = false,
                rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                activeCategoryRequester = activeCategoryRequester,
                onFirstItemPlaced = onFirstItemPlaced,
            )
        }
    }

    // 2. Acesso READ_TV_LISTINGS & Serviços de Streaming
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
                showChevron = WatchNextAccessCardPolicy.shouldShowChevron(
                    hasListingPermission = watchNext.hasListingPermission,
                    isStandardOemRestricted = isStandardOemRestricted,
                    canRequestRuntimePermission = watchNext.canRequestRuntimePermission,
                ),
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

    // 3. Metadados (Token de Leitura TMDB opcional & Enriquecimento)
    SettingsSectionGroup(title = stringResource(R.string.settings_acc_wn_metadata_title)) {
        CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
            val hasToken = uiState.tmdbReadAccessToken.isNotBlank()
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
                showChevron = true,
                onClick = onOpenTmdbTokenDialog,
                modifier = if (tmdbAnchorFocusRequester != null) {
                    Modifier.focusRequester(tmdbAnchorFocusRequester)
                } else {
                    Modifier
                },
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
