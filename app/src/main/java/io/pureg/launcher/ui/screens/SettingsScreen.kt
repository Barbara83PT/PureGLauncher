package io.pureg.launcher.ui.screens

import android.content.ActivityNotFoundException
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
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
import io.pureg.launcher.feature.debloat.resolveBridgeSubtitleRes
import io.pureg.launcher.feature.personalmessage.PersonalMessageSyncStatus
import io.pureg.launcher.feature.updater.UpdaterGateway
import io.pureg.launcher.feature.updater.UpdaterInlinePanePolicy
import io.pureg.launcher.feature.wallpaper.data.CustomPhotoProcessor
import io.pureg.launcher.feature.wallpaper.domain.SkyMotionMode
import io.pureg.launcher.feature.wallpaper.data.OpenMeteoClient
import io.pureg.launcher.feature.wallpaper.data.UploadServerState
import io.pureg.launcher.feature.wallpaper.domain.CustomPhotoWeatherIntensity
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.WallpaperSourceMode
import io.pureg.launcher.feature.wallpaper.ui.CustomPhotoQrDialog
import io.pureg.launcher.feature.watchnext.WatchNextCardFormat
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.about.DonationDialog
import io.pureg.launcher.ui.about.PrivacyPolicyDialog
import io.pureg.launcher.ui.components.LanguageSelectorDialog
import io.pureg.launcher.ui.components.PersonalMessageUrlDialog
import io.pureg.launcher.ui.components.RemoteRemapDialog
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
import io.pureg.launcher.ui.screens.settings.WallpaperLockSettingsPane
import io.pureg.launcher.ui.screens.settings.WatchNextSettingsPane
import io.pureg.launcher.ui.theme.GlassDayNightMode
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.PureGPillShape
import io.pureg.launcher.ui.theme.TvFocusDefaults
import io.pureg.launcher.ui.themes.glass.GlassOverlayCardShell
import io.pureg.launcher.ui.themes.glass.GlassSettingsScreen
import io.pureg.launcher.ui.themes.material.MaterialSettingsSplitView
import io.pureg.launcher.ui.themes.nothing.NothingOverlayCardShell
import io.pureg.launcher.ui.themes.nothing.NothingSettingsScreen

/** Chaves dos itens focáveis da secção "Continuar a Ver" das Definições (ordem PureG Pro). */
internal object WatchNextFocusKeys {
    const val HERO = "wn_hero_toggle"
    const val CARD_FORMAT = "wn_card_format"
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
 * `Hero → Formato → Acesso READ_TV_LISTINGS → Canais → Serviços → Metadados (TMDB)`.
 */
internal fun buildWatchNextFocusItems(
    serviceCount: Int,
    includeHero: Boolean = true,
): List<WatchNextFocusItem> = buildList {
    if (includeHero) {
        add(WatchNextFocusItem(key = WatchNextFocusKeys.HERO, isFirstItem = true, isLastItem = false))
    }
    add(WatchNextFocusItem(key = WatchNextFocusKeys.CARD_FORMAT, isFirstItem = !includeHero, isLastItem = false))
    add(WatchNextFocusItem(key = WatchNextFocusKeys.ACCESS, isFirstItem = false, isLastItem = false))
    add(WatchNextFocusItem(key = WatchNextFocusKeys.CHANNELS, isFirstItem = false, isLastItem = false))
    repeat(serviceCount) { index ->
        add(WatchNextFocusItem(key = WatchNextFocusKeys.service(index), isFirstItem = false, isLastItem = false))
    }
    add(WatchNextFocusItem(key = WatchNextFocusKeys.ADVANCED_TMDB, isFirstItem = false, isLastItem = true))
}

internal enum class SettingsBackAction {
    FocusSidebar,
    ExitToHome,
}

/**
 * Política determinística de `KEY_BACK` nas Definições (comum a Material, Glass e Nothing):
 * - Com modal aberto, deixa o próprio modal consumir `BACK`;
 * - Com foco confirmado no painel direito (e sem troca de tema pendente), 1.º `BACK` volta à sidebar;
 * - Na sidebar, na barra superior ou com foco perdido/em transição de tema, fecha imediatamente para `HOME`.
 */
internal object SettingsBackPolicy {
    const val SETTINGS_CLOSE_BACK_GUARD_MS: Long = 350L

    fun resolve(
        isRightPanelFocused: Boolean,
        hasModalOpen: Boolean,
        hasPendingThemeSwitch: Boolean,
    ): SettingsBackAction? {
        if (hasModalOpen) return null
        if (isRightPanelFocused && !hasPendingThemeSwitch) {
            return SettingsBackAction.FocusSidebar
        }
        return SettingsBackAction.ExitToHome
    }

    fun shouldIgnoreHomeBackAfterSettingsClose(
        nowUptimeMs: Long,
        lastSettingsCloseUptimeMs: Long,
        debounceMs: Long = SETTINGS_CLOSE_BACK_GUARD_MS,
    ): Boolean {
        if (lastSettingsCloseUptimeMs <= 0L) return false
        val elapsed = nowUptimeMs - lastSettingsCloseUptimeMs
        return elapsed in 0L until debounceMs
    }
}

@Composable
fun SettingsScreen(
    uiState: LauncherUiState,
    debloatFeatureProvider: DebloatFeatureProvider,
    onUltraLightToggle: (Boolean) -> Unit,
    onMemoryProfileModeChange: (MemoryProfileMode) -> Unit = { mode ->
        onUltraLightToggle(mode == MemoryProfileMode.ULTRA_LIGHT)
    },
    onMenuThemeModeChange: (MenuThemeMode) -> Unit,
    onNothingDotMatrixClockEnabled: (Boolean) -> Unit = {},
    onGlassDayNightModeChange: (GlassDayNightMode) -> Unit = {},
    onAppIconShapeChange: (AppIconShape) -> Unit,
    onAppIconSizeChange: (AppIconSize) -> Unit,
    onDominantIconAccentEnabled: (Boolean) -> Unit = {},
    onShowHomeAppLabels: (Boolean) -> Unit = {},
    onMediaIslandEnabled: (Boolean) -> Unit = {},
    onTopBarVpnBadgeEnabled: (Boolean) -> Unit = {},
    onOpenProfiles: () -> Unit = {},
    onExpressiveFocusScaleEnabled: (Boolean) -> Unit = {},
    onStaticWallpaperStyle: (StaticWallpaperStyle) -> Unit = {},
    onWatchNextRequestPermission: () -> Unit,
    onWatchNextIncludeAppChannelsToggle: (Boolean) -> Unit,
    onWatchNextServiceToggle: (String, Boolean) -> Unit,
    onContinueWatchingHeroToggle: (Boolean) -> Unit,
    onWatchNextCardFormatChange: (WatchNextCardFormat) -> Unit = {},
    onTmdbReadAccessTokenSave: (String) -> Unit,
    onTmdbEnrichmentEnabled: (Boolean) -> Unit = {},
    onAutoCheckUpdatesOnStartupToggle: (Boolean) -> Unit = {},
    onAutoDownloadUpdatesToggle: (Boolean) -> Unit = {},
    updaterGateway: UpdaterGateway? = null,
    onConsumeSettingsNavigationTarget: () -> Unit,
    onLanguageChange: (String) -> Unit,
    onWeatherCityChange: (String) -> Unit,
    onDynamicWallpaperEnabledToggle: (Boolean) -> Unit,
    onWallpaperSourceModeChange: (WallpaperSourceMode) -> Unit = {},
    onSkyMotionModeChange: (SkyMotionMode) -> Unit = {},
    onCustomPhotoWeatherIntensityChange: (CustomPhotoWeatherIntensity) -> Unit = {},
    onCustomPhotoNightDimmingToggle: (Boolean) -> Unit = {},
    onRemoveCustomPhoto: () -> Unit = {},
    onImportCustomPhotoUri: (Uri, (CustomPhotoProcessor.ProcessResult) -> Unit) -> Unit = { _, _ -> },
    customPhotoUploadState: UploadServerState = UploadServerState.Idle,
    onStartCustomPhotoUploadServer: () -> Unit = {},
    onStopCustomPhotoUploadServer: () -> Unit = {},
    onDynamicWallpaperRefreshNow: () -> Unit,
    onDynamicWallpaperSearchCities: (String) -> Unit,
    onDynamicWallpaperSelectCity: (OpenMeteoClient.GeocodingCity) -> Unit,
    onDynamicWallpaperClearCitySearch: () -> Unit,
    onPersonalMessageEnabledToggle: (Boolean) -> Unit,
    onPersonalMessageUrlSave: (String) -> Unit,
    onPersonalMessageTestSync: () -> Unit,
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
    onExitToHome: () -> Unit = {},
    onSettingsSubpaneActiveChanged: (Boolean) -> Unit = {},
    onOpenScreensaverPreview: () -> Unit = {},
    externalScreensaverActive: Boolean = false,
    modifier: Modifier = Modifier,
    menuEntryFocusRequester: FocusRequester? = null,
    topBarSettingsFocusRequester: FocusRequester? = null,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val layoutDirection = LocalLayoutDirection.current
    val scheme = LocalPureGVisualScheme.current

    var showWeatherDialog by remember { mutableStateOf(false) }
    var showCustomPhotoQrDialog by remember { mutableStateOf(false) }
    var showPersonalMessageUrlDialog by remember { mutableStateOf(false) }
    var awaitingManualSyncToast by remember { mutableStateOf(false) }
    var sawManualSyncRunning by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showHomeButtonDialog by remember { mutableStateOf(false) }
    var showRemoteRemapDialog by remember { mutableStateOf(false) }
    var showCompanionOverlay by remember { mutableStateOf(false) }
    var showDebloatSheet by remember { mutableStateOf(false) }
    var showRestoreStockDialog by remember { mutableStateOf(false) }
    var showInlineUpdaterPane by rememberSaveable { mutableStateOf(false) }
    var pendingInlinePaneFocus by remember { mutableStateOf(false) }
    var settingsSubpaneGuardActive by remember { mutableStateOf(false) }
    var showTmdbTokenDialog by remember { mutableStateOf(false) }
    var showPrivacyPolicyDialog by remember { mutableStateOf(false) }
    var showDonationDialog by remember { mutableStateOf(false) }

    fun closeInlineUpdaterPane() {
        pendingInlinePaneFocus = false
        settingsSubpaneGuardActive = false
        showInlineUpdaterPane = false
        onSettingsSubpaneActiveChanged(false)
    }

    val openCustomPhotoDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            onImportCustomPhotoUri(uri) { result ->
                val messageRes = when (result) {
                    is CustomPhotoProcessor.ProcessResult.Success -> R.string.dw_custom_photo_applied_toast
                    is CustomPhotoProcessor.ProcessResult.Failure -> when (result.reason) {
                        CustomPhotoProcessor.ErrorReason.FILE_TOO_LARGE ->
                            R.string.dw_custom_photo_error_too_large
                        CustomPhotoProcessor.ErrorReason.UNSUPPORTED_FORMAT ->
                            R.string.dw_custom_photo_error_format
                        CustomPhotoProcessor.ErrorReason.DECODE_FAILED,
                        CustomPhotoProcessor.ErrorReason.IO_ERROR,
                        -> R.string.dw_custom_photo_error_failed
                    }
                }
                Toast.makeText(context, resources.getString(messageRes), Toast.LENGTH_SHORT).show()
            }
        }
    }

    val updaterNotice = updaterGateway?.uiNotice?.collectAsStateWithLifecycle()?.value
    LaunchedEffect(updaterGateway, uiState.autoCheckUpdatesOnStartup, uiState.autoDownloadUpdates) {
        if (updaterGateway != null && updaterGateway.isSupported) {
            updaterGateway.onSettingsPanelOpened(
                autoCheckEnabled = uiState.autoCheckUpdatesOnStartup,
                autoDownloadEnabled = uiState.autoDownloadUpdates,
            )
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

    val categoryFocusRequesters = remember {
        SettingsSection.entries.associateWith { FocusRequester() }
    }
    // O requester de descida da TopBar fica SEMPRE anexado à categoria ativa
    // (rail esquerda em Material/Glass; tabs 01–05 no topo em Nothing),
    // para que `TopBar ↓` nunca mude de categoria nem salte para as opções.
    val effectiveCategoryFocusRequesters = remember(selectedCategory, menuEntryFocusRequester) {
        if (menuEntryFocusRequester == null) {
            categoryFocusRequesters
        } else {
            categoryFocusRequesters.mapValues { (category, requester) ->
                if (category == selectedCategory) menuEntryFocusRequester else requester
            }
        }
    }
    val activeCategoryRequester = effectiveCategoryFocusRequesters.getValue(selectedCategory)
    val rightPanelFirstItemRequester = remember(selectedCategory) { FocusRequester() }
    val themeModeFocusRequesters = remember {
        MenuThemeMode.entries.associateWith { FocusRequester() }
    }
    var pendingThemeFocusMode by remember { mutableStateOf<MenuThemeMode?>(null) }
    val aboutAnchorFocusRequester = remember { FocusRequester() }
    val donationAnchorFocusRequester = remember { FocusRequester() }
    val bridgeAnchorFocusRequester = remember { FocusRequester() }
    val updaterAnchorFocusRequester = remember { FocusRequester() }
    val customPhotoQrAnchorFocusRequester = remember { FocusRequester() }
    val cityAnchorFocusRequester = remember { FocusRequester() }
    val screensaverPreviewAnchorFocusRequester = remember { FocusRequester() }
    val tmdbAnchorFocusRequester = remember { FocusRequester() }
    val languageAnchorFocusRequester = remember { FocusRequester() }
    val homeButtonAnchorFocusRequester = remember { FocusRequester() }
    val remoteRemapAnchorFocusRequester = remember { FocusRequester() }
    val restoreStockAnchorFocusRequester = remember { FocusRequester() }
    val personalMessageUrlAnchorFocusRequester = remember { FocusRequester() }
    var lastCategoryReturnTarget by remember { mutableStateOf<FocusRequester?>(null) }
    val detailScrollState = rememberScrollState()

    val hasModalOpen = externalScreensaverActive ||
        showWeatherDialog ||
        showCustomPhotoQrDialog ||
        showPersonalMessageUrlDialog ||
        showLanguageDialog ||
        showRemoteRemapDialog ||
        showHomeButtonDialog ||
        showCompanionOverlay ||
        showDebloatSheet ||
        showRestoreStockDialog ||
        showTmdbTokenDialog ||
        showPrivacyPolicyDialog ||
        showDonationDialog

    // Modais de flavor/ecrã inteiro sem requester próprio de retorno: só estes devem
    // devolver o foco à categoria ativa ao fechar (preservando foco e scroll nos modais
    // do painel direito que já tratam o seu próprio `onClosedFocusRequester`).
    val hasCategoryReturnModalOpen = showHomeButtonDialog ||
        showCompanionOverlay ||
        showRestoreStockDialog

    DisposableEffect(Unit) {
        onDispose { onSettingsSubpaneActiveChanged(false) }
    }
    LaunchedEffect(showInlineUpdaterPane, pendingInlinePaneFocus) {
        if (!showInlineUpdaterPane && pendingInlinePaneFocus) {
            pendingInlinePaneFocus = false
        }
        if (showInlineUpdaterPane && pendingInlinePaneFocus) {
            withFrameNanos { }
            var focused = runCatching { rightPanelFirstItemRequester.requestFocus() }.isSuccess
            if (!focused) {
                withFrameNanos { }
                focused = runCatching { rightPanelFirstItemRequester.requestFocus() }.isSuccess
            }
            if (focused) {
                pendingInlinePaneFocus = false
            }
        }
    }

    var hadExternalScreensaverOpen by remember { mutableStateOf(false) }
    LaunchedEffect(externalScreensaverActive) {
        if (hadExternalScreensaverOpen && !externalScreensaverActive) {
            withFrameNanos { }
            withFrameNanos { }
            if (selectedCategory == SettingsSection.BACKGROUND_LOCK) {
                var restored = runCatching {
                    screensaverPreviewAnchorFocusRequester.requestFocus()
                }.isSuccess
                if (!restored) {
                    kotlinx.coroutines.delay(60L)
                    restored = runCatching {
                        screensaverPreviewAnchorFocusRequester.requestFocus()
                    }.isSuccess
                }
                if (restored) {
                    isRightPanelFocused = true
                } else {
                    isRightPanelFocused = false
                    runCatching { activeCategoryRequester.requestFocus() }
                }
            } else {
                isRightPanelFocused = false
                val restored = runCatching { activeCategoryRequester.requestFocus() }.isSuccess
                if (!restored) {
                    kotlinx.coroutines.delay(60L)
                    runCatching { activeCategoryRequester.requestFocus() }
                }
            }
        }
        hadExternalScreensaverOpen = externalScreensaverActive
    }

    var hadDebloatSheetOpen by remember { mutableStateOf(false) }
    LaunchedEffect(showDebloatSheet) {
        if (hadDebloatSheetOpen && !showDebloatSheet) {
            if (selectedCategory == SettingsSection.ADVANCED_ABOUT) {
                withFrameNanos { }
                withFrameNanos { }
                val restored = runCatching { bridgeAnchorFocusRequester.requestFocus() }.isSuccess
                if (restored) {
                    isRightPanelFocused = true
                } else {
                    kotlinx.coroutines.delay(60L)
                    isRightPanelFocused = runCatching { bridgeAnchorFocusRequester.requestFocus() }.isSuccess
                }
            }
            settingsSubpaneGuardActive = false
            onSettingsSubpaneActiveChanged(false)
        }
        hadDebloatSheetOpen = showDebloatSheet
    }

    var hadInlineUpdaterOpen by remember { mutableStateOf(false) }
    LaunchedEffect(showInlineUpdaterPane) {
        if (showInlineUpdaterPane) {
            detailScrollState.scrollTo(0)
            settingsSubpaneGuardActive = true
            onSettingsSubpaneActiveChanged(true)
        } else if (hadInlineUpdaterOpen) {
            if (selectedCategory == SettingsSection.ADVANCED_ABOUT) {
                withFrameNanos { }
                withFrameNanos { }
                val restored = runCatching { updaterAnchorFocusRequester.requestFocus() }.isSuccess
                if (restored) {
                    isRightPanelFocused = true
                } else {
                    kotlinx.coroutines.delay(60L)
                    isRightPanelFocused = runCatching { updaterAnchorFocusRequester.requestFocus() }.isSuccess
                }
            }
            settingsSubpaneGuardActive = false
            onSettingsSubpaneActiveChanged(false)
        }
        hadInlineUpdaterOpen = showInlineUpdaterPane
    }

    var hadCategoryReturnModalOpen by remember { mutableStateOf(false) }
    LaunchedEffect(hasCategoryReturnModalOpen) {
        if (hadCategoryReturnModalOpen && !hasCategoryReturnModalOpen) {
            withFrameNanos { }
            withFrameNanos { }
            val anchor = lastCategoryReturnTarget
            val restoredAnchor = anchor != null && runCatching { anchor.requestFocus() }.isSuccess
            if (restoredAnchor) {
                isRightPanelFocused = true
            } else {
                isRightPanelFocused = false
                val restored = runCatching { activeCategoryRequester.requestFocus() }.isSuccess
                if (!restored) {
                    kotlinx.coroutines.delay(60L)
                    runCatching { activeCategoryRequester.requestFocus() }
                }
            }
            lastCategoryReturnTarget = null
        }
        hadCategoryReturnModalOpen = hasCategoryReturnModalOpen
    }

    // Política determinística de BACK em 2 passos:
    // - Com subpainel inline (Atualizações) aberto, o próprio subpainel consome BACK e devolve foco ao cartão;
    // - Foco no painel direito -> 1.º BACK devolve o foco à categoria ativa na sidebar/tab;
    // - Foco na sidebar, barra superior ou perdido após troca de tema -> fecha imediatamente para HOME.
    // Intercepta também KEYCODE_BACK em `onPreviewKeyEvent` para impedir que o Android 14 (API 34)
    // limpe apenas o foco (`focused=[]`) no 1.º toque antes do `BackHandler` disparar.
    var lastBackHandledUptimeMs by remember { mutableStateOf(0L) }
    var consumedBackDown by remember { mutableStateOf(false) }

    fun handleSettingsBack(): Boolean {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastBackHandledUptimeMs in 0L..120L) return true
        return when (
            SettingsBackPolicy.resolve(
                isRightPanelFocused = isRightPanelFocused,
                hasModalOpen = hasModalOpen,
                hasPendingThemeSwitch = pendingThemeFocusMode != null,
            )
        ) {
            SettingsBackAction.FocusSidebar -> {
                lastBackHandledUptimeMs = now
                isRightPanelFocused = false
                runCatching { activeCategoryRequester.requestFocus() }
                true
            }
            SettingsBackAction.ExitToHome -> {
                lastBackHandledUptimeMs = now
                isRightPanelFocused = false
                onExitToHome()
                true
            }
            null -> false
        }
    }

    val settingsBackPreviewModifier = Modifier.onPreviewKeyEvent { keyEvent ->
        if (hasModalOpen || showInlineUpdaterPane) return@onPreviewKeyEvent false
        val isBackKey = keyEvent.key == Key.Back || keyEvent.key == Key.Escape ||
            keyEvent.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_BACK
        if (!isBackKey) return@onPreviewKeyEvent false
        when (keyEvent.type) {
            KeyEventType.KeyDown -> {
                if (keyEvent.nativeKeyEvent.repeatCount == 0) {
                    consumedBackDown = handleSettingsBack()
                }
                consumedBackDown
            }
            KeyEventType.KeyUp -> {
                if (consumedBackDown) {
                    consumedBackDown = false
                    true
                } else {
                    false
                }
            }
            else -> false
        }
    }

    BackHandler(enabled = !hasModalOpen && !showInlineUpdaterPane) {
        handleSettingsBack()
    }

    LaunchedEffect(selectedCategory) {
        if (!pendingFocusAboutAnchor) {
            detailScrollState.scrollTo(0)
        }
    }

    LaunchedEffect(uiState.menuThemeMode) {
        if (pendingThemeFocusMode == null) {
            // Sincroniza estado interno de foco ao reconstruir a árvore do novo tema.
            isRightPanelFocused = false
        }
    }

    LaunchedEffect(uiState.menuThemeMode, pendingThemeFocusMode) {
        val targetMode = pendingThemeFocusMode ?: return@LaunchedEffect
        if (uiState.menuThemeMode == targetMode) {
            withFrameNanos { }
            var focused = runCatching {
                themeModeFocusRequesters.getValue(targetMode).requestFocus()
            }.isSuccess
            if (!focused) {
                withFrameNanos { }
                focused = runCatching {
                    themeModeFocusRequesters.getValue(targetMode).requestFocus()
                }.isSuccess
            }
            isRightPanelFocused = focused
            pendingThemeFocusMode = null
        }
    }

    LaunchedEffect(Unit) {
        if (uiState.settingsNavigationTarget == null) {
            withFrameNanos { }
            val focused = runCatching {
                effectiveCategoryFocusRequesters.getValue(selectedCategory).requestFocus()
            }.isSuccess
            if (!focused) {
                withFrameNanos { }
                runCatching {
                    effectiveCategoryFocusRequesters.getValue(selectedCategory).requestFocus()
                }
            }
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
            if (UpdaterInlinePanePolicy.shouldCloseOnExplicitNavigation(
                    isInlinePaneOpen = showInlineUpdaterPane,
                    targetSection = resolvedSection,
                )
            ) {
                closeInlineUpdaterPane()
            }
            selectedCategory = resolvedSection
            pendingMoveRightToPanel = target.focusDetailPanel || target.openAboutModal
            pendingFocusAboutAnchor = target.openAboutModal
            runCatching { effectiveCategoryFocusRequesters.getValue(resolvedSection).requestFocus() }
        }
        onConsumeSettingsNavigationTarget()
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

    val editionLabel = if (uiState.debloatCapability.isCompanionTrusted) {
        stringResource(R.string.edition_debloat)
    } else {
        stringResource(R.string.edition_github)
    }

    val modeLabel = stringResource(
        when (uiState.dayPeriod) {
            DayPeriod.SUNRISE -> R.string.dw_period_sunrise
            DayPeriod.DAY -> R.string.dw_period_day
            DayPeriod.SUNSET -> R.string.dw_period_sunset
            DayPeriod.NIGHT -> R.string.dw_period_night
        },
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
                                rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                                activeCategoryRequester = activeCategoryRequester,
                                onFirstItemPlaced = { firstDetailItemPlaced = true },
                                themeModeFocusRequesters = themeModeFocusRequesters,
                                onMenuThemeModeChange = { mode ->
                                    pendingThemeFocusMode = mode
                                    onMenuThemeModeChange(mode)
                                },
                                onNothingDotMatrixClockEnabled = onNothingDotMatrixClockEnabled,
                                onGlassDayNightModeChange = onGlassDayNightModeChange,
                                onAppIconShapeChange = onAppIconShapeChange,
                                onAppIconSizeChange = onAppIconSizeChange,
                                onDominantIconAccentEnabled = onDominantIconAccentEnabled,
                                onExpressiveFocusScaleEnabled = onExpressiveFocusScaleEnabled,
                                onShowHomeAppLabels = onShowHomeAppLabels,
                                onMediaIslandEnabled = onMediaIslandEnabled,
                                onTopBarVpnBadgeEnabled = onTopBarVpnBadgeEnabled,
                            )

                            SettingsSection.BACKGROUND_LOCK -> WallpaperLockSettingsPane(
                                uiState = uiState,
                                rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                                activeCategoryRequester = activeCategoryRequester,
                                onFirstItemPlaced = { firstDetailItemPlaced = true },
                                onDynamicWallpaperEnabledToggle = onDynamicWallpaperEnabledToggle,
                                onWallpaperSourceModeChange = onWallpaperSourceModeChange,
                                onSkyMotionModeChange = onSkyMotionModeChange,
                                onOpenCustomPhotoQrDialog = { showCustomPhotoQrDialog = true },
                                customPhotoQrAnchorFocusRequester = customPhotoQrAnchorFocusRequester,
                                cityAnchorFocusRequester = cityAnchorFocusRequester,
                                screensaverPreviewAnchorFocusRequester = screensaverPreviewAnchorFocusRequester,
                                onPickCustomPhotoLocal = {
                                    try {
                                        openCustomPhotoDocumentLauncher.launch(arrayOf("image/*"))
                                    } catch (_: ActivityNotFoundException) {
                                        Toast.makeText(
                                            context,
                                            resources.getString(R.string.dw_custom_photo_no_picker),
                                            Toast.LENGTH_LONG,
                                        ).show()
                                    }
                                },
                                onCustomPhotoWeatherIntensityChange = onCustomPhotoWeatherIntensityChange,
                                onCustomPhotoNightDimmingToggle = onCustomPhotoNightDimmingToggle,
                                onRemoveCustomPhoto = {
                                    onRemoveCustomPhoto()
                                    Toast.makeText(
                                        context,
                                        resources.getString(R.string.dw_custom_photo_removed_toast),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                },
                                onOpenCityPicker = { showWeatherDialog = true },
                                onDynamicWallpaperRefreshNow = onDynamicWallpaperRefreshNow,
                                onStaticWallpaperStyle = onStaticWallpaperStyle,
                                onSetAsSystemDream = onSetAsSystemDream,
                                onOpenScreensaverPreview = onOpenScreensaverPreview,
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
                                onWatchNextCardFormatChange = onWatchNextCardFormatChange,
                                onWatchNextRequestPermission = onWatchNextRequestPermission,
                                onWatchNextIncludeAppChannelsToggle = onWatchNextIncludeAppChannelsToggle,
                                onWatchNextServiceToggle = onWatchNextServiceToggle,
                                onOpenTmdbTokenDialog = { showTmdbTokenDialog = true },
                                onTmdbEnrichmentEnabled = onTmdbEnrichmentEnabled,
                                tmdbAnchorFocusRequester = tmdbAnchorFocusRequester,
                            )

                            SettingsSection.GENERAL_SYSTEM -> GeneralSystemSettingsPane(
                                uiState = uiState,
                                rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                                activeCategoryRequester = activeCategoryRequester,
                                onFirstItemPlaced = { firstDetailItemPlaced = true },
                                onOpenLanguageDialog = { showLanguageDialog = true },
                                onOpenHomeButtonDialog = {
                                    lastCategoryReturnTarget = homeButtonAnchorFocusRequester
                                    showHomeButtonDialog = true
                                },
                                onOpenRemoteRemapDialog = { showRemoteRemapDialog = true },
                                onOpenRestoreStockDialog = {
                                    lastCategoryReturnTarget = restoreStockAnchorFocusRequester
                                    showRestoreStockDialog = true
                                },
                                onActionUnavailable = onActionUnavailable,
                                languageAnchorFocusRequester = languageAnchorFocusRequester,
                                homeButtonAnchorFocusRequester = homeButtonAnchorFocusRequester,
                                remoteRemapAnchorFocusRequester = remoteRemapAnchorFocusRequester,
                                restoreStockAnchorFocusRequester = restoreStockAnchorFocusRequester,
                            )

                            SettingsSection.ADVANCED_ABOUT -> Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusGroup(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (
                                    BuildConfig.ENABLE_GITHUB_UPDATER &&
                                    showInlineUpdaterPane &&
                                    updaterGateway?.isSupported == true
                                ) {
                                    updaterGateway.InlineUpdaterPane(
                                        activeCategoryRequester = activeCategoryRequester,
                                        firstItemFocusRequester = rightPanelFirstItemRequester,
                                        onFirstItemPlaced = {
                                            firstDetailItemPlaced = true
                                            if (pendingInlinePaneFocus) {
                                                val focused = runCatching {
                                                    rightPanelFirstItemRequester.requestFocus()
                                                }.isSuccess
                                                if (focused) {
                                                    pendingInlinePaneFocus = false
                                                }
                                            }
                                        },
                                        onClose = {
                                            closeInlineUpdaterPane()
                                        },
                                    )
                                } else {
                                    AdvancedAboutSettingsPane(
                                        uiState = uiState,
                                        personalMessageState = personalMessageState,
                                        editionLabel = editionLabel,
                                        updaterNotice = updaterNotice,
                                        updaterSupported = updaterGateway?.isSupported == true,
                                        rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                                        activeCategoryRequester = activeCategoryRequester,
                                        bridgeAnchorFocusRequester = bridgeAnchorFocusRequester,
                                        updaterAnchorFocusRequester = updaterAnchorFocusRequester,
                                        aboutAnchorFocusRequester = aboutAnchorFocusRequester,
                                        donationAnchorFocusRequester = donationAnchorFocusRequester,
                                        personalMessageUrlAnchorFocusRequester = personalMessageUrlAnchorFocusRequester,
                                        onFirstItemPlaced = { firstDetailItemPlaced = true },
                                        onMemoryProfileModeChange = onMemoryProfileModeChange,
                                        onOpenDebloatSheet = {
                                            settingsSubpaneGuardActive = true
                                            onSettingsSubpaneActiveChanged(true)
                                            showDebloatSheet = true
                                        },
                                        onPersonalMessageEnabledToggle = onPersonalMessageEnabledToggle,
                                        onOpenPersonalMessageUrlDialog = { showPersonalMessageUrlDialog = true },
                                        onOpenUpdaterDialog = {
                                            pendingInlinePaneFocus = true
                                            settingsSubpaneGuardActive = true
                                            onSettingsSubpaneActiveChanged(true)
                                            showInlineUpdaterPane = true
                                        },
                                        onAutoCheckUpdatesOnStartupToggle = onAutoCheckUpdatesOnStartupToggle,
                                        onAutoDownloadUpdatesToggle = onAutoDownloadUpdatesToggle,
                                        onOpenDonationDialog = { showDonationDialog = true },
                                        onOpenPrivacyPolicyDialog = { showPrivacyPolicyDialog = true },
                                    )
                                }
                            }
                        }
        Spacer(modifier = Modifier.height(6.dp))
    }

    // Esqueleto Split-View único e invariante para os 3 temas × Dia/Noite:
    // Esquerda = Home/Sistema ao vivo sobre wallpaper real | Centro = 5 Categorias | Direita = Side-Sheet de Detalhes.
    val sheetShape = RoundedCornerShape(scheme.cardRadius)
    val sheetBorderModifier = if (scheme.profile.isMaterial) {
        Modifier
    } else {
        Modifier.border(BorderStroke(1.dp, scheme.sheetBorder), sheetShape)
    }

    if (scheme.profile.isMaterial) {
        MaterialSettingsSplitView(
            categories = visibleCategories,
            selectedCategory = selectedCategory,
            categoryFocusRequesters = effectiveCategoryFocusRequesters,
            topBarSettingsFocusRequester = topBarSettingsFocusRequester,
            activeCategoryRequester = activeCategoryRequester,
            rightPanelFirstItemRequester = rightPanelFirstItemRequester,
            firstDetailItemPlaced = firstDetailItemPlaced,
            detailScrollState = detailScrollState,
            onSelectCategory = { category ->
                if (category != selectedCategory) pendingThemeFocusMode = null
                if (UpdaterInlinePanePolicy.shouldCloseOnExplicitNavigation(
                        isInlinePaneOpen = showInlineUpdaterPane,
                        targetSection = category,
                    )
                ) {
                    closeInlineUpdaterPane()
                }
                selectedCategory = category
                pendingMoveRightToPanel = true
            },
            onFocusCategory = { category ->
                if (UpdaterInlinePanePolicy.shouldAcceptAutoCategorySelection(
                        isInlinePaneOpen = settingsSubpaneGuardActive,
                    ) &&
                    category != selectedCategory
                ) {
                    pendingThemeFocusMode = null
                    selectedCategory = category
                }
            },
            onRightPanelFocusChange = { isRightPanelFocused = it },
            onOpenAndroidSettings = {
                if (!SystemIntentHelper.openSystemSettings(context)) {
                    onActionUnavailable()
                }
            },
            isInlineSubpaneOpen = showInlineUpdaterPane || showDebloatSheet,
            modifier = modifier.then(settingsBackPreviewModifier),
        ) {
            CompositionLocalProvider(
                LocalSettingsTopBarFocusRequester provides topBarSettingsFocusRequester,
                LocalSettingsActiveCategoryFocusRequester provides activeCategoryRequester,
                LocalSettingsCategoryTabsOnTop provides false,
                LocalSettingsInlineSubpaneOpen provides (showInlineUpdaterPane || showDebloatSheet),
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
            categoryFocusRequesters = effectiveCategoryFocusRequesters,
            topBarSettingsFocusRequester = topBarSettingsFocusRequester,
            activeCategoryRequester = activeCategoryRequester,
            rightPanelFirstItemRequester = rightPanelFirstItemRequester,
            firstDetailItemPlaced = firstDetailItemPlaced,
            detailScrollState = detailScrollState,
            onSelectCategory = { category ->
                if (category != selectedCategory) pendingThemeFocusMode = null
                if (UpdaterInlinePanePolicy.shouldCloseOnExplicitNavigation(
                        isInlinePaneOpen = showInlineUpdaterPane,
                        targetSection = category,
                    )
                ) {
                    closeInlineUpdaterPane()
                }
                selectedCategory = category
                pendingMoveRightToPanel = true
            },
            onFocusCategory = { category ->
                if (UpdaterInlinePanePolicy.shouldAcceptAutoCategorySelection(
                        isInlinePaneOpen = settingsSubpaneGuardActive,
                    ) &&
                    category != selectedCategory
                ) {
                    pendingThemeFocusMode = null
                    selectedCategory = category
                }
            },
            onRightPanelFocusChange = { isRightPanelFocused = it },
            onOpenAndroidSettings = {
                if (!SystemIntentHelper.openSystemSettings(context)) {
                    onActionUnavailable()
                }
            },
            isInlineSubpaneOpen = showInlineUpdaterPane || showDebloatSheet,
            modifier = modifier.then(settingsBackPreviewModifier),
        ) {
            CompositionLocalProvider(
                LocalSettingsTopBarFocusRequester provides topBarSettingsFocusRequester,
                LocalSettingsActiveCategoryFocusRequester provides activeCategoryRequester,
                LocalSettingsCategoryTabsOnTop provides false,
                LocalSettingsInlineSubpaneOpen provides (showInlineUpdaterPane || showDebloatSheet),
            ) {
                settingsPaneContent()
            }
        }
    } else if (scheme.profile.isNothing) {
        // Lote 2A — Nothing (Dot-Matrix Modular): Painel Técnico Modular Noite & Dia.
        NothingSettingsScreen(
            categories = visibleCategories,
            selectedCategory = selectedCategory,
            categoryFocusRequesters = effectiveCategoryFocusRequesters,
            topBarSettingsFocusRequester = topBarSettingsFocusRequester,
            activeCategoryRequester = activeCategoryRequester,
            rightPanelFirstItemRequester = rightPanelFirstItemRequester,
            firstDetailItemPlaced = firstDetailItemPlaced,
            detailScrollState = detailScrollState,
            onSelectCategory = { category ->
                if (category != selectedCategory) pendingThemeFocusMode = null
                if (UpdaterInlinePanePolicy.shouldCloseOnExplicitNavigation(
                        isInlinePaneOpen = showInlineUpdaterPane,
                        targetSection = category,
                    )
                ) {
                    closeInlineUpdaterPane()
                }
                selectedCategory = category
                pendingMoveRightToPanel = true
            },
            onFocusCategory = { category ->
                if (UpdaterInlinePanePolicy.shouldAcceptAutoCategorySelection(
                        isInlinePaneOpen = settingsSubpaneGuardActive,
                    ) &&
                    category != selectedCategory
                ) {
                    pendingThemeFocusMode = null
                    selectedCategory = category
                }
            },
            onRightPanelFocusChange = { isRightPanelFocused = it },
            onOpenAndroidSettings = {
                if (!SystemIntentHelper.openSystemSettings(context)) {
                    onActionUnavailable()
                }
            },
            isInlineSubpaneOpen = showInlineUpdaterPane || showDebloatSheet,
            modifier = modifier.then(settingsBackPreviewModifier),
        ) {
            CompositionLocalProvider(
                LocalSettingsTopBarFocusRequester provides topBarSettingsFocusRequester,
                LocalSettingsActiveCategoryFocusRequester provides activeCategoryRequester,
                LocalSettingsCategoryTabsOnTop provides true,
                LocalSettingsInlineSubpaneOpen provides (showInlineUpdaterPane || showDebloatSheet),
            ) {
                settingsPaneContent()
            }
        }
    }
    // Modais e Side-Sheets auxiliares
    if (showPrivacyPolicyDialog) {
        PrivacyPolicyDialog(
            onDismiss = { showPrivacyPolicyDialog = false },
            onClosedFocusRequester = aboutAnchorFocusRequester,
        )
    }

    if (showDonationDialog) {
        DonationDialog(
            onDismiss = { showDonationDialog = false },
            onClosedFocusRequester = donationAnchorFocusRequester,
        )
    }

    if (BuildConfig.ENABLE_COMPANION_BRIDGE && showDebloatSheet) {
        val debloatFirstFocus = remember { FocusRequester() }
        var debloatFirstItemPlaced by remember { mutableStateOf(false) }
        val bridgeSubtitle = stringResource(resolveBridgeSubtitleRes(uiState.debloatCapability))
        LaunchedEffect(debloatFirstItemPlaced) {
            if (debloatFirstItemPlaced) {
                runCatching { debloatFirstFocus.requestFocus() }
            }
        }
        if (scheme.profile.isNothing) {
            // Lote 2B — Nothing (Dot-Matrix Modular): painel técnico à direita para o Clean Debloat.
            NothingOverlayCardShell(
                title = stringResource(R.string.settings_acc_debloat_title),
                subtitle = bridgeSubtitle,
                onDismiss = {
                    showDebloatSheet = false
                },
                fillMaxSafeHeight = true,
                onClosedFocusRequester = bridgeAnchorFocusRequester,
            ) {
                CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                    debloatFeatureProvider.SettingsSectionEntry(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        firstItemFocusRequester = debloatFirstFocus,
                        backToLeftFocusRequester = FocusRequester.Cancel,
                        onOpenCompanion = {
                            lastCategoryReturnTarget = bridgeAnchorFocusRequester
                            showCompanionOverlay = true
                        },
                        onSystemPermissionUpdated = onRefreshSystemModules,
                        onFirstItemPlaced = { debloatFirstItemPlaced = true },
                        themeModeName = uiState.glassDayNightMode.storedValue,
                        languageTag = uiState.selectedLanguageTag,
                        ultraLight = uiState.visualConfig.ultraLightActive,
                    )
                }
            }
        } else if (scheme.profile.isGlass) {
            // Lote 2B — Glass (Apple tvOS): cartão flutuante à direita para o Clean Debloat.
            GlassOverlayCardShell(
                title = stringResource(R.string.settings_acc_debloat_title),
                subtitle = bridgeSubtitle,
                panelWidth = 500.dp,
                panelMaxWidth = 520.dp,
                onDismiss = {
                    showDebloatSheet = false
                },
                fillMaxSafeHeight = true,
                onClosedFocusRequester = bridgeAnchorFocusRequester,
            ) {
                CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                    debloatFeatureProvider.SettingsSectionEntry(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        firstItemFocusRequester = debloatFirstFocus,
                        backToLeftFocusRequester = FocusRequester.Cancel,
                        onOpenCompanion = {
                            lastCategoryReturnTarget = bridgeAnchorFocusRequester
                            showCompanionOverlay = true
                        },
                        onSystemPermissionUpdated = onRefreshSystemModules,
                        onFirstItemPlaced = { debloatFirstItemPlaced = true },
                        themeModeName = uiState.glassDayNightMode.storedValue,
                        languageTag = uiState.selectedLanguageTag,
                        ultraLight = uiState.visualConfig.ultraLightActive,
                    )
                }
            }
        } else {
        PureGSideSheet(
            title = stringResource(R.string.settings_acc_debloat_title),
            subtitle = bridgeSubtitle,
            onDismiss = {
                showDebloatSheet = false
            },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = bridgeAnchorFocusRequester,
        ) {
            CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                debloatFeatureProvider.SettingsSectionEntry(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    firstItemFocusRequester = debloatFirstFocus,
                    backToLeftFocusRequester = FocusRequester.Cancel,
                    onOpenCompanion = { showCompanionOverlay = true },
                    onSystemPermissionUpdated = onRefreshSystemModules,
                    onFirstItemPlaced = { debloatFirstItemPlaced = true },
                    themeModeName = uiState.glassDayNightMode.storedValue,
                    languageTag = uiState.selectedLanguageTag,
                    ultraLight = uiState.visualConfig.ultraLightActive,
                )
            }
        }
        }
    }

    if (showCustomPhotoQrDialog) {
        CustomPhotoQrDialog(
            serverState = customPhotoUploadState,
            onStartServer = onStartCustomPhotoUploadServer,
            onStopServer = onStopCustomPhotoUploadServer,
            onDismiss = { showCustomPhotoQrDialog = false },
            onApplied = {
                Toast.makeText(
                    context,
                    resources.getString(R.string.dw_custom_photo_applied_toast),
                    Toast.LENGTH_SHORT,
                ).show()
            },
            onClosedFocusRequester = if (uiState.dynamicWallpaperUiState.sourceMode == WallpaperSourceMode.CUSTOM_PHOTO) {
                customPhotoQrAnchorFocusRequester
            } else {
                activeCategoryRequester
            },
        )
    }

    if (showWeatherDialog) {
        val dynamicWallpaper = uiState.dynamicWallpaperUiState
        WeatherCityDialog(
            currentCity = dynamicWallpaper.cityName.ifBlank { uiState.weatherState.cityName },
            searchResults = dynamicWallpaper.citySearchResults,
            isSearching = dynamicWallpaper.isSearchingCities,
            searchError = dynamicWallpaper.citySearchError,
            onSearch = onDynamicWallpaperSearchCities,
            onClearSearch = onDynamicWallpaperClearCitySearch,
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
            onClosedFocusRequester = cityAnchorFocusRequester,
        )
    }

    if (showPersonalMessageUrlDialog) {
        PersonalMessageUrlDialog(
            currentUrl = personalMessageState.feedUrl,
            onClosedFocusRequester = personalMessageUrlAnchorFocusRequester,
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

    if (showLanguageDialog) {
        LanguageSelectorDialog(
            selectedLanguageTag = uiState.selectedLanguageTag,
            onSelectLanguage = { tag ->
                onLanguageChange(tag)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false },
            onClosedFocusRequester = languageAnchorFocusRequester,
        )
    }

    if (showRemoteRemapDialog) {
        RemoteRemapDialog(
            installedApps = uiState.allVisibleApps,
            isAccessibilityEnabled = uiState.homeButtonConfig.isServiceEnabledInSystem,
            onClosedFocusRequester = remoteRemapAnchorFocusRequester,
            onOpenAccessibilitySettings = {
                onAccessibilityDisclosureAccepted()
                if (!SystemIntentHelper.openAccessibilitySettings(context)) {
                    onActionUnavailable()
                }
            },
            onDismiss = {
                showRemoteRemapDialog = false
            },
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
            onOpenCompanion = {
                lastCategoryReturnTarget = homeButtonAnchorFocusRequester
                showCompanionOverlay = true
            },
            onDismiss = {
                showHomeButtonDialog = false
            },
            onDontShowAgain = null,
            onAccessibilityDisclosureDeclined = onAccessibilityDisclosureDeclined,
        )
    }

    if (showCompanionOverlay) {
        debloatFeatureProvider.CompanionOverlay(
            onDismiss = {
                showCompanionOverlay = false
            },
            onSystemPermissionUpdated = onRefreshSystemModules,
            themeModeName = uiState.glassDayNightMode.storedValue,
            languageTag = uiState.selectedLanguageTag,
            ultraLight = uiState.visualConfig.ultraLightActive,
        )
    }

    if (showRestoreStockDialog) {
        debloatFeatureProvider.RestoreStockLauncherDialog(
            onDismiss = {
                showRestoreStockDialog = false
            },
            onFallbackToSystemPicker = onRestoreStockLauncher,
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
            onClosedFocusRequester = tmdbAnchorFocusRequester,
        )
    }
}
