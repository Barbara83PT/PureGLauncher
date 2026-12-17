package io.pureg.launcher.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.SelectableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.core.performance.MemoryProfileMode
import io.pureg.launcher.core.system.SystemIntentHelper
import io.pureg.launcher.core.wallpaper.StaticWallpaperStyle
import io.pureg.launcher.feature.apps.AppIconShape
import io.pureg.launcher.feature.apps.AppIconSize
import io.pureg.launcher.feature.debloat.DebloatFeatureProvider
import io.pureg.launcher.feature.dns.PrivateDnsMode
import io.pureg.launcher.feature.personalmessage.PersonalMessageSyncStatus
import io.pureg.launcher.feature.updater.UpdaterGateway
import io.pureg.launcher.feature.wallpaper.data.OpenMeteoClient
import io.pureg.launcher.feature.wallpaper.domain.ChristmasWallpaperMode
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.WallpaperPreviewOverride
import io.pureg.launcher.feature.watchnext.SimklPlaybackTarget
import io.pureg.launcher.feature.watchnext.WatchNextCardFormat
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.SimklManualSyncState
import io.pureg.launcher.ui.about.PrivacyPolicyDialog
import io.pureg.launcher.ui.components.LanguageSelectorDialog
import io.pureg.launcher.ui.components.PersonalMessageUrlDialog
import io.pureg.launcher.ui.components.PrivateDnsDialog
import io.pureg.launcher.ui.components.PureGScreensaverOverlay
import io.pureg.launcher.ui.components.RemoteRemapDialog
import io.pureg.launcher.ui.components.SimklPinDialog
import io.pureg.launcher.ui.components.TmdbTokenDialog
import io.pureg.launcher.ui.components.WeatherCityDialog
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.components.autoSelectOnFocus
import io.pureg.launcher.ui.components.rememberFocusSelectionDebouncer
import io.pureg.launcher.ui.glass.PureGSideSheet
import io.pureg.launcher.ui.navigation.SettingsSection
import io.pureg.launcher.ui.screens.settings.AdvancedAboutSettingsPane
import io.pureg.launcher.ui.screens.settings.AppearanceSettingsPane
import io.pureg.launcher.ui.screens.settings.GeneralSystemSettingsPane
import io.pureg.launcher.ui.screens.settings.HomeLivePreviewPane
import io.pureg.launcher.ui.screens.settings.WallpaperLockSettingsPane
import io.pureg.launcher.ui.screens.settings.WatchNextSettingsPane
import io.pureg.launcher.ui.theme.GlassDayNightMode
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.NothingDotDensity
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.PureGPillShape
import io.pureg.launcher.ui.theme.TvFocusDefaults
import io.pureg.launcher.ui.theme.nothingDotMatrixBackground
import io.pureg.launcher.ui.themes.glass.GlassOverlayCardShell
import io.pureg.launcher.ui.themes.glass.GlassSettingsScreen
import io.pureg.launcher.ui.themes.material.MaterialSettingsSplitView
import io.pureg.launcher.ui.themes.nothing.NothingOverlayCardShell
import io.pureg.launcher.ui.themes.nothing.NothingSettingsScreen

private data class SettingsCategoryMeta(
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int,
)

private fun SettingsSection.meta(): SettingsCategoryMeta = when (this) {
    SettingsSection.APPEARANCE -> SettingsCategoryMeta(
        labelRes = R.string.settings_nav_appearance_home,
        iconRes = R.drawable.ic_palette,
    )
    SettingsSection.BACKGROUND_LOCK -> SettingsCategoryMeta(
        labelRes = R.string.settings_nav_background_lock,
        iconRes = R.drawable.ic_wallpaper,
    )
    SettingsSection.WATCH_NEXT -> SettingsCategoryMeta(
        labelRes = R.string.settings_nav_watch_next,
        iconRes = R.drawable.ic_play_circle,
    )
    SettingsSection.GENERAL_SYSTEM -> SettingsCategoryMeta(
        labelRes = R.string.settings_nav_general_system,
        iconRes = R.drawable.ic_tune,
    )
    SettingsSection.ADVANCED_ABOUT -> SettingsCategoryMeta(
        labelRes = R.string.settings_nav_advanced_about,
        iconRes = R.drawable.ic_verified_user,
    )
}

private const val SETTINGS_CATEGORY_FOCUS_DEBOUNCE_MS = 140L

/** Chaves dos itens focáveis da secção "Continuar a Ver" das Definições (ordem PureG Pro). */
internal object WatchNextFocusKeys {
    const val HERO = "wn_hero_toggle"
    const val SIMKL_ACCOUNT = "wn_simkl_account"
    const val SIMKL_PLAYBACK_TARGET = "wn_simkl_playback_target"
    const val ACCESS = "wn_access"
    const val CHANNELS = "wn_channels"
    const val ADVANCED_TMDB = "wn_advanced_tmdb"

    fun service(index: Int): String = "wn_service_$index"
}

/** Bandeiras de foco D-Pad de um item do painel direito. */
internal data class WatchNextFocusItem(
    val key: String,
    val isFirstItem: Boolean,
    val isLastItem: Boolean,
)

/**
 * Política de estrutura do painel direito de Definições (testável na JVM).
 *
 * O painel **tem** de ser um contentor rolável não-preguiçoso (`Column + verticalScroll`),
 * para que todos os alvos acima permaneçam compostos ao navegar com D-Pad.
 */
internal object SettingsDetailPanePolicy {
    const val USES_EAGER_SCROLL_CONTAINER = true
    const val ONLY_FIRST_ITEM_CLIMBS_TO_TOP_BAR = true

    fun canClimbToTopBar(item: WatchNextFocusItem): Boolean = item.isFirstItem
}

/**
 * Estrutura pura (testável) dos itens focáveis de **Continuar a Ver** na ordem final:
 * `Hero → Simkl → Acesso READ_TV_LISTINGS → Canais → Serviços → Avançado (TMDB)`.
 */
internal fun buildWatchNextFocusItems(serviceCount: Int): List<WatchNextFocusItem> = buildList {
    add(WatchNextFocusItem(key = WatchNextFocusKeys.HERO, isFirstItem = true, isLastItem = false))
    add(WatchNextFocusItem(key = WatchNextFocusKeys.SIMKL_ACCOUNT, isFirstItem = false, isLastItem = false))
    add(
        WatchNextFocusItem(
            key = WatchNextFocusKeys.SIMKL_PLAYBACK_TARGET,
            isFirstItem = false,
            isLastItem = false,
        ),
    )
    add(WatchNextFocusItem(key = WatchNextFocusKeys.ACCESS, isFirstItem = false, isLastItem = false))
    add(WatchNextFocusItem(key = WatchNextFocusKeys.CHANNELS, isFirstItem = false, isLastItem = false))
    repeat(serviceCount) { index ->
        add(WatchNextFocusItem(key = WatchNextFocusKeys.service(index), isFirstItem = false, isLastItem = false))
    }
    add(WatchNextFocusItem(key = WatchNextFocusKeys.ADVANCED_TMDB, isFirstItem = false, isLastItem = true))
}

@Composable
fun SettingsScreen(
    uiState: LauncherUiState,
    debloatFeatureProvider: DebloatFeatureProvider,
    onUltraLightToggle: (Boolean) -> Unit,
    onMemoryProfileModeChange: (MemoryProfileMode) -> Unit = { mode ->
        onUltraLightToggle(mode == MemoryProfileMode.ULTRA_LIGHT)
    },
    onLiquidGlassToggle: (Boolean) -> Unit,
    onLiquidClockToggle: (Boolean) -> Unit,
    onMenuThemeModeChange: (MenuThemeMode) -> Unit,
    onNothingDotDensityChange: (NothingDotDensity) -> Unit = {},
    onNothingDotMatrixClockEnabled: (Boolean) -> Unit = {},
    onGlassDayNightModeChange: (GlassDayNightMode) -> Unit = {},
    onAppIconShapeChange: (AppIconShape) -> Unit,
    onAppIconSizeChange: (AppIconSize) -> Unit,
    onDominantIconAccentEnabled: (Boolean) -> Unit = {},
    onShowWidgetsTab: (Boolean) -> Unit = {},
    onMediaIslandEnabled: (Boolean) -> Unit = {},
    onTopBarVpnBadgeEnabled: (Boolean) -> Unit = {},
    onOpenProfiles: () -> Unit = {},
    onExpressiveFocusScaleEnabled: (Boolean) -> Unit = {},
    onStaticWallpaperStyle: (StaticWallpaperStyle) -> Unit = {},
    onWatchNextRequestPermission: () -> Unit,
    onWatchNextIncludeAppChannelsToggle: (Boolean) -> Unit,
    onShowWatchNextDiagnosticsToggle: (Boolean) -> Unit,
    onWatchNextServiceToggle: (String, Boolean) -> Unit,
    onContinueWatchingHeroToggle: (Boolean) -> Unit,
    onWatchNextBackdropEdgeToEdgeToggle: (Boolean) -> Unit = {},
    onWatchNextCardFormatChange: (WatchNextCardFormat) -> Unit = {},
    onTmdbReadAccessTokenSave: (String) -> Unit,
    onTmdbEnrichmentEnabled: (Boolean) -> Unit = {},
    onSimklAuthorized: (String) -> Unit,
    onSimklDisconnect: () -> Unit,
    onSimklPlaybackTargetChange: (SimklPlaybackTarget) -> Unit,
    onSimklSyncNow: () -> Unit = {},
    onClearSimklManualSyncState: () -> Unit = {},
    onAutoCheckUpdatesOnStartupToggle: (Boolean) -> Unit = {},
    updaterGateway: UpdaterGateway? = null,
    onConsumeSettingsNavigationTarget: () -> Unit,
    onLanguageChange: (String) -> Unit,
    onWeatherCityChange: (String) -> Unit,
    onDynamicWallpaperEnabledToggle: (Boolean) -> Unit,
    onDynamicWallpaperSkyOnlyHomeToggle: (Boolean) -> Unit,
    onDynamicWallpaperChristmasModeChange: (ChristmasWallpaperMode) -> Unit = {},
    onDynamicWallpaperRefreshNow: () -> Unit,
    onDynamicWallpaperSearchCities: (String) -> Unit,
    onDynamicWallpaperSelectCity: (OpenMeteoClient.GeocodingCity) -> Unit,
    onDynamicWallpaperClearCitySearch: () -> Unit,
    onDynamicWallpaperAutoDetectLocation: () -> Unit,
    onDynamicWallpaperPreviewChange: (WallpaperPreviewOverride) -> Unit,
    onDynamicWallpaperResetPreview: () -> Unit,
    onDynamicWallpaperEnterFullScreen: () -> Unit,
    onPersonalMessageEnabledToggle: (Boolean) -> Unit,
    onPersonalMessageUrlSave: (String) -> Unit,
    onPersonalMessageTestSync: () -> Unit,
    onApplyPrivateDns: (PrivateDnsMode, String) -> Unit,
    onToggleLocalDnsVpn: (String) -> Unit,
    onDreamClockToggle: (Boolean) -> Unit,
    onDreamWeekdayToggle: (Boolean) -> Unit,
    onDreamWeatherToggle: (Boolean) -> Unit,
    onDreamNowPlayingToggle: (Boolean) -> Unit,
    onSetAsSystemDream: () -> Unit,
    onHomeButtonInterceptToggle: (Boolean) -> Unit,
    onAccessibilityDisclosureDeclined: () -> Unit = {},
    onAccessibilityDisclosureAccepted: () -> Unit = {},
    onRestoreStockLauncher: () -> Unit,
    onRefreshSystemModules: () -> Unit,
    onActionUnavailable: () -> Unit,
    onOpenOnboardingNow: () -> Unit = {},
    onResetOnboardingFlag: () -> Unit = {},
    modifier: Modifier = Modifier,
    menuEntryFocusRequester: FocusRequester? = null,
    topBarSettingsFocusRequester: FocusRequester? = null,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val layoutDirection = LocalLayoutDirection.current
    val scheme = LocalPureGVisualScheme.current

    var showWeatherDialog by remember { mutableStateOf(false) }
    var showPersonalMessageUrlDialog by remember { mutableStateOf(false) }
    var awaitingManualSyncToast by remember { mutableStateOf(false) }
    var sawManualSyncRunning by remember { mutableStateOf(false) }
    var showPrivateDnsDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showScreensaverPreviewOverlay by remember { mutableStateOf(false) }
    var showHomeButtonDialog by remember { mutableStateOf(false) }
    var showRemoteRemapDialog by remember { mutableStateOf(false) }
    var showCompanionOverlay by remember { mutableStateOf(false) }
    var showDebloatSheet by remember { mutableStateOf(false) }
    var showDevLabSheet by remember { mutableStateOf(false) }
    var showRestoreStockDialog by remember { mutableStateOf(false) }
    var showUpdaterDialog by remember { mutableStateOf(false) }
    var showTmdbTokenDialog by remember { mutableStateOf(false) }
    var showSimklPinDialog by remember { mutableStateOf(false) }
    var showPrivacyPolicyDialog by remember { mutableStateOf(false) }

    val updaterNotice = updaterGateway?.uiNotice?.collectAsStateWithLifecycle()?.value
    LaunchedEffect(updaterGateway, uiState.autoCheckUpdatesOnStartup) {
        if (updaterGateway != null && updaterGateway.isSupported) {
            updaterGateway.onSettingsPanelOpened(uiState.autoCheckUpdatesOnStartup)
        }
    }

    LaunchedEffect(uiState.simklManualSyncState) {
        val syncState = uiState.simklManualSyncState
        val toastMessage = when (syncState) {
            SimklManualSyncState.Idle,
            SimklManualSyncState.Syncing -> null
            is SimklManualSyncState.Success ->
                resources.getString(R.string.settings_simkl_sync_success, syncState.itemCount)
            SimklManualSyncState.NotConnected ->
                resources.getString(R.string.settings_simkl_sync_no_account)
            SimklManualSyncState.MissingClientId ->
                resources.getString(R.string.settings_simkl_missing_client_id)
            is SimklManualSyncState.Error -> {
                val detail = syncState.httpCode?.let { "HTTP $it" }
                    ?: syncState.detail
                    ?: "Network"
                resources.getString(R.string.settings_simkl_sync_error, detail)
            }
        }
        if (toastMessage != null) {
            Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
            onClearSimklManualSyncState()
        }
    }

    val personalMessageState = uiState.personalMessageState
    LaunchedEffect(awaitingManualSyncToast, personalMessageState.syncStatus) {
        if (!awaitingManualSyncToast) {
            sawManualSyncRunning = false
            return@LaunchedEffect
        }
        val status = personalMessageState.syncStatus
        if (status is PersonalMessageSyncStatus.Syncing) {
            sawManualSyncRunning = true
            return@LaunchedEffect
        }
        if (!sawManualSyncRunning && status !is PersonalMessageSyncStatus.InvalidUrl) {
            return@LaunchedEffect
        }

        val toastText = when (status) {
            is PersonalMessageSyncStatus.Success -> resources.getString(
                R.string.settings_personal_message_sync_success,
                status.promptsCount,
                status.messagesCount,
            )
            PersonalMessageSyncStatus.EmptyContent ->
                resources.getString(R.string.settings_personal_message_sync_empty)
            PersonalMessageSyncStatus.InvalidUrl ->
                resources.getString(R.string.settings_personal_message_sync_invalid_url)
            is PersonalMessageSyncStatus.NetworkFailure -> if (status.httpStatusCode != null) {
                resources.getString(
                    R.string.settings_personal_message_sync_http_error,
                    status.httpStatusCode,
                )
            } else {
                resources.getString(R.string.settings_personal_message_sync_network_error)
            }
            PersonalMessageSyncStatus.Idle,
            PersonalMessageSyncStatus.Syncing -> null
        }
        if (toastText != null) {
            Toast.makeText(context, toastText, Toast.LENGTH_SHORT).show()
        }
        awaitingManualSyncToast = false
        sawManualSyncRunning = false
    }

    val visibleCategories = remember { SettingsSection.visibleOrder() }
    var selectedCategory by rememberSaveable(
        stateSaver = androidx.compose.runtime.saveable.listSaver<SettingsSection, String>(
            save = { listOf(it.name) },
            restore = { saved ->
                saved.firstOrNull()?.let { name ->
                    runCatching { SettingsSection.valueOf(name) }.getOrNull()
                } ?: SettingsSection.APPEARANCE
            },
        ),
    ) {
        mutableStateOf(uiState.settingsNavigationTarget?.section ?: SettingsSection.APPEARANCE)
    }
    if (selectedCategory !in visibleCategories) {
        selectedCategory = visibleCategories.first()
    }

    var pendingMoveRightToPanel by remember {
        mutableStateOf(uiState.settingsNavigationTarget?.focusDetailPanel == true)
    }
    var pendingFocusAboutAnchor by remember {
        mutableStateOf(uiState.settingsNavigationTarget?.openAboutModal == true)
    }
    var firstDetailItemPlaced by remember(selectedCategory) { mutableStateOf(false) }
    var isRightPanelFocused by remember { mutableStateOf(false) }

    val categoryFocusRequesters = remember(menuEntryFocusRequester) {
        SettingsSection.entries.associateWith { category ->
            if (category == SettingsSection.APPEARANCE && menuEntryFocusRequester != null) {
                menuEntryFocusRequester
            } else {
                FocusRequester()
            }
        }
    }
    val activeCategoryRequester = categoryFocusRequesters.getValue(selectedCategory)
    val rightPanelFirstItemRequester = remember(selectedCategory) { FocusRequester() }
    val aboutAnchorFocusRequester = remember { FocusRequester() }
    val detailScrollState = rememberScrollState()
    val categoryDebouncer = rememberFocusSelectionDebouncer(
        debounceMillis = SETTINGS_CATEGORY_FOCUS_DEBOUNCE_MS,
    )

    val hasModalOpen = showWeatherDialog ||
        showPersonalMessageUrlDialog ||
        showPrivateDnsDialog ||
        showLanguageDialog ||
        showScreensaverPreviewOverlay ||
        showRemoteRemapDialog ||
        showHomeButtonDialog ||
        showCompanionOverlay ||
        showDebloatSheet ||
        showDevLabSheet ||
        showRestoreStockDialog ||
        showUpdaterDialog ||
        showTmdbTokenDialog ||
        showSimklPinDialog ||
        showPrivacyPolicyDialog ||
        uiState.dynamicWallpaperUiState.isFullScreenPreview

    // 2 estágios de BACK: sair dos controlos volta à barra lateral de categorias; na barra lateral, BACK fecha as Definições.
    BackHandler(enabled = isRightPanelFocused && !hasModalOpen) {
        runCatching { activeCategoryRequester.requestFocus() }
    }

    LaunchedEffect(Unit) {
        if (uiState.settingsNavigationTarget == null) {
            runCatching { categoryFocusRequesters.getValue(selectedCategory).requestFocus() }
        }
    }

    LaunchedEffect(uiState.settingsNavigationTarget?.nonce) {
        val target = uiState.settingsNavigationTarget ?: return@LaunchedEffect
        val resolvedSection = if (target.openAboutModal) {
            SettingsSection.ADVANCED_ABOUT
        } else {
            target.section
        }
        if (resolvedSection in visibleCategories) {
            selectedCategory = resolvedSection
            pendingMoveRightToPanel = target.focusDetailPanel || target.openAboutModal
            pendingFocusAboutAnchor = target.openAboutModal
            runCatching { categoryFocusRequesters.getValue(resolvedSection).requestFocus() }
        }
        onConsumeSettingsNavigationTarget()
    }

    LaunchedEffect(selectedCategory) {
        detailScrollState.scrollTo(0)
    }

    LaunchedEffect(selectedCategory, pendingMoveRightToPanel, pendingFocusAboutAnchor, firstDetailItemPlaced) {
        if (pendingFocusAboutAnchor && selectedCategory == SettingsSection.ADVANCED_ABOUT) {
            detailScrollState.animateScrollTo(detailScrollState.maxValue)
            if (runCatching { aboutAnchorFocusRequester.requestFocus() }.isSuccess) {
                pendingFocusAboutAnchor = false
                pendingMoveRightToPanel = false
            }
        } else if (pendingMoveRightToPanel && firstDetailItemPlaced) {
            if (runCatching { rightPanelFirstItemRequester.requestFocus() }.isSuccess) {
                pendingMoveRightToPanel = false
            }
        }
    }

    val editionLabel = when {
        !BuildConfig.ENABLE_GITHUB_UPDATER -> stringResource(R.string.edition_standard)
        uiState.debloatCapability.isCompanionTrusted -> stringResource(R.string.edition_debloat)
        else -> stringResource(R.string.edition_github)
    }

    val dnsState = uiState.privateDnsState
    val dnsSubtitle = when {
        dnsState.isLocalVpnSupported && dnsState.isLocalVpnActive -> stringResource(
            R.string.dns_status_vpn_active,
            dnsState.activeLocalVpnHostname
                ?: dnsState.effectiveHostname
                ?: io.pureg.launcher.feature.dns.DEFAULT_PRIVATE_DNS_HOST,
        )
        dnsState.isSystemHostnameActive -> stringResource(
            R.string.dns_status_system_active,
            dnsState.systemSpecifier.orEmpty(),
        )
        dnsState.configuredMode == PrivateDnsMode.OFF ->
            stringResource(R.string.dns_status_disabled)
        else -> stringResource(
            R.string.dns_status_permission_needed,
            dnsState.effectiveHostname ?: io.pureg.launcher.feature.dns.DEFAULT_PRIVATE_DNS_HOST,
        )
    }

    val modeLabel = stringResource(
        if (uiState.dayPeriod == DayPeriod.DAY) R.string.dw_period_day else R.string.dw_period_night,
    )
    val activeThemeLabel = when (uiState.menuThemeMode) {
        MenuThemeMode.GOOGLE_TV -> "${stringResource(R.string.settings_menu_theme_google_tv)} · $modeLabel"
        MenuThemeMode.LIQUID_GLASS -> "${stringResource(R.string.settings_menu_theme_liquid_glass)} · $modeLabel"
        MenuThemeMode.NOTHING_OS -> "${stringResource(R.string.settings_menu_theme_nothing_os)} · $modeLabel"
    }

    val settingsPaneContent: @Composable () -> Unit = {
                        when (selectedCategory) {
                            SettingsSection.APPEARANCE -> AppearanceSettingsPane(
                                uiState = uiState,
                                personalMessageState = personalMessageState,
                                rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                                activeCategoryRequester = activeCategoryRequester,
                                onFirstItemPlaced = { firstDetailItemPlaced = true },
                                onMenuThemeModeChange = onMenuThemeModeChange,
                                onNothingDotDensityChange = onNothingDotDensityChange,
                                onNothingDotMatrixClockEnabled = onNothingDotMatrixClockEnabled,
                                onGlassDayNightModeChange = onGlassDayNightModeChange,
                                onAppIconShapeChange = onAppIconShapeChange,
                                onAppIconSizeChange = onAppIconSizeChange,
                                onDominantIconAccentEnabled = onDominantIconAccentEnabled,
                                onShowWidgetsTab = onShowWidgetsTab,
                                onMediaIslandEnabled = onMediaIslandEnabled,
                                onTopBarVpnBadgeEnabled = onTopBarVpnBadgeEnabled,
                                onPersonalMessageEnabledToggle = onPersonalMessageEnabledToggle,
                                onOpenPersonalMessageUrlDialog = { showPersonalMessageUrlDialog = true },
                            )

                            SettingsSection.BACKGROUND_LOCK -> WallpaperLockSettingsPane(
                                uiState = uiState,
                                rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                                activeCategoryRequester = activeCategoryRequester,
                                onFirstItemPlaced = { firstDetailItemPlaced = true },
                                onDynamicWallpaperEnabledToggle = onDynamicWallpaperEnabledToggle,
                                onDynamicWallpaperSkyOnlyHomeToggle = onDynamicWallpaperSkyOnlyHomeToggle,
                                onDynamicWallpaperChristmasModeChange = onDynamicWallpaperChristmasModeChange,
                                onOpenCityPicker = { showWeatherDialog = true },
                                onDynamicWallpaperRefreshNow = onDynamicWallpaperRefreshNow,
                                onDynamicWallpaperPreviewChange = onDynamicWallpaperPreviewChange,
                                onDynamicWallpaperResetPreview = onDynamicWallpaperResetPreview,
                                onDynamicWallpaperEnterFullScreen = onDynamicWallpaperEnterFullScreen,
                                onStaticWallpaperStyle = onStaticWallpaperStyle,
                                onSetAsSystemDream = onSetAsSystemDream,
                                onOpenScreensaverPreview = { showScreensaverPreviewOverlay = true },
                                onDreamClockToggle = onDreamClockToggle,
                                onDreamWeekdayToggle = onDreamWeekdayToggle,
                                onDreamWeatherToggle = onDreamWeatherToggle,
                                onDreamNowPlayingToggle = onDreamNowPlayingToggle,
                                onActionUnavailable = onActionUnavailable,
                            )

                            SettingsSection.WATCH_NEXT -> WatchNextSettingsPane(
                                uiState = uiState,
                                rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                                activeCategoryRequester = activeCategoryRequester,
                                onFirstItemPlaced = { firstDetailItemPlaced = true },
                                onContinueWatchingHeroToggle = onContinueWatchingHeroToggle,
                                onWatchNextBackdropEdgeToEdgeToggle = onWatchNextBackdropEdgeToEdgeToggle,
                                onWatchNextCardFormatChange = onWatchNextCardFormatChange,
                                onSimklDisconnect = onSimklDisconnect,
                                onOpenSimklPinDialog = { showSimklPinDialog = true },
                                onSimklSyncNow = onSimklSyncNow,
                                onSimklPlaybackTargetChange = onSimklPlaybackTargetChange,
                                onActionUnavailable = onActionUnavailable,
                                onWatchNextRequestPermission = onWatchNextRequestPermission,
                                onWatchNextIncludeAppChannelsToggle = onWatchNextIncludeAppChannelsToggle,
                                onWatchNextServiceToggle = onWatchNextServiceToggle,
                                onOpenTmdbTokenDialog = { showTmdbTokenDialog = true },
                                onTmdbEnrichmentEnabled = onTmdbEnrichmentEnabled,
                            )

                            SettingsSection.GENERAL_SYSTEM -> GeneralSystemSettingsPane(
                                uiState = uiState,
                                rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                                activeCategoryRequester = activeCategoryRequester,
                                onFirstItemPlaced = { firstDetailItemPlaced = true },
                                onOpenLanguageDialog = { showLanguageDialog = true },
                                onOpenHomeButtonDialog = { showHomeButtonDialog = true },
                                onOpenRemoteRemapDialog = { showRemoteRemapDialog = true },
                                onExpressiveFocusScaleEnabled = onExpressiveFocusScaleEnabled,
                                onOpenRestoreStockDialog = { showRestoreStockDialog = true },
                                onActionUnavailable = onActionUnavailable,
                            )

                            SettingsSection.ADVANCED_ABOUT -> AdvancedAboutSettingsPane(
                                uiState = uiState,
                                editionLabel = editionLabel,
                                dnsSubtitle = dnsSubtitle,
                                updaterNotice = updaterNotice,
                                updaterSupported = updaterGateway?.isSupported == true,
                                rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                                activeCategoryRequester = activeCategoryRequester,
                                aboutAnchorFocusRequester = aboutAnchorFocusRequester,
                                onFirstItemPlaced = { firstDetailItemPlaced = true },
                                onMemoryProfileModeChange = onMemoryProfileModeChange,
                                onOpenPrivateDnsDialog = { showPrivateDnsDialog = true },
                                onOpenDebloatSheet = { showDebloatSheet = true },
                                onOpenUpdaterDialog = { showUpdaterDialog = true },
                                onAutoCheckUpdatesOnStartupToggle = onAutoCheckUpdatesOnStartupToggle,
                                onOpenDevLabSheet = { showDevLabSheet = true },
                                onOpenPrivacyPolicyDialog = { showPrivacyPolicyDialog = true },
                            )
                        }
        Spacer(modifier = Modifier.height(6.dp))
    }

    // Esqueleto Split-View único e invariante para os 3 temas × Dia/Noite:
    // Esquerda = Home/Sistema ao vivo sobre wallpaper real | Centro = 5 Categorias | Direita = Side-Sheet de Detalhes.
    val perf = LocalPerformanceProfile.current
    val sheetShape = RoundedCornerShape(scheme.cardRadius)
    val sheetBorderModifier = if (scheme.profile.isMaterial) {
        Modifier
    } else {
        Modifier.border(BorderStroke(1.dp, scheme.sheetBorder), sheetShape)
    }
    val nothingDotModifier = if (scheme.profile == PureGDesignProfile.NOTHING_DOT && !perf.ultraLightActive) {
        Modifier.nothingDotMatrixBackground(scheme)
    } else {
        Modifier
    }

    if (scheme.profile.isMaterial) {
        MaterialSettingsSplitView(
            categories = visibleCategories,
            selectedCategory = selectedCategory,
            categoryFocusRequesters = categoryFocusRequesters,
            topBarSettingsFocusRequester = topBarSettingsFocusRequester,
            activeCategoryRequester = activeCategoryRequester,
            rightPanelFirstItemRequester = rightPanelFirstItemRequester,
            firstDetailItemPlaced = firstDetailItemPlaced,
            detailScrollState = detailScrollState,
            onSelectCategory = { category ->
                selectedCategory = category
                pendingMoveRightToPanel = true
            },
            onRightPanelFocusChange = { isRightPanelFocused = it },
            modifier = modifier,
        ) {
            CompositionLocalProvider(
                LocalSettingsTopBarFocusRequester provides topBarSettingsFocusRequester,
                LocalSettingsActiveCategoryFocusRequester provides activeCategoryRequester,
            ) {
                settingsPaneContent()
            }
        }
    } else if (scheme.profile.isGlass) {
        // Lote 2A — Glass (Apple tvOS): Centro de Controlo flutuante à direita com Home viva à esquerda.
        GlassSettingsScreen(
            uiState = uiState,
            activeThemeLabel = activeThemeLabel,
            editionLabel = editionLabel,
            categories = visibleCategories,
            selectedCategory = selectedCategory,
            categoryFocusRequesters = categoryFocusRequesters,
            topBarSettingsFocusRequester = topBarSettingsFocusRequester,
            activeCategoryRequester = activeCategoryRequester,
            rightPanelFirstItemRequester = rightPanelFirstItemRequester,
            firstDetailItemPlaced = firstDetailItemPlaced,
            detailScrollState = detailScrollState,
            onSelectCategory = { category ->
                selectedCategory = category
                pendingMoveRightToPanel = true
            },
            onRightPanelFocusChange = { isRightPanelFocused = it },
            modifier = modifier,
        ) {
            CompositionLocalProvider(
                LocalSettingsTopBarFocusRequester provides topBarSettingsFocusRequester,
                LocalSettingsActiveCategoryFocusRequester provides activeCategoryRequester,
            ) {
                settingsPaneContent()
            }
        }
    } else if (scheme.profile.isNothing) {
        // Lote 2A — Nothing (Dot-Matrix Modular): Painel Técnico Modular Noite & Dia.
        NothingSettingsScreen(
            categories = visibleCategories,
            selectedCategory = selectedCategory,
            categoryFocusRequesters = categoryFocusRequesters,
            topBarSettingsFocusRequester = topBarSettingsFocusRequester,
            activeCategoryRequester = activeCategoryRequester,
            rightPanelFirstItemRequester = rightPanelFirstItemRequester,
            firstDetailItemPlaced = firstDetailItemPlaced,
            detailScrollState = detailScrollState,
            onSelectCategory = { category ->
                selectedCategory = category
                pendingMoveRightToPanel = true
            },
            onRightPanelFocusChange = { isRightPanelFocused = it },
            modifier = modifier,
        ) {
            CompositionLocalProvider(
                LocalSettingsTopBarFocusRequester provides topBarSettingsFocusRequester,
                LocalSettingsActiveCategoryFocusRequester provides activeCategoryRequester,
            ) {
                settingsPaneContent()
            }
        }
    } else {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 48.dp, end = 48.dp, top = 4.dp, bottom = 27.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top,
        ) {
            // 1. Pré-visualização ao vivo (não-focável) sobre o wallpaper real
            HomeLivePreviewPane(
                uiState = uiState,
                selectedCategory = selectedCategory,
                activeThemeLabel = activeThemeLabel,
                editionLabel = editionLabel,
                modifier = Modifier.width(230.dp),
            )

            // 2. Barra lateral de 5 categorias
            Column(
                modifier = Modifier
                    .width(196.dp)
                    .heightIn(max = 470.dp)
                    .fillMaxHeight()
                    .clip(sheetShape)
                    .background(scheme.sheetSurface.copy(alpha = if (scheme.profile.isGlass) 0.76f else 0.86f), sheetShape)
                    .then(sheetBorderModifier)
                    .padding(10.dp)
                    .focusGroup(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                visibleCategories.forEachIndexed { index, category ->
                    val meta = category.meta()
                    val isSelected = selectedCategory == category
                    val prevCatRequester = visibleCategories.getOrNull(index - 1)
                        ?.let { categoryFocusRequesters.getValue(it) }
                    val nextCatRequester = visibleCategories.getOrNull(index + 1)
                        ?.let { categoryFocusRequesters.getValue(it) }
                    val itemShape = if (scheme.profile.isGlass) {
                        PureGPillShape
                    } else {
                        RoundedCornerShape(scheme.chipRadius)
                    }
                    var catFocused by remember(category) { mutableStateOf(false) }

                    Surface(
                        selected = isSelected,
                        onClick = {
                            selectedCategory = category
                            pendingMoveRightToPanel = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(categoryFocusRequesters.getValue(category))
                            .onFocusChanged { catFocused = it.isFocused }
                            .autoSelectOnFocus(
                                debouncer = categoryDebouncer,
                                key = category.name,
                                isSelected = isSelected,
                                onSelect = { selectedCategory = category },
                            )
                            .focusProperties {
                                up = if (index == 0 && topBarSettingsFocusRequester != null) {
                                    topBarSettingsFocusRequester
                                } else {
                                    prevCatRequester ?: FocusRequester.Cancel
                                }
                                down = nextCatRequester ?: FocusRequester.Cancel
                                applyHorizontalFocus(
                                    layoutDirection = layoutDirection,
                                    start = FocusRequester.Cancel,
                                    end = if (firstDetailItemPlaced) {
                                        rightPanelFirstItemRequester
                                    } else {
                                        FocusRequester.Cancel
                                    },
                                )
                            },
                        shape = SelectableSurfaceDefaults.shape(shape = itemShape),
                        colors = TvFocusDefaults.chipColors(),
                        border = TvFocusDefaults.chipBorder(shape = itemShape),
                        scale = TvFocusDefaults.chipScale(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                painter = painterResource(meta.iconRes),
                                contentDescription = null,
                                tint = when {
                                    catFocused -> scheme.itemFocusedText
                                    isSelected -> scheme.itemSelectedText
                                    else -> scheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = stringResource(meta.labelRes),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = scheme.headlineFont,
                                    fontWeight = if (isSelected || catFocused) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 14.sp,
                                ),
                                color = when {
                                    catFocused -> scheme.itemFocusedText
                                    isSelected -> scheme.itemSelectedText
                                    else -> scheme.onSurface
                                },
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // 3. Painel lateral direito (Side-Sheet translúcido único <= 470 dp)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(min = 380.dp, max = 440.dp)
                    .heightIn(max = 470.dp)
                    .fillMaxHeight()
                    .clip(sheetShape)
                    .background(scheme.sheetSurface, sheetShape)
                    .then(nothingDotModifier)
                    .then(sheetBorderModifier)
                    .onFocusChanged { isRightPanelFocused = it.hasFocus }
                    .focusGroup(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(selectedCategory.meta().labelRes),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = scheme.headlineFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 20.sp,
                        ),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(scheme.dividerSubtle),
                )

                CompositionLocalProvider(
                    LocalSettingsTopBarFocusRequester provides topBarSettingsFocusRequester,
                    LocalSettingsActiveCategoryFocusRequester provides activeCategoryRequester,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(detailScrollState)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        settingsPaneContent()
                    }
                }
            }
        }
    }
    }
    // Modais e Side-Sheets auxiliares
    if (showPrivacyPolicyDialog) {
        PrivacyPolicyDialog(
            onDismiss = { showPrivacyPolicyDialog = false },
            onClosedFocusRequester = activeCategoryRequester,
        )
    }

    if (BuildConfig.ENABLE_COMPANION_BRIDGE && showDebloatSheet) {
        val debloatFirstFocus = remember { FocusRequester() }
        val debloatBackFocus = remember { FocusRequester() }
        if (scheme.profile.isNothing) {
            // Lote 2B — Nothing (Dot-Matrix Modular): painel técnico à direita para o Clean Debloat.
            NothingOverlayCardShell(
                title = stringResource(R.string.settings_acc_debloat_title),
                subtitle = stringResource(R.string.settings_summary_bridge_ready),
                onDismiss = { showDebloatSheet = false },
                fillMaxSafeHeight = true,
                onClosedFocusRequester = activeCategoryRequester,
            ) {
                CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                    debloatFeatureProvider.SettingsSectionEntry(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        firstItemFocusRequester = debloatFirstFocus,
                        backToLeftFocusRequester = debloatBackFocus,
                        onOpenCompanion = { showCompanionOverlay = true },
                        onSystemPermissionUpdated = onRefreshSystemModules,
                        onFirstItemPlaced = {},
                        themeModeName = uiState.menuThemeMode.name,
                        languageTag = uiState.selectedLanguageTag,
                        ultraLight = uiState.visualConfig.ultraLightActive,
                    )
                }
            }
        } else if (scheme.profile.isGlass) {
            // Lote 2B — Glass (Apple tvOS): cartão flutuante à direita para o Clean Debloat.
            GlassOverlayCardShell(
                title = stringResource(R.string.settings_acc_debloat_title),
                subtitle = stringResource(R.string.settings_summary_bridge_ready),
                onDismiss = { showDebloatSheet = false },
                fillMaxSafeHeight = true,
                onClosedFocusRequester = activeCategoryRequester,
            ) {
                CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                    debloatFeatureProvider.SettingsSectionEntry(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        firstItemFocusRequester = debloatFirstFocus,
                        backToLeftFocusRequester = debloatBackFocus,
                        onOpenCompanion = { showCompanionOverlay = true },
                        onSystemPermissionUpdated = onRefreshSystemModules,
                        onFirstItemPlaced = {},
                        themeModeName = uiState.menuThemeMode.name,
                        languageTag = uiState.selectedLanguageTag,
                        ultraLight = uiState.visualConfig.ultraLightActive,
                    )
                }
            }
        } else {
        PureGSideSheet(
            title = stringResource(R.string.settings_acc_debloat_title),
            subtitle = stringResource(R.string.settings_summary_bridge_ready),
            onDismiss = { showDebloatSheet = false },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = activeCategoryRequester,
        ) {
            CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                debloatFeatureProvider.SettingsSectionEntry(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    firstItemFocusRequester = debloatFirstFocus,
                    backToLeftFocusRequester = debloatBackFocus,
                    onOpenCompanion = { showCompanionOverlay = true },
                    onSystemPermissionUpdated = onRefreshSystemModules,
                    onFirstItemPlaced = {},
                    themeModeName = uiState.menuThemeMode.name,
                    languageTag = uiState.selectedLanguageTag,
                    ultraLight = uiState.visualConfig.ultraLightActive,
                )
            }
        }
        }
    }

    if (BuildConfig.ENABLE_DEV_LAB && showDevLabSheet) {
        val devFirstFocus = remember { FocusRequester() }
        val devBackFocus = remember { FocusRequester() }
        if (scheme.profile.isNothing) {
            // Lote 2B — Nothing (Dot-Matrix Modular): painel técnico à direita para o Laboratório Dev.
            NothingOverlayCardShell(
                title = stringResource(R.string.settings_nav_dev_lab),
                subtitle = stringResource(R.string.settings_dev_lab_banner_desc),
                onDismiss = { showDevLabSheet = false },
                fillMaxSafeHeight = true,
                onClosedFocusRequester = activeCategoryRequester,
            ) {
                DevLabSettingsPane(
                    uiState = uiState,
                    firstItemFocusRequester = devFirstFocus,
                    backToLeftFocusRequester = devBackFocus,
                    onOpenOnboardingNow = onOpenOnboardingNow,
                    onResetOnboardingFlag = onResetOnboardingFlag,
                    onTestScreensaverNow = { showScreensaverPreviewOverlay = true },
                    onMenuThemeModeChange = onMenuThemeModeChange,
                    onDynamicWallpaperPreviewChange = onDynamicWallpaperPreviewChange,
                    onDynamicWallpaperResetPreview = onDynamicWallpaperResetPreview,
                    onDynamicWallpaperEnterFullScreen = onDynamicWallpaperEnterFullScreen,
                    onShowWatchNextDiagnosticsToggle = onShowWatchNextDiagnosticsToggle,
                    onLiquidGlassToggle = onLiquidGlassToggle,
                    onLiquidClockToggle = onLiquidClockToggle,
                    onPersonalMessageTestSync = onPersonalMessageTestSync,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            }
        } else if (scheme.profile.isGlass) {
            // Lote 2B — Glass (Apple tvOS): cartão flutuante à direita para o Laboratório Dev.
            GlassOverlayCardShell(
                title = stringResource(R.string.settings_nav_dev_lab),
                subtitle = stringResource(R.string.settings_dev_lab_banner_desc),
                onDismiss = { showDevLabSheet = false },
                fillMaxSafeHeight = true,
                onClosedFocusRequester = activeCategoryRequester,
            ) {
                DevLabSettingsPane(
                    uiState = uiState,
                    firstItemFocusRequester = devFirstFocus,
                    backToLeftFocusRequester = devBackFocus,
                    onOpenOnboardingNow = onOpenOnboardingNow,
                    onResetOnboardingFlag = onResetOnboardingFlag,
                    onTestScreensaverNow = { showScreensaverPreviewOverlay = true },
                    onMenuThemeModeChange = onMenuThemeModeChange,
                    onDynamicWallpaperPreviewChange = onDynamicWallpaperPreviewChange,
                    onDynamicWallpaperResetPreview = onDynamicWallpaperResetPreview,
                    onDynamicWallpaperEnterFullScreen = onDynamicWallpaperEnterFullScreen,
                    onShowWatchNextDiagnosticsToggle = onShowWatchNextDiagnosticsToggle,
                    onLiquidGlassToggle = onLiquidGlassToggle,
                    onLiquidClockToggle = onLiquidClockToggle,
                    onPersonalMessageTestSync = onPersonalMessageTestSync,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            }
        } else {
        PureGSideSheet(
            title = stringResource(R.string.settings_nav_dev_lab),
            subtitle = stringResource(R.string.settings_dev_lab_banner_desc),
            onDismiss = { showDevLabSheet = false },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = activeCategoryRequester,
        ) {
            DevLabSettingsPane(
                uiState = uiState,
                firstItemFocusRequester = devFirstFocus,
                backToLeftFocusRequester = devBackFocus,
                onOpenOnboardingNow = onOpenOnboardingNow,
                onResetOnboardingFlag = onResetOnboardingFlag,
                onTestScreensaverNow = { showScreensaverPreviewOverlay = true },
                onMenuThemeModeChange = onMenuThemeModeChange,
                onDynamicWallpaperPreviewChange = onDynamicWallpaperPreviewChange,
                onDynamicWallpaperResetPreview = onDynamicWallpaperResetPreview,
                onDynamicWallpaperEnterFullScreen = onDynamicWallpaperEnterFullScreen,
                onShowWatchNextDiagnosticsToggle = onShowWatchNextDiagnosticsToggle,
                onLiquidGlassToggle = onLiquidGlassToggle,
                onLiquidClockToggle = onLiquidClockToggle,
                onPersonalMessageTestSync = onPersonalMessageTestSync,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        }
        }
    }

    if (showWeatherDialog) {
        val dynamicWallpaper = uiState.dynamicWallpaperUiState
        WeatherCityDialog(
            currentCity = dynamicWallpaper.cityName.ifBlank { uiState.weatherState.cityName },
            searchResults = dynamicWallpaper.citySearchResults,
            isSearching = dynamicWallpaper.isSearchingCities,
            searchError = dynamicWallpaper.citySearchError,
            onSearch = onDynamicWallpaperSearchCities,
            onSelectCity = { city ->
                onDynamicWallpaperSelectCity(city)
                onDynamicWallpaperClearCitySearch()
                showWeatherDialog = false
            },
            onClearCity = { onWeatherCityChange("") },
            onDismiss = {
                onDynamicWallpaperClearCitySearch()
                showWeatherDialog = false
            },
            onClosedFocusRequester = activeCategoryRequester,
        )
    }

    if (showPersonalMessageUrlDialog) {
        PersonalMessageUrlDialog(
            currentUrl = personalMessageState.feedUrl,
            onDismiss = { showPersonalMessageUrlDialog = false },
            onSaveUrl = { normalizedUrl ->
                if (normalizedUrl.isNotBlank()) {
                    sawManualSyncRunning = false
                    awaitingManualSyncToast = true
                }
                onPersonalMessageUrlSave(normalizedUrl)
            },
        )
    }

    if (showPrivateDnsDialog) {
        PrivateDnsDialog(
            state = uiState.privateDnsState,
            onDismiss = { showPrivateDnsDialog = false },
            onApplyDns = onApplyPrivateDns,
            onToggleLocalDnsVpn = onToggleLocalDnsVpn,
            onClosedFocusRequester = activeCategoryRequester,
        )
    }

    if (showLanguageDialog) {
        LanguageSelectorDialog(
            selectedLanguageTag = uiState.selectedLanguageTag,
            onSelectLanguage = { tag ->
                onLanguageChange(tag)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false },
            onClosedFocusRequester = activeCategoryRequester,
        )
    }

    if (showScreensaverPreviewOverlay) {
        PureGScreensaverOverlay(
            config = uiState.screensaverConfig,
            weatherState = uiState.weatherState,
            nowPlaying = uiState.nowPlaying,
            dynamicWallpaperUri = uiState.dynamicWallpaperUiState
                .takeIf { it.isEnabled }
                ?.scene
                ?.primaryImageUri,
            onDismiss = { showScreensaverPreviewOverlay = false },
        )
    }

    if (showRemoteRemapDialog) {
        RemoteRemapDialog(
            installedApps = uiState.allVisibleApps,
            isAccessibilityEnabled = uiState.homeButtonConfig.isServiceEnabledInSystem,
            onClosedFocusRequester = activeCategoryRequester,
            onOpenAccessibilitySettings = {
                onAccessibilityDisclosureAccepted()
                if (!SystemIntentHelper.openAccessibilitySettings(context)) {
                    onActionUnavailable()
                }
            },
            onDismiss = { showRemoteRemapDialog = false },
            onAccessibilityDisclosureDeclined = onAccessibilityDisclosureDeclined,
        )
    }

    if (showHomeButtonDialog) {
        debloatFeatureProvider.HomeButtonSettingsDialog(
            config = uiState.homeButtonConfig,
            onToggleIntercept = onHomeButtonInterceptToggle,
            onSystemModulesChanged = onRefreshSystemModules,
            onOpenAccessibilitySettings = {
                onAccessibilityDisclosureAccepted()
                if (!SystemIntentHelper.openAccessibilitySettings(context)) {
                    onActionUnavailable()
                }
            },
            onOpenAppDetailsSettings = {
                if (!SystemIntentHelper.openAppDetailsSettings(context)) {
                    onActionUnavailable()
                }
            },
            onOpenCompanion = { showCompanionOverlay = true },
            onDismiss = { showHomeButtonDialog = false },
            onAccessibilityDisclosureDeclined = onAccessibilityDisclosureDeclined,
        )
    }

    if (showCompanionOverlay) {
        debloatFeatureProvider.CompanionOverlay(
            onDismiss = { showCompanionOverlay = false },
            onSystemPermissionUpdated = onRefreshSystemModules,
            themeModeName = uiState.menuThemeMode.name,
            languageTag = uiState.selectedLanguageTag,
            ultraLight = uiState.visualConfig.ultraLightActive,
        )
    }

    if (showRestoreStockDialog) {
        debloatFeatureProvider.RestoreStockLauncherDialog(
            onDismiss = { showRestoreStockDialog = false },
            onFallbackToSystemPicker = onRestoreStockLauncher,
        )
    }

    if (BuildConfig.ENABLE_GITHUB_UPDATER && showUpdaterDialog && updaterGateway?.isSupported == true) {
        updaterGateway.UpdaterDialog(
            onDismiss = { showUpdaterDialog = false },
        )
    }

    if (showTmdbTokenDialog) {
        TmdbTokenDialog(
            initialToken = uiState.tmdbReadAccessToken,
            onSave = { token ->
                onTmdbReadAccessTokenSave(token)
                showTmdbTokenDialog = false
            },
            onDismiss = { showTmdbTokenDialog = false },
            onClosedFocusRequester = activeCategoryRequester,
        )
    }

    if (showSimklPinDialog) {
        SimklPinDialog(
            clientId = BuildConfig.SIMKL_CLIENT_ID,
            onAuthorized = { token ->
                onSimklAuthorized(token)
                showSimklPinDialog = false
            },
            onDismiss = { showSimklPinDialog = false },
            onClosedFocusRequester = activeCategoryRequester,
        )
    }
}
