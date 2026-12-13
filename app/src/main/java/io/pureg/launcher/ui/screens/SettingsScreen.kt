package io.pureg.launcher.ui.screens

import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import kotlinx.coroutines.delay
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
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.MaterialVariant
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.NothingDotDensity
import io.pureg.launcher.ui.theme.NothingVariant
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.nothingDotMatrixBackground
import io.pureg.launcher.ui.theme.prismaGlassBrush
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
        iconRes = R.drawable.ic_palette,
    )
    SettingsSection.BACKGROUND_LOCK -> SettingsCategoryMeta(
        labelRes = R.string.settings_nav_background_lock,
        subtitleRes = R.string.settings_nav_dynamic_wallpaper,
        iconRes = R.drawable.ic_wallpaper,
    )
    SettingsSection.WATCH_NEXT -> SettingsCategoryMeta(
        labelRes = R.string.settings_nav_watch_next,
        subtitleRes = R.string.settings_watch_next_hero_title,
        iconRes = R.drawable.ic_play_circle,
    )
    SettingsSection.PUREG_DEBLOAT -> SettingsCategoryMeta(
        labelRes = R.string.settings_nav_cleanyourtv,
        subtitleRes = R.string.settings_nav_cleanyourtv,
        iconRes = R.drawable.ic_verified_user,
    )
    SettingsSection.SYSTEM_PERFORMANCE -> SettingsCategoryMeta(
        labelRes = R.string.settings_nav_system,
        subtitleRes = R.string.settings_nav_system_perf,
        iconRes = R.drawable.ic_tune,
    )
    SettingsSection.ABOUT_UPDATES -> SettingsCategoryMeta(
        labelRes = R.string.settings_about_privacy_updates_btn,
        subtitleRes = R.string.about_brand_tagline,
        iconVector = Icons.Rounded.Info,
    )
    SettingsSection.DEV_LAB -> SettingsCategoryMeta(
        labelRes = R.string.settings_nav_dev_lab,
        subtitleRes = R.string.settings_dev_lab_banner_desc,
        iconRes = R.drawable.ic_science,
    )
}

private const val SETTINGS_CATEGORY_FOCUS_DEBOUNCE_MS = 160L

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

/** Bloco plano direto (sem acordeao legado): titulo + conteudo em cartao do tema ativo. */
@Composable
internal fun SettingsFlatBlock(title: String, content: @Composable () -> Unit) {
    val scheme = LocalPureGVisualScheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(scheme.cardSurface, RoundedCornerShape(scheme.cardRadius))
            .border(1.dp, scheme.sheetBorder, RoundedCornerShape(scheme.cardRadius))
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = scheme.headlineFont),
            color = scheme.onSurface,
        )
        content()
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
    onExpressiveAccentPaletteChange: (io.pureg.launcher.ui.theme.ExpressiveAccentPalette) -> Unit = {},
    onPrismaAccentPaletteChange: (io.pureg.launcher.ui.theme.PrismaAccentPalette) -> Unit = {},
    onGlyphAccentPaletteChange: (io.pureg.launcher.ui.theme.GlyphAccentPalette) -> Unit = {},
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

    // Folha de detalhes aberta por omissão sem barreiras de acordeões fechados.
    var openSections by remember {
        mutableStateOf(
            mapOf(
                SettingsSection.APPEARANCE to setOf(
                    "app-theme",
                    "app-nothing-matrix",
                    "app-icons",
                    "app-topbar",
                    "app-motion",
                    "app-personal-msg",
                ),
                SettingsSection.BACKGROUND_LOCK to setOf("wp-engine", "wp-dream"),
                SettingsSection.WATCH_NEXT to setOf("wn-hero", "wn-simkl", "wn-services"),
                SettingsSection.PUREG_DEBLOAT to setOf("db-bridge"),
                SettingsSection.SYSTEM_PERFORMANCE to setOf(
                    "sys-language",
                    "sys-ram",
                    "sys-network",
                    "sys-launcher",
                ),
                SettingsSection.DEV_LAB to setOf("dev-lab"),
                SettingsSection.ABOUT_UPDATES to setOf("ab-updates", "ab-credits"),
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
                SettingsSection.ABOUT_UPDATES -> false
                SettingsSection.PUREG_DEBLOAT -> BuildConfig.ENABLE_COMPANION_BRIDGE
                SettingsSection.DEV_LAB -> BuildConfig.ENABLE_DEV_LAB
                else -> true
            }
        }
    }
    var showAboutModal by remember { mutableStateOf(false) }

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
    val appearanceFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    fun appearanceFocusRequester(key: String): FocusRequester =
        appearanceFocusRequesters.getOrPut(key) { FocusRequester() }
    var pendingRestoreAppearanceFocusKey by remember { mutableStateOf<String?>(null) }
    // Blindagem de foco: contentor estavel acima do when(designProfile) que nunca e
    // destruido ao trocar familia/variante/modo. Antes de cada troca o foco vai para ca;
    // o LaunchedEffect de retry devolve-o depois para o botao exato do novo ramo.
    val stableSettingsFocusRequester = remember { FocusRequester() }
    fun parkFocusOnStableSettings() {
        runCatching { stableSettingsFocusRequester.requestFocus() }
    }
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

    val scheme = LocalPureGVisualScheme.current
    val designProfile = scheme.profile
    LaunchedEffect(designProfile, scheme.isDay, pendingRestoreAppearanceFocusKey) {
        val focusKey = pendingRestoreAppearanceFocusKey ?: return@LaunchedEffect
        // Ao trocar de família/variante/modo muda o ramo do when(designProfile) e o nó focado
        // pode ainda não estar anexado: tenta em vários frames até existir e só então limpa.
        var restored = false
        repeat(12) { attempt ->
            withFrameNanos { }
            if (attempt > 0) delay(16L)
            val requester = appearanceFocusRequesters[focusKey]
            if (requester != null && runCatching { requester.requestFocus() }.isSuccess) {
                restored = true
                return@repeat
            }
        }
        if (restored) {
            pendingRestoreAppearanceFocusKey = null
        }
    }
    val selectedCategoryIndex = visibleCategories.indexOf(selectedCategory).coerceAtLeast(0)
    val footerAboutFocusRequester = remember { FocusRequester() }
    val settingsFooter: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "${stringResource(R.string.app_name)} · v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = scheme.labelFont),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Surface(
                onClick = { showAboutModal = true },
                modifier = Modifier
                    .focusRequester(footerAboutFocusRequester)
                    .focusProperties {
                        down = FocusRequester.Cancel
                        applyHorizontalFocus(
                            layoutDirection = layoutDirection,
                            start = FocusRequester.Cancel,
                            end = FocusRequester.Cancel,
                        )
                    },
                shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(999.dp)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = scheme.cardSurface,
                    contentColor = scheme.onSurfaceVariant,
                    focusedContainerColor = scheme.itemFocusedBg,
                    focusedContentColor = scheme.itemFocusedText,
                ),
                border = ClickableSurfaceDefaults.border(
                    border = Border(BorderStroke(1.dp, scheme.sheetBorder.copy(alpha = 0.40f)), shape = RoundedCornerShape(999.dp)),
                    focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = RoundedCornerShape(999.dp)),
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.settings_about_privacy_updates_btn),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = scheme.labelFont),
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
    @Composable
    fun categoryLiveSubtitle(category: SettingsSection): String = when (category) {
        SettingsSection.APPEARANCE -> activeThemeLabel
        SettingsSection.BACKGROUND_LOCK -> dreamSubtitle
        SettingsSection.WATCH_NEXT -> if (uiState.watchNextServices.isNotEmpty()) {
            "${uiState.watchNextServices.count { it.isEnabled }} / ${uiState.watchNextServices.size}"
        } else {
            stringResource(category.meta().subtitleRes)
        }
        SettingsSection.PUREG_DEBLOAT -> stringResource(R.string.settings_summary_bridge_ready)
        SettingsSection.SYSTEM_PERFORMANCE -> dnsSubtitle
        SettingsSection.ABOUT_UPDATES -> versionBadgeText
        SettingsSection.DEV_LAB -> BuildConfig.EDITION_NAME
    }

    // Conteúdo partilhado das categorias (evita duplicação entre os 9 layouts temáticos de Definições).
    val settingsCategoryContent: @Composable ColumnScope.() -> Unit = {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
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
                        SettingsSection.PUREG_DEBLOAT, SettingsSection.DEV_LAB, SettingsSection.ABOUT_UPDATES -> Unit

                        SettingsSection.APPEARANCE -> {
                            val dummyFirstRequester = remember { FocusRequester() }
                            @Composable
                            fun appearanceCard(title: String, content: @Composable () -> Unit) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(scheme.cardSurface, RoundedCornerShape(scheme.cardRadius))
                                        .border(1.dp, scheme.sheetBorder, RoundedCornerShape(scheme.cardRadius))
                                        .padding(horizontal = 20.dp, vertical = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = scheme.headlineFont),
                                        color = scheme.onSurface,
                                    )
                                    content()
                                }
                            }
                            @Composable
                            fun appearanceOledRow(title: String, content: @Composable () -> Unit) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(scheme.surfaceContainerLowest, RoundedCornerShape(12.dp))
                                        .border(1.dp, scheme.outline, RoundedCornerShape(12.dp))
                                        .padding(horizontal = 20.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = scheme.headlineFont),
                                        color = scheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Box(modifier = Modifier.weight(1.4f)) { content() }
                                }
                            }
                            @Composable
                            fun appearanceDayNightRow(titleRes: Int) {
                                SettingsChipSelectorRow(
                                    title = null,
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
                                    onSelect = { mode ->
                                        pendingRestoreAppearanceFocusKey = "daynight_${mode.storedValue}"
                                        parkFocusOnStableSettings()
                                        onGlassDayNightModeChange(mode)
                                    },
                                    isFirstRow = false,
                                    isLastRow = false,
                                    rightPanelFirstItemRequester = dummyFirstRequester,
                                    activeCategoryRequester = activeCategoryRequester,
                                    segmented = true,
                                    itemFocusRequesters = { mode -> appearanceFocusRequester("daynight_${mode.storedValue}") },
                                )
                            }
                            @Composable
                            fun appearanceFamilyRow() {
                                SettingsChipSelectorRow(
                                    title = null,
                                    options = MenuThemeMode.entries,
                                    selectedOption = uiState.menuThemeMode,
                                    keySelector = { it.storedValue },
                                    labelProvider = { mode ->
                                        when (mode) {
                                            MenuThemeMode.GOOGLE_TV -> stringResource(R.string.settings_family_material_short)
                                            MenuThemeMode.LIQUID_GLASS -> stringResource(R.string.settings_family_glass_short)
                                            MenuThemeMode.NOTHING_OS -> stringResource(R.string.settings_family_nothing_short)
                                        }
                                    },
                                    onSelect = { mode ->
                                        pendingRestoreAppearanceFocusKey = "theme_${mode.storedValue}"
                                        parkFocusOnStableSettings()
                                        onMenuThemeModeChange(mode)
                                    },
                                    isFirstRow = true,
                                    isLastRow = false,
                                    rightPanelFirstItemRequester = rightPanelFirstItemRequester,
                                    activeCategoryRequester = activeCategoryRequester,
                                    onFirstItemPlaced = { firstDetailItemPlaced = true },
                                    segmented = true,
                                    itemFocusRequesters = { mode -> appearanceFocusRequester("theme_${mode.storedValue}") },
                                )
                            }
                            @Composable
                            fun appearanceVariantRow() {
                                if (uiState.menuThemeMode == MenuThemeMode.GOOGLE_TV) {
                                    SettingsMaterialVariantSelectorRow(
                                        title = null,
                                        selectedVariant = uiState.materialVariant,
                                        onSelect = { variant ->
                                            pendingRestoreAppearanceFocusKey = "mat_${variant.name}"
                                            parkFocusOnStableSettings()
                                            onMaterialVariantChange(variant)
                                        },
                                        isFirstRow = false,
                                        isLastRow = false,
                                        rightPanelFirstItemRequester = dummyFirstRequester,
                                        activeCategoryRequester = activeCategoryRequester,
                                        variantFocusRequesters = MaterialVariant.entries.associateWith {
                                            appearanceFocusRequester("mat_${it.name}")
                                        },
                                    )
                                    if (uiState.materialVariant == MaterialVariant.EXPRESSIVE) {
                                        SettingsAccentPaletteRow(
                                            title = null,
                                            options = io.pureg.launcher.ui.theme.ExpressiveAccentPalette.entries,
                                            selectedOption = uiState.expressiveAccentPalette,
                                            keySelector = { it.storedValue },
                                            labelProvider = { palette ->
                                                when (palette) {
                                                    io.pureg.launcher.ui.theme.ExpressiveAccentPalette.PUREG ->
                                                        stringResource(R.string.settings_expressive_palette_pureg)
                                                    io.pureg.launcher.ui.theme.ExpressiveAccentPalette.GLACIAL ->
                                                        stringResource(R.string.settings_expressive_palette_glacial)
                                                    io.pureg.launcher.ui.theme.ExpressiveAccentPalette.CORAL ->
                                                        stringResource(R.string.settings_expressive_palette_coral)
                                                }
                                            },
                                            swatchColors = { palette ->
                                                if (scheme.isDay) {
                                                    listOf(palette.dayPrimary, palette.daySecondary, palette.dayTertiary)
                                                } else {
                                                    listOf(palette.nightPrimary, palette.nightSecondary, palette.nightTertiary)
                                                }
                                            },
                                            onSelect = { palette ->
                                                pendingRestoreAppearanceFocusKey = "exp_palette_${palette.storedValue}"
                                                parkFocusOnStableSettings()
                                                onExpressiveAccentPaletteChange(palette)
                                            },
                                            isFirstRow = false,
                                            isLastRow = false,
                                            rightPanelFirstItemRequester = dummyFirstRequester,
                                            activeCategoryRequester = activeCategoryRequester,
                                            itemFocusRequesters = { palette ->
                                                appearanceFocusRequester("exp_palette_${palette.storedValue}")
                                            },
                                        )
                                    }
                                }
                                if (uiState.menuThemeMode == MenuThemeMode.NOTHING_OS) {
                                    SettingsNothingVariantSelectorRow(
                                        title = null,
                                        selectedVariant = uiState.nothingVariant,
                                        onSelect = { variant ->
                                            pendingRestoreAppearanceFocusKey = "nothing_${variant.name}"
                                            parkFocusOnStableSettings()
                                            onNothingVariantChange(variant)
                                        },
                                        isFirstRow = false,
                                        isLastRow = false,
                                        rightPanelFirstItemRequester = dummyFirstRequester,
                                        activeCategoryRequester = activeCategoryRequester,
                                        variantFocusRequesters = NothingVariant.entries.associateWith {
                                            appearanceFocusRequester("nothing_${it.name}")
                                        },
                                    )
                                    if (uiState.nothingVariant == NothingVariant.GLYPH) {
                                        SettingsAccentPaletteRow(
                                            title = null,
                                            options = io.pureg.launcher.ui.theme.GlyphAccentPalette.entries,
                                            selectedOption = uiState.glyphAccentPalette,
                                            keySelector = { it.storedValue },
                                            labelProvider = { palette ->
                                                when (palette) {
                                                    io.pureg.launcher.ui.theme.GlyphAccentPalette.CLASSICO ->
                                                        stringResource(R.string.settings_glyph_palette_classico)
                                                    io.pureg.launcher.ui.theme.GlyphAccentPalette.CIANO_PUREG ->
                                                        stringResource(R.string.settings_glyph_palette_ciano)
                                                    io.pureg.launcher.ui.theme.GlyphAccentPalette.CARMESIM ->
                                                        stringResource(R.string.settings_glyph_palette_carmesim)
                                                }
                                            },
                                            swatchColors = { palette ->
                                                if (scheme.isDay) {
                                                    listOf(palette.dayPrimary, palette.dayAccent)
                                                } else {
                                                    listOf(palette.nightPrimary, palette.nightAccent)
                                                }
                                            },
                                            onSelect = { palette ->
                                                pendingRestoreAppearanceFocusKey = "glyph_palette_${palette.storedValue}"
                                                parkFocusOnStableSettings()
                                                onGlyphAccentPaletteChange(palette)
                                            },
                                            isFirstRow = false,
                                            isLastRow = false,
                                            rightPanelFirstItemRequester = dummyFirstRequester,
                                            activeCategoryRequester = activeCategoryRequester,
                                            itemFocusRequesters = { palette ->
                                                appearanceFocusRequester("glyph_palette_${palette.storedValue}")
                                            },
                                        )
                                    }
                                }
                                if (uiState.menuThemeMode == MenuThemeMode.LIQUID_GLASS) {
                                    SettingsGlassVariantSelectorRow(
                                        title = null,
                                        selectedVariant = uiState.liquidGlassVariant,
                                        onSelect = { variant ->
                                            pendingRestoreAppearanceFocusKey = "glass_${variant.name}"
                                            parkFocusOnStableSettings()
                                            onLiquidGlassVariantChange(variant)
                                        },
                                        isFirstRow = false,
                                        isLastRow = false,
                                        rightPanelFirstItemRequester = dummyFirstRequester,
                                        activeCategoryRequester = activeCategoryRequester,
                                        variantFocusRequesters = LiquidGlassVariant.entries.associateWith {
                                            appearanceFocusRequester("glass_${it.name}")
                                        },
                                    )
                                    if (uiState.liquidGlassVariant == LiquidGlassVariant.OBSIDIAN_ORIGINAL) {
                                        SettingsAccentPaletteRow(
                                            title = null,
                                            options = io.pureg.launcher.ui.theme.PrismaAccentPalette.entries,
                                            selectedOption = uiState.prismaAccentPalette,
                                            keySelector = { it.storedValue },
                                            labelProvider = { palette ->
                                                when (palette) {
                                                    io.pureg.launcher.ui.theme.PrismaAccentPalette.AURORA_PG ->
                                                        stringResource(R.string.settings_prisma_palette_aurora)
                                                    io.pureg.launcher.ui.theme.PrismaAccentPalette.ESMERALDA ->
                                                        stringResource(R.string.settings_prisma_palette_esmeralda)
                                                    io.pureg.launcher.ui.theme.PrismaAccentPalette.OCASO ->
                                                        stringResource(R.string.settings_prisma_palette_ocaso)
                                                }
                                            },
                                            swatchColors = { palette ->
                                                if (scheme.isDay) {
                                                    listOf(palette.dayPrimary, palette.daySecondary, palette.dayTertiary)
                                                } else {
                                                    listOf(palette.nightPrimary, palette.nightSecondary, palette.nightTertiary)
                                                }
                                            },
                                            onSelect = { palette ->
                                                pendingRestoreAppearanceFocusKey = "prisma_palette_${palette.storedValue}"
                                                parkFocusOnStableSettings()
                                                onPrismaAccentPaletteChange(palette)
                                            },
                                            isFirstRow = false,
                                            isLastRow = false,
                                            rightPanelFirstItemRequester = dummyFirstRequester,
                                            activeCategoryRequester = activeCategoryRequester,
                                            itemFocusRequesters = { palette ->
                                                appearanceFocusRequester("prisma_palette_${palette.storedValue}")
                                            },
                                        )
                                    }
                                }
                            }
                            when (designProfile) {
                                PureGDesignProfile.MATERIAL_EXPRESSIVE -> {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(20.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                                        ) {
                                            Box(modifier = Modifier.weight(8f)) {
                                                appearanceCard(stringResource(R.string.settings_menu_theme_title)) { appearanceFamilyRow() }
                                            }
                                            Box(modifier = Modifier.weight(4f)) {
                                                if (uiState.materialVariant == MaterialVariant.EXPRESSIVE) {
                                                    SettingsAccentPaletteRow(
                                                        title = null,
                                                        options = io.pureg.launcher.ui.theme.ExpressiveAccentPalette.entries,
                                                        selectedOption = uiState.expressiveAccentPalette,
                                                        keySelector = { it.storedValue },
                                                        labelProvider = { palette ->
                                                            when (palette) {
                                                                io.pureg.launcher.ui.theme.ExpressiveAccentPalette.PUREG ->
                                                                    stringResource(R.string.settings_expressive_palette_pureg)
                                                                io.pureg.launcher.ui.theme.ExpressiveAccentPalette.GLACIAL ->
                                                                    stringResource(R.string.settings_expressive_palette_glacial)
                                                                io.pureg.launcher.ui.theme.ExpressiveAccentPalette.CORAL ->
                                                                    stringResource(R.string.settings_expressive_palette_coral)
                                                            }
                                                        },
                                                        swatchColors = { palette ->
                                                            if (scheme.isDay) {
                                                                listOf(palette.dayPrimary, palette.daySecondary, palette.dayTertiary)
                                                            } else {
                                                                listOf(palette.nightPrimary, palette.nightSecondary, palette.nightTertiary)
                                                            }
                                                        },
                                                        onSelect = { palette ->
                                                            pendingRestoreAppearanceFocusKey = "exp_palette_${palette.storedValue}"
                                                            parkFocusOnStableSettings()
                                                            onExpressiveAccentPaletteChange(palette)
                                                        },
                                                        isFirstRow = false,
                                                        isLastRow = false,
                                                        rightPanelFirstItemRequester = dummyFirstRequester,
                                                        activeCategoryRequester = activeCategoryRequester,
                                                        itemFocusRequesters = { palette ->
                                                            appearanceFocusRequester("exp_palette_${palette.storedValue}")
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                                        ) {
                                            Box(modifier = Modifier.weight(7f)) {
                                                appearanceCard(stringResource(R.string.settings_material_variant_title)) {
                                                SettingsMaterialVariantSelectorRow(
                                                    title = null,
                                                    selectedVariant = uiState.materialVariant,
                                                    onSelect = { variant ->
                                                        pendingRestoreAppearanceFocusKey = "mat_${variant.name}"
                                                        parkFocusOnStableSettings()
                                                        onMaterialVariantChange(variant)
                                                    },
                                                    isFirstRow = false,
                                                    isLastRow = false,
                                                    rightPanelFirstItemRequester = dummyFirstRequester,
                                                    activeCategoryRequester = activeCategoryRequester,
                                                    variantFocusRequesters = MaterialVariant.entries.associateWith {
                                                        appearanceFocusRequester("mat_${it.name}")
                                                    },
                                                )
                                                }
                                            }
                                            Box(modifier = Modifier.weight(5f)) {
                                                appearanceCard(stringResource(R.string.settings_lighting_short_title)) {
                                                    appearanceDayNightRow(R.string.settings_lighting_short_title)
                                                }
                                            }
                                        }
                                    }
                                }
                                PureGDesignProfile.GLASS_PRISMA -> {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(16.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        ) {
                                            Box(modifier = Modifier.weight(1f)) {
                                                appearanceCard(stringResource(R.string.settings_menu_theme_title)) { appearanceFamilyRow() }
                                            }
                                            Box(modifier = Modifier.weight(1f)) {
                                                appearanceCard(stringResource(R.string.settings_variant_short_title)) { appearanceVariantRow() }
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        ) {
                                            Box(modifier = Modifier.weight(1f)) {
                                                appearanceCard(stringResource(R.string.settings_glass_day_night_title)) {
                                                    appearanceDayNightRow(R.string.settings_glass_day_night_title)
                                                }
                                            }
                                            Box(modifier = Modifier.weight(1f)) {
                                                appearanceCard(stringResource(R.string.settings_acc_icons_title)) {
                                                    Text(
                                                        text = stringResource(R.string.settings_icons_short_desc),
                                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont),
                                                        color = scheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                PureGDesignProfile.MATERIAL_OLED -> {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        appearanceOledRow(stringResource(R.string.settings_menu_theme_title)) { appearanceFamilyRow() }
                                        appearanceOledRow(stringResource(R.string.settings_material_variant_title)) { appearanceVariantRow() }
                                        appearanceOledRow(stringResource(R.string.settings_glass_day_night_title)) {
                                            appearanceDayNightRow(R.string.settings_glass_day_night_title)
                                        }
                                        appearanceOledRow(stringResource(R.string.settings_acc_icons_title)) {
                                            Text(
                                                text = stringResource(R.string.settings_icons_short_desc),
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont),
                                                color = scheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                                PureGDesignProfile.NOTHING_MONO -> {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(18.dp),
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = stringResource(R.string.settings_shelf_theme_title),
                                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = scheme.labelFont, letterSpacing = 1.2.sp),
                                                color = scheme.onSurfaceVariant,
                                            )
                                            appearanceFamilyRow()
                                        }
                                        Box(
                                            modifier = Modifier.fillMaxWidth().height(1.dp).background(scheme.sheetBorder),
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = stringResource(R.string.settings_shelf_variant_nothing_title),
                                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = scheme.labelFont, letterSpacing = 1.2.sp),
                                                color = scheme.onSurfaceVariant,
                                            )
                                            appearanceVariantRow()
                                        }
                                        Box(
                                            modifier = Modifier.fillMaxWidth().height(1.dp).background(scheme.sheetBorder),
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = stringResource(R.string.settings_shelf_lighting_title),
                                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = scheme.labelFont, letterSpacing = 1.2.sp),
                                                color = scheme.onSurfaceVariant,
                                            )
                                            appearanceDayNightRow(R.string.settings_shelf_lighting_title)
                                        }
                                        Box(
                                            modifier = Modifier.fillMaxWidth().height(1.dp).background(scheme.sheetBorder),
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                text = stringResource(R.string.settings_shelf_personalization_title),
                                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = scheme.labelFont, letterSpacing = 1.2.sp),
                                                color = scheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = stringResource(R.string.settings_icons_short_desc),
                                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont),
                                                color = scheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                                else -> {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(16.dp),
                                    ) {
                                        appearanceFamilyRow()
                                        appearanceVariantRow()
                                        appearanceDayNightRow(R.string.settings_glass_day_night_title)
                                    }
                                }
                            }

                            if (designProfile == PureGDesignProfile.NOTHING_DOT) {
                                val nothingMatrixOpen = isSectionOpen(SettingsSection.APPEARANCE, "app-nothing-matrix")
                                SettingsFlatBlock(stringResource(R.string.settings_acc_nothing_matrix_title)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                            }

                            val iconsOpen = isSectionOpen(SettingsSection.APPEARANCE, "app-icons")
                            val iconsSummary = "${stringResource(uiState.appIconShape.labelRes)} · ${stringResource(uiState.appIconSize.labelRes)}"
                            SettingsFlatBlock(stringResource(R.string.settings_acc_icons_title)) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                            }

                            if (designProfile == PureGDesignProfile.NOTHING_MONO) {
                                SettingsFlatBlock(stringResource(R.string.settings_acc_motion_title)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                                            SettingsToggleCard(
                                                title = stringResource(R.string.settings_nothing_mono_invert_title),
                                                subtitle = stringResource(R.string.settings_nothing_mono_invert_desc),
                                                checked = uiState.nothingMonoDirectInversion,
                                                onCheckedChange = onNothingMonoDirectInversion,
                                                iconRes = R.drawable.ic_remote,
                                            )
                                        }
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
                            val topbarOpen = isSectionOpen(SettingsSection.APPEARANCE, "app-topbar")
                            SettingsFlatBlock(stringResource(R.string.settings_section_home_topbar_title)) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                    if (BuildConfig.ENABLE_GITHUB_UPDATER) {
                                    SettingsToggleCard(
                                        title = stringResource(R.string.settings_topbar_vpn_badge_title),
                                        subtitle = stringResource(R.string.settings_topbar_vpn_badge_desc),
                                        checked = uiState.topBarVpnBadgeEnabled,
                                        onCheckedChange = onTopBarVpnBadgeEnabled,
                                        iconRes = R.drawable.ic_dns,
                                    )
                                    }
                                }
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
                            SettingsFlatBlock(stringResource(R.string.settings_section_home_topbar_title)) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                                    if (isConnected) {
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
                            val profilesOpen = isSectionOpen(SettingsSection.SYSTEM_PERFORMANCE, "sys-profiles")
                            SettingsAccordionSection(
                                title = stringResource(R.string.profiles_title),
                                description = stringResource(R.string.profiles_pin_required),
                                summary = uiState.profiles.firstOrNull { it.id == uiState.activeProfileId }?.name ?: "",
                                isOpen = profilesOpen,
                                onToggle = { toggleSection(SettingsSection.SYSTEM_PERFORMANCE, "sys-profiles") },
                                iconRes = R.drawable.ic_person,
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
                                        title = stringResource(R.string.profiles_title),
                                        subtitle = stringResource(R.string.profiles_pin_required),
                                        iconRes = R.drawable.ic_person,
                                        onClick = { onOpenProfiles() },
                                    )
                                }
                            }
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
                                    isFirstItem = false,
                                    isLastItem = false,
                                    rightPanelFirstItemRequester = dummyFirstRequester,
                                    activeCategoryRequester = activeCategoryRequester,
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
                            val motionOpen = isSectionOpen(SettingsSection.APPEARANCE, "app-motion")
                            SettingsFlatBlock(stringResource(R.string.settings_acc_motion_title)) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                CompositionLocalProvider(LocalSettingsTopBarFocusRequester provides null) {
                                    SettingsToggleCard(
                                        title = stringResource(R.string.settings_expressive_focus_scale_title),
                                        subtitle = stringResource(R.string.settings_expressive_focus_scale_desc),
                                        checked = uiState.expressiveFocusScaleEnabled,
                                        onCheckedChange = onExpressiveFocusScaleEnabled,
                                        iconRes = R.drawable.ic_remote,
                                    )
                                }
                                }
                            }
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

    val horizontalCategoryStrip: @Composable (Modifier) -> Unit = { stripModifier ->
        Row(
            modifier = stripModifier
                .horizontalScroll(rememberScrollState())
                .focusGroup()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            visibleCategories.forEachIndexed { index, category ->
                val isSelected = selectedCategory == category
                PureGFilterChip(
                    label = stringResource(category.meta().labelRes),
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
    }

    val sheetShape = RoundedCornerShape(scheme.cardRadius)
    val sheetHeader: @Composable (String?) -> Unit = { eyebrow ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (!eyebrow.isNullOrBlank()) {
                    Text(
                        text = eyebrow,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = scheme.labelFont,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp,
                        ),
                        color = scheme.focusRingColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = stringResource(selectedCategory.meta().labelRes),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = scheme.displayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (selectedCategory == SettingsSection.APPEARANCE) {
                        activeThemeLabel
                    } else {
                        stringResource(selectedCategory.meta().subtitleRes)
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = scheme.bodyFont,
                        fontSize = 13.sp,
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(scheme.sheetBorder),
        )
    }

    // Dentro do cartão de conteúdo direito: CIMA no 1.º item sobe para o ícone de Definições
    // na barra superior; ESQUERDA (`start`) regressa à categoria ativa.
    CompositionLocalProvider(
        LocalSettingsTopBarFocusRequester provides topBarSettingsFocusRequester,
        LocalSettingsActiveCategoryFocusRequester provides activeCategoryRequester,
        LocalSettingsFooterFocusRequester provides footerAboutFocusRequester,
    ) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .focusRequester(stableSettingsFocusRequester)
            .focusTarget()
            .nothingDotMatrixBackground(
                enabled = designProfile == PureGDesignProfile.NOTHING_DOT,
                dotColor = if (scheme.isDay) Color(0x221A1B21) else Color(0x26FFFFFF),
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PureGTokens.Scrim.copy(alpha = 0.28f)),
        )

        val outerModifier = Modifier
            .fillMaxSize()
            .padding(start = 48.dp, end = 48.dp, top = 12.dp, bottom = 27.dp)

        when (designProfile) {
            // 1) Material Expressive & Nothing Dot: faixa superior de categorias + folha (Stitch, sem split legado)
            PureGDesignProfile.MATERIAL_EXPRESSIVE,
            PureGDesignProfile.NOTHING_DOT -> {
                val isDot = designProfile == PureGDesignProfile.NOTHING_DOT
                Column(
                    modifier = outerModifier,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (isDot) stringResource(R.string.nav_settings).uppercase() else stringResource(R.string.nav_settings),
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontFamily = scheme.displayFont,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    shadow = if (scheme.isDay) null else PureGTokens.TextShadow,
                                ),
                                color = if (scheme.isDay) scheme.onSurface else Color.White,
                                maxLines = 1,
                            )
                            Text(
                                text = stringResource(R.string.settings_subtitle),
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont, fontSize = 13.sp),
                                color = if (scheme.isDay) scheme.onSurfaceVariant else Color.White.copy(alpha = 0.80f),
                                maxLines = 1,
                            )
                        }
                        if (isDot) {
                            Text(
                                text = "%02d / %02d".format(selectedCategoryIndex + 1, visibleCategories.size),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = scheme.labelFont,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if (scheme.isDay) scheme.onSurfaceVariant else Color.White.copy(alpha = 0.78f),
                            )
                        }
                    }
                    horizontalCategoryStrip(Modifier.fillMaxWidth())
                    Surface(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        shape = sheetShape,
                        colors = SurfaceDefaults.colors(
                            containerColor = scheme.sheetSurface,
                            contentColor = scheme.onSurface,
                        ),
                        border = Border(BorderStroke(scheme.borderWidth, scheme.sheetBorder), shape = sheetShape),
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            sheetHeader(if (isDot) stringResource(R.string.settings_eyebrow_dot_matrix) else null)
                            settingsCategoryContent()
                            settingsFooter()
                        }
                    }
                }
            }

            // 2) Glass Monocromo & Nothing Glyph: Cartão Contextual à Esquerda + Folha Direita
            PureGDesignProfile.GLASS_MONOCHROME,
            PureGDesignProfile.NOTHING_GLYPH -> {
                val isGlyph = designProfile == PureGDesignProfile.NOTHING_GLYPH
                Column(
                    modifier = outerModifier,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (isGlyph) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(999.dp))
                                .background(scheme.sheetSurface)
                                .border(1.dp, scheme.sheetBorder, RoundedCornerShape(999.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            horizontalCategoryStrip(Modifier.fillMaxWidth())
                        }
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(22.dp),
                    ) {
                        // Cartão Editorial / Técnico à Esquerda
                        Surface(
                            modifier = Modifier
                                .weight(0.35f)
                                .fillMaxHeight(),
                            shape = sheetShape,
                            colors = SurfaceDefaults.colors(
                                containerColor = scheme.sheetSurface,
                                contentColor = scheme.onSurface,
                            ),
                            border = Border(
                                BorderStroke(
                                    if (isGlyph) 1.5.dp else scheme.borderWidth,
                                    if (isGlyph) scheme.onSurface.copy(alpha = 0.55f) else scheme.sheetBorder,
                                ),
                                shape = sheetShape,
                            ),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(scheme.cardSurface)
                                            .border(1.dp, scheme.sheetBorder, RoundedCornerShape(16.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        val meta = selectedCategory.meta()
                                        if (meta.iconVector != null) {
                                            Icon(imageVector = meta.iconVector, contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(26.dp))
                                        } else if (meta.iconRes != null) {
                                            Icon(painter = painterResource(meta.iconRes), contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(26.dp))
                                        }
                                    }
                                    Text(
                                            text = stringResource(if (isGlyph) R.string.settings_eyebrow_glyph_interface else R.string.settings_eyebrow_glass_mono),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = scheme.labelFont,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 0.9.sp,
                                        ),
                                        color = scheme.focusRingColor,
                                    )
                                    Text(
                                        text = stringResource(selectedCategory.meta().labelRes),
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFamily = scheme.displayFont,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = scheme.onSurface,
                                    )
                                    Text(
                                        text = if (selectedCategory == SettingsSection.APPEARANCE) {
                                            activeThemeLabel
                                        } else {
                                            stringResource(selectedCategory.meta().subtitleRes)
                                        },
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = scheme.bodyFont,
                                        ),
                                        color = scheme.onSurfaceVariant,
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(scheme.cardSurface)
                                        .border(1.dp, scheme.sheetBorder, RoundedCornerShape(999.dp))
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = activeThemeLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = scheme.labelFont),
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        // Folha de Controlos à Direita
                        Surface(
                            modifier = Modifier
                                .weight(0.65f)
                                .fillMaxHeight(),
                            shape = sheetShape,
                            colors = SurfaceDefaults.colors(
                                containerColor = scheme.sheetSurface,
                                contentColor = scheme.onSurface,
                            ),
                            border = Border(BorderStroke(scheme.borderWidth, scheme.sheetBorder), shape = sheetShape),
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                if (!isGlyph) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 18.dp, vertical = 12.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(scheme.cardSurface)
                                                .border(1.dp, scheme.sheetBorder, RoundedCornerShape(999.dp))
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                        ) {
                                            horizontalCategoryStrip(Modifier.fillMaxWidth())
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(1.dp)
                                            .background(scheme.sheetBorder),
                                    )
                                } else {
                                    sheetHeader(null)
                                }
                                settingsCategoryContent()
                                settingsFooter()
                            }
                        }
                    }
                }
            }

            // 3) Glass Prisma: Popover Prismático com Rail Compacto de Ícones à Esquerda
            PureGDesignProfile.GLASS_PRISMA -> {
                Box(
                    modifier = outerModifier,
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        modifier = Modifier
                            .widthIn(max = 1160.dp)
                            .fillMaxSize(),
                        shape = sheetShape,
                        colors = SurfaceDefaults.colors(
                            containerColor = scheme.sheetSurface,
                            contentColor = scheme.onSurface,
                        ),
                        border = Border(BorderStroke(1.5.dp, scheme.sheetBorder), shape = sheetShape),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(prismaGlassBrush(scheme.isDay)),
                        ) {
                            Column(
                                modifier = Modifier
                                    .width(96.dp)
                                    .fillMaxHeight()
                                    .padding(horizontal = 14.dp, vertical = 18.dp)
                                    .verticalScroll(rememberScrollState())
                                    .focusGroup(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                visibleCategories.forEachIndexed { index, category ->
                                    val isSelected = selectedCategory == category
                                    val meta = category.meta()
                                    val railShape = RoundedCornerShape(16.dp)
                                    var railFocused by remember { mutableStateOf(false) }
                                    Surface(
                                        selected = isSelected,
                                        onClick = {
                                            selectedCategory = category
                                            categoryPanelOpen = true
                                            runCatching { rightPanelFirstItemRequester.requestFocus() }
                                        },
                                        modifier = Modifier
                                            .size(56.dp)
                                            .focusRequester(categoryFocusRequesters.getValue(category))
                                            .onFocusChanged { railFocused = it.isFocused }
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
                                                if (index == 0 && topBarSettingsFocusRequester != null) {
                                                    up = topBarSettingsFocusRequester
                                                }
                                                if (index == visibleCategories.lastIndex) {
                                                    down = FocusRequester.Cancel
                                                }
                                                applyHorizontalFocus(
                                                    layoutDirection = layoutDirection,
                                                    start = FocusRequester.Cancel,
                                                    end = rightPanelFirstItemRequester,
                                                )
                                            },
                                        shape = SelectableSurfaceDefaults.shape(shape = railShape),
                                        colors = SelectableSurfaceDefaults.colors(
                                            containerColor = scheme.cardSurface,
                                            contentColor = scheme.onSurfaceVariant,
                                            focusedContainerColor = scheme.itemFocusedBg,
                                            focusedContentColor = scheme.itemFocusedText,
                                            pressedContainerColor = scheme.itemFocusedBg,
                                            pressedContentColor = scheme.itemFocusedText,
                                            selectedContainerColor = scheme.itemSelectedBg,
                                            selectedContentColor = scheme.itemSelectedText,
                                            focusedSelectedContainerColor = scheme.itemFocusedBg,
                                            focusedSelectedContentColor = scheme.itemFocusedText,
                                            pressedSelectedContainerColor = scheme.itemFocusedBg,
                                            pressedSelectedContentColor = scheme.itemFocusedText,
                                        ),
                                        border = SelectableSurfaceDefaults.border(
                                            border = Border(BorderStroke(1.dp, scheme.itemNormalBorder), shape = railShape),
                                            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = railShape),
                                            selectedBorder = Border(BorderStroke(scheme.selectedBorderWidth, scheme.itemSelectedBorder), shape = railShape),
                                            focusedSelectedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = railShape),
                                        ),
                                        scale = SelectableSurfaceDefaults.scale(
                                            focusedScale = scheme.focusScale,
                                            selectedScale = 1.0f,
                                            focusedSelectedScale = scheme.focusScale,
                                        ),
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            val tint = when {
                                                railFocused -> scheme.itemFocusedText
                                                isSelected -> scheme.itemSelectedText
                                                else -> scheme.onSurfaceVariant
                                            }
                                            if (meta.iconVector != null) {
                                                Icon(
                                                    imageVector = meta.iconVector,
                                                    contentDescription = stringResource(meta.labelRes),
                                                    tint = tint,
                                                    modifier = Modifier.size(24.dp),
                                                )
                                            } else if (meta.iconRes != null) {
                                                Icon(
                                                    painter = painterResource(meta.iconRes),
                                                    contentDescription = stringResource(meta.labelRes),
                                                    tint = tint,
                                                    modifier = Modifier.size(24.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = scheme.labelFont),
                                    color = scheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(scheme.sheetBorder),
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            ) {
                                sheetHeader(stringResource(R.string.settings_eyebrow_glass_prisma))
                                settingsCategoryContent()
                                settingsFooter()
                            }
                        }
                    }
                }
            }

            // 4a) Material Tonal: faixa horizontal centrada no topo (full-width) + coluna central max-w-5xl.
            PureGDesignProfile.MATERIAL_TONAL -> {
                Column(
                    modifier = outerModifier,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(scheme.surfaceContainerLow)
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        horizontalCategoryStrip(Modifier.widthIn(max = 1120.dp))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(scheme.outlineVariant.copy(alpha = 0.40f)),
                    )
                    Surface(
                        modifier = Modifier
                            .widthIn(max = 1024.dp)
                            .fillMaxWidth()
                            .weight(1f),
                        shape = sheetShape,
                        colors = SurfaceDefaults.colors(
                            containerColor = scheme.sheetSurface,
                            contentColor = scheme.onSurface,
                        ),
                        border = Border(BorderStroke(scheme.borderWidth, scheme.sheetBorder), shape = sheetShape),
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            sheetHeader(null)
                            settingsCategoryContent()
                            settingsFooter()
                        }
                    }
                }
            }

            // 4b) Material OLED / Slate: dock de alto contraste com bordas apenas em cima/baixo.
            PureGDesignProfile.MATERIAL_OLED -> {
                Column(
                    modifier = outerModifier
                        .drawBehind {
                            val stroke = 1.dp.toPx()
                            drawLine(
                                color = scheme.outline,
                                start = Offset(0f, 0f),
                                end = Offset(size.width, 0f),
                                strokeWidth = stroke,
                            )
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 1120.dp)
                            .fillMaxWidth()
                            .background(scheme.surfaceContainerLowest)
                            .border(1.dp, scheme.outline, RoundedCornerShape(16.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        horizontalCategoryStrip(Modifier.weight(1f))
                    }
                    Surface(
                        modifier = Modifier
                            .widthIn(max = 1024.dp)
                            .fillMaxWidth()
                            .weight(1f),
                        shape = sheetShape,
                        colors = SurfaceDefaults.colors(
                            containerColor = scheme.sheetSurface,
                            contentColor = scheme.onSurface,
                        ),
                        border = Border(BorderStroke(1.5.dp, scheme.outline), shape = sheetShape),
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            sheetHeader(stringResource(R.string.settings_eyebrow_oled_slate))
                            settingsCategoryContent()
                            settingsFooter()
                        }
                    }
                }
            }

            // 4c) Glass Cristal: sheet tvOS centrada max-w-3xl com cabeçalho interno.
            PureGDesignProfile.GLASS_CRISTAL -> {
                Box(
                    modifier = outerModifier,
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        modifier = Modifier
                            .widthIn(max = 768.dp)
                            .fillMaxHeight(),
                        shape = sheetShape,
                        colors = SurfaceDefaults.colors(
                            containerColor = scheme.sheetSurface,
                            contentColor = scheme.onSurface,
                        ),
                        border = Border(BorderStroke(scheme.borderWidth, scheme.sheetBorder), shape = sheetShape),
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = activeThemeLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = scheme.labelFont,
                                    ),
                                    color = scheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(scheme.cardSurface)
                                        .border(1.dp, scheme.sheetBorder, RoundedCornerShape(999.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    horizontalCategoryStrip(Modifier.fillMaxWidth())
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(scheme.sheetBorder),
                            )
                            settingsCategoryContent()
                            settingsFooter()
                        }
                    }
                }
            }

            // 4d) Nothing Mono: prateleiras horizontais de largura total (max-w-6xl), sem contentor.
            PureGDesignProfile.NOTHING_MONO -> {
                Column(
                    modifier = outerModifier,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 1152.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(selectedCategory.meta().labelRes),
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontFamily = scheme.displayFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 32.sp,
                                ),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = activeThemeLabel,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "%02d · %s".format(
                                selectedCategoryIndex + 1,
                                stringResource(selectedCategory.meta().labelRes).uppercase(),
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = scheme.labelFont),
                            color = if (scheme.isDay) scheme.onSurface else Color.White,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .widthIn(max = 1152.dp)
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(scheme.sheetBorder),
                    )
                    Box(
                        modifier = Modifier
                            .widthIn(max = 1152.dp)
                            .fillMaxWidth()
                            .weight(1f),
                    ) {
                        horizontalCategoryStrip(Modifier.fillMaxWidth())
                        Column(modifier = Modifier.fillMaxSize()) {
                            settingsCategoryContent()
                            settingsFooter()
                        }
                    }
                }
            }
        }
    }
    }

    if (showAboutModal) {
        io.pureg.launcher.ui.about.AboutSettingsModal(
            editionLabel = editionLabel,
            updaterGateway = updaterGateway,
            autoCheckUpdatesOnStartup = uiState.autoCheckUpdatesOnStartup,
            onAutoCheckUpdatesOnStartupToggle = onAutoCheckUpdatesOnStartupToggle,
            onDismiss = { showAboutModal = false },
            onClosedFocusRequester = footerAboutFocusRequester,
        )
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

