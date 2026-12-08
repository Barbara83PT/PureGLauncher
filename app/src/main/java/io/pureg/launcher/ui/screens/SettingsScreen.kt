package io.pureg.launcher.ui.screens

import android.os.Build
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.SelectableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.core.performance.MemoryProfileMode
import io.pureg.launcher.core.preferences.LauncherPreferences
import io.pureg.launcher.core.system.LocaleHelper
import io.pureg.launcher.core.system.SystemIntentHelper
import io.pureg.launcher.core.wallpaper.StaticWallpaperStyle
import io.pureg.launcher.feature.apps.AppIconRequest
import io.pureg.launcher.feature.apps.AppIconShape
import io.pureg.launcher.feature.apps.AppIconSize
import io.pureg.launcher.feature.debloat.DebloatFeatureProvider
import io.pureg.launcher.feature.dns.PrivateDnsLabels
import io.pureg.launcher.feature.dns.PrivateDnsMode
import io.pureg.launcher.feature.personalmessage.PersonalMessageSyncStatus
import io.pureg.launcher.feature.updater.UpdaterGateway
import io.pureg.launcher.feature.wallpaper.data.OpenMeteoClient
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.WallpaperPreviewOverride
import io.pureg.launcher.feature.wallpaper.ui.WallpaperSettingsScreen
import io.pureg.launcher.feature.watchnext.WatchNextPermissionSource
import io.pureg.launcher.feature.watchnext.WatchNextServiceSettingItem
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.SimklManualSyncState
import io.pureg.launcher.ui.about.AboutSettingsPane
import io.pureg.launcher.ui.components.FocusSelectionDebouncer
import io.pureg.launcher.ui.components.LanguageSelectorDialog
import io.pureg.launcher.ui.components.PersonalMessageUrlDialog
import io.pureg.launcher.ui.components.PrivateDnsDialog
import io.pureg.launcher.ui.components.PureGFilterChip
import io.pureg.launcher.ui.components.PureGSectionCard
import io.pureg.launcher.ui.components.PureGScreensaverOverlay
import io.pureg.launcher.ui.components.PureGStatusPill
import io.pureg.launcher.ui.components.PureGSwitch
import io.pureg.launcher.ui.components.RemoteRemapDialog
import io.pureg.launcher.ui.components.SettingsPanelHeader
import io.pureg.launcher.ui.components.SettingsVersionRow
import io.pureg.launcher.ui.components.WeatherCityDialog
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.components.autoSelectOnFocus
import io.pureg.launcher.ui.components.rememberFocusSelectionDebouncer
import io.pureg.launcher.ui.navigation.SettingsSection
import io.pureg.launcher.ui.theme.LiquidGlassVariant
import io.pureg.launcher.ui.theme.MaterialVariant
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.NothingDotDensity
import io.pureg.launcher.ui.theme.NothingVariant
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.chipShapeForTheme
import io.pureg.launcher.ui.theme.TvFocusDefaults

private data class SettingsCategoryMeta(
    @StringRes val labelRes: Int,
    @StringRes val subtitleRes: Int,
    @DrawableRes val iconRes: Int? = null,
    val iconVector: ImageVector? = null,
    val debloatOnly: Boolean = false,
)

private fun SettingsSection.meta(): SettingsCategoryMeta = when (this) {
    SettingsSection.APPEARANCE -> SettingsCategoryMeta(
        labelRes = R.string.settings_nav_appearance,
        subtitleRes = R.string.settings_menu_theme_title,
        iconRes = R.drawable.ic_apps_grid,
    )
    SettingsSection.BACKGROUND_LOCK -> SettingsCategoryMeta(
        labelRes = R.string.settings_nav_background_lock,
        subtitleRes = R.string.settings_nav_dynamic_wallpaper,
        iconRes = R.drawable.ic_wallpaper,
    )
    SettingsSection.WATCH_NEXT -> SettingsCategoryMeta(
        labelRes = R.string.settings_nav_watch_next,
        subtitleRes = R.string.settings_watch_next_hero_title,
        iconRes = R.drawable.ic_play_tv,
    )
    SettingsSection.PUREG_DEBLOAT -> SettingsCategoryMeta(
        labelRes = R.string.settings_nav_cleanyourtv,
        subtitleRes = R.string.settings_nav_cleanyourtv,
        iconRes = R.drawable.ic_shield_clean,
    )
    SettingsSection.SYSTEM_PERFORMANCE -> SettingsCategoryMeta(
        labelRes = R.string.settings_nav_system_perf,
        subtitleRes = R.string.settings_nav_system_perf,
        iconVector = Icons.Rounded.Settings,
    )
    SettingsSection.ABOUT_UPDATES -> SettingsCategoryMeta(
        labelRes = R.string.settings_nav_about_updates,
        subtitleRes = R.string.about_brand_tagline,
        iconVector = Icons.Rounded.Info,
    )
    SettingsSection.DEV_LAB -> SettingsCategoryMeta(
        labelRes = R.string.settings_nav_dev_lab,
        subtitleRes = R.string.settings_dev_lab_banner_desc,
        iconRes = R.drawable.ic_tv,
    )
}

private const val SETTINGS_CATEGORY_FOCUS_DEBOUNCE_MS = 45L

/** Chaves dos itens focáveis da secção "Continuar a Ver" das Definições. */
internal object WatchNextFocusKeys {
    const val HERO = "wn_hero_toggle"
    const val TMDB = "wn_tmdb_token"
    const val SIMKL_ACCOUNT = "wn_simkl_account"
    const val SIMKL_PLAYBACK_TARGET = "wn_simkl_playback_target"
    const val ACCESS = "wn_access"
    const val CHANNELS = "wn_channels"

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
 * O painel **tem** de ser um contentor rolável não-preguiçoso: numa lista preguiçosa os
 * cartões fora do viewport (Hero/TMDB/Simkl quando o foco desce até aos chips ou a
 * "Acesso a Continuar a Ver") são desmontados e CIMA deixa de ter alvo, prendendo o foco.
 */
internal object SettingsDetailPanePolicy {
    /** O painel direito usa Column + verticalScroll (nunca LazyColumn). */
    const val USES_EAGER_SCROLL_CONTAINER = true

    /** Só o primeiro item esconde o alvo de CIMA para a barra superior. */
    const val ONLY_FIRST_ITEM_CLIMBS_TO_TOP_BAR = true

    /**
     * Verdadeiro se o item pode saltar para a barra de navegação superior por CIMA.
     * Exclusivo do primeiro item da lista: nos restantes, CIMA fica com o item anterior.
     */
    fun canClimbToTopBar(item: WatchNextFocusItem): Boolean = item.isFirstItem
}

/**
 * Estrutura pura (testável) dos itens focáveis da secção "Continuar a Ver", pela ordem
 * vertical real: exatamente um item inicial ([WatchNextFocusKeys.HERO] — único autorizado
 * a saltar para a barra superior por CIMA) e exatamente um item final, para que a
 * navegação CIMA/BAIXO percorra a lista do primeiro ao último sem ficar presa nem cortada.
 */
internal fun buildWatchNextFocusItems(serviceCount: Int): List<WatchNextFocusItem> = buildList {
    add(WatchNextFocusItem(key = WatchNextFocusKeys.HERO, isFirstItem = true, isLastItem = false))
    add(WatchNextFocusItem(key = WatchNextFocusKeys.TMDB, isFirstItem = false, isLastItem = false))
    add(WatchNextFocusItem(key = WatchNextFocusKeys.SIMKL_ACCOUNT, isFirstItem = false, isLastItem = false))
    add(
        WatchNextFocusItem(
            key = WatchNextFocusKeys.SIMKL_PLAYBACK_TARGET,
            isFirstItem = false,
            isLastItem = false,
        ),
    )
    add(WatchNextFocusItem(key = WatchNextFocusKeys.ACCESS, isFirstItem = false, isLastItem = false))
    if (serviceCount > 0) {
        add(WatchNextFocusItem(key = WatchNextFocusKeys.CHANNELS, isFirstItem = false, isLastItem = false))
        repeat(serviceCount - 1) { index ->
            add(WatchNextFocusItem(key = WatchNextFocusKeys.service(index), isFirstItem = false, isLastItem = false))
        }
        add(
            WatchNextFocusItem(
                key = WatchNextFocusKeys.service(serviceCount - 1),
                isFirstItem = false,
                isLastItem = true,
            ),
        )
    } else {
        add(WatchNextFocusItem(key = WatchNextFocusKeys.CHANNELS, isFirstItem = false, isLastItem = true))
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
    onLiquidGlassToggle: (Boolean) -> Unit,
    onLiquidClockToggle: (Boolean) -> Unit,
    onMenuThemeModeChange: (MenuThemeMode) -> Unit,
    onMaterialVariantChange: (MaterialVariant) -> Unit = {},
    onNothingVariantChange: (NothingVariant) -> Unit = {},
    onNothingDotDensityChange: (NothingDotDensity) -> Unit = {},
    onNothingDotMatrixClockEnabled: (Boolean) -> Unit = {},
    onNothingMonoDirectInversion: (Boolean) -> Unit = {},
    onLiquidGlassVariantChange: (LiquidGlassVariant) -> Unit,
    onGlassDayNightModeChange: (io.pureg.launcher.ui.theme.GlassDayNightMode) -> Unit = {},
    onAppIconShapeChange: (AppIconShape) -> Unit,
    onAppIconSizeChange: (AppIconSize) -> Unit,
    onDominantIconAccentEnabled: (Boolean) -> Unit = {},
    onShowWidgetsTab: (Boolean) -> Unit = {},
    onMediaIslandEnabled: (Boolean) -> Unit = {},
    onTopBarVpnBadgeEnabled: (Boolean) -> Unit = {},
    onExpressiveFocusScaleEnabled: (Boolean) -> Unit = {},
    onStaticWallpaperStyle: (StaticWallpaperStyle) -> Unit = {},
    onWatchNextRequestPermission: () -> Unit,
    onWatchNextIncludeAppChannelsToggle: (Boolean) -> Unit,
    onShowWatchNextDiagnosticsToggle: (Boolean) -> Unit,
    onWatchNextServiceToggle: (String, Boolean) -> Unit,
    onContinueWatchingHeroToggle: (Boolean) -> Unit,
    onWatchNextBackdropEdgeToEdgeToggle: (Boolean) -> Unit = {},
    onWatchNextCardFormatChange: (io.pureg.launcher.feature.watchnext.WatchNextCardFormat) -> Unit = {},
    onTmdbReadAccessTokenSave: (String) -> Unit,
    onTmdbEnrichmentEnabled: (Boolean) -> Unit = {},
    onSimklAuthorized: (String) -> Unit,
    onSimklDisconnect: () -> Unit,
    onSimklPlaybackTargetChange: (io.pureg.launcher.feature.watchnext.SimklPlaybackTarget) -> Unit,
    onSimklSyncNow: () -> Unit = {},
    onClearSimklManualSyncState: () -> Unit = {},
    onAutoCheckUpdatesOnStartupToggle: (Boolean) -> Unit = {},
    updaterGateway: UpdaterGateway? = null,
    onConsumeSettingsNavigationTarget: () -> Unit,
    onLanguageChange: (String) -> Unit,
    onWeatherCityChange: (String) -> Unit,
    onDynamicWallpaperEnabledToggle: (Boolean) -> Unit,
    onDynamicWallpaperSkyOnlyHomeToggle: (Boolean) -> Unit,
    onDynamicWallpaperChristmasModeChange: (io.pureg.launcher.feature.wallpaper.domain.ChristmasWallpaperMode) -> Unit = {},
    onDynamicWallpaperRefreshNow: () -> Unit,
    onDynamicWallpaperSearchCities: (String) -> Unit,
    onDynamicWallpaperSelectCity: (OpenMeteoClient.GeocodingCity) -> Unit,
    onDynamicWallpaperSelectQuickCity: (String) -> Unit,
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
    var showRestoreStockDialog by remember { mutableStateOf(false) }
    var showUpdaterDialog by remember { mutableStateOf(false) }
    var showTmdbTokenDialog by remember { mutableStateOf(false) }
    var showSimklPinDialog by remember { mutableStateOf(false) }
    // Estado do updater para o botão inline "Atualizar". No flavor playStore é no-op puro.
    val updaterNotice = updaterGateway?.uiNotice?.collectAsStateWithLifecycle()?.value
    val updateAvailable = updaterNotice?.isUpdateAvailable == true
    val updateChecking = updaterNotice?.isChecking == true
    val onUpdateAction: () -> Unit = {
        val gateway = updaterGateway
        if (gateway == null || !gateway.isSupported) {
            showUpdaterDialog = true
        } else {
            gateway.triggerPrimaryUpdateAction()
        }
    }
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

    var selectedCategory by remember {
        mutableStateOf(uiState.settingsNavigationTarget?.section ?: SettingsSection.APPEARANCE)
    }
    var pendingMoveRightToPanel by remember {
        mutableStateOf(uiState.settingsNavigationTarget?.focusDetailPanel == true)
    }
    var firstDetailItemPlaced by remember(selectedCategory) { mutableStateOf(false) }
    var isRightPanelFocused by remember { mutableStateOf(false) }
    // No layout em 3 níveis verticais, a categoria ativa está sempre aberta com o conteúdo
    // imediatamente visível abaixo da barra horizontal de categorias.
    var categoryPanelOpen by remember { mutableStateOf(true) }
    var isSubmenuFocused by remember { mutableStateOf(false) }

    // Secções expansíveis (estilo Nuvio): 1.ª secção de cada categoria aberta desde o início.
    var openSections by remember {
        mutableStateOf(
            mapOf(
                SettingsSection.APPEARANCE to setOf("app-theme"),
                SettingsSection.BACKGROUND_LOCK to setOf("wp-engine"),
                SettingsSection.WATCH_NEXT to setOf("wn-hero"),
                SettingsSection.PUREG_DEBLOAT to setOf("db-bridge"),
                SettingsSection.SYSTEM_PERFORMANCE to setOf("sys-ram"),
                SettingsSection.DEV_LAB to setOf("dev-lab"),
                SettingsSection.ABOUT_UPDATES to setOf("ab-updates"),
            ),
        )
    }

    fun isSectionOpen(category: SettingsSection, sectionId: String): Boolean =
        sectionId in openSections[category].orEmpty()

    fun toggleSection(category: SettingsSection, sectionId: String) {
        val current = openSections[category].orEmpty()
        val next = if (sectionId in current) current - sectionId else current + sectionId
        openSections = openSections + (category to next)
    }

    val visibleCategories = remember {
        SettingsSection.entries.filter { section ->
            when (section) {
                SettingsSection.PUREG_DEBLOAT -> BuildConfig.ENABLE_COMPANION_BRIDGE
                SettingsSection.DEV_LAB -> BuildConfig.ENABLE_DEV_LAB
                else -> true
            }
        }
    }

    if (selectedCategory !in visibleCategories) {
        selectedCategory = visibleCategories.first()
    }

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
    val rightPanelFirstItemRequester = remember { FocusRequester() }
    val versionActionFocusRequester = remember { FocusRequester() }
    // Painel direito em Column rolável (não LazyColumn): todos os itens focáveis permanecem
    // compostos, pelo que o D-Pad sobe sempre até aos cartões do topo e o verticalScroll faz
    // bringIntoView automático. Uma lista preguiçosa desmontava Hero/TMDB/Simkl ao descer e
    // o CIMA deixava de ter alvo — o foco ficava preso nos chips/Acesso.
    val detailScrollState = rememberScrollState()
    // Bandeiras de foco D-Pad da secção "Continuar a Ver" (exatamente 1.º e último item):
    // garante subida fluida até aos cartões do topo sem saltar para a barra superior.
    val watchNextFocusByItem = remember(uiState.watchNextServices.size) {
        buildWatchNextFocusItems(serviceCount = uiState.watchNextServices.size)
            .associateBy { it.key }
    }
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
        showRestoreStockDialog ||
        showUpdaterDialog ||
        showTmdbTokenDialog ||
        showSimklPinDialog ||
        uiState.dynamicWallpaperUiState.isFullScreenPreview

    // 1.º «Voltar atrás» nos submenus regressa à categoria ativa na barra lateral esquerda;
    // 2.º «Voltar atrás» (com foco já na barra lateral) sai das Definições pelo BackHandler principal.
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
        if (target.section in visibleCategories) {
            selectedCategory = target.section
            if (target.section == SettingsSection.WATCH_NEXT && target.focusDetailPanel) {
                val cur = openSections[SettingsSection.WATCH_NEXT].orEmpty()
                openSections = openSections + (SettingsSection.WATCH_NEXT to (cur + "wn-services"))
            }
            pendingMoveRightToPanel = target.focusDetailPanel
            runCatching { categoryFocusRequesters.getValue(target.section).requestFocus() }
        }
        onConsumeSettingsNavigationTarget()
    }

    LaunchedEffect(selectedCategory) {
        detailScrollState.scrollTo(0)
    }

    LaunchedEffect(selectedCategory, pendingMoveRightToPanel, firstDetailItemPlaced) {
        if (pendingMoveRightToPanel && firstDetailItemPlaced) {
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
    val versionBadgeText = "$editionLabel · v${BuildConfig.VERSION_NAME}"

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

    val dreamConfig = uiState.screensaverConfig
    val dreamSubtitle = if (dreamConfig.isSelectedInSystem) {
        stringResource(R.string.screensaver_status_selected, dreamConfig.enabledElementCount)
    } else {
        stringResource(R.string.screensaver_status_not_selected, dreamConfig.enabledElementCount)
    }

    // Dentro do cartão de conteúdo, CIMA no 1.º item sobe SEMPRE para a categoria ativa
    // na barra horizontal das Definições (e daí sobe para o ícone Definições na barra superior).
    CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides activeCategoryRequester) {
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PureGTokens.Scrim.copy(alpha = 0.28f)),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp, vertical = 27.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ------------------------------------ NÍVEL 1: BARRA HORIZONTAL DE CATEGORIAS
            androidx.compose.foundation.lazy.LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .focusGroup(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(
                    count = visibleCategories.size,
                    key = { index -> visibleCategories[index].name },
                ) { index ->
                    val category = visibleCategories[index]
                    val isSelected = selectedCategory == category
                    val categoryMeta = category.meta()
                    PureGFilterChip(
                        label = stringResource(categoryMeta.labelRes),
                        selected = isSelected,
                        onClick = {
                            selectedCategory = category
                            categoryPanelOpen = true
                            runCatching { rightPanelFirstItemRequester.requestFocus() }
                        },
                        modifier = Modifier
                            .focusRequester(categoryFocusRequesters.getValue(category))
                            .autoSelectOnFocus(
                                debouncer = categoryDebouncer,
                                key = category,
                                isSelected = isSelected,
                                onSelect = {
                                    selectedCategory = category
                                    categoryPanelOpen = true
                                },
                            )
                            .focusProperties {
                                if (topBarSettingsFocusRequester != null) {
                                    up = topBarSettingsFocusRequester
                                }
                                down = rightPanelFirstItemRequester
                                applyHorizontalFocus(
                                    layoutDirection = layoutDirection,
                                    start = if (index == 0) FocusRequester.Cancel else null,
                                    end = if (index == visibleCategories.lastIndex) FocusRequester.Cancel else null,
                                )
                            },
                    )
                }
            }

            // ---------------------------- NÍVEL 2: CABEÇALHO DA CATEGORIA + ESTADO/ATUALIZAR
            val activeThemeLabel = when (uiState.menuThemeMode) {
                MenuThemeMode.GOOGLE_TV -> {
                    val varLabel = when (uiState.materialVariant) {
                        MaterialVariant.TONAL -> stringResource(R.string.settings_material_variant_tonal)
                        MaterialVariant.EXPRESSIVE -> stringResource(R.string.settings_material_variant_expressive)
                        MaterialVariant.OLED -> stringResource(R.string.settings_material_variant_oled)
                    }
                    val modeLabel = stringResource(
                        if (uiState.dayPeriod == DayPeriod.DAY) R.string.dw_period_day else R.string.dw_period_night,
                    )
                    "${stringResource(R.string.settings_menu_theme_google_tv)} · $varLabel · $modeLabel"
                }
                MenuThemeMode.LIQUID_GLASS -> {
                    val varLabel = when (uiState.liquidGlassVariant) {
                        LiquidGlassVariant.MONOCHROME_ADAPTIVE -> stringResource(R.string.settings_glass_variant_monochrome)
                        LiquidGlassVariant.CLEAR_GLASS -> stringResource(R.string.settings_glass_variant_cristal)
                        LiquidGlassVariant.OBSIDIAN_ORIGINAL -> stringResource(R.string.settings_glass_variant_prisma)
                    }
                    "${stringResource(R.string.settings_menu_theme_liquid_glass)} · $varLabel"
                }
                MenuThemeMode.NOTHING_OS -> {
                    val varLabel = when (uiState.nothingVariant) {
                        NothingVariant.DOT -> stringResource(R.string.settings_nothing_variant_dot)
                        NothingVariant.GLYPH -> stringResource(R.string.settings_nothing_variant_glyph)
                        NothingVariant.MONO -> stringResource(R.string.settings_nothing_variant_mono)
                    }
                    val modeLabel = stringResource(
                        if (uiState.dayPeriod == DayPeriod.DAY) R.string.dw_period_day else R.string.dw_period_night,
                    )
                    "${stringResource(R.string.settings_menu_theme_nothing_os)} · $varLabel · $modeLabel"
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(selectedCategory.meta().labelRes),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 26.sp,
                            shadow = PureGTokens.TextShadow,
                        ),
                        color = PureGTokens.WallpaperText,
                        maxLines = 2,
                    )
                    Text(
                        text = stringResource(selectedCategory.meta().subtitleRes),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            shadow = PureGTokens.TextShadow,
                        ),
                        color = PureGTokens.WallpaperTextMuted,
                        maxLines = 2,
                    )
                }

                PureGStatusPill(
                    text = activeThemeLabel,
                    containerColor = PureGTokens.SurfaceElevated,
                    contentColor = PureGTokens.TextIce,
                )

                SettingsVersionRow(
                    versionText = versionBadgeText,
                    updateAvailable = updateAvailable,
                    isChecking = updateChecking,
                    onAction = onUpdateAction,
                    actionFocusRequester = versionActionFocusRequester,
                    upFocusRequester = activeCategoryRequester,
                    downFocusRequester = rightPanelFirstItemRequester,
                    leftFocusRequester = rightPanelFirstItemRequester,
                    modifier = Modifier.widthIn(min = 260.dp, max = 380.dp),
                )
            }

            // ------------------------------ NÍVEL 3: CARTÃO PRINCIPAL ÚNICO A TODA A LARGURA
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(bottom = 8.dp),
                shape = MaterialTheme.shapes.large,
                colors = SurfaceDefaults.colors(
                    containerColor = PureGTokens.SurfacePanelScrim,
                    contentColor = PureGTokens.OnSurface,
                ),
                border = Border(BorderStroke(1.dp, PureGTokens.BorderStrong), shape = MaterialTheme.shapes.large),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .focusGroup()
                        .onFocusChanged { focusState ->
                            isSubmenuFocused = focusState.hasFocus
                            isRightPanelFocused = focusState.hasFocus
                        },
                ) {
            if (selectedCategory == SettingsSection.PUREG_DEBLOAT) {
                val dbOpen = isSectionOpen(SettingsSection.PUREG_DEBLOAT, "db-bridge")
                SettingsAccordionSection(
                    title = stringResource(R.string.settings_acc_debloat_title),
                    description = stringResource(R.string.settings_acc_debloat_desc),
                    summary = stringResource(R.string.settings_summary_bridge_ready),
                    isOpen = dbOpen,
                    onToggle = { toggleSection(SettingsSection.PUREG_DEBLOAT, "db-bridge") },
                    iconRes = R.drawable.ic_shield_clean,
                    modifier = if (dbOpen) Modifier.weight(1f) else Modifier,
                    headerModifier = Modifier.settingsRightPanelItemFocus(
                        isFirstItem = true,
                        isLastItem = !dbOpen,
                        rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                        activeCategoryRequester = activeCategoryRequester,
                        onFirstItemPlaced = { firstDetailItemPlaced = true },
                    ),
                ) {
                    val innerDebloatRequester = remember { FocusRequester() }
                    CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                        debloatFeatureProvider.SettingsSectionEntry(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            firstItemFocusRequester = innerDebloatRequester,
                            backToLeftFocusRequester = activeCategoryRequester,
                            onOpenCompanion = { showCompanionOverlay = true },
                            onSystemPermissionUpdated = onRefreshSystemModules,
                            onFirstItemPlaced = {},
                            themeModeName = uiState.menuThemeMode.name,
                            languageTag = uiState.selectedLanguageTag,
                            ultraLight = uiState.visualConfig.ultraLightActive,
                        )
                    }
                }
            } else if (selectedCategory == SettingsSection.DEV_LAB && BuildConfig.ENABLE_DEV_LAB) {
                val devOpen = isSectionOpen(SettingsSection.DEV_LAB, "dev-lab")
                SettingsAccordionSection(
                    title = stringResource(R.string.settings_nav_dev_lab),
                    description = stringResource(R.string.settings_dev_lab_banner_desc),
                    summary = BuildConfig.EDITION_NAME,
                    isOpen = devOpen,
                    onToggle = { toggleSection(SettingsSection.DEV_LAB, "dev-lab") },
                    iconRes = R.drawable.ic_tv,
                    modifier = if (devOpen) Modifier.weight(1f) else Modifier,
                    headerModifier = Modifier.settingsRightPanelItemFocus(
                        isFirstItem = true,
                        isLastItem = !devOpen,
                        rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                        activeCategoryRequester = activeCategoryRequester,
                        onFirstItemPlaced = { firstDetailItemPlaced = true },
                    ),
                ) {
                    val innerDevRequester = remember { FocusRequester() }
                    DevLabSettingsPane(
                        uiState = uiState,
                        firstItemFocusRequester = innerDevRequester,
                        backToLeftFocusRequester = activeCategoryRequester,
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
                            .fillMaxWidth()
                            .weight(1f),
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(detailScrollState)
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (selectedCategory) {
                        SettingsSection.PUREG_DEBLOAT, SettingsSection.DEV_LAB -> Unit

                        SettingsSection.ABOUT_UPDATES -> {
                            val updatesOpen = isSectionOpen(SettingsSection.ABOUT_UPDATES, "ab-updates")
                            SettingsAccordionSection(
                                title = stringResource(R.string.settings_acc_updates_title),
                                description = stringResource(R.string.settings_acc_updates_desc),
                                summary = "v${BuildConfig.VERSION_NAME}",
                                isOpen = updatesOpen,
                                onToggle = { toggleSection(SettingsSection.ABOUT_UPDATES, "ab-updates") },
                                iconVector = Icons.Rounded.Info,
                                headerModifier = Modifier
                                    .settingsRightPanelItemFocus(
                                        isFirstItem = true,
                                        isLastItem = false,
                                        rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                                        activeCategoryRequester = activeCategoryRequester,
                                        isLastHorizontalChip = false,
                                        onFirstItemPlaced = { firstDetailItemPlaced = true },
                                    )
                                    .focusProperties {
                                        applyHorizontalFocus(
                                            layoutDirection = layoutDirection,
                                            end = versionActionFocusRequester,
                                        )
                                    },
                            ) {
                                CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                                    SettingsInfoCard(
                                        title = editionLabel,
                                        description = stringResource(
                                            R.string.updater_current_version_format,
                                            "v${BuildConfig.VERSION_NAME}",
                                        ),
                                        iconVector = Icons.Rounded.Info,
                                    )
                                    if (BuildConfig.ENABLE_GITHUB_UPDATER) {
                                        SettingsActionCard(
                                            title = stringResource(R.string.settings_updater_title),
                                            subtitle = stringResource(R.string.settings_updater_desc),
                                            iconVector = Icons.Rounded.Refresh,
                                            accentColor = if (updateAvailable) PureGColors.Secondary else PureGColors.Primary,
                                            trailingBadge = when {
                                                updateChecking -> stringResource(R.string.settings_update_checking)
                                                updateAvailable -> stringResource(R.string.settings_update_action)
                                                else -> "v${BuildConfig.VERSION_NAME}"
                                            },
                                            onClick = { showUpdaterDialog = true },
                                            modifier = Modifier.settingsRightPanelItemFocus(
                                                isFirstItem = false,
                                                isLastItem = false,
                                                rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                                                activeCategoryRequester = activeCategoryRequester,
                                            ),
                                        )
                                        SettingsToggleCard(
                                            title = stringResource(R.string.settings_auto_update_check_title),
                                            subtitle = stringResource(R.string.settings_auto_update_check_desc),
                                            checked = uiState.autoCheckUpdatesOnStartup,
                                            onCheckedChange = onAutoCheckUpdatesOnStartupToggle,
                                            iconRes = R.drawable.ic_refresh,
                                        )
                                    }
                                }
                            }

                            val creditsOpen = isSectionOpen(SettingsSection.ABOUT_UPDATES, "ab-credits")
                            SettingsAccordionSection(
                                title = stringResource(R.string.settings_acc_credits_title),
                                description = stringResource(R.string.settings_acc_credits_desc),
                                summary = stringResource(R.string.app_name),
                                isOpen = creditsOpen,
                                onToggle = { toggleSection(SettingsSection.ABOUT_UPDATES, "ab-credits") },
                                iconRes = R.drawable.ic_tv,
                                headerModifier = Modifier.settingsRightPanelItemFocus(
                                    isFirstItem = false,
                                    isLastItem = !creditsOpen,
                                    rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                                    activeCategoryRequester = activeCategoryRequester,
                                ),
                            ) {
                                val innerAboutRequester = remember { FocusRequester() }
                                CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                                    AboutSettingsPane(
                                        editionLabel = editionLabel,
                                        firstItemFocusRequester = innerAboutRequester,
                                        backToLeftFocusRequester = versionActionFocusRequester,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(340.dp),
                                    )
                                }
                            }
                        }

                        SettingsSection.APPEARANCE -> {
                            val dummyFirstRequester = remember { FocusRequester() }
                            val lumSummary = when (uiState.glassDayNightMode) {
                                io.pureg.launcher.ui.theme.GlassDayNightMode.AUTO -> stringResource(
                                    R.string.settings_glass_day_night_auto,
                                )
                                io.pureg.launcher.ui.theme.GlassDayNightMode.DAY -> stringResource(
                                    R.string.settings_glass_day_night_day,
                                )
                                io.pureg.launcher.ui.theme.GlassDayNightMode.NIGHT -> stringResource(
                                    R.string.settings_glass_day_night_night,
                                )
                            }
                            val themeOpen = isSectionOpen(SettingsSection.APPEARANCE, "app-theme")
                            SettingsAccordionSection(
                                title = stringResource(R.string.settings_acc_theme_title),
                                description = stringResource(R.string.settings_acc_theme_desc),
                                summary = lumSummary,
                                isOpen = themeOpen,
                                onToggle = { toggleSection(SettingsSection.APPEARANCE, "app-theme") },
                                iconRes = R.drawable.ic_apps_grid,
                                headerModifier = Modifier.settingsRightPanelItemFocus(
                                    isFirstItem = true,
                                    isLastItem = false,
                                    rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                                    activeCategoryRequester = activeCategoryRequester,
                                    onFirstItemPlaced = { firstDetailItemPlaced = true },
                                ),
                            ) {
                                CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                                    SettingsChipSelectorRow(
                                        title = stringResource(R.string.settings_menu_theme_title),
                                        options = MenuThemeMode.entries,
                                        selectedOption = uiState.menuThemeMode,
                                        keySelector = { it.storedValue },
                                        labelProvider = { mode ->
                                            when (mode) {
                                                MenuThemeMode.GOOGLE_TV -> stringResource(R.string.settings_menu_theme_google_tv)
                                                MenuThemeMode.LIQUID_GLASS -> stringResource(R.string.settings_menu_theme_liquid_glass)
                                                MenuThemeMode.NOTHING_OS -> stringResource(R.string.settings_menu_theme_nothing_os)
                                            }
                                        },
                                        onSelect = onMenuThemeModeChange,
                                        isFirstRow = false,
                                        isLastRow = false,
                                        rightPanelFirstItemRequester = dummyFirstRequester,
                                        activeCategoryRequester = activeCategoryRequester,
                                    )
                                    if (uiState.menuThemeMode == MenuThemeMode.GOOGLE_TV) {
                                        SettingsMaterialVariantSelectorRow(
                                            title = stringResource(R.string.settings_material_variant_title),
                                            selectedVariant = uiState.materialVariant,
                                            onSelect = onMaterialVariantChange,
                                            isFirstRow = false,
                                            isLastRow = false,
                                            rightPanelFirstItemRequester = dummyFirstRequester,
                                            activeCategoryRequester = activeCategoryRequester,
                                        )
                                    }
                                    if (uiState.menuThemeMode == MenuThemeMode.NOTHING_OS) {
                                        SettingsNothingVariantSelectorRow(
                                            title = stringResource(R.string.settings_nothing_variant_title),
                                            selectedVariant = uiState.nothingVariant,
                                            onSelect = onNothingVariantChange,
                                            isFirstRow = false,
                                            isLastRow = false,
                                            rightPanelFirstItemRequester = dummyFirstRequester,
                                            activeCategoryRequester = activeCategoryRequester,
                                        )
                                    }
                                    if (uiState.menuThemeMode == MenuThemeMode.LIQUID_GLASS) {
                                        SettingsChipSelectorRow(
                                            title = stringResource(R.string.settings_glass_variant_title),
                                            options = LiquidGlassVariant.entries,
                                            selectedOption = uiState.liquidGlassVariant,
                                            keySelector = { it.storedValue },
                                            labelProvider = { variant ->
                                                when (variant) {
                                                    LiquidGlassVariant.MONOCHROME_ADAPTIVE ->
                                                        stringResource(R.string.settings_glass_variant_monochrome)
                                                    LiquidGlassVariant.CLEAR_GLASS ->
                                                        stringResource(R.string.settings_glass_variant_cristal)
                                                    LiquidGlassVariant.OBSIDIAN_ORIGINAL ->
                                                        stringResource(R.string.settings_glass_variant_prisma)
                                                }
                                            },
                                            onSelect = onLiquidGlassVariantChange,
                                            isFirstRow = false,
                                            isLastRow = false,
                                            rightPanelFirstItemRequester = dummyFirstRequester,
                                            activeCategoryRequester = activeCategoryRequester,
                                        )
                                    }
                                    SettingsChipSelectorRow(
                                        title = stringResource(R.string.settings_glass_day_night_title),
                                        options = io.pureg.launcher.ui.theme.GlassDayNightMode.entries,
                                        selectedOption = uiState.glassDayNightMode,
                                        keySelector = { it.storedValue },
                                        labelProvider = { mode ->
                                            when (mode) {
                                                io.pureg.launcher.ui.theme.GlassDayNightMode.AUTO ->
                                                    stringResource(R.string.settings_glass_day_night_auto)
                                                io.pureg.launcher.ui.theme.GlassDayNightMode.DAY ->
                                                    stringResource(R.string.settings_glass_day_night_day)
                                                io.pureg.launcher.ui.theme.GlassDayNightMode.NIGHT ->
                                                    stringResource(R.string.settings_glass_day_night_night)
                                            }
                                        },
                                        onSelect = onGlassDayNightModeChange,
                                        isFirstRow = false,
                                        isLastRow = false,
                                        rightPanelFirstItemRequester = dummyFirstRequester,
                                        activeCategoryRequester = activeCategoryRequester,
                                    )
                                }
                            }

                            if (uiState.menuThemeMode == MenuThemeMode.NOTHING_OS) {
                                val nothingMatrixOpen = isSectionOpen(SettingsSection.APPEARANCE, "app-nothing-matrix")
                                SettingsAccordionSection(
                                    title = stringResource(R.string.settings_acc_nothing_matrix_title),
                                    description = stringResource(R.string.settings_acc_nothing_matrix_desc),
                                    summary = stringResource(uiState.nothingDotDensity.labelRes),
                                    isOpen = nothingMatrixOpen,
                                    onToggle = { toggleSection(SettingsSection.APPEARANCE, "app-nothing-matrix") },
                                    iconRes = R.drawable.ic_apps_grid,
                                ) {
                                    CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                                        SettingsChipSelectorRow(
                                            title = stringResource(R.string.settings_nothing_density_title),
                                            options = NothingDotDensity.entries,
                                            selectedOption = uiState.nothingDotDensity,
                                            keySelector = { it.storedValue },
                                            labelProvider = { stringResource(it.labelRes) },
                                            onSelect = onNothingDotDensityChange,
                                            isFirstRow = false,
                                            isLastRow = false,
                                            rightPanelFirstItemRequester = dummyFirstRequester,
                                            activeCategoryRequester = activeCategoryRequester,
                                        )
                                        SettingsToggleCard(
                                            title = stringResource(R.string.settings_nothing_dot_clock_title),
                                            subtitle = stringResource(R.string.settings_nothing_dot_clock_desc),
                                            checked = uiState.nothingDotMatrixClockEnabled,
                                            onCheckedChange = onNothingDotMatrixClockEnabled,
                                            iconRes = R.drawable.ic_screensaver,
                                        )
                                    }
                                }
                            }

                            val iconsOpen = isSectionOpen(SettingsSection.APPEARANCE, "app-icons")
                            val iconsSummary = "${stringResource(uiState.appIconShape.labelRes)} · ${stringResource(uiState.appIconSize.labelRes)}"
                            SettingsAccordionSection(
                                title = stringResource(R.string.settings_acc_icons_title),
                                description = stringResource(R.string.settings_acc_icons_desc),
                                summary = iconsSummary,
                                isOpen = iconsOpen,
                                onToggle = { toggleSection(SettingsSection.APPEARANCE, "app-icons") },
                                iconRes = R.drawable.ic_apps_grid,
                            ) {
                                CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                                    SettingsChipSelectorRow(
                                        title = stringResource(R.string.settings_icon_shape_title),
                                        options = AppIconShape.entries,
                                        selectedOption = uiState.appIconShape,
                                        keySelector = { it.name },
                                        labelProvider = { stringResource(it.labelRes) },
                                        onSelect = onAppIconShapeChange,
                                        isFirstRow = false,
                                        isLastRow = false,
                                        rightPanelFirstItemRequester = dummyFirstRequester,
                                        activeCategoryRequester = activeCategoryRequester,
                                    )
                                    SettingsChipSelectorRow(
                                        title = stringResource(R.string.settings_icon_size_title),
                                        options = AppIconSize.entries,
                                        selectedOption = uiState.appIconSize,
                                        keySelector = { it.name },
                                        labelProvider = { stringResource(it.labelRes) },
                                        onSelect = onAppIconSizeChange,
                                        isFirstRow = false,
                                        isLastRow = false,
                                        rightPanelFirstItemRequester = dummyFirstRequester,
                                        activeCategoryRequester = activeCategoryRequester,
                                    )
                                    SettingsToggleCard(
                                        title = stringResource(R.string.settings_dominant_icon_accent_title),
                                        subtitle = stringResource(R.string.settings_dominant_icon_accent_desc),
                                        checked = uiState.dominantIconAccentEnabled,
                                        onCheckedChange = onDominantIconAccentEnabled,
                                        iconRes = R.drawable.ic_apps_grid,
                                    )
                                }
                            }

                            val topbarOpen = isSectionOpen(SettingsSection.APPEARANCE, "app-topbar")
                            SettingsAccordionSection(
                                title = stringResource(R.string.settings_acc_topbar_title),
                                description = stringResource(R.string.settings_acc_topbar_desc),
                                summary = stringResource(
                                    if (uiState.mediaIslandEnabled) {
                                        R.string.settings_summary_island_active
                                    } else {
                                        R.string.settings_summary_minimal
                                    },
                                ),
                                isOpen = topbarOpen,
                                onToggle = { toggleSection(SettingsSection.APPEARANCE, "app-topbar") },
                                iconRes = R.drawable.ic_tv,
                            ) {
                                CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                                    SettingsToggleCard(
                                        title = stringResource(R.string.settings_show_widgets_tab_title),
                                        subtitle = stringResource(R.string.settings_show_widgets_tab_desc),
                                        checked = uiState.showWidgetsTab,
                                        onCheckedChange = onShowWidgetsTab,
                                        iconRes = R.drawable.ic_apps_grid,
                                    )
                                    SettingsToggleCard(
                                        title = stringResource(R.string.settings_media_island_title),
                                        subtitle = stringResource(R.string.settings_media_island_desc),
                                        checked = uiState.mediaIslandEnabled,
                                        onCheckedChange = onMediaIslandEnabled,
                                        iconRes = R.drawable.ic_music_note,
                                    )
                                    SettingsToggleCard(
                                        title = stringResource(R.string.settings_topbar_vpn_badge_title),
                                        subtitle = stringResource(R.string.settings_topbar_vpn_badge_desc),
                                        checked = uiState.topBarVpnBadgeEnabled,
                                        onCheckedChange = onTopBarVpnBadgeEnabled,
                                        iconRes = R.drawable.ic_dns,
                                    )
                                }
                            }

                            val motionOpen = isSectionOpen(SettingsSection.APPEARANCE, "app-motion")
                            SettingsAccordionSection(
                                title = stringResource(R.string.settings_acc_motion_title),
                                description = stringResource(R.string.settings_acc_motion_desc),
                                summary = stringResource(
                                    if (uiState.expressiveFocusScaleEnabled) {
                                        R.string.settings_summary_marked_scale
                                    } else {
                                        R.string.settings_summary_subtle_scale
                                    },
                                ),
                                isOpen = motionOpen,
                                onToggle = { toggleSection(SettingsSection.APPEARANCE, "app-motion") },
                                iconRes = R.drawable.ic_remote,
                            ) {
                                CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                                    if (uiState.menuThemeMode == MenuThemeMode.NOTHING_OS) {
                                        SettingsToggleCard(
                                            title = stringResource(R.string.settings_nothing_mono_invert_title),
                                            subtitle = stringResource(R.string.settings_nothing_mono_invert_desc),
                                            checked = uiState.nothingMonoDirectInversion,
                                            onCheckedChange = onNothingMonoDirectInversion,
                                            iconRes = R.drawable.ic_remote,
                                        )
                                    }
                                    SettingsToggleCard(
                                        title = stringResource(R.string.settings_expressive_focus_scale_title),
                                        subtitle = stringResource(R.string.settings_expressive_focus_scale_desc),
                                        checked = uiState.expressiveFocusScaleEnabled,
                                        onCheckedChange = onExpressiveFocusScaleEnabled,
                                        iconRes = R.drawable.ic_remote,
                                    )
                                }
                            }

                            val pmOpen = isSectionOpen(SettingsSection.APPEARANCE, "app-personal-msg")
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
                            SettingsAccordionSection(
                                title = stringResource(R.string.settings_section_personal_message),
                                description = stringResource(R.string.settings_acc_personal_msg_desc),
                                summary = stringResource(
                                    if (personalMessageState.isEnabled) R.string.common_active else R.string.common_disabled,
                                ),
                                isOpen = pmOpen,
                                onToggle = { toggleSection(SettingsSection.APPEARANCE, "app-personal-msg") },
                                iconRes = R.drawable.ic_message_envelope,
                                headerModifier = Modifier.settingsRightPanelItemFocus(
                                    isFirstItem = false,
                                    isLastItem = !pmOpen,
                                    rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                                    activeCategoryRequester = activeCategoryRequester,
                                ),
                            ) {
                                CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                                    SettingsToggleCard(
                                        title = stringResource(R.string.settings_personal_message_title),
                                        subtitle = pmSubtitle,
                                        checked = personalMessageState.isEnabled,
                                        onCheckedChange = onPersonalMessageEnabledToggle,
                                        iconRes = R.drawable.ic_message_envelope,
                                        modifier = Modifier.settingsRightPanelItemFocus(
                                            isFirstItem = false,
                                            isLastItem = !personalMessageState.isEnabled,
                                            rightPanelFirstItemRequester = dummyFirstRequester,
                                            activeCategoryRequester = activeCategoryRequester,
                                        ),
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
                                            accentColor = if (hasUrl) PureGColors.Secondary else PureGColors.Primary,
                                            trailingBadge = if (hasUrl) stringResource(R.string.common_active) else null,
                                            onClick = { showPersonalMessageUrlDialog = true },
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

                        SettingsSection.BACKGROUND_LOCK -> {
                            val dummyFirstRequester = remember { FocusRequester() }
                            val wpOpen = isSectionOpen(SettingsSection.BACKGROUND_LOCK, "wp-engine")
                            val wpSummary = if (uiState.dynamicWallpaperUiState.isEnabled) {
                                stringResource(R.string.settings_summary_dynamic_sky)
                            } else {
                                stringResource(uiState.staticWallpaperStyle.labelRes)
                            }
                            SettingsAccordionSection(
                                title = stringResource(R.string.settings_nav_dynamic_wallpaper),
                                description = stringResource(R.string.settings_acc_wp_engine_desc),
                                summary = wpSummary,
                                isOpen = wpOpen,
                                onToggle = { toggleSection(SettingsSection.BACKGROUND_LOCK, "wp-engine") },
                                iconRes = R.drawable.ic_wallpaper,
                                headerModifier = Modifier.settingsRightPanelItemFocus(
                                    isFirstItem = true,
                                    isLastItem = false,
                                    rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                                    activeCategoryRequester = activeCategoryRequester,
                                    onFirstItemPlaced = { firstDetailItemPlaced = true },
                                ),
                            ) {
                                CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                                    WallpaperSettingsScreen(
                                        uiState = uiState.dynamicWallpaperUiState,
                                        firstItemFocusRequester = dummyFirstRequester,
                                        backToLeftFocusRequester = activeCategoryRequester,
                                        onToggleEnabled = onDynamicWallpaperEnabledToggle,
                                        onToggleSkyOnlyHome = onDynamicWallpaperSkyOnlyHomeToggle,
                                        onChristmasModeChange = onDynamicWallpaperChristmasModeChange,
                                        onOpenCityPicker = { showWeatherDialog = true },
                                        onRefreshNow = onDynamicWallpaperRefreshNow,
                                        onUpdatePreviewOverride = onDynamicWallpaperPreviewChange,
                                        onResetPreviewOverride = onDynamicWallpaperResetPreview,
                                        onEnterFullScreenPreview = onDynamicWallpaperEnterFullScreen,
                                        modifier = Modifier.fillMaxWidth(),
                                        onFirstItemPlaced = {},
                                        embedInParentScroll = true,
                                    )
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
                                }
                            }

                            val dreamOpen = isSectionOpen(SettingsSection.BACKGROUND_LOCK, "wp-dream")
                            SettingsAccordionSection(
                                title = stringResource(R.string.settings_acc_dream_title),
                                description = stringResource(R.string.settings_acc_dream_desc),
                                summary = if (dreamConfig.isSelectedInSystem) {
                                    stringResource(R.string.common_active)
                                } else {
                                    "${dreamConfig.enabledElementCount}/4"
                                },
                                isOpen = dreamOpen,
                                onToggle = { toggleSection(SettingsSection.BACKGROUND_LOCK, "wp-dream") },
                                iconRes = R.drawable.ic_screensaver,
                                headerModifier = Modifier.settingsRightPanelItemFocus(
                                    isFirstItem = false,
                                    isLastItem = !dreamOpen,
                                    rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                                    activeCategoryRequester = activeCategoryRequester,
                                ),
                            ) {
                                CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                                    val showSetDefaultDream = uiState.privateDnsState.hasWriteSecureSettings &&
                                        !dreamConfig.isSelectedInSystem
                                    if (showSetDefaultDream) {
                                        SettingsActionCard(
                                            title = stringResource(R.string.screensaver_set_default_now),
                                            subtitle = dreamSubtitle,
                                            iconRes = R.drawable.ic_screensaver,
                                            accentColor = PureGColors.Secondary,
                                            onClick = onSetAsSystemDream,
                                        )
                                    }
                                    SettingsActionCard(
                                        title = stringResource(R.string.settings_lock_android_action_title),
                                        subtitle = stringResource(R.string.settings_lock_android_action_desc),
                                        iconRes = R.drawable.ic_screensaver,
                                        accentColor = if (dreamConfig.isSelectedInSystem) {
                                            PureGColors.Secondary
                                        } else {
                                            PureGColors.Primary
                                        },
                                        trailingBadge = if (dreamConfig.isSelectedInSystem) {
                                            stringResource(R.string.common_active)
                                        } else {
                                            null
                                        },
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
                                        onClick = { showScreensaverPreviewOverlay = true },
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
                                    SettingsActionCard(
                                        title = stringResource(R.string.settings_weather_title),
                                        subtitle = if (uiState.weatherState.isConfigured) {
                                            stringResource(
                                                R.string.settings_weather_desc_configured,
                                                uiState.weatherState.cityName,
                                            )
                                        } else {
                                            stringResource(R.string.settings_weather_desc_unset)
                                        },
                                        iconRes = R.drawable.ic_weather,
                                        trailingBadge = uiState.weatherState.cityName.takeIf { it.isNotBlank() },
                                        onClick = { showWeatherDialog = true },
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

                        SettingsSection.WATCH_NEXT -> {
                            val dummyFirstRequester = remember { FocusRequester() }
                            val wnHeroOpen = isSectionOpen(SettingsSection.WATCH_NEXT, "wn-hero")
                            val formatLabel = when (uiState.watchNextCardFormat) {
                                io.pureg.launcher.feature.watchnext.WatchNextCardFormat.LANDSCAPE ->
                                    stringResource(R.string.settings_watch_next_card_format_landscape)
                                io.pureg.launcher.feature.watchnext.WatchNextCardFormat.POSTER ->
                                    stringResource(R.string.settings_watch_next_card_format_poster)
                            }
                            SettingsAccordionSection(
                                title = stringResource(R.string.settings_acc_wn_hero_title),
                                description = stringResource(R.string.settings_acc_wn_hero_desc),
                                summary = formatLabel,
                                isOpen = wnHeroOpen,
                                onToggle = { toggleSection(SettingsSection.WATCH_NEXT, "wn-hero") },
                                iconRes = R.drawable.ic_play_tv,
                                headerModifier = Modifier.settingsRightPanelItemFocus(
                                    isFirstItem = true,
                                    isLastItem = false,
                                    rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                                    activeCategoryRequester = activeCategoryRequester,
                                    onFirstItemPlaced = { firstDetailItemPlaced = true },
                                ),
                            ) {
                                CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                                    SettingsToggleCard(
                                        title = stringResource(R.string.settings_watch_next_hero_title),
                                        subtitle = stringResource(R.string.settings_watch_next_hero_desc),
                                        checked = uiState.continueWatchingHeroEnabled,
                                        onCheckedChange = onContinueWatchingHeroToggle,
                                        iconRes = R.drawable.ic_play_tv,
                                    )
                                    SettingsToggleCard(
                                        title = stringResource(R.string.settings_watch_next_backdrop_edge_to_edge_title),
                                        subtitle = stringResource(R.string.settings_watch_next_backdrop_edge_to_edge_desc),
                                        checked = uiState.watchNextBackdropEdgeToEdge,
                                        onCheckedChange = onWatchNextBackdropEdgeToEdgeToggle,
                                        iconRes = R.drawable.ic_play_tv,
                                    )
                                    SettingsChipSelectorRow(
                                        title = stringResource(R.string.settings_watch_next_card_format_title),
                                        options = io.pureg.launcher.feature.watchnext.WatchNextCardFormat.entries,
                                        selectedOption = uiState.watchNextCardFormat,
                                        keySelector = { it.storedValue },
                                        labelProvider = { format ->
                                            when (format) {
                                                io.pureg.launcher.feature.watchnext.WatchNextCardFormat.LANDSCAPE ->
                                                    stringResource(R.string.settings_watch_next_card_format_landscape)
                                                io.pureg.launcher.feature.watchnext.WatchNextCardFormat.POSTER ->
                                                    stringResource(R.string.settings_watch_next_card_format_poster)
                                            }
                                        },
                                        onSelect = onWatchNextCardFormatChange,
                                        isFirstRow = false,
                                        isLastRow = false,
                                        rightPanelFirstItemRequester = dummyFirstRequester,
                                        activeCategoryRequester = activeCategoryRequester,
                                    )
                                    val hasToken = uiState.tmdbReadAccessToken.isNotBlank()
                                    SettingsActionCard(
                                        title = stringResource(R.string.settings_tmdb_token_title),
                                        subtitle = if (hasToken) {
                                            stringResource(R.string.settings_tmdb_token_desc_configured)
                                        } else {
                                            stringResource(R.string.settings_tmdb_token_desc_unset)
                                        },
                                        iconRes = R.drawable.ic_play_tv,
                                        accentColor = if (hasToken) PureGColors.Secondary else PureGColors.Primary,
                                        trailingBadge = if (hasToken) stringResource(R.string.common_active) else null,
                                        onClick = { showTmdbTokenDialog = true },
                                    )
                                    SettingsToggleCard(
                                        title = stringResource(R.string.settings_tmdb_enrichment_title),
                                        subtitle = stringResource(R.string.settings_tmdb_enrichment_desc),
                                        checked = uiState.tmdbEnrichmentEnabled,
                                        onCheckedChange = onTmdbEnrichmentEnabled,
                                        iconRes = R.drawable.ic_play_tv,
                                    )
                                }
                            }

                            val wnSimklOpen = isSectionOpen(SettingsSection.WATCH_NEXT, "wn-simkl")
                            SettingsAccordionSection(
                                title = stringResource(R.string.settings_acc_wn_simkl_title),
                                description = stringResource(R.string.settings_acc_wn_simkl_desc),
                                summary = stringResource(
                                    if (uiState.isSimklConnected) R.string.common_active else R.string.settings_watch_next_status_pending,
                                ),
                                isOpen = wnSimklOpen,
                                onToggle = { toggleSection(SettingsSection.WATCH_NEXT, "wn-simkl") },
                                iconRes = R.drawable.ic_play_tv,
                            ) {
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
                                        iconRes = R.drawable.ic_play_tv,
                                        accentColor = if (isConnected) PureGColors.Secondary else PureGColors.Primary,
                                        trailingBadge = if (isConnected) stringResource(R.string.common_active) else null,
                                        onClick = {
                                            when {
                                                !hasClientId -> onActionUnavailable()
                                                isConnected -> onSimklDisconnect()
                                                else -> showSimklPinDialog = true
                                            }
                                        },
                                    )
                                    SettingsActionCard(
                                        title = if (isSimklSyncing) {
                                            stringResource(R.string.settings_simkl_syncing)
                                        } else {
                                            stringResource(R.string.settings_simkl_sync_now)
                                        },
                                        subtitle = stringResource(R.string.settings_simkl_sync_desc),
                                        iconRes = R.drawable.ic_refresh,
                                        accentColor = if (isSimklSyncing) PureGColors.Secondary else PureGColors.Primary,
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
                                        options = io.pureg.launcher.feature.watchnext.SimklPlaybackTarget.entries,
                                        selectedOption = uiState.simklPlaybackTarget,
                                        keySelector = { it.name },
                                        labelProvider = { target ->
                                            when (target) {
                                                io.pureg.launcher.feature.watchnext.SimklPlaybackTarget.AUTO ->
                                                    stringResource(R.string.settings_simkl_target_auto)
                                                io.pureg.launcher.feature.watchnext.SimklPlaybackTarget.STREMIO -> "Stremio"
                                                io.pureg.launcher.feature.watchnext.SimklPlaybackTarget.JELLYFIN -> "Jellyfin"
                                                io.pureg.launcher.feature.watchnext.SimklPlaybackTarget.KODI -> "Kodi"
                                                io.pureg.launcher.feature.watchnext.SimklPlaybackTarget.ANDROID_TV_SEARCH ->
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

                            val wnServicesOpen = isSectionOpen(SettingsSection.WATCH_NEXT, "wn-services")
                            val watchNext = uiState.watchNextData
                            SettingsAccordionSection(
                                title = stringResource(R.string.settings_watch_next_services_title),
                                description = stringResource(R.string.settings_acc_wn_services_desc),
                                summary = "${uiState.watchNextServices.size}",
                                isOpen = wnServicesOpen,
                                onToggle = { toggleSection(SettingsSection.WATCH_NEXT, "wn-services") },
                                iconRes = R.drawable.ic_tv,
                                headerModifier = Modifier.settingsRightPanelItemFocus(
                                    isFirstItem = false,
                                    isLastItem = !wnServicesOpen,
                                    rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                                    activeCategoryRequester = activeCategoryRequester,
                                ),
                            ) {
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
                                        iconRes = R.drawable.ic_play_tv,
                                        accentColor = if (watchNext.hasListingPermission) {
                                            PureGColors.Secondary
                                        } else {
                                            PureGColors.Primary
                                        },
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
                                        modifier = Modifier.settingsRightPanelItemFocus(
                                            isFirstItem = false,
                                            isLastItem = uiState.watchNextServices.isEmpty(),
                                            rightPanelFirstItemRequester = dummyFirstRequester,
                                            activeCategoryRequester = activeCategoryRequester,
                                        ),
                                    )
                                    if (uiState.watchNextServices.isEmpty()) {
                                        SettingsInfoCard(
                                            title = stringResource(R.string.settings_watch_next_services_title),
                                            description = stringResource(R.string.watch_next_services_empty),
                                            iconRes = R.drawable.ic_tv,
                                        )
                                    } else {
                                        uiState.watchNextServices.forEachIndexed { index, service ->
                                            SettingsServiceToggleCard(
                                                service = service,
                                                onCheckedChange = { enabled ->
                                                    onWatchNextServiceToggle(service.packageName, enabled)
                                                },
                                                modifier = Modifier.settingsRightPanelItemFocus(
                                                    isFirstItem = false,
                                                    isLastItem = index == uiState.watchNextServices.lastIndex,
                                                    rightPanelFirstItemRequester = dummyFirstRequester,
                                                    activeCategoryRequester = activeCategoryRequester,
                                                ),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        SettingsSection.SYSTEM_PERFORMANCE -> {
                            val dummyFirstRequester = remember { FocusRequester() }
                            val normalizedLanguageTag = LocaleHelper.normalizeSupportedLanguageTag(
                                uiState.selectedLanguageTag,
                            )
                            val automaticLabel = stringResource(R.string.device_mode_auto)
                            val systemDefaultLabel = stringResource(R.string.settings_language_system)
                            val languageSummary = remember(
                                normalizedLanguageTag,
                                automaticLabel,
                                systemDefaultLabel,
                            ) {
                                LocaleHelper.formatSelectedLanguageSummary(
                                    languageTag = normalizedLanguageTag,
                                    automaticLabel = automaticLabel,
                                    systemDefaultLabel = systemDefaultLabel,
                                )
                            }
                            val languageOpen = isSectionOpen(SettingsSection.SYSTEM_PERFORMANCE, "sys-language")
                            SettingsAccordionSection(
                                title = stringResource(R.string.settings_acc_language_title),
                                description = stringResource(R.string.settings_acc_language_desc),
                                summary = languageSummary,
                                isOpen = languageOpen,
                                onToggle = { toggleSection(SettingsSection.SYSTEM_PERFORMANCE, "sys-language") },
                                iconRes = R.drawable.ic_language,
                                headerModifier = Modifier.settingsRightPanelItemFocus(
                                    isFirstItem = true,
                                    isLastItem = false,
                                    rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                                    activeCategoryRequester = activeCategoryRequester,
                                    onFirstItemPlaced = { firstDetailItemPlaced = true },
                                ),
                            ) {
                                CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                                    SettingsActionCard(
                                        title = stringResource(R.string.settings_language_title),
                                        subtitle = languageSummary,
                                        iconRes = R.drawable.ic_language,
                                        onClick = { showLanguageDialog = true },
                                    )
                                }
                            }

                            val profile = uiState.memoryProfile
                            val memLabel = when (profile.memoryMode) {
                                MemoryProfileMode.AUTO -> stringResource(R.string.settings_memory_profile_auto)
                                MemoryProfileMode.BALANCED -> stringResource(R.string.settings_memory_profile_balanced)
                                MemoryProfileMode.ULTRA_LIGHT -> stringResource(R.string.settings_memory_profile_ultra_light)
                            }
                            val ramOpen = isSectionOpen(SettingsSection.SYSTEM_PERFORMANCE, "sys-ram")
                            SettingsAccordionSection(
                                title = stringResource(R.string.settings_acc_ram_title),
                                description = stringResource(R.string.settings_acc_ram_desc),
                                summary = memLabel,
                                isOpen = ramOpen,
                                onToggle = { toggleSection(SettingsSection.SYSTEM_PERFORMANCE, "sys-ram") },
                                iconRes = R.drawable.ic_memory,
                                headerModifier = Modifier.settingsRightPanelItemFocus(
                                    isFirstItem = false,
                                    isLastItem = false,
                                    rightPanelFirstItemRequester = dummyFirstRequester,
                                    activeCategoryRequester = activeCategoryRequester,
                                ),
                            ) {
                                CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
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
                                        isFirstRow = false,
                                        isLastRow = false,
                                        rightPanelFirstItemRequester = dummyFirstRequester,
                                        activeCategoryRequester = activeCategoryRequester,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_memory_profile_ram_desc, profile.totalRamMb),
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                        color = PureGTokens.OnSurfaceSecondary,
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                    )
                                }
                            }

                            val networkOpen = isSectionOpen(SettingsSection.SYSTEM_PERFORMANCE, "sys-network")
                            SettingsAccordionSection(
                                title = stringResource(R.string.settings_acc_network_title),
                                description = stringResource(R.string.settings_acc_network_desc),
                                summary = stringResource(PrivateDnsLabels.modeLabelRes(dnsState.configuredMode)),
                                isOpen = networkOpen,
                                onToggle = { toggleSection(SettingsSection.SYSTEM_PERFORMANCE, "sys-network") },
                                iconRes = R.drawable.ic_dns,
                            ) {
                                CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                                    SettingsActionCard(
                                        title = stringResource(R.string.settings_private_dns_title),
                                        subtitle = dnsSubtitle,
                                        iconRes = R.drawable.ic_dns,
                                        accentColor = if (dnsState.isSystemHostnameActive || (dnsState.isLocalVpnSupported && dnsState.isLocalVpnActive)) {
                                            PureGColors.Secondary
                                        } else {
                                            PureGColors.Primary
                                        },
                                        onClick = { showPrivateDnsDialog = true },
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
                                    SettingsActionCard(
                                        title = stringResource(R.string.settings_media_access_title),
                                        subtitle = if (uiState.isMediaListenerEnabled) {
                                            stringResource(R.string.settings_media_access_desc_enabled)
                                        } else {
                                            stringResource(R.string.settings_media_access_desc_disabled)
                                        },
                                        iconRes = R.drawable.ic_music_note,
                                        accentColor = if (uiState.isMediaListenerEnabled) {
                                            PureGColors.Secondary
                                        } else {
                                            PureGColors.Primary
                                        },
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
                                }
                            }

                            val launcherOpen = isSectionOpen(SettingsSection.SYSTEM_PERFORMANCE, "sys-launcher")
                            val homeConfig = uiState.homeButtonConfig
                            val hasCompanionAdb = uiState.debloatCapability.isCompanionReady
                            val homeActive = homeConfig.isResolvedAsDefaultHome || homeConfig.isEffectivelyActive
                            SettingsAccordionSection(
                                title = stringResource(R.string.settings_acc_launcher_title),
                                description = stringResource(R.string.settings_acc_launcher_desc),
                                summary = stringResource(if (homeActive) R.string.common_active else R.string.settings_watch_next_status_pending),
                                isOpen = launcherOpen,
                                onToggle = { toggleSection(SettingsSection.SYSTEM_PERFORMANCE, "sys-launcher") },
                                iconRes = R.drawable.ic_remote,
                                headerModifier = Modifier.settingsRightPanelItemFocus(
                                    isFirstItem = false,
                                    isLastItem = !launcherOpen,
                                    rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                                    activeCategoryRequester = activeCategoryRequester,
                                ),
                            ) {
                                CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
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
                                    SettingsActionCard(
                                        title = stringResource(R.string.settings_home_button_title),
                                        subtitle = homeSubtitle,
                                        iconRes = R.drawable.ic_remote,
                                        accentColor = if (homeActive) PureGColors.Secondary else PureGColors.Primary,
                                        trailingBadge = if (homeActive) stringResource(R.string.common_active) else null,
                                        onClick = { showHomeButtonDialog = true },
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
                                            accentColor = PureGColors.Warning,
                                            descriptionMaxLines = Int.MAX_VALUE,
                                        )
                                        SettingsActionCard(
                                            title = stringResource(R.string.home_button_open_app_details),
                                            subtitle = stringResource(R.string.home_button_open_app_details_desc),
                                            iconRes = R.drawable.ic_shield_clean,
                                            accentColor = PureGColors.Primary,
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
                                        accentColor = PureGColors.Primary,
                                        onClick = { showRemoteRemapDialog = true },
                                    )
                                    SettingsActionCard(
                                        title = stringResource(R.string.settings_restore_stock_title),
                                        subtitle = stringResource(R.string.settings_restore_stock_open_picker),
                                        iconRes = R.drawable.ic_restore,
                                        onClick = { showRestoreStockDialog = true },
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
                }
            }
                }
            }
        }
    }
    }

    if (showWeatherDialog) {
        val dynamicWallpaper = uiState.dynamicWallpaperUiState
        WeatherCityDialog(
            currentCity = dynamicWallpaper.cityName.ifBlank { uiState.weatherState.cityName },
            searchResults = dynamicWallpaper.citySearchResults,
            isSearching = dynamicWallpaper.isSearchingCities,
            onSearch = onDynamicWallpaperSearchCities,
            onSelectCity = { city ->
                onDynamicWallpaperSelectCity(city)
                onDynamicWallpaperClearCitySearch()
                showWeatherDialog = false
            },
            onSelectQuickCity = { cityName ->
                onDynamicWallpaperSelectQuickCity(cityName)
                onDynamicWallpaperClearCitySearch()
                showWeatherDialog = false
            },
            onAutoDetect = {
                onDynamicWallpaperAutoDetectLocation()
                onDynamicWallpaperClearCitySearch()
                showWeatherDialog = false
            },
            onClearCity = { onWeatherCityChange("") },
            onDismiss = {
                onDynamicWallpaperClearCitySearch()
                showWeatherDialog = false
            },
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
        io.pureg.launcher.ui.components.TmdbTokenDialog(
            initialToken = uiState.tmdbReadAccessToken,
            onSave = { token ->
                onTmdbReadAccessTokenSave(token)
                showTmdbTokenDialog = false
            },
            onDismiss = { showTmdbTokenDialog = false },
        )
    }

    if (showSimklPinDialog) {
        io.pureg.launcher.ui.components.SimklPinDialog(
            clientId = BuildConfig.SIMKL_CLIENT_ID,
            onAuthorized = { token ->
                onSimklAuthorized(token)
                showSimklPinDialog = false
            },
            onDismiss = { showSimklPinDialog = false },
        )
    }
}

@Composable
private fun SettingsMasterItem(
    category: SettingsSection,
    isSelected: Boolean,
    debouncer: FocusSelectionDebouncer,
    onSelect: () -> Unit,
    onMoveToSubmenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val categoryMeta = category.meta()
    var isFocused by remember { mutableStateOf(false) }
    val visuallySelected = debouncer.isVisuallySelected(
        key = category,
        isSelected = isSelected,
    )
    val useBrandFill = visuallySelected || isFocused
    val itemShape = RoundedCornerShape(14.dp)

    Surface(
        selected = visuallySelected,
        onClick = { onMoveToSubmenu() },
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown &&
                    keyEvent.key == Key.DirectionLeft
                ) {
                    onMoveToSubmenu()
                    true
                } else {
                    false
                }
            }
            .autoSelectOnFocus(
                debouncer = debouncer,
                key = category,
                isSelected = isSelected,
                onFocusStateChange = { isFocused = it },
                onSelect = onSelect,
            ),
        shape = SelectableSurfaceDefaults.shape(shape = itemShape),
        colors = SelectableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = PureGTokens.OnSurfaceSecondary,
            focusedContainerColor = PureGTokens.FocusSurface,
            focusedContentColor = PureGTokens.FocusContent,
            pressedContainerColor = PureGTokens.FocusSurface,
            pressedContentColor = PureGTokens.FocusContent,
            selectedContainerColor = if (PureGTokens.activeTheme == MenuThemeMode.NOTHING_OS) {
                PureGTokens.PrimaryContainer
            } else {
                PureGTokens.SurfaceSelected
            },
            selectedContentColor = PureGTokens.OnSurface,
            focusedSelectedContainerColor = PureGTokens.FocusSurface,
            focusedSelectedContentColor = PureGTokens.FocusContent,
            pressedSelectedContainerColor = PureGTokens.FocusSurface,
            pressedSelectedContentColor = PureGTokens.FocusContent,
        ),
        border = SelectableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border(BorderStroke(2.dp, PureGTokens.FocusBorderBrush), shape = itemShape),
            selectedBorder = Border(BorderStroke(1.5.dp, PureGTokens.SelectedBorderBrush), shape = itemShape),
            focusedSelectedBorder = Border(BorderStroke(2.dp, PureGTokens.FocusBorderBrush), shape = itemShape),
        ),
        scale = SelectableSurfaceDefaults.scale(
            focusedScale = 1.0f,
            selectedScale = 1.0f,
            focusedSelectedScale = 1.0f,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val iconBoxShape = MaterialTheme.shapes.extraSmall
            val iconTint = when {
                isFocused -> PureGTokens.FocusContent
                isSelected -> PureGTokens.Primary
                else -> PureGTokens.OnSurface
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .then(
                        if (isFocused) {
                            Modifier.background(PureGTokens.FocusContent.copy(alpha = 0.14f), iconBoxShape)
                        } else {
                            Modifier
                                .background(PureGTokens.IconBadgeContainer, iconBoxShape)
                                .border(1.dp, PureGTokens.IconBadgeBorder, iconBoxShape)
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (categoryMeta.iconVector != null) {
                    Icon(
                        imageVector = categoryMeta.iconVector,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(16.dp),
                    )
                } else if (categoryMeta.iconRes != null) {
                    Icon(
                        painter = painterResource(categoryMeta.iconRes),
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Text(
                text = stringResource(categoryMeta.labelRes),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = if (useBrandFill) FontWeight.SemiBold else FontWeight.Medium,
                    fontSize = 15.sp,
                ),
                color = when {
                    isFocused -> PureGTokens.FocusContent
                    isSelected -> PureGTokens.OnSurface
                    else -> PureGTokens.OnSurfaceSecondary
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

