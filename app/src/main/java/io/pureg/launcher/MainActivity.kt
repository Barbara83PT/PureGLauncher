package io.pureg.launcher

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.view.KeyEvent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
import io.pureg.launcher.core.system.LocaleHelper
import io.pureg.launcher.core.system.SystemIntentHelper
import io.pureg.launcher.feature.apps.AppIconShape
import io.pureg.launcher.feature.apps.AppIconSize
import io.pureg.launcher.feature.apps.AppLaunchHelper
import io.pureg.launcher.feature.apps.AppsFilterOption
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.feature.debloat.DebloatFeatureProvider
import io.pureg.launcher.feature.dns.ApplyDnsResult
import io.pureg.launcher.feature.dns.DEFAULT_PRIVATE_DNS_HOST
import io.pureg.launcher.feature.dns.PrivateDnsMode
import io.pureg.launcher.feature.homebutton.HomeRedirectPromptPolicy
import io.pureg.launcher.feature.homebutton.PureGHomeAccessibilityService
import io.pureg.launcher.feature.homebutton.RemoteRemapStore
import io.pureg.launcher.feature.updater.UpdaterGateway
import io.pureg.launcher.feature.wallpaper.data.OpenMeteoClient
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.WallpaperPreviewOverride
import io.pureg.launcher.feature.wallpaper.ui.DynamicWallpaperLayer
import io.pureg.launcher.feature.wallpaper.ui.formatMinutesOfDay
import io.pureg.launcher.feature.wallpaper.ui.labelRes
import io.pureg.launcher.feature.wallpaper.ui.moonPhaseLabelRes
import io.pureg.launcher.feature.watchnext.WatchNextProgramItem
import io.pureg.launcher.feature.watchnext.WatchNextRepository
import io.pureg.launcher.feature.widgets.VerifiedWidgetCardData
import io.pureg.launcher.ui.AppTileSource
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.LauncherViewModel
import io.pureg.launcher.ui.components.AppContextMenuDialog
import io.pureg.launcher.ui.components.LauncherWallpaperLayer
import io.pureg.launcher.ui.components.MoveAppToFolderDialog
import io.pureg.launcher.ui.components.PureGStatusPill
import io.pureg.launcher.ui.components.OnboardingSetupDialog
import io.pureg.launcher.ui.components.PureGScreensaverOverlay
import io.pureg.launcher.ui.glass.ExpressiveModalBackdropHost
import io.pureg.launcher.ui.glass.GlassScreenGeometry
import io.pureg.launcher.ui.glass.LocalGlassBackdropSnapshot
import io.pureg.launcher.ui.glass.LocalGlassScreenGeometry
import io.pureg.launcher.ui.glass.LocalModalBlurController
import io.pureg.launcher.ui.glass.ModalBlurController
import io.pureg.launcher.ui.glass.readViewScreenOrigin
import io.pureg.launcher.ui.glass.rememberGlassBackdropSnapshot
import io.pureg.launcher.ui.navigation.LauncherDestination
import io.pureg.launcher.ui.navigation.TopNavigationBar
import io.pureg.launcher.ui.screens.AppsScreen
import io.pureg.launcher.ui.screens.HomeScreen
import io.pureg.launcher.ui.screens.SettingsScreen
import io.pureg.launcher.ui.screens.WatchNextScreen
import io.pureg.launcher.ui.screens.WidgetsScreen
import io.pureg.launcher.ui.theme.LocalExpressiveVisualConfig
import io.pureg.launcher.ui.theme.ExpressiveAccentPalette
import io.pureg.launcher.ui.theme.GlyphAccentPalette
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.LiquidGlassVariant
import io.pureg.launcher.ui.theme.PrismaAccentPalette
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.PureGTheme
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.WallpaperScrimProgression
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference
import java.time.LocalDate

class MainActivity : ComponentActivity() {

    private val appContainer: AppContainer
        get() = (application as PureGApplication).container

    private val viewModel: LauncherViewModel by viewModels {
        LauncherViewModel.factory(appContainer)
    }

    private var pendingVpnHostname: String = DEFAULT_PRIVATE_DNS_HOST
    private val homePressNonce = MutableStateFlow(0L)

    private val vpnPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (!appContainer.localDnsVpnGateway.isSupported) return@registerForActivityResult
        if (result.resultCode == Activity.RESULT_OK) {
            appContainer.localDnsVpnGateway.start(this, pendingVpnHostname)
            viewModel.refreshSystemModules()
        } else {
            showShortToast(getString(R.string.dns_vpn_permission_denied))
        }
    }

    private val watchNextPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            LauncherPreferencesRepository.setWatchNextPermissionPermanentlyDenied(this, false)
            LauncherPreferencesRepository.setWatchNextGrantedViaAdb(this, false)
            viewModel.refreshWatchNext()
        } else if (!WatchNextRepository.isReadTvListingsRuntimeRequestable(this)) {
            LauncherPreferencesRepository.setWatchNextPermissionPermanentlyDenied(this, false)
            showShortToast(getString(R.string.watch_next_permission_oem_restricted_toast))
        } else {
            val permanentlyDenied = !ActivityCompat.shouldShowRequestPermissionRationale(
                this,
                WatchNextRepository.READ_TV_LISTINGS_PERMISSION,
            )
            LauncherPreferencesRepository.setWatchNextPermissionPermanentlyDenied(
                this,
                permanentlyDenied,
            )
            showShortToast(getString(R.string.watch_next_permission_denied))
        }
    }

    private fun requestOrOpenWatchNextPermission() {
        val alreadyGranted = ContextCompat.checkSelfPermission(
            this,
            WatchNextRepository.READ_TV_LISTINGS_PERMISSION,
        ) == PackageManager.PERMISSION_GRANTED
        if (alreadyGranted) {
            LauncherPreferencesRepository.setWatchNextPermissionPermanentlyDenied(this, false)
            viewModel.refreshWatchNext()
            return
        }

        if (!WatchNextRepository.isReadTvListingsRuntimeRequestable(this)) {
            LauncherPreferencesRepository.setWatchNextPermissionPermanentlyDenied(this, false)
            if (appContainer.debloatFeatureProvider.capability.isCompanionReady) {
                viewModel.refreshWatchNext()
            } else {
                showShortToast(getString(R.string.watch_next_permission_oem_restricted_toast))
            }
            return
        }

        val permanentlyDenied =
            LauncherPreferencesRepository.isWatchNextPermissionPermanentlyDenied(this)
        if (permanentlyDenied) {
            if (!SystemIntentHelper.openAppDetailsSettings(this)) {
                showShortToast(getString(R.string.settings_action_unavailable))
            }
        } else {
            watchNextPermissionLauncher.launch(WatchNextRepository.READ_TV_LISTINGS_PERMISSION)
        }
    }

    override fun attachBaseContext(newBase: Context) {
        val savedLanguageTag = LauncherPreferencesRepository.readCachedLanguageTag(newBase)
        super.attachBaseContext(LocaleHelper.wrapContextIfNeeded(newBase, savedLanguageTag))
    }

    private val screenActiveHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val clearKeepScreenOnRunnable = Runnable {
        window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun keepScreenActiveTemporarily() {
        window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        screenActiveHandler.removeCallbacks(clearKeepScreenOnRunnable)
        screenActiveHandler.postDelayed(clearKeepScreenOnRunnable, 5 * 60_000L)
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        keepScreenActiveTemporarily()
    }

    override fun onPause() {
        screenActiveHandler.removeCallbacks(clearKeepScreenOnRunnable)
        window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        keepScreenActiveTemporarily()
        if (ContextCompat.checkSelfPermission(
                this,
                WatchNextRepository.READ_TV_LISTINGS_PERMISSION,
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            LauncherPreferencesRepository.setWatchNextPermissionPermanentlyDenied(this, false)
        }
        viewModel.onActivityResumed()
    }

    private val pendingRemapRoute = MutableStateFlow<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val remapRoute = intent.getStringExtra(PureGHomeAccessibilityService.EXTRA_REMAP_ROUTE)
        if (remapRoute != null) {
            pendingRemapRoute.value = remapRoute
            return
        }
        if (isHomeRedirectIntent(intent)) {
            viewModel.onHomeButtonPressed()
            homePressNonce.value += 1L
        }
    }

    private fun isHomeRedirectIntent(intent: Intent?): Boolean {
        if (intent == null) return false
        if (intent.getBooleanExtra(PureGHomeAccessibilityService.EXTRA_FROM_HOME_REDIRECT, false)) {
            return true
        }
        return intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(KEY_PENDING_VPN_HOSTNAME, pendingVpnHostname)
        super.onSaveInstanceState(outState)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val existing = activeInstanceRef?.get()
        if (existing != null && existing !== this && !existing.isFinishing && !existing.isDestroyed) {
            val currentIsHome = isHomeRedirectIntent(intent)
            val existingIsHome = existing.isHomeRedirectIntent(existing.intent)
            if (!currentIsHome && existingIsHome) {
                val bringHomeIntent = Intent(this, MainActivity::class.java).apply {
                    action = Intent.ACTION_MAIN
                    addCategory(Intent.CATEGORY_HOME)
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP,
                    )
                }
                runCatching { startActivity(bringHomeIntent) }
                finishAndRemoveTask()
                return
            }
            if (!existing.isChangingConfigurations) {
                runCatching { existing.finishAndRemoveTask() }
            }
        }
        activeInstanceRef = WeakReference(this)

        if (savedInstanceState != null) {
            pendingVpnHostname = savedInstanceState.getString(KEY_PENDING_VPN_HOSTNAME)
                ?: DEFAULT_PRIVATE_DNS_HOST
        }

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val activeDestination by viewModel.activeDestinationFlow.collectAsStateWithLifecycle()
            val homePressCount by homePressNonce.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current

            LaunchedEffect(lifecycleOwner) {
                lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    while (true) {
                        viewModel.tickWallpaperClock()
                        val nowMs = System.currentTimeMillis()
                        val delayMs = (60_000L - (nowMs % 60_000L)).coerceIn(1_000L, 60_000L)
                        delay(delayMs)
                    }
                }
            }

            PureGTheme(
                performanceProfile = uiState.memoryProfile,
                menuThemeMode = uiState.menuThemeMode,
                materialVariant = uiState.materialVariant,
                nothingVariant = uiState.nothingVariant,
                nothingDotDensity = uiState.nothingDotDensity,
                nothingMonoDirectInversion = uiState.nothingMonoDirectInversion,
                nothingDotMatrixClockEnabled = uiState.nothingDotMatrixClockEnabled,
                liquidGlassVariant = uiState.liquidGlassVariant,
                expressiveAccentPalette = uiState.expressiveAccentPalette,
                prismaAccentPalette = uiState.prismaAccentPalette,
                glyphAccentPalette = uiState.glyphAccentPalette,
                dayPeriod = uiState.dayPeriod,
                expressiveFocusScaleEnabled = uiState.expressiveFocusScaleEnabled,
                dominantIconAccentEnabled = uiState.dominantIconAccentEnabled,
                visualConfig = uiState.visualConfig,
            ) {
                var showScreensaverOverlay by remember { mutableStateOf(false) }
                var forceShowOnboarding by remember { mutableStateOf(false) }
                // Feedback de falha de cifragem de token (fail-closed): toast localizado
                // apenas quando o nonce muda (nunca em cada recomposição).
                var lastTokenEncryptErrorSeen by remember { mutableIntStateOf(0) }
                LaunchedEffect(uiState.tokenEncryptErrorNonce) {
                    if (uiState.tokenEncryptErrorNonce > lastTokenEncryptErrorSeen) {
                        lastTokenEncryptErrorSeen = uiState.tokenEncryptErrorNonce
                        showShortToast(getString(R.string.token_encrypt_failed))
                    }
                }
                val remapRoute by pendingRemapRoute.collectAsStateWithLifecycle()
                LaunchedEffect(remapRoute) {
                    when (remapRoute) {
                        PureGHomeAccessibilityService.ROUTE_HOME -> {
                            showScreensaverOverlay = false
                            viewModel.selectDestination(LauncherDestination.HOME)
                        }
                        PureGHomeAccessibilityService.ROUTE_APPS -> {
                            showScreensaverOverlay = false
                            viewModel.selectDestination(LauncherDestination.APPS)
                        }
                        PureGHomeAccessibilityService.ROUTE_SETTINGS -> {
                            showScreensaverOverlay = false
                            viewModel.selectDestination(LauncherDestination.SETTINGS)
                        }
                        PureGHomeAccessibilityService.ROUTE_SCREENSAVER -> {
                            showScreensaverOverlay = true
                        }
                    }
                    if (remapRoute != null) {
                        pendingRemapRoute.value = null
                    }
                }
                var homeBackReturnNonce by remember { mutableIntStateOf(0) }
                val modalBlurController = remember { ModalBlurController() }
                val dynamicWallpaper = uiState.dynamicWallpaperUiState
                val activeScene = dynamicWallpaper.scene.takeIf { dynamicWallpaper.isEnabled }
                // Progressão DreamService (0 %) < Início (0.24) < Continuar a Ver (0.48),
                // animada por animateFloatAsState no DynamicWallpaperLayer.
                val targetScrim = WallpaperScrimProgression.resolve(
                    isDreamService = dynamicWallpaper.isFullScreenPreview,
                    destination = activeDestination.toScrimDestination(),
                )
                val animatedScrim by animateFloatAsState(
                    targetValue = targetScrim,
                    animationSpec = tween(durationMillis = 420),
                    label = "wallpaper_scrim_progression",
                )
                val backdropExtraScrim = if (activeScene == null) 0f else animatedScrim
                val effectiveVisualConfig = LocalExpressiveVisualConfig.current
                val glassBackdrop = rememberGlassBackdropSnapshot(
                    enabled = effectiveVisualConfig.enableLiquidGlassShader ||
                        effectiveVisualConfig.enableLiquidClock ||
                        effectiveVisualConfig.enableDialogBackdropBlur,
                    dynamicScene = activeScene,
                    wallpaperSpec = uiState.wallpaperSpec,
                    extraScrimAlpha = backdropExtraScrim,
                )
                val rootView = LocalView.current
                var profilesOpenNonce by remember { mutableStateOf(0) }
                var screenGeometry by remember { mutableStateOf(GlassScreenGeometry()) }

                LaunchedEffect(homePressCount) {
                    if (homePressCount > 0L) {
                        showScreensaverOverlay = false
                    }
                }

                BackHandler(enabled = true) {
                    when {
                        uiState.dynamicWallpaperUiState.isFullScreenPreview -> {
                            viewModel.setWallpaperFullScreenPreview(false)
                        }
                        showScreensaverOverlay -> showScreensaverOverlay = false
                        uiState.moveFolderTarget != null -> viewModel.dismissMoveToFolderDialog()
                        uiState.contextMenuTarget != null -> viewModel.dismissContextMenu()
                        uiState.moveModeState != null -> viewModel.finishMoveMode()
                        activeDestination != LauncherDestination.HOME -> {
                            viewModel.selectDestination(LauncherDestination.HOME)
                            homeBackReturnNonce += 1
                        }
                        else -> {
                            // No Início (sem modais nem prévia em ecrã cheio): BACK apenas
                            // devolve o foco ao início do conteúdo de forma previsível.
                            // NUNCA abre o protetor de ecrã por acidente — o gesto universal
                            // de saída não pode transformar-se numa sequela BACK→dream→BACK.
                            homeBackReturnNonce += 1
                        }
                    }
                }

                CompositionLocalProvider(
                    LocalModalBlurController provides modalBlurController,
                    LocalGlassBackdropSnapshot provides glassBackdrop,
                    LocalGlassScreenGeometry provides screenGeometry,
                ) {
                    ExpressiveModalBackdropHost(
                        controller = modalBlurController,
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { coords ->
                                val size = coords.size
                                val offset = readViewScreenOrigin(rootView)
                                if (size != IntSize.Zero &&
                                    (screenGeometry.rootSizePx != size || screenGeometry.rootScreenOffsetPx != offset)
                                ) {
                                    screenGeometry = GlassScreenGeometry(
                                        rootSizePx = size,
                                        rootScreenOffsetPx = offset,
                                    )
                                }
                            },
                    ) {
                        PureGLauncherShell(
                    uiState = uiState,
                    activeDestination = activeDestination,
                    homeBackReturnNonce = homeBackReturnNonce,
                    profilesOpenNonce = profilesOpenNonce,
                    debloatFeatureProvider = appContainer.debloatFeatureProvider,
                    onSelectDestination = viewModel::selectDestination,
                    onLaunchApp = { app ->
                        if (AppLaunchHelper.launchApp(this@MainActivity, app)) {
                            viewModel.recordAppLaunch(app.packageName)
                        } else {
                            showShortToast(getString(R.string.apps_launch_error, app.label))
                        }
                    },
                    onOpenAppMenu = viewModel::openContextMenu,
                    onMoveFavoriteDelta = { delta ->
                        viewModel.moveActiveApp(delta = delta, activeFilter = null)
                    },
                    onMoveAppGridDelta = { delta, filter ->
                        viewModel.moveActiveApp(delta = delta, activeFilter = filter)
                    },
                    onFinishMoveMode = viewModel::finishMoveMode,
                    onCycleAppsSortOrder = viewModel::cycleAppsSortOrder,
                    onCycleAppsViewMode = viewModel::cycleAppsViewMode,
                    onUngroupAppFolder = viewModel::deleteAppFolder,
                    onMediaPlayPause = viewModel::mediaPlayPause,
                    onMediaSkipPrevious = viewModel::mediaSkipPrevious,
                    onMediaSkipNext = viewModel::mediaSkipNext,
                    onOpenNowPlayingApp = {
                        if (!viewModel.openNowPlayingApp(this@MainActivity)) {
                            showShortToast(getString(R.string.settings_action_unavailable))
                        }
                    },
                    onOpenWidget = { widget ->
                        if (!viewModel.openWidgetAction(this@MainActivity, widget)) {
                            showShortToast(getString(R.string.widgets_host_open_error, widget.title))
                        }
                    },
                    onRefreshWidgets = viewModel::refreshWidgets,
                    onOpenSettingsSection = viewModel::openSettingsSection,
                    onRefreshWatchNext = viewModel::refreshWatchNext,
                    onRequestWatchNextPermission = ::requestOrOpenWatchNextPermission,
                    onOpenWatchNextPermissionSettings = {
                        if (!WatchNextRepository.isReadTvListingsRuntimeRequestable(this@MainActivity)) {
                            showShortToast(getString(R.string.watch_next_permission_oem_restricted_toast))
                        } else if (!SystemIntentHelper.openAppDetailsSettings(this@MainActivity)) {
                            showShortToast(getString(R.string.settings_action_unavailable))
                        }
                    },
                    onOpenWatchNextProgram = { item ->
                        if (!viewModel.openWatchNextProgram(this@MainActivity, item)) {
                            showShortToast(getString(R.string.watch_next_resume_error, item.title))
                        }
                    },
                    onOpenWatchNextSettings = viewModel::openWatchNextSettings,
                    onConsumeSettingsNavigationTarget = viewModel::consumeSettingsNavigationTarget,
                    onUltraLightToggle = { enabled -> viewModel.setMemoryProfileMode(if (enabled) io.pureg.launcher.core.performance.MemoryProfileMode.ULTRA_LIGHT else io.pureg.launcher.core.performance.MemoryProfileMode.AUTO) },
                    onMemoryProfileModeChange = viewModel::setMemoryProfileMode,
                    onLiquidGlassToggle = viewModel::setLiquidGlassEnabled,
                    onLiquidClockToggle = viewModel::setLiquidClockEnabled,
                    onMenuThemeModeChange = viewModel::setMenuThemeMode,
                    onMaterialVariantChange = viewModel::setMaterialVariant,
                    onNothingVariantChange = viewModel::setNothingVariant,
                    onNothingDotDensityChange = viewModel::setNothingDotDensity,
                    onNothingDotMatrixClockEnabled = viewModel::setNothingDotMatrixClockEnabled,
                    onNothingMonoDirectInversion = viewModel::setNothingMonoDirectInversion,
                    onLiquidGlassVariantChange = viewModel::setLiquidGlassVariant,
                    onGlassDayNightModeChange = viewModel::setGlassDayNightMode,
                    onExpressiveAccentPaletteChange = viewModel::setExpressiveAccentPalette,
                    onPrismaAccentPaletteChange = viewModel::setPrismaAccentPalette,
                    onGlyphAccentPaletteChange = viewModel::setGlyphAccentPalette,
                    onAppIconShapeChange = viewModel::setAppIconShape,
                    onAppIconSizeChange = viewModel::setAppIconSize,
                    onDominantIconAccentEnabled = viewModel::setDominantIconAccentEnabled,
                    onShowWidgetsTab = viewModel::setShowWidgetsTab,
                    onMediaIslandEnabled = viewModel::setMediaIslandEnabled,
                    onTopBarVpnBadgeEnabled = viewModel::setTopBarVpnBadgeEnabled,
                    // O estado do modal vive dentro de PureGLauncherShell; aqui apenas se
                    // sinaliza a abertura via nonce (incremento = pedido de abertura).
                    onOpenProfiles = { profilesOpenNonce += 1 },
                    onSaveProfiles = viewModel::setProfiles,
                    onSetAccessPin = viewModel::setAccessPin,
                    onCompletePinUnlock = viewModel::completePinUnlock,
                    onCancelPinUnlock = viewModel::cancelPinUnlock,
                    onExpressiveFocusScaleEnabled = viewModel::setExpressiveFocusScaleEnabled,
                    onStaticWallpaperStyle = viewModel::setStaticWallpaperStyle,
                    onWatchNextIncludeAppChannelsToggle = viewModel::setWatchNextIncludeAppChannels,
                    onShowWatchNextDiagnosticsToggle = viewModel::setShowWatchNextDiagnostics,
                    onWatchNextServiceToggle = viewModel::setWatchNextPackageEnabled,
                    onContinueWatchingHeroToggle = viewModel::setContinueWatchingHeroEnabled,
                    onWatchNextBackdropEdgeToEdgeToggle = viewModel::setWatchNextBackdropEdgeToEdge,
                    onWatchNextCardFormatChange = viewModel::setWatchNextCardFormat,
                    onTmdbReadAccessTokenSave = viewModel::setTmdbReadAccessToken,
                    onTmdbEnrichmentEnabled = viewModel::setTmdbEnrichmentEnabled,
                    onSimklAuthorized = viewModel::setSimklAccessToken,
                    onSimklDisconnect = viewModel::disconnectSimkl,
                    onSimklPlaybackTargetChange = viewModel::setSimklPlaybackTarget,
                    onSimklSyncNow = viewModel::syncSimklNow,
                    onClearSimklManualSyncState = viewModel::clearSimklManualSyncState,
                    onAutoCheckUpdatesOnStartupToggle = viewModel::setAutoCheckUpdatesOnStartup,
                    updaterGateway = appContainer.updaterGateway,
                    onPlayContinueWatching = { item ->
                        if (!viewModel.openContinueWatchingItem(this@MainActivity, item)) {
                            showShortToast(getString(R.string.settings_action_unavailable))
                        }
                    },
                    onEnrichContinueWatching = { item ->
                        viewModel.enrichContinueWatchingItem(this@MainActivity, item)
                    },
                    onLanguageChange = { languageTag ->
                        viewModel.setPreferredLanguageTag(languageTag)
                        val needsRecreate = LocaleHelper.applyLanguage(this@MainActivity, languageTag)
                        if (needsRecreate) {
                            recreate()
                        }
                    },
                    onWeatherCityChange = viewModel::setWeatherCity,
                    onDynamicWallpaperEnabledToggle = viewModel::setDynamicWallpaperEnabled,
                    onDynamicWallpaperSkyOnlyHomeToggle = viewModel::setDynamicWallpaperSkyOnlyHome,
                    onDynamicWallpaperChristmasModeChange = viewModel::setDynamicWallpaperChristmasMode,
                    isScreensaverActive = showScreensaverOverlay,
                    onDynamicWallpaperRefreshNow = viewModel::refreshDynamicWallpaperNow,
                    onDynamicWallpaperSearchCities = viewModel::searchWallpaperCities,
                    onDynamicWallpaperSelectCity = viewModel::selectWallpaperCity,
                    onDynamicWallpaperSelectQuickCity = viewModel::selectQuickWallpaperCity,
                    onDynamicWallpaperClearCitySearch = viewModel::clearWallpaperCitySearch,
                    onDynamicWallpaperAutoDetectLocation = viewModel::autoDetectWallpaperLocation,
                    onDynamicWallpaperPreviewChange = viewModel::updateWallpaperPreviewOverride,
                    onDynamicWallpaperResetPreview = viewModel::resetWallpaperPreview,
                    onDynamicWallpaperEnterFullScreen = { viewModel.setWallpaperFullScreenPreview(true) },
                    onDynamicWallpaperExitFullScreen = { viewModel.setWallpaperFullScreenPreview(false) },
                    onRevealPersonalMessage = viewModel::revealPersonalMessage,
                    onPersonalMessageForeground = viewModel::refreshPersonalMessageIfNeeded,
                    onPersonalMessageDateChanged = viewModel::onCalendarDateChanged,
                    onPersonalMessageEnabledToggle = viewModel::setPersonalMessageEnabled,
                    onPersonalMessageUrlSave = viewModel::savePersonalMessageFeedUrl,
                    onPersonalMessageTestSync = viewModel::testAndSyncPersonalMessage,
                    onApplyPrivateDns = { mode, customHost ->
                        when (val result = viewModel.applyPrivateDns(mode, customHost)) {
                            is ApplyDnsResult.AppliedViaSystem -> {
                                val label = result.activeHostname ?: getString(R.string.dns_mode_off)
                                showShortToast(getString(R.string.dns_apply_success, label))
                            }
                            ApplyDnsResult.LocalVpnStopped ->
                                showShortToast(getString(R.string.dns_vpn_stopped))
                            ApplyDnsResult.PermissionRequired ->
                                showShortToast(getString(R.string.dns_permission_needed_toast))
                            ApplyDnsResult.InvalidHostname ->
                                showShortToast(getString(R.string.dns_dialog_invalid_host))
                            ApplyDnsResult.Failed ->
                                showShortToast(getString(R.string.dns_apply_error))
                        }
                    },
                    onToggleLocalDnsVpn = { hostname ->
                        val gateway = appContainer.localDnsVpnGateway
                        if (!gateway.isSupported) return@PureGLauncherShell
                        if (gateway.isRunning.value) {
                            gateway.stop(this@MainActivity)
                            viewModel.refreshSystemModules()
                        } else {
                            pendingVpnHostname = hostname
                            val prepareIntent = gateway.prepareConsentIntent(this@MainActivity)
                            if (prepareIntent != null) {
                                vpnPermissionLauncher.launch(prepareIntent)
                            } else {
                                gateway.start(this@MainActivity, hostname)
                                viewModel.refreshSystemModules()
                            }
                        }
                    },
                    onDreamClockToggle = viewModel::setDreamShowClock,
                    onDreamWeekdayToggle = viewModel::setDreamShowWeekday,
                    onDreamWeatherToggle = viewModel::setDreamShowWeather,
                    onDreamNowPlayingToggle = viewModel::setDreamShowNowPlaying,
                    onSetAsSystemDream = {
                        if (viewModel.applySystemDream()) {
                            showShortToast(getString(R.string.screensaver_set_default_success))
                        } else if (!SystemIntentHelper.openDreamSettings(this@MainActivity)) {
                            showShortToast(getString(R.string.settings_action_unavailable))
                        }
                    },
                    onHomeButtonInterceptToggle = { enabled ->
                        if (!enabled && !RemoteRemapStore.hasAnyMapping(this@MainActivity)) {
                            LauncherPreferencesRepository.setAccessibilityWasConnectedSync(
                                this@MainActivity,
                                false,
                            )
                        }
                        viewModel.setHomeButtonInterceptEnabled(enabled)
                    },
                    onAccessibilityDisclosureDeclined = {
                        viewModel.setAccessibilityDisclosureDeclined(true)
                    },
                    onAccessibilityDisclosureAccepted = {
                        viewModel.setAccessibilityDisclosureDeclined(false)
                    },
                    onRestoreStockLauncher = {
                        viewModel.setHomeButtonInterceptEnabled(false)
                        if (!SystemIntentHelper.openHomeLauncherSettings(this@MainActivity)) {
                            showShortToast(getString(R.string.settings_action_unavailable))
                        }
                    },
                    onRefreshSystemModules = viewModel::refreshSystemModules,
                    onActionUnavailable = {
                        showShortToast(getString(R.string.settings_action_unavailable))
                    },
                    onToggleFavorite = viewModel::toggleFavorite,
                    onOpenOnboardingNow = { forceShowOnboarding = true },
                    onResetOnboardingFlag = {
                        viewModel.setOnboardingCompleted(false)
                        showShortToast(getString(R.string.settings_dev_lab_reset_onboarding_done))
                    },
                )
                    } // fecha ExpressiveModalBackdropHost

                val menuTarget = uiState.contextMenuTarget
                var appInfoTarget by remember { mutableStateOf<io.pureg.launcher.feature.apps.InstalledApp?>(null) }
                if (menuTarget != null) {
                    val currentFolderName = uiState.appFolders
                        .firstOrNull { menuTarget.app.packageName in it.packageNames }
                        ?.name
                    AppContextMenuDialog(
                        app = menuTarget.app,
                        currentFolderName = currentFolderName,
                        onDismiss = viewModel::dismissContextMenu,
                        onOpenApp = {
                            viewModel.dismissContextMenu()
                            if (AppLaunchHelper.launchApp(this@MainActivity, menuTarget.app)) {
                                viewModel.recordAppLaunch(menuTarget.app.packageName)
                            } else {
                                showShortToast(getString(R.string.apps_launch_error, menuTarget.app.label))
                            }
                        },
                        onToggleFavorite = { viewModel.toggleFavorite(menuTarget.app.packageName) },
                        onMove = { viewModel.startMoveMode(menuTarget.app, menuTarget.source) },
                        onMoveToFolder = { viewModel.openMoveToFolderDialog(menuTarget.app) },
                        onToggleHidden = {
                            viewModel.setAppHidden(
                                packageName = menuTarget.app.packageName,
                                hidden = !menuTarget.app.isHidden,
                            )
                        },
                        onOpenAppInfo = {
                            appInfoTarget = menuTarget.app
                            viewModel.dismissContextMenu()
                        },
                        onUninstall = {
                            viewModel.dismissContextMenu()
                            if (menuTarget.app.isSystemApp) {
                                showShortToast(
                                    getString(
                                        R.string.apps_uninstall_system_unavailable,
                                        menuTarget.app.label,
                                    ),
                                )
                            } else if (!AppLaunchHelper.requestUninstall(
                                    this@MainActivity,
                                    menuTarget.app.packageName,
                                )
                            ) {
                                showShortToast(
                                    getString(R.string.apps_uninstall_error, menuTarget.app.label),
                                )
                            }
                        },
                        showMoveAction = true,
                    )

                val infoTarget = appInfoTarget
                if (infoTarget != null) {
                    val infoVersion = remember(infoTarget.packageName) {
                        runCatching {
                            this@MainActivity.packageManager.getPackageInfo(infoTarget.packageName, 0).versionName
                        }.getOrNull()
                    }
                    io.pureg.launcher.ui.components.AppInfoDialog(
                        app = infoTarget,
                        versionName = infoVersion,
                        onDismiss = { appInfoTarget = null },
                        onOpenApp = {
                            appInfoTarget = null
                            if (AppLaunchHelper.launchApp(this@MainActivity, infoTarget)) {
                                viewModel.recordAppLaunch(infoTarget.packageName)
                            } else {
                                showShortToast(getString(R.string.apps_launch_error, infoTarget.label))
                            }
                        },
                        onToggleFavorite = { viewModel.toggleFavorite(infoTarget.packageName) },
                        onToggleHidden = {
                            viewModel.setAppHidden(
                                packageName = infoTarget.packageName,
                                hidden = !infoTarget.isHidden,
                            )
                            appInfoTarget = null
                        },
                        onOpenSystemInfo = {
                            appInfoTarget = null
                            if (!SystemIntentHelper.openAppDetailsSettings(this@MainActivity, infoTarget.packageName)) {
                                showShortToast(getString(R.string.settings_action_unavailable))
                            }
                        },
                        onUninstallConfirmed = {
                            appInfoTarget = null
                            if (infoTarget.isSystemApp) {
                                showShortToast(getString(R.string.app_info_uninstall_system_unavailable, infoTarget.label))
                            } else if (!AppLaunchHelper.requestUninstall(this@MainActivity, infoTarget.packageName)) {
                                showShortToast(getString(R.string.apps_uninstall_error, infoTarget.label))
                            }
                        },
                    )
                }
                }

                val moveFolderTarget = uiState.moveFolderTarget
                if (moveFolderTarget != null) {
                    MoveAppToFolderDialog(
                        app = moveFolderTarget,
                        existingFolders = uiState.appFolders,
                        onDismiss = viewModel::dismissMoveToFolderDialog,
                        onMoveToFolder = { folderId, folderName ->
                            viewModel.moveAppToFolder(
                                packageName = moveFolderTarget.packageName,
                                folderId = folderId,
                                folderName = folderName,
                            )
                        },
                        onRemoveFromFolders = {
                            viewModel.removeAppFromFolders(moveFolderTarget.packageName)
                        },
                    )
                }

                AnimatedVisibility(
                    visible = showScreensaverOverlay,
                    enter = fadeIn(animationSpec = tween(durationMillis = 650)),
                    exit = fadeOut(animationSpec = tween(durationMillis = 350)),
                ) {
                    val hasLiveDynamicWallpaper = uiState.dynamicWallpaperUiState.isEnabled &&
                        uiState.dynamicWallpaperUiState.scene != null
                    PureGScreensaverOverlay(
                        config = uiState.screensaverConfig,
                        weatherState = uiState.weatherState,
                        nowPlaying = uiState.nowPlaying,
                        onDismiss = { showScreensaverOverlay = false },
                        dynamicWallpaperUri = uiState.dynamicWallpaperUiState
                            .takeIf { it.isEnabled }
                            ?.scene
                            ?.primaryImageUri,
                        useDialog = !hasLiveDynamicWallpaper,
                        transparentBackground = hasLiveDynamicWallpaper,
                    )
                }

                var showAccessibilityRecoveryDialog by remember { mutableStateOf(false) }
                var showCompanionRecoveryOverlay by remember { mutableStateOf(false) }
                var checkedAccessibilityRecovery by remember { mutableStateOf(false) }
                // Último estado conhecido do serviço: permite reavaliar em resume quando
                // o serviço cai depois do arranque (revogação nas Definições Android),
                // sem remostrar o diálogo a cada recomposição nem em cada resume normal.
                var lastKnownAccessibilityEnabled by remember { mutableStateOf<Boolean?>(null) }
                LaunchedEffect(uiState.homeButtonConfig.isServiceEnabledInSystem) {
                    val enabledNow = uiState.homeButtonConfig.isServiceEnabledInSystem
                    val wasEnabled = lastKnownAccessibilityEnabled
                    lastKnownAccessibilityEnabled = enabledNow
                    if (wasEnabled == true && !enabledNow) {
                        // Caiu durante a sessão: volta a avaliar na próxima composição.
                        checkedAccessibilityRecovery = false
                    }
                }

                LaunchedEffect(
                    uiState.onboardingCompleted,
                    uiState.accessibilityDisclosureDeclined,
                    forceShowOnboarding,
                    uiState.homeButtonConfig.isServiceEnabledInSystem,
                    uiState.homeButtonConfig.isInterceptEnabled,
                    uiState.homeButtonConfig.isResolvedAsDefaultHome,
                ) {
                    if (uiState.homeButtonConfig.isServiceEnabledInSystem) {
                        showAccessibilityRecoveryDialog = false
                        checkedAccessibilityRecovery = true
                        return@LaunchedEffect
                    }
                    if (checkedAccessibilityRecovery || !uiState.onboardingCompleted || forceShowOnboarding) {
                        return@LaunchedEffect
                    }
                    delay(650L)
                    checkedAccessibilityRecovery = true
                    // Auditoria A2 + M4: lê SharedPreferences fora da Main Thread.
                    val (wasConnected, hasAnyMapping, promptDismissed) = withContext(Dispatchers.IO) {
                        Triple(
                            LauncherPreferencesRepository.wasAccessibilityPreviouslyConnected(this@MainActivity),
                            RemoteRemapStore.hasAnyMapping(this@MainActivity),
                            LauncherPreferencesRepository.isHomeRedirectPromptDismissed(this@MainActivity),
                        )
                    }
                    val needsRecovery = wasConnected && (
                        (uiState.homeButtonConfig.isInterceptEnabled && !uiState.homeButtonConfig.isResolvedAsDefaultHome) ||
                            hasAnyMapping
                        )
                    val shouldShow = HomeRedirectPromptPolicy.shouldShowOnLaunch(
                        serviceEnabledInSystem = uiState.homeButtonConfig.isServiceEnabledInSystem,
                        onboardingCompleted = uiState.onboardingCompleted,
                        previouslyConnected = wasConnected,
                        needsRecovery = needsRecovery,
                        promptDismissed = promptDismissed,
                        disclosureDeclined = uiState.accessibilityDisclosureDeclined,
                    )
                    if (shouldShow) {
                        showAccessibilityRecoveryDialog = true
                    }
                }

                if (showAccessibilityRecoveryDialog && !showScreensaverOverlay) {
                    appContainer.debloatFeatureProvider.HomeButtonSettingsDialog(
                        config = uiState.homeButtonConfig,
                        onToggleIntercept = { enabled ->
                            if (!enabled && !RemoteRemapStore.hasAnyMapping(this@MainActivity)) {
                                LauncherPreferencesRepository.setAccessibilityWasConnectedSync(
                                    this@MainActivity,
                                    false,
                                )
                            }
                            viewModel.setHomeButtonInterceptEnabled(enabled)
                        },
                        onSystemModulesChanged = viewModel::refreshSystemModules,
                        onOpenAccessibilitySettings = {
                            viewModel.setAccessibilityDisclosureDeclined(false)
                            if (!SystemIntentHelper.openAccessibilitySettings(this@MainActivity)) {
                                showShortToast(getString(R.string.settings_action_unavailable))
                            }
                        },
                        onOpenAppDetailsSettings = {
                            if (!SystemIntentHelper.openAppDetailsSettings(this@MainActivity)) {
                                showShortToast(getString(R.string.settings_action_unavailable))
                            }
                        },
                        onOpenCompanion = {
                            showAccessibilityRecoveryDialog = false
                            showCompanionRecoveryOverlay = true
                        },
                        onDismiss = { showAccessibilityRecoveryDialog = false },
                        onDontShowAgain = {
                            LauncherPreferencesRepository.setHomeRedirectPromptDismissedSync(
                                this@MainActivity,
                                true,
                            )
                            showAccessibilityRecoveryDialog = false
                        },
                        onAccessibilityDisclosureDeclined = {
                            viewModel.setAccessibilityDisclosureDeclined(true)
                            showAccessibilityRecoveryDialog = false
                        },
                    )
                }

                if (showCompanionRecoveryOverlay && !showScreensaverOverlay) {
                    appContainer.debloatFeatureProvider.CompanionOverlay(
                        onDismiss = { showCompanionRecoveryOverlay = false },
                        onSystemPermissionUpdated = viewModel::refreshSystemModules,
                        themeModeName = uiState.menuThemeMode.name,
                        languageTag = uiState.selectedLanguageTag,
                        ultraLight = uiState.visualConfig.ultraLightActive,
                    )
                }

                if ((!uiState.onboardingCompleted || forceShowOnboarding) && !showScreensaverOverlay) {
                    OnboardingSetupDialog(
                        selectedLanguageTag = uiState.selectedLanguageTag,
                        selectedMenuThemeMode = uiState.menuThemeMode,
                        weatherState = uiState.weatherState,
                        dynamicWallpaper = uiState.dynamicWallpaperUiState,
                        homeButtonConfig = uiState.homeButtonConfig,
                        installedApps = uiState.allVisibleApps,
                        onLanguageChange = { languageTag ->
                            viewModel.setPreferredLanguageTag(languageTag)
                            val needsRecreate = LocaleHelper.applyLanguage(this@MainActivity, languageTag)
                            if (needsRecreate) {
                                recreate()
                            }
                        },
                        onMenuThemeModeChange = viewModel::setMenuThemeMode,
                        selectedMaterialVariant = uiState.materialVariant,
                        selectedLiquidGlassVariant = uiState.liquidGlassVariant,
                        selectedNothingVariant = uiState.nothingVariant,
                        onMaterialVariantChange = viewModel::setMaterialVariant,
                        onLiquidGlassVariantChange = viewModel::setLiquidGlassVariant,
                        onNothingVariantChange = viewModel::setNothingVariant,
                        selectedGlassDayNightMode = uiState.glassDayNightMode,
                        selectedExpressiveAccentPalette = uiState.expressiveAccentPalette,
                        selectedPrismaAccentPalette = uiState.prismaAccentPalette,
                        selectedGlyphAccentPalette = uiState.glyphAccentPalette,
                        onGlassDayNightModeChange = viewModel::setGlassDayNightMode,
                        onExpressiveAccentPaletteChange = viewModel::setExpressiveAccentPalette,
                        onPrismaAccentPaletteChange = viewModel::setPrismaAccentPalette,
                        onGlyphAccentPaletteChange = viewModel::setGlyphAccentPalette,
                        onDynamicWallpaperSearchCities = viewModel::searchWallpaperCities,
                        onDynamicWallpaperSelectCity = viewModel::selectWallpaperCity,
                        onDynamicWallpaperSelectQuickCity = viewModel::selectQuickWallpaperCity,
                        onDynamicWallpaperClearCitySearch = viewModel::clearWallpaperCitySearch,
                        onDynamicWallpaperAutoDetectLocation = viewModel::autoDetectWallpaperLocation,
                        onWeatherCityChange = viewModel::setWeatherCity,
                        onOpenAccessibilitySettings = {
                            viewModel.setAccessibilityDisclosureDeclined(false)
                            if (!SystemIntentHelper.openAccessibilitySettings(this@MainActivity)) {
                                showShortToast(getString(R.string.settings_action_unavailable))
                            }
                        },
                        onOpenHomeLauncherSettings = {
                            if (!SystemIntentHelper.openHomeLauncherSettings(this@MainActivity)) {
                                showShortToast(getString(R.string.settings_action_unavailable))
                            }
                        },
                        onRefreshSystemModules = viewModel::refreshSystemModules,
                        onComplete = {
                            forceShowOnboarding = false
                            viewModel.setOnboardingCompleted(true)
                        },
                        onAccessibilityDisclosureDeclined = {
                            viewModel.setAccessibilityDisclosureDeclined(true)
                        },
                    )
                }
                } // fecha CompositionLocalProvider
            }
        }
    }

    override fun onDestroy() {
        if (activeInstanceRef?.get() === this) {
            activeInstanceRef = null
        }
        super.onDestroy()
    }

    private fun showShortToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_SEARCH) {
            searchRequestedState.value = true
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    companion object {
        val searchRequestedState = kotlinx.coroutines.flow.MutableStateFlow(false)
        private const val KEY_PENDING_VPN_HOSTNAME = "pending_vpn_hostname"
        private var activeInstanceRef: WeakReference<MainActivity>? = null
    }
}

@Composable
private fun rememberIsAnyVpnActive(localDnsVpnActive: Boolean): Boolean {
    val context = LocalContext.current
    val cm = remember(context) {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
    }
    var active by remember { mutableStateOf(false) }
    LaunchedEffect(cm) {
        if (cm == null) return@LaunchedEffect
        // Auditoria A2: evita IPC Binder síncrono (ConnectivityManager.allNetworks) no 1.º frame.
        active = withContext(Dispatchers.IO) {
            runCatching {
                @Suppress("DEPRECATION")
                cm.allNetworks.any { net ->
                    cm.getNetworkCapabilities(net)
                        ?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN) == true
                }
            }.getOrDefault(false)
        }
    }
    DisposableEffect(cm) {
        if (cm == null) return@DisposableEffect onDispose {}
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
        val callback = object : android.net.ConnectivityManager.NetworkCallback() {
            private fun refresh() {
                val hasVpn = cm.allNetworks.any { net ->
                    cm.getNetworkCapabilities(net)
                        ?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN) == true
                }
                mainHandler.post { active = hasVpn }
            }
            override fun onAvailable(network: android.net.Network) = refresh()
            override fun onLost(network: android.net.Network) = refresh()
            override fun onCapabilitiesChanged(
                network: android.net.Network,
                networkCapabilities: android.net.NetworkCapabilities,
            ) = refresh()
        }
        val req = android.net.NetworkRequest.Builder()
            .addTransportType(android.net.NetworkCapabilities.TRANSPORT_VPN)
            .removeCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()
        runCatching { cm.registerNetworkCallback(req, callback) }
        onDispose {
            mainHandler.removeCallbacksAndMessages(null)
            runCatching { cm.unregisterNetworkCallback(callback) }
        }
    }
    return active && !localDnsVpnActive
}

@Composable
private fun PureGLauncherShell(
    uiState: LauncherUiState,
    activeDestination: LauncherDestination,
    homeBackReturnNonce: Int,
    debloatFeatureProvider: DebloatFeatureProvider,
    onSelectDestination: (LauncherDestination) -> Unit,
    onMenuThemeModeChange: (MenuThemeMode) -> Unit,
    onMaterialVariantChange: (io.pureg.launcher.ui.theme.MaterialVariant) -> Unit,
    onNothingVariantChange: (io.pureg.launcher.ui.theme.NothingVariant) -> Unit,
    onNothingDotDensityChange: (io.pureg.launcher.ui.theme.NothingDotDensity) -> Unit,
    onNothingDotMatrixClockEnabled: (Boolean) -> Unit,
    onNothingMonoDirectInversion: (Boolean) -> Unit,
    onLiquidGlassVariantChange: (LiquidGlassVariant) -> Unit,
    onGlassDayNightModeChange: (io.pureg.launcher.ui.theme.GlassDayNightMode) -> Unit,
    onExpressiveAccentPaletteChange: (ExpressiveAccentPalette) -> Unit = {},
    onPrismaAccentPaletteChange: (PrismaAccentPalette) -> Unit = {},
    onGlyphAccentPaletteChange: (GlyphAccentPalette) -> Unit = {},
    onLaunchApp: (InstalledApp) -> Unit,
    onOpenAppMenu: (InstalledApp, AppTileSource) -> Unit,
    onMoveFavoriteDelta: (Int) -> Unit,
    onMoveAppGridDelta: (Int, AppsFilterOption) -> Unit,
    onFinishMoveMode: () -> Unit,
    onCycleAppsSortOrder: () -> Unit,
    onCycleAppsViewMode: () -> Unit,
    onUngroupAppFolder: (String) -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaSkipPrevious: () -> Unit,
    onMediaSkipNext: () -> Unit,
    onOpenNowPlayingApp: () -> Unit,
    onOpenWidget: (VerifiedWidgetCardData) -> Unit,
    onRefreshWidgets: () -> Unit,
    onWidgetLayoutChange: (List<io.pureg.launcher.feature.widgets.WidgetLayoutEntry>) -> Unit = {},
    onOpenSettingsSection: (io.pureg.launcher.ui.navigation.SettingsSection) -> Unit = {},
    profilesOpenNonce: Int = 0,
    onOpenProfiles: () -> Unit = {},
    onSaveProfiles: (List<io.pureg.launcher.feature.profiles.LauncherProfile>, String) -> Unit = { _, _ -> },
    onSetAccessPin: (String?, Int, Long) -> Unit = { _, _, _ -> },
    onCompletePinUnlock: () -> Unit = {},
    onCancelPinUnlock: () -> Unit = {},
    onRefreshWatchNext: () -> Unit,
    onRequestWatchNextPermission: () -> Unit,
    onOpenWatchNextPermissionSettings: () -> Unit,
    onOpenWatchNextProgram: (WatchNextProgramItem) -> Unit,
    onOpenWatchNextSettings: () -> Unit,
    onConsumeSettingsNavigationTarget: () -> Unit,
    onUltraLightToggle: (Boolean) -> Unit,
    onMemoryProfileModeChange: (io.pureg.launcher.core.performance.MemoryProfileMode) -> Unit,
    onLiquidGlassToggle: (Boolean) -> Unit,
    onLiquidClockToggle: (Boolean) -> Unit,
    onAppIconShapeChange: (AppIconShape) -> Unit,
    onAppIconSizeChange: (AppIconSize) -> Unit,
    onDominantIconAccentEnabled: (Boolean) -> Unit,
    onShowWidgetsTab: (Boolean) -> Unit,
    onMediaIslandEnabled: (Boolean) -> Unit,
    onTopBarVpnBadgeEnabled: (Boolean) -> Unit,
    onExpressiveFocusScaleEnabled: (Boolean) -> Unit,
    onStaticWallpaperStyle: (io.pureg.launcher.core.wallpaper.StaticWallpaperStyle) -> Unit,
    onWatchNextIncludeAppChannelsToggle: (Boolean) -> Unit,
    onShowWatchNextDiagnosticsToggle: (Boolean) -> Unit,
    onWatchNextServiceToggle: (String, Boolean) -> Unit,
    onContinueWatchingHeroToggle: (Boolean) -> Unit,
    onWatchNextBackdropEdgeToEdgeToggle: (Boolean) -> Unit,
    onWatchNextCardFormatChange: (io.pureg.launcher.feature.watchnext.WatchNextCardFormat) -> Unit,
    onTmdbReadAccessTokenSave: (String) -> Unit,
    onTmdbEnrichmentEnabled: (Boolean) -> Unit,
    onSimklAuthorized: (String) -> Unit,
    onSimklDisconnect: () -> Unit,
    onSimklPlaybackTargetChange: (io.pureg.launcher.feature.watchnext.SimklPlaybackTarget) -> Unit,
    onSimklSyncNow: () -> Unit,
    onClearSimklManualSyncState: () -> Unit,
    onAutoCheckUpdatesOnStartupToggle: (Boolean) -> Unit,
    updaterGateway: UpdaterGateway? = null,
    onPlayContinueWatching: (io.pureg.launcher.feature.watchnext.ContinueWatchingItem) -> Unit,
    onEnrichContinueWatching: suspend (io.pureg.launcher.feature.watchnext.ContinueWatchingItem) -> io.pureg.launcher.feature.watchnext.ContinueWatchingItem,
    onLanguageChange: (String) -> Unit,
    onWeatherCityChange: (String) -> Unit,
    onDynamicWallpaperEnabledToggle: (Boolean) -> Unit,
    onDynamicWallpaperSkyOnlyHomeToggle: (Boolean) -> Unit,
    onDynamicWallpaperChristmasModeChange: (io.pureg.launcher.feature.wallpaper.domain.ChristmasWallpaperMode) -> Unit = {},
    isScreensaverActive: Boolean,
    onDynamicWallpaperRefreshNow: () -> Unit,
    onDynamicWallpaperSearchCities: (String) -> Unit,
    onDynamicWallpaperSelectCity: (OpenMeteoClient.GeocodingCity) -> Unit,
    onDynamicWallpaperSelectQuickCity: (String) -> Unit,
    onDynamicWallpaperClearCitySearch: () -> Unit,
    onDynamicWallpaperAutoDetectLocation: () -> Unit,
    onDynamicWallpaperPreviewChange: (WallpaperPreviewOverride) -> Unit,
    onDynamicWallpaperResetPreview: () -> Unit,
    onDynamicWallpaperEnterFullScreen: () -> Unit,
    onDynamicWallpaperExitFullScreen: () -> Unit,
    onRevealPersonalMessage: (String) -> Unit,
    onPersonalMessageForeground: () -> Unit,
    onPersonalMessageDateChanged: (LocalDate) -> Unit,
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
    onAccessibilityDisclosureDeclined: () -> Unit,
    onAccessibilityDisclosureAccepted: () -> Unit,
    onRestoreStockLauncher: () -> Unit,
    onRefreshSystemModules: () -> Unit,
    onActionUnavailable: () -> Unit,
    onToggleFavorite: (String) -> Unit = {},
    onOpenOnboardingNow: () -> Unit = {},
    onResetOnboardingFlag: () -> Unit = {},
) {
    val shellContext = LocalContext.current
    val topBarTabFocusRequesters = remember {
        LauncherDestination.entries.associateWith { FocusRequester() }
    }
    val settingsIconFocusRequester = topBarTabFocusRequesters.getValue(LauncherDestination.SETTINGS)
    val settingsMenuFocusRequester = remember { FocusRequester() }
    var showGlobalSearch by remember { mutableStateOf(false) }
    var showNotifications by remember { mutableStateOf(false) }
    var showProfilesInternal by remember { mutableStateOf(false) }
    LaunchedEffect(profilesOpenNonce) {
        if (profilesOpenNonce > 0) showProfilesInternal = true
    }
    // Desbloqueio por PIN para entrar nas Definições a partir de um perfil restrito.
    var showPinUnlock by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.pinUnlockNonce) {
        if (uiState.pinUnlockNonce > 0 && uiState.pendingPinUnlock != null) {
            showPinUnlock = true
        }
    }
    val notificationsFocusRequester = remember { FocusRequester() }
    val profileTopFocusRequester = remember { FocusRequester() }
    val searchRequested by MainActivity.searchRequestedState.collectAsStateWithLifecycle()
    LaunchedEffect(searchRequested) {
        if (searchRequested) {
            showGlobalSearch = true
            MainActivity.searchRequestedState.value = false
        }
    }
    val searchButtonFocusRequester = remember { FocusRequester() }
    val homeContentFocusRequester = remember { FocusRequester() }
    val homeRightCardFocusRequester = remember { FocusRequester() }
    val watchNextContentFocusRequester = remember { FocusRequester() }
    val watchNextActionsFocusRequester = remember { FocusRequester() }
    val widgetsContentFocusRequester = remember { FocusRequester() }
    val appsFirstFilterFocusRequester = remember { FocusRequester() }
    val dynamicWallpaper = uiState.dynamicWallpaperUiState

    LaunchedEffect(homeBackReturnNonce) {
        if (homeBackReturnNonce > 0) {
            runCatching {
                topBarTabFocusRequesters.getValue(LauncherDestination.HOME).requestFocus()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val activeScene = dynamicWallpaper.scene
        if (dynamicWallpaper.isEnabled && activeScene != null) {
            // Mesma progressão do MainActivity, aplicada ao bitmap pré-composto.
            val targetScrim = WallpaperScrimProgression.resolve(
                isDreamService = isScreensaverActive || dynamicWallpaper.isFullScreenPreview,
                destination = activeDestination.toScrimDestination(),
            )
            val extraScrim by animateFloatAsState(
                targetValue = targetScrim,
                animationSpec = tween(durationMillis = 420),
                label = "wallpaper_scrim_progression_shell",
            )
            DynamicWallpaperLayer(
                scene = activeScene,
                extraScrimAlpha = extraScrim,
                showReadabilityScrim = !isScreensaverActive && !dynamicWallpaper.isFullScreenPreview,
                skyOnlyFraming = dynamicWallpaper.skyOnlyHomeEnabled &&
                    !isScreensaverActive &&
                    !dynamicWallpaper.isFullScreenPreview,
            )
        } else {
            LauncherWallpaperLayer(
                spec = uiState.wallpaperSpec,
                staticStyle = uiState.staticWallpaperStyle,
                dayPeriod = uiState.dayPeriod,
            )
        }

        if (dynamicWallpaper.isFullScreenPreview && dynamicWallpaper.isEnabled && activeScene != null) {
            val fullScreenFocus = remember { FocusRequester() }
            LaunchedEffect(Unit) {
                runCatching { fullScreenFocus.requestFocus() }
            }
            val preview = dynamicWallpaper.previewOverride
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(fullScreenFocus)
                    .focusable()
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (keyEvent.key) {
                            Key.DirectionLeft -> {
                                val nextMin = (preview.timeOfDayMinutes - 15).coerceAtLeast(0)
                                onDynamicWallpaperPreviewChange(preview.copy(enabled = true, timeOfDayMinutes = nextMin))
                                true
                            }
                            Key.DirectionRight -> {
                                val nextMin = (preview.timeOfDayMinutes + 15).coerceAtMost(1439)
                                onDynamicWallpaperPreviewChange(preview.copy(enabled = true, timeOfDayMinutes = nextMin))
                                true
                            }
                            Key.DirectionUp -> {
                                val nextPhase = (preview.moonPhaseIndex + 1) % 8
                                val targetMin = if (nextPhase > 0 && preview.timeOfDayMinutes in 451..1109) 22 * 60 + 30 else preview.timeOfDayMinutes
                                onDynamicWallpaperPreviewChange(
                                    preview.copy(
                                        enabled = true,
                                        moonPhaseIndex = nextPhase,
                                        timeOfDayMinutes = targetMin,
                                        lockMoonVisible = true,
                                    ),
                                )
                                true
                            }
                            Key.DirectionDown -> {
                                val nextPhase = (preview.moonPhaseIndex + 7) % 8
                                val targetMin = if (nextPhase > 0 && preview.timeOfDayMinutes in 451..1109) 22 * 60 + 30 else preview.timeOfDayMinutes
                                onDynamicWallpaperPreviewChange(
                                    preview.copy(
                                        enabled = true,
                                        moonPhaseIndex = nextPhase,
                                        timeOfDayMinutes = targetMin,
                                        lockMoonVisible = true,
                                    ),
                                )
                                true
                            }
                            Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                                val nextMin = (preview.timeOfDayMinutes + 60) % 1440
                                onDynamicWallpaperPreviewChange(preview.copy(enabled = true, timeOfDayMinutes = nextMin))
                                true
                            }
                            Key.Back, Key.Escape -> {
                                onDynamicWallpaperExitFullScreen()
                                true
                            }
                            else -> false
                        }
                    },
            ) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 48.dp, vertical = 28.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = SurfaceDefaults.colors(
                        containerColor = PureGTokens.SurfacePanelScrim,
                        contentColor = PureGTokens.OnSurface,
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        PureGStatusPill(
                            text = formatMinutesOfDay(preview.timeOfDayMinutes),
                            containerColor = PureGColors.PrimaryContainer,
                            contentColor = PureGColors.PrimaryFixed,
                        )
                        Text(
                            text = "${stringResource(activeScene.season.labelRes())} · ${stringResource(activeScene.condition.labelRes())} · ${stringResource(moonPhaseLabelRes(activeScene.celestial.moon.phaseIndex))}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = PureGColors.OnBackground,
                        )
                        Text(
                            text = stringResource(R.string.dw_qa_fullscreen_controls),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = PureGColors.OnSurfaceMuted,
                        )
                    }
                }
            }
            return@Box
        }

        val activeProfile = LocalPureGVisualScheme.current.profile
        val hasHomeUpNextCard = activeProfile == PureGDesignProfile.MATERIAL_EXPRESSIVE ||
            activeProfile == PureGDesignProfile.GLASS_PRISMA ||
            activeProfile == PureGDesignProfile.NOTHING_GLYPH
        val hasHomeRightCard = hasHomeUpNextCard || (
            uiState.personalMessageState.activeMessage != null &&
                uiState.personalMessageState.isEnabled
            )
        val watchNextHasShelves = uiState.watchNextShelves.isNotEmpty()
        // BAIXO na barra superior acompanha a navegação espacial: só desce ao conteúdo
        // quando existe um alvo único e previsível. Aplica-se o mesmo destino aos grupos
        // de abas e ao botão de Definições para o anel de foco ser sempre o visível.
        val activeDownFocusRequester = when (activeDestination) {
            LauncherDestination.HOME -> homeContentFocusRequester
            LauncherDestination.WATCH_NEXT -> if (watchNextHasShelves) {
                watchNextContentFocusRequester
            } else {
                watchNextActionsFocusRequester
            }
            LauncherDestination.WIDGETS -> widgetsContentFocusRequester
            LauncherDestination.APPS -> appsFirstFilterFocusRequester
            LauncherDestination.SETTINGS -> settingsMenuFocusRequester
            else -> null
        }
        val activeSettingsDownRequester = when (activeDestination) {
            LauncherDestination.HOME -> if (hasHomeRightCard) {
                homeRightCardFocusRequester
            } else {
                homeContentFocusRequester
            }
            LauncherDestination.WATCH_NEXT -> watchNextActionsFocusRequester
            else -> activeDownFocusRequester
        }

        val shellUiAlpha by animateFloatAsState(
            targetValue = if (isScreensaverActive) 0f else 1f,
            animationSpec = tween(durationMillis = 450),
            label = "shell_screensaver_ui_alpha",
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = shellUiAlpha },
        ) {
            val isEdgeToEdgeWatchNext = activeDestination == LauncherDestination.WATCH_NEXT &&
                uiState.watchNextBackdropEdgeToEdge
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (isEdgeToEdgeWatchNext) {
                            Modifier
                        } else {
                            Modifier.padding(top = 84.dp)
                        },
                    ),
            ) {
                when (activeDestination) {
                    LauncherDestination.HOME -> HomeScreen(
                        uiState = uiState,
                        onLaunchApp = onLaunchApp,
                        onOpenAppMenu = { app -> onOpenAppMenu(app, AppTileSource.HOME_FAVORITES) },
                        onMoveFavoriteDelta = onMoveFavoriteDelta,
                        onFinishMoveMode = onFinishMoveMode,
                        onBrowseApps = { onSelectDestination(LauncherDestination.APPS) },
                        onRevealPersonalMessage = onRevealPersonalMessage,
                        onPersonalMessageForeground = onPersonalMessageForeground,
                        onPersonalMessageDateChanged = onPersonalMessageDateChanged,
                        onActionUnavailable = onActionUnavailable,
                        onApplyFavorites = { selected ->
                            val current = uiState.favoriteApps.map { it.packageName }.toSet()
                            (selected - current).forEach { pkg -> onToggleFavorite(pkg) }
                            (current - selected).forEach { pkg -> onToggleFavorite(pkg) }
                        },
                        onOpenWatchNextProgram = onOpenWatchNextProgram,
                        onOpenWatchNextTab = { onSelectDestination(LauncherDestination.WATCH_NEXT) },
                        topBarFocusRequester = topBarTabFocusRequesters.getValue(LauncherDestination.HOME),
                        firstFavoriteFocusRequester = homeContentFocusRequester,
                        topRightCardFocusRequester = homeRightCardFocusRequester,
                    )

                    LauncherDestination.WATCH_NEXT -> WatchNextScreen(
                        uiState = uiState,
                        onRefresh = onRefreshWatchNext,
                        onOpenServicesSettings = onOpenWatchNextSettings,
                        onRequestListingPermission = onRequestWatchNextPermission,
                        onOpenAppPermissionSettings = onOpenWatchNextPermissionSettings,
                        onOpenProgram = onOpenWatchNextProgram,
                        onPlayContinueWatching = onPlayContinueWatching,
                        onEnrichContinueWatching = onEnrichContinueWatching,
                        onCardFormatChange = onWatchNextCardFormatChange,
                        topContentPadding = if (isEdgeToEdgeWatchNext) 84.dp else 6.dp,
                        topBarFocusRequester = topBarTabFocusRequesters.getValue(LauncherDestination.WATCH_NEXT),
                        firstContentFocusRequester = watchNextContentFocusRequester,
                        topActionsFocusRequester = watchNextActionsFocusRequester,
                    )

                    LauncherDestination.WIDGETS -> WidgetsScreen(
                        uiState = uiState,
                        onRefreshWidgets = onRefreshWidgets,
                        onWidgetLayoutChange = onWidgetLayoutChange,
                        onOpenWidget = onOpenWidget,
                        onNavigateToWatchNext = { onSelectDestination(LauncherDestination.WATCH_NEXT) },
                        onOpenVpnSettings = { onSelectDestination(LauncherDestination.SETTINGS) },
                        onOpenNowPlayingApp = onOpenNowPlayingApp,
                        topBarFocusRequester = topBarTabFocusRequesters.getValue(LauncherDestination.WIDGETS),
                        firstContentFocusRequester = widgetsContentFocusRequester,
                    )

                    LauncherDestination.APPS -> AppsScreen(
                        uiState = uiState,
                        onLaunchApp = onLaunchApp,
                        onOpenAppMenu = { app -> onOpenAppMenu(app, AppTileSource.APPS_GRID) },
                        onMoveAppDelta = onMoveAppGridDelta,
                        onFinishMoveMode = onFinishMoveMode,
                        onCycleSortOrder = onCycleAppsSortOrder,
                        onCycleViewMode = onCycleAppsViewMode,
                        onUngroupFolder = onUngroupAppFolder,
                        firstFilterFocusRequester = appsFirstFilterFocusRequester,
                        topBarFocusRequester = topBarTabFocusRequesters.getValue(LauncherDestination.APPS),
                    )

                    LauncherDestination.SETTINGS -> SettingsScreen(
                        uiState = uiState,
                        debloatFeatureProvider = debloatFeatureProvider,
                        onUltraLightToggle = onUltraLightToggle,
                        onMemoryProfileModeChange = onMemoryProfileModeChange,
                        onLiquidGlassToggle = onLiquidGlassToggle,
                        onLiquidClockToggle = onLiquidClockToggle,
                        onMenuThemeModeChange = onMenuThemeModeChange,
                        onMaterialVariantChange = onMaterialVariantChange,
                        onNothingVariantChange = onNothingVariantChange,
                        onNothingDotDensityChange = onNothingDotDensityChange,
                        onNothingDotMatrixClockEnabled = onNothingDotMatrixClockEnabled,
                        onNothingMonoDirectInversion = onNothingMonoDirectInversion,
                        onLiquidGlassVariantChange = onLiquidGlassVariantChange,
                        onGlassDayNightModeChange = onGlassDayNightModeChange,
                        onExpressiveAccentPaletteChange = onExpressiveAccentPaletteChange,
                        onPrismaAccentPaletteChange = onPrismaAccentPaletteChange,
                        onGlyphAccentPaletteChange = onGlyphAccentPaletteChange,
                        onAppIconShapeChange = onAppIconShapeChange,
                        onAppIconSizeChange = onAppIconSizeChange,
                        onDominantIconAccentEnabled = onDominantIconAccentEnabled,
                        onShowWidgetsTab = onShowWidgetsTab,
                        onMediaIslandEnabled = onMediaIslandEnabled,
                        onTopBarVpnBadgeEnabled = onTopBarVpnBadgeEnabled,
                        onOpenProfiles = onOpenProfiles,
                        onExpressiveFocusScaleEnabled = onExpressiveFocusScaleEnabled,
                        onStaticWallpaperStyle = onStaticWallpaperStyle,
                        onWatchNextRequestPermission = onRequestWatchNextPermission,
                        onWatchNextIncludeAppChannelsToggle = onWatchNextIncludeAppChannelsToggle,
                        onShowWatchNextDiagnosticsToggle = onShowWatchNextDiagnosticsToggle,
                        onWatchNextServiceToggle = onWatchNextServiceToggle,
                        onContinueWatchingHeroToggle = onContinueWatchingHeroToggle,
                        onWatchNextBackdropEdgeToEdgeToggle = onWatchNextBackdropEdgeToEdgeToggle,
                        onWatchNextCardFormatChange = onWatchNextCardFormatChange,
                        onTmdbReadAccessTokenSave = onTmdbReadAccessTokenSave,
                        onTmdbEnrichmentEnabled = onTmdbEnrichmentEnabled,
                        onSimklAuthorized = onSimklAuthorized,
                        onSimklDisconnect = onSimklDisconnect,
                        onSimklPlaybackTargetChange = onSimklPlaybackTargetChange,
                        onSimklSyncNow = onSimklSyncNow,
                        onClearSimklManualSyncState = onClearSimklManualSyncState,
                        onAutoCheckUpdatesOnStartupToggle = onAutoCheckUpdatesOnStartupToggle,
                        updaterGateway = updaterGateway,
                        onConsumeSettingsNavigationTarget = onConsumeSettingsNavigationTarget,
                        onLanguageChange = onLanguageChange,
                        onWeatherCityChange = onWeatherCityChange,
                        onDynamicWallpaperEnabledToggle = onDynamicWallpaperEnabledToggle,
                        onDynamicWallpaperSkyOnlyHomeToggle = onDynamicWallpaperSkyOnlyHomeToggle,
                        onDynamicWallpaperChristmasModeChange = onDynamicWallpaperChristmasModeChange,
                        onDynamicWallpaperRefreshNow = onDynamicWallpaperRefreshNow,
                        onDynamicWallpaperSearchCities = onDynamicWallpaperSearchCities,
                        onDynamicWallpaperSelectCity = onDynamicWallpaperSelectCity,
                        onDynamicWallpaperSelectQuickCity = onDynamicWallpaperSelectQuickCity,
                        onDynamicWallpaperClearCitySearch = onDynamicWallpaperClearCitySearch,
                        onDynamicWallpaperAutoDetectLocation = onDynamicWallpaperAutoDetectLocation,
                        onDynamicWallpaperPreviewChange = onDynamicWallpaperPreviewChange,
                        onDynamicWallpaperResetPreview = onDynamicWallpaperResetPreview,
                        onDynamicWallpaperEnterFullScreen = onDynamicWallpaperEnterFullScreen,
                        onPersonalMessageEnabledToggle = onPersonalMessageEnabledToggle,
                        onPersonalMessageUrlSave = onPersonalMessageUrlSave,
                        onPersonalMessageTestSync = onPersonalMessageTestSync,
                        onApplyPrivateDns = onApplyPrivateDns,
                        onToggleLocalDnsVpn = onToggleLocalDnsVpn,
                        onDreamClockToggle = onDreamClockToggle,
                        onDreamWeekdayToggle = onDreamWeekdayToggle,
                        onDreamWeatherToggle = onDreamWeatherToggle,
                        onDreamNowPlayingToggle = onDreamNowPlayingToggle,
                        onSetAsSystemDream = onSetAsSystemDream,
                        onHomeButtonInterceptToggle = onHomeButtonInterceptToggle,
                        onAccessibilityDisclosureDeclined = onAccessibilityDisclosureDeclined,
                        onAccessibilityDisclosureAccepted = onAccessibilityDisclosureAccepted,
                        onRestoreStockLauncher = onRestoreStockLauncher,
                        onRefreshSystemModules = onRefreshSystemModules,
                        onActionUnavailable = onActionUnavailable,
                        onOpenOnboardingNow = onOpenOnboardingNow,
                        onResetOnboardingFlag = onResetOnboardingFlag,
                        menuEntryFocusRequester = settingsMenuFocusRequester,
                        topBarSettingsFocusRequester = settingsIconFocusRequester,
                    )
                }
            }

            val activeProfile = uiState.profiles.firstOrNull { it.id == uiState.activeProfileId }
            val notificationKinds = remember(uiState.nowPlaying, uiState.isMediaListenerEnabled, uiState.isSimklConnected, uiState.homeButtonConfig, uiState.startupUpdateNotice, uiState.debloatCapability) {
                io.pureg.launcher.feature.profiles.NotificationPolicy.buildKinds(
                    hasNowPlaying = uiState.nowPlaying != null,
                    hasContinueWatchingPermission = uiState.isMediaListenerEnabled || uiState.watchNextShelves.isNotEmpty(),
                    isSimklConnected = uiState.isSimklConnected,
                    isAccessibilityActive = uiState.homeButtonConfig.isEffectivelyActive,
                    hasUpdateAvailable = uiState.startupUpdateNotice.isUpdateAvailable,
                    isDebloatIncluded = uiState.debloatCapability.isIncludedInBuild,
                    isDebloatReady = uiState.debloatCapability.isCompanionReady,
                )
            }
            TopNavigationBar(
                currentDestination = activeDestination,
                onSelectDestination = onSelectDestination,
                settingsIconFocusRequester = settingsIconFocusRequester,
                downFocusRequester = activeDownFocusRequester,
                settingsDownFocusRequester = activeSettingsDownRequester,
                tabFocusRequesters = topBarTabFocusRequesters,
                nowPlaying = if (uiState.mediaIslandEnabled) uiState.nowPlaying else null,
                onMediaPlayPause = onMediaPlayPause,
                onMediaSkipPrevious = onMediaSkipPrevious,
                onMediaSkipNext = onMediaSkipNext,
                onOpenNowPlayingApp = onOpenNowPlayingApp,
                showWidgetsTab = uiState.showWidgetsTab,
                showSearchButton = true,
                onSearchClick = { showGlobalSearch = true },
                showNotificationsButton = true,
                onNotificationsClick = { showNotifications = true },
                notificationsFocusRequester = notificationsFocusRequester,
                notificationsBadgeCount = notificationKinds.size,
                showProfileButton = true,
                onProfileClick = { showProfilesInternal = true },
                profileFocusRequester = profileTopFocusRequester,
                searchFocusRequester = searchButtonFocusRequester,
                showVpnButton = BuildConfig.ENABLE_GITHUB_UPDATER && uiState.topBarVpnBadgeEnabled,
                isVpnActive = rememberIsAnyVpnActive(uiState.privateDnsState.isLocalVpnActive),
                isWatchNextEdgeToEdge = isEdgeToEdgeWatchNext &&
                    uiState.continueWatchingHeroEnabled &&
                    uiState.watchNextShelves.isNotEmpty() &&
                    !uiState.visualConfig.ultraLightActive,
                hasAvailableUpdateBadge = uiState.startupUpdateNotice.isUpdateAvailable,
                onVpnClick = {
                    val vpnApp = uiState.allVisibleApps.firstOrNull { app ->
                        val pkg = app.packageName.lowercase()
                        val lbl = app.label.lowercase()
                        "vpn" in pkg || "vpn" in lbl ||
                            "wireguard" in pkg || "openvpn" in pkg ||
                            "tailscale" in pkg || "mullvad" in pkg
                    }
                    if (vpnApp != null) {
                        onLaunchApp(vpnApp)
                    } else {
                        runCatching {
                            shellContext.startActivity(
                                Intent(android.provider.Settings.ACTION_VPN_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    }
                },
                modifier = Modifier.align(Alignment.TopCenter),
            )

            val appsLaunchErrorTemplate = stringResource(R.string.apps_launch_error, "")
            if (showGlobalSearch) {
                val continueItems = uiState.watchNextShelves.flatMap { it.items }
                io.pureg.launcher.ui.components.GlobalSearchDialog(
                    apps = uiState.allVisibleApps,
                    blockedPackages = activeProfile?.blockedPackages ?: emptySet(),
                    continueItems = continueItems,
                    onDismiss = { showGlobalSearch = false },
                    onOpenApp = { app ->
                        showGlobalSearch = false
                        if (AppLaunchHelper.launchApp(shellContext, app)) {
                            // registo via ViewModel fica no fluxo normal de Apps/Home
                        } else {
                            android.widget.Toast.makeText(shellContext, appsLaunchErrorTemplate.replace("%%", app.label).ifBlank { app.label }, android.widget.Toast.LENGTH_SHORT).show() // lint-ok: shell fora de composicao de recurso direta
                        }
                    },
                    onOpenAppMenu = { app ->
                        showGlobalSearch = false
                        onOpenAppMenu(app, AppTileSource.APPS_GRID)
                    },
                    onOpenContinueItem = { item ->
                        showGlobalSearch = false
                        onOpenWatchNextProgram(item)
                    },
                    onOpenSettingsSection = { section ->
                        showGlobalSearch = false
                        onOpenSettingsSection(section)
                    },
                    onClosedFocusRequester = searchButtonFocusRequester,
                )
            }

            if (showNotifications) {
                io.pureg.launcher.ui.components.NotificationsCenterDialog(
                    kinds = notificationKinds,
                    nowPlayingTitle = uiState.nowPlaying?.title,
                    updateVersionTag = uiState.startupUpdateNotice.availableVersionTag,
                    onOpenKind = { kind ->
                        showNotifications = false
                        when (kind) {
                            io.pureg.launcher.feature.profiles.NotificationKind.NOW_PLAYING -> onOpenNowPlayingApp()
                            io.pureg.launcher.feature.profiles.NotificationKind.CONTINUE_WATCHING_PERMISSION,
                            io.pureg.launcher.feature.profiles.NotificationKind.SIMKL_NOT_CONNECTED -> onSelectDestination(LauncherDestination.WATCH_NEXT)
                            io.pureg.launcher.feature.profiles.NotificationKind.ACCESSIBILITY -> onOpenSettingsSection(io.pureg.launcher.ui.navigation.SettingsSection.SYSTEM_PERFORMANCE)
                            io.pureg.launcher.feature.profiles.NotificationKind.UPDATE_AVAILABLE -> onOpenSettingsSection(io.pureg.launcher.ui.navigation.SettingsSection.ABOUT_UPDATES)
                            io.pureg.launcher.feature.profiles.NotificationKind.DEBLOAT_BRIDGE -> onOpenSettingsSection(io.pureg.launcher.ui.navigation.SettingsSection.PUREG_DEBLOAT)
                        }
                    },
                    onDismiss = { showNotifications = false },
                    onClosedFocusRequester = notificationsFocusRequester,
                )
            }
            if (showProfilesInternal) {
                io.pureg.launcher.ui.components.ProfilesParentalDialog(
                    profiles = uiState.profiles,
                    activeProfileId = uiState.activeProfileId,
                    hasPin = !uiState.pinHashEncoded.isNullOrBlank(),
                    currentPinHashEncoded = uiState.pinHashEncoded,
                    failedAttempts = uiState.pinFailedAttempts,
                    lockedUntilMillis = uiState.pinLockedUntilMillis,
                    apps = uiState.allVisibleApps,
                    onSaveProfiles = onSaveProfiles,
                    onSetPin = onSetAccessPin,
                    onVerifyPin = { pin ->
                        io.pureg.launcher.feature.profiles.ProfilePinPolicy.verifyPin(
                            pin,
                            io.pureg.launcher.feature.profiles.ProfilePinPolicy.StoredPin.decode(uiState.pinHashEncoded),
                        )
                    },
                    onDismiss = { showProfilesInternal = false },
                    onClosedFocusRequester = profileTopFocusRequester,
                )
            }
            if (showPinUnlock) {
                io.pureg.launcher.ui.components.PinUnlockDialog(
                    currentPinHashEncoded = uiState.pinHashEncoded,
                    failedAttempts = uiState.pinFailedAttempts,
                    lockedUntilMillis = uiState.pinLockedUntilMillis,
                    onUnlocked = {
                        showPinUnlock = false
                        onCompletePinUnlock()
                    },
                    onDismiss = {
                        showPinUnlock = false
                        onCancelPinUnlock()
                    },
                    onSetPin = onSetAccessPin,
                    onClosedFocusRequester = settingsIconFocusRequester,
                )
            }
        }
    }
}

/** Mapeia a navegação ativa para a enumeração pura da progressão de scrim. */
private fun LauncherDestination.toScrimDestination(): WallpaperScrimProgression.LauncherDestinationLike =
    when (this) {
        LauncherDestination.HOME -> WallpaperScrimProgression.LauncherDestinationLike.HOME
        LauncherDestination.WATCH_NEXT -> WallpaperScrimProgression.LauncherDestinationLike.WATCH_NEXT
        LauncherDestination.APPS -> WallpaperScrimProgression.LauncherDestinationLike.APPS
        LauncherDestination.WIDGETS -> WallpaperScrimProgression.LauncherDestinationLike.WIDGETS
        LauncherDestination.SETTINGS -> WallpaperScrimProgression.LauncherDestinationLike.SETTINGS
    }
