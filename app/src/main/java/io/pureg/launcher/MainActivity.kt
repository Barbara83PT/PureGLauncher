package io.pureg.launcher

import android.annotation.SuppressLint
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.view.KeyEvent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.SystemClock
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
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
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
import io.pureg.launcher.core.system.LocaleHelper
import io.pureg.launcher.core.system.SystemIntentHelper
import io.pureg.launcher.core.wallpaper.StaticWallpaperStyle
import io.pureg.launcher.core.wallpaper.WallpaperSpec
import io.pureg.launcher.feature.apps.AppIconShape
import io.pureg.launcher.feature.apps.AppIconSize
import io.pureg.launcher.feature.apps.AppLaunchHelper
import io.pureg.launcher.feature.apps.AppsFilterOption
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.feature.debloat.DebloatFeatureProvider
import io.pureg.launcher.feature.homebutton.HomeRedirectPromptPolicy
import io.pureg.launcher.feature.homebutton.PureGHomeAccessibilityService
import io.pureg.launcher.feature.homebutton.RemoteRemapStore
import io.pureg.launcher.feature.updater.UpdaterGateway
import io.pureg.launcher.ui.components.PostUpdateConfirmedBanner
import io.pureg.launcher.ui.components.UpdateAvailableBanner
import io.pureg.launcher.feature.wallpaper.data.CustomPhotoProcessor
import io.pureg.launcher.feature.wallpaper.data.OpenMeteoClient
import io.pureg.launcher.feature.wallpaper.data.UploadServerState
import io.pureg.launcher.feature.wallpaper.domain.CustomPhotoWeatherIntensity
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.SkyMotionMode
import io.pureg.launcher.feature.wallpaper.domain.WallpaperSourceMode
import io.pureg.launcher.feature.wallpaper.ui.CustomPhotoWeatherLayer
import io.pureg.launcher.feature.wallpaper.ui.MinimalSkyWallpaperLayer
import io.pureg.launcher.feature.wallpaper.ui.SkyAnimationPausePolicy
import io.pureg.launcher.feature.wallpaper.ui.WallpaperModalOverlayPolicy
import io.pureg.launcher.feature.wallpaper.ui.labelRes
import io.pureg.launcher.feature.watchnext.WatchNextProgramItem
import io.pureg.launcher.feature.watchnext.WatchNextRepository
import io.pureg.launcher.ui.AppTileSource
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.LauncherViewModel
import io.pureg.launcher.ui.components.AppContextMenuDialog
import io.pureg.launcher.ui.components.LauncherWallpaperLayer
import io.pureg.launcher.ui.components.MoveAppToFolderDialog
import io.pureg.launcher.ui.components.OnboardingBrandBackdrop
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
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.glass.shouldEnableBackdropSampler
import io.pureg.launcher.ui.navigation.LauncherDestination
import io.pureg.launcher.ui.navigation.TopNavigationBar
import io.pureg.launcher.ui.screens.AppsScreen
import io.pureg.launcher.ui.screens.HomeScreen
import io.pureg.launcher.ui.screens.AppsScreen
import io.pureg.launcher.ui.screens.SettingsBackPolicy
import io.pureg.launcher.ui.screens.SettingsScreen
import io.pureg.launcher.ui.screens.WatchNextScreen
import io.pureg.launcher.ui.theme.LocalClockTickMillisFlow
import io.pureg.launcher.ui.theme.LocalExpressiveVisualConfig
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.PureGTheme
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.WallpaperScrimProgression
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference
import java.time.LocalDate

class MainActivity : ComponentActivity() {

    private val appContainer: AppContainer
        get() = (application as PureGApplication).container

    private val viewModel: LauncherViewModel by viewModels {
        LauncherViewModel.factory(appContainer)
    }

    private val homePressNonce = MutableStateFlow(0L)
    private val screensaverBackKeyInterceptor = ScreensaverBackKeyInterceptor()
    private var isInWindowScreensaverActive: Boolean = false
    private var canOpenScreensaverFromHomeBack: Boolean = false
    private var dismissInWindowScreensaverAction: (() -> Unit)? = null
    private var openScreensaverFromHomeBackAction: (() -> Unit)? = null

    private val watchNextPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            lifecycleScope.launch(Dispatchers.IO) {
                LauncherPreferencesRepository.setWatchNextPermissionPermanentlyDenied(this@MainActivity, false)
                LauncherPreferencesRepository.setWatchNextGrantedViaAdb(this@MainActivity, false)
            }
            viewModel.refreshWatchNext()
        } else if (!WatchNextRepository.isReadTvListingsRuntimeRequestable(this)) {
            lifecycleScope.launch(Dispatchers.IO) {
                LauncherPreferencesRepository.setWatchNextPermissionPermanentlyDenied(this@MainActivity, false)
            }
            showShortToast(getString(R.string.watch_next_permission_oem_restricted_toast))
        } else {
            val permanentlyDenied = !ActivityCompat.shouldShowRequestPermissionRationale(
                this,
                WatchNextRepository.READ_TV_LISTINGS_PERMISSION,
            )
            lifecycleScope.launch(Dispatchers.IO) {
                LauncherPreferencesRepository.setWatchNextPermissionPermanentlyDenied(
                    this@MainActivity,
                    permanentlyDenied,
                )
            }
            showShortToast(getString(R.string.watch_next_permission_denied))
        }
    }

    private fun requestOrOpenWatchNextPermission() {
        val alreadyGranted = ContextCompat.checkSelfPermission(
            this,
            WatchNextRepository.READ_TV_LISTINGS_PERMISSION,
        ) == PackageManager.PERMISSION_GRANTED
        if (alreadyGranted) {
            lifecycleScope.launch(Dispatchers.IO) {
                LauncherPreferencesRepository.setWatchNextPermissionPermanentlyDenied(this@MainActivity, false)
            }
            viewModel.refreshWatchNext()
            return
        }

        if (!WatchNextRepository.isReadTvListingsRuntimeRequestable(this)) {
            lifecycleScope.launch(Dispatchers.IO) {
                LauncherPreferencesRepository.setWatchNextPermissionPermanentlyDenied(this@MainActivity, false)
            }
            if (appContainer.debloatFeatureProvider.capability.isCompanionReady) {
                viewModel.refreshWatchNext()
            } else {
                showShortToast(getString(R.string.watch_next_permission_oem_restricted_toast))
            }
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            val permanentlyDenied =
                LauncherPreferencesRepository.isWatchNextPermissionPermanentlyDenied(this@MainActivity)
            withContext(Dispatchers.Main) {
                if (permanentlyDenied) {
                    if (!SystemIntentHelper.openAppDetailsSettings(this@MainActivity)) {
                        showShortToast(getString(R.string.settings_action_unavailable))
                    }
                } else {
                    watchNextPermissionLauncher.launch(WatchNextRepository.READ_TV_LISTINGS_PERMISSION)
                }
            }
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
        screensaverBackKeyInterceptor.reset()
        screenActiveHandler.removeCallbacks(clearKeepScreenOnRunnable)
        window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        keepScreenActiveTemporarily()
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

    private var systemStateReceiverRegistered = false
    private val systemStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED,
                -> viewModel.onSystemTimeOrTimezoneChanged()

                Intent.ACTION_LOCALE_CHANGED -> viewModel.onSystemLocaleChanged()
            }
        }
    }

    private fun registerSystemStateReceiver() {
        if (systemStateReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_LOCALE_CHANGED)
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                systemStateReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }.onSuccess {
            systemStateReceiverRegistered = true
        }
    }

    private fun unregisterSystemStateReceiver() {
        if (!systemStateReceiverRegistered) return
        runCatching { unregisterReceiver(systemStateReceiver) }
        systemStateReceiverRegistered = false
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
        registerSystemStateReceiver()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val weatherDetailState by viewModel.weatherDetailState.collectAsStateWithLifecycle()
            val activeDestination by viewModel.activeDestinationFlow.collectAsStateWithLifecycle()
            val homePressCount by homePressNonce.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current

            LaunchedEffect(Unit) {
                withFrameNanos { }
                viewModel.onFirstFrameRendered()
            }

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
                nothingDotMatrixClockEnabled = uiState.nothingDotMatrixClockEnabled,
                dayPeriod = uiState.dayPeriod,
                expressiveFocusScaleEnabled = uiState.expressiveFocusScaleEnabled,
                dominantIconAccentEnabled = uiState.dominantIconAccentEnabled,
                visualConfig = uiState.visualConfig,
            ) {
                var showScreensaverOverlay by remember { mutableStateOf(false) }
                val customPhotoUploadState by viewModel.customPhotoUploadState.collectAsStateWithLifecycle()
                var forceShowOnboarding by remember { mutableStateOf(false) }
                var homeBackReturnNonce by remember { mutableIntStateOf(0) }
                var appInfoTarget by remember {
                    mutableStateOf<io.pureg.launcher.feature.apps.InstalledApp?>(null)
                }
                var showAccessibilityRecoveryDialog by remember { mutableStateOf(false) }
                var showCompanionRecoveryOverlay by remember { mutableStateOf(false) }
                val showOnboarding = (!uiState.onboardingCompleted || forceShowOnboarding) && !showScreensaverOverlay
                // Regista o consumidor de confirmação de instalação na Activity em primeiro plano
                // (evita bloqueio BAL no Android 14/15 quando o diálogo do atualizador é fechado).
                (application as? PureGApplication)?.container?.updaterGateway?.BindInstallConfirmHandler()
                // Feedback de falha de cifragem de token (fail-closed): toast localizado
                // apenas quando o nonce muda (nunca em cada recomposição).
                var lastTokenEncryptErrorSeen by remember { mutableIntStateOf(0) }
                LaunchedEffect(uiState.tokenEncryptErrorNonce) {
                    if (uiState.tokenEncryptErrorNonce > lastTokenEncryptErrorSeen) {
                        lastTokenEncryptErrorSeen = uiState.tokenEncryptErrorNonce
                        showShortToast(getString(R.string.token_encrypt_failed))
                    }
                }
                var lastCustomPhotoFallbackErrorSeen by remember { mutableIntStateOf(0) }
                LaunchedEffect(uiState.customPhotoFallbackErrorNonce) {
                    if (uiState.customPhotoFallbackErrorNonce > lastCustomPhotoFallbackErrorSeen) {
                        lastCustomPhotoFallbackErrorSeen = uiState.customPhotoFallbackErrorNonce
                        showShortToast(getString(R.string.dw_custom_photo_error_failed))
                    }
                }
                val remapRoute by pendingRemapRoute.collectAsStateWithLifecycle()
                LaunchedEffect(remapRoute) {
                    when (remapRoute) {
                        PureGHomeAccessibilityService.ROUTE_HOME -> {
                            showScreensaverOverlay = false
                            viewModel.closeWeatherForecast()
                            viewModel.selectDestination(LauncherDestination.HOME)
                            homeBackReturnNonce += 1
                        }
                        PureGHomeAccessibilityService.ROUTE_APPS -> {
                            showScreensaverOverlay = false
                            viewModel.closeWeatherForecast()
                            viewModel.selectDestination(LauncherDestination.APPS)
                            homeBackReturnNonce += 1
                        }
                        PureGHomeAccessibilityService.ROUTE_SETTINGS -> {
                            showScreensaverOverlay = false
                            viewModel.closeWeatherForecast()
                            viewModel.selectDestination(LauncherDestination.SETTINGS)
                            homeBackReturnNonce += 1
                        }
                        PureGHomeAccessibilityService.ROUTE_SCREENSAVER -> {
                            showScreensaverOverlay = true
                        }
                    }
                    if (remapRoute != null) {
                        pendingRemapRoute.value = null
                    }
                }
                var lastSettingsCloseUptimeMs by remember { mutableStateOf(0L) }
                var lastScreensaverCloseUptimeMs by remember { mutableStateOf(0L) }
                val hasLiveDynamicWallpaper = uiState.dynamicWallpaperUiState.isEnabled &&
                    (
                        uiState.dynamicWallpaperUiState.scene != null ||
                            uiState.dynamicWallpaperUiState.sourceMode == WallpaperSourceMode.CUSTOM_PHOTO ||
                            uiState.dynamicWallpaperUiState.sourceMode == WallpaperSourceMode.MINIMAL_SKY
                        )
                val isInWindowScreensaver = showScreensaverOverlay && hasLiveDynamicWallpaper
                var shellAllowsHomeBackOpen by remember { mutableStateOf(false) }
                val canOpenFromHomeBackNow = !showOnboarding &&
                    !showScreensaverOverlay &&
                    activeDestination == LauncherDestination.HOME &&
                    !weatherDetailState.isOpen &&
                    uiState.moveFolderTarget == null &&
                    uiState.contextMenuTarget == null &&
                    uiState.moveModeState == null &&
                    appInfoTarget == null &&
                    !showAccessibilityRecoveryDialog &&
                    !showCompanionRecoveryOverlay &&
                    shellAllowsHomeBackOpen
                val closeScreensaver: () -> Unit = {
                    lastScreensaverCloseUptimeMs = SystemClock.uptimeMillis()
                    showScreensaverOverlay = false
                }
                val openScreensaverFromHomeBack: () -> Unit = {
                    if (!SettingsBackPolicy.shouldIgnoreHomeBackAfterSettingsClose(
                            nowUptimeMs = SystemClock.uptimeMillis(),
                            lastSettingsCloseUptimeMs = maxOf(lastSettingsCloseUptimeMs, lastScreensaverCloseUptimeMs),
                        )
                    ) {
                        showScreensaverOverlay = true
                    }
                }
                SideEffect {
                    isInWindowScreensaverActive = isInWindowScreensaver
                    canOpenScreensaverFromHomeBack = canOpenFromHomeBackNow
                    dismissInWindowScreensaverAction = if (isInWindowScreensaver) closeScreensaver else null
                    openScreensaverFromHomeBackAction = if (canOpenFromHomeBackNow) openScreensaverFromHomeBack else null
                }
                DisposableEffect(Unit) {
                    onDispose {
                        isInWindowScreensaverActive = false
                        canOpenScreensaverFromHomeBack = false
                        dismissInWindowScreensaverAction = null
                        openScreensaverFromHomeBackAction = null
                    }
                }
                val modalBlurController = remember { ModalBlurController() }
                val dynamicWallpaper = uiState.dynamicWallpaperUiState
                val activeScene = dynamicWallpaper.scene.takeIf { dynamicWallpaper.isEnabled }
                val isCustomPhotoActive = dynamicWallpaper.isEnabled &&
                    dynamicWallpaper.sourceMode == WallpaperSourceMode.CUSTOM_PHOTO
                val isMinimalSkyActive = dynamicWallpaper.isEnabled &&
                    dynamicWallpaper.sourceMode == WallpaperSourceMode.MINIMAL_SKY
                // Progressão única DreamService (0 %) < Início (0.24) < Continuar a Ver (0.48),
                // lida via lambda deferida na fase de desenho da camada de wallpaper (PERF-04).
                val targetScrim = WallpaperScrimProgression.resolve(
                    isDreamService = showScreensaverOverlay,
                    destination = activeDestination.toScrimDestination(),
                )
                val animatedScrim by animateFloatAsState(
                    targetValue = targetScrim,
                    animationSpec = tween(durationMillis = 420),
                    label = "wallpaper_scrim_progression",
                )
                val hasActiveWallpaperLayer = activeScene != null || isCustomPhotoActive || isMinimalSkyActive
                val backdropExtraScrim = if (!hasActiveWallpaperLayer) 0f else targetScrim
                val scrimAlphaProvider: () -> Float = remember(hasActiveWallpaperLayer) {
                    { if (!hasActiveWallpaperLayer) 0f else animatedScrim }
                }
                val effectiveVisualConfig = LocalExpressiveVisualConfig.current
                val needsBackdropSample = shouldEnableBackdropSampler(
                    ultraLightActive = uiState.memoryProfile.ultraLightActive,
                    isModalActive = modalBlurController.isModalActive,
                    menuThemeMode = uiState.menuThemeMode,
                    enableLiquidClock = effectiveVisualConfig.enableLiquidClock,
                )
                val glassBackdrop = rememberGlassBackdropSnapshot(
                    enabled = needsBackdropSample,
                    dynamicScene = if (showOnboarding) null else activeScene,
                    wallpaperSpec = if (showOnboarding) {
                        WallpaperSpec.StaticDrawable(
                            drawableResId = StaticWallpaperStyle.PUREG_BRAND.backgroundRes(
                                isDay = uiState.dayPeriod == DayPeriod.DAY,
                            ),
                            fallbackColorArgb = 0L,
                        )
                    } else {
                        uiState.wallpaperSpec
                    },
                    extraScrimAlpha = if (showOnboarding) 0f else backdropExtraScrim,
                    staticStyle = if (showOnboarding) StaticWallpaperStyle.PUREG_BRAND else uiState.staticWallpaperStyle,
                    dayPeriod = uiState.dayPeriod,
                    sourceMode = dynamicWallpaper.sourceMode,
                    customPhotoUpdatedAt = dynamicWallpaper.customPhotoUpdatedAt,
                    customPhotoNightDimming = dynamicWallpaper.customPhotoNightDimming,
                )
                val rootView = LocalView.current
                var screenGeometry by remember { mutableStateOf(GlassScreenGeometry()) }

                LaunchedEffect(homePressCount) {
                    if (homePressCount > 0L) {
                        showScreensaverOverlay = false
                        viewModel.closeWeatherForecast()
                        homeBackReturnNonce += 1
                    }
                }

                BackHandler(enabled = true) {
                    when {
                        showScreensaverOverlay -> {
                            lastScreensaverCloseUptimeMs = SystemClock.uptimeMillis()
                            showScreensaverOverlay = false
                        }
                        weatherDetailState.isOpen -> {
                            lastSettingsCloseUptimeMs = SystemClock.uptimeMillis()
                            viewModel.closeWeatherForecast()
                        }
                        uiState.moveFolderTarget != null -> {
                            lastSettingsCloseUptimeMs = SystemClock.uptimeMillis()
                            viewModel.dismissMoveToFolderDialog()
                        }
                        uiState.contextMenuTarget != null -> {
                            lastSettingsCloseUptimeMs = SystemClock.uptimeMillis()
                            viewModel.dismissContextMenu()
                        }
                        uiState.moveModeState != null -> {
                            lastSettingsCloseUptimeMs = SystemClock.uptimeMillis()
                            viewModel.finishMoveMode()
                        }
                        activeDestination != LauncherDestination.HOME -> {
                            lastSettingsCloseUptimeMs = SystemClock.uptimeMillis()
                            viewModel.selectDestination(LauncherDestination.HOME)
                            homeBackReturnNonce += 1
                        }
                        else -> {
                            if (!SettingsBackPolicy.shouldIgnoreHomeBackAfterSettingsClose(
                                    nowUptimeMs = SystemClock.uptimeMillis(),
                                    lastSettingsCloseUptimeMs = maxOf(lastSettingsCloseUptimeMs, lastScreensaverCloseUptimeMs),
                                )
                            ) {
                                showScreensaverOverlay = true
                            }
                        }
                    }
                }

                val homeItemRestoreFocusRequester = remember { FocusRequester() }
                val homeModalRestoreFocusRequester = remember { FocusRequester() }
                val appsItemRestoreFocusRequester = remember { FocusRequester() }
                val appModalClosedFocusRequester = if (activeDestination == LauncherDestination.APPS) {
                    appsItemRestoreFocusRequester
                } else {
                    homeModalRestoreFocusRequester
                }
                CompositionLocalProvider(
                    LocalModalBlurController provides modalBlurController,
                    LocalGlassBackdropSnapshot provides glassBackdrop,
                    LocalGlassScreenGeometry provides screenGeometry,
                    LocalClockTickMillisFlow provides viewModel.clockTickMillisFlow,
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
                        if (showOnboarding) {
                            OnboardingBrandBackdrop(
                                isDay = uiState.dayPeriod == DayPeriod.DAY,
                            )
                        } else {
                        PureGLauncherShell(
                    homeContentFocusRequester = homeItemRestoreFocusRequester,
                    homeModalRestoreFocusRequester = homeModalRestoreFocusRequester,
                    appsItemRestoreFocusRequester = appsItemRestoreFocusRequester,
                    uiState = uiState,
                    weatherDetailState = weatherDetailState,
                    activeDestination = activeDestination,
                    homeBackReturnNonce = homeBackReturnNonce,
                    hasExternalModalOverlay = uiState.contextMenuTarget != null ||
                        appInfoTarget != null ||
                        uiState.moveFolderTarget != null ||
                        showAccessibilityRecoveryDialog ||
                        showCompanionRecoveryOverlay,
                    wallpaperScrimAlphaProvider = scrimAlphaProvider,
                    debloatFeatureProvider = appContainer.debloatFeatureProvider,
                    onSelectDestination = { destination ->
                        val destinationChanged = destination != activeDestination
                        viewModel.selectDestination(destination)
                        if (destinationChanged) {
                            homeBackReturnNonce += 1
                        }
                    },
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
                        val opened = viewModel.openNowPlayingApp(this@MainActivity)
                        if (!opened) {
                            showShortToast(getString(R.string.settings_action_unavailable))
                        }
                        opened
                    },
                    onOpenSettingsSection = viewModel::openSettingsSection,
                    onOpenWeatherForecast = { viewModel.openWeatherForecast() },
                    onRefreshWeatherForecast = { viewModel.openWeatherForecast(forceRefresh = true) },
                    onCloseWeatherForecast = viewModel::closeWeatherForecast,
                    onOpenAboutSettings = viewModel::openAboutSettings,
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
                    onMenuThemeModeChange = viewModel::setMenuThemeMode,
                    onNothingDotMatrixClockEnabled = viewModel::setNothingDotMatrixClockEnabled,
                    onGlassDayNightModeChange = viewModel::setGlassDayNightMode,
                    onAppIconShapeChange = viewModel::setAppIconShape,
                    onAppIconSizeChange = viewModel::setAppIconSize,
                    onDominantIconAccentEnabled = viewModel::setDominantIconAccentEnabled,
                    onShowHomeAppLabels = viewModel::setShowHomeAppLabels,
                    onMediaIslandEnabled = viewModel::setMediaIslandEnabled,
                    onTopBarVpnBadgeEnabled = viewModel::setTopBarVpnBadgeEnabled,
                    onExpressiveFocusScaleEnabled = viewModel::setExpressiveFocusScaleEnabled,
                    onStaticWallpaperStyle = viewModel::setStaticWallpaperStyle,
                    onWatchNextIncludeAppChannelsToggle = viewModel::setWatchNextIncludeAppChannels,
                    onWatchNextServiceToggle = viewModel::setWatchNextPackageEnabled,
                    onContinueWatchingHeroToggle = viewModel::setContinueWatchingHeroEnabled,
                    onWatchNextCardFormatChange = viewModel::setWatchNextCardFormat,
                    onTmdbReadAccessTokenSave = viewModel::setTmdbReadAccessToken,
                    onTmdbEnrichmentEnabled = viewModel::setTmdbEnrichmentEnabled,
                    onAutoCheckUpdatesOnStartupToggle = viewModel::setAutoCheckUpdatesOnStartup,
                    onAutoDownloadUpdatesToggle = viewModel::setAutoDownloadUpdates,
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
                    onWallpaperSourceModeChange = viewModel::setWallpaperSourceMode,
                    onSkyMotionModeChange = viewModel::setSkyMotionMode,
                    onCustomPhotoWeatherIntensityChange = viewModel::setCustomPhotoWeatherIntensity,
                    onCustomPhotoNightDimmingToggle = viewModel::setCustomPhotoNightDimming,
                    onRemoveCustomPhoto = viewModel::removeCustomPhoto,
                    onImportCustomPhotoUri = viewModel::importCustomPhotoFromUri,
                    customPhotoUploadState = customPhotoUploadState,
                    onStartCustomPhotoUploadServer = viewModel::startCustomPhotoUploadServer,
                    onStopCustomPhotoUploadServer = viewModel::stopCustomPhotoUploadServer,
                    isScreensaverActive = showScreensaverOverlay,
                    onOpenScreensaverPreview = { showScreensaverOverlay = true },
                    onDynamicWallpaperRefreshNow = viewModel::refreshDynamicWallpaperNow,
                    onDynamicWallpaperSearchCities = viewModel::searchWallpaperCities,
                    onDynamicWallpaperSelectCity = viewModel::selectWallpaperCity,
                    onDynamicWallpaperClearCitySearch = viewModel::clearWallpaperCitySearch,
                    onRevealPersonalMessage = viewModel::revealPersonalMessage,
                    onPersonalMessageForeground = viewModel::refreshPersonalMessageIfNeeded,
                    onPersonalMessageDateChanged = viewModel::onCalendarDateChanged,
                    onPersonalMessageEnabledToggle = viewModel::setPersonalMessageEnabled,
                    onPersonalMessageUrlSave = viewModel::savePersonalMessageFeedUrl,
                    onPersonalMessageTestSync = viewModel::testAndSyncPersonalMessage,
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
                        if (!enabled) {
                            lifecycleScope.launch(Dispatchers.IO) {
                                if (!RemoteRemapStore.hasAnyMapping(this@MainActivity)) {
                                    LauncherPreferencesRepository.setAccessibilityWasConnectedSync(
                                        this@MainActivity,
                                        false,
                                    )
                                }
                            }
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
                    onSetFavorites = viewModel::setFavorites,
                    onOpenOnboardingNow = { forceShowOnboarding = true },
                    onResetOnboardingFlag = {
                        viewModel.setOnboardingCompleted(false)
                        showShortToast(getString(R.string.settings_dev_lab_reset_onboarding_done))
                    },
                    onExitSettingsToHome = {
                        lastSettingsCloseUptimeMs = SystemClock.uptimeMillis()
                        viewModel.selectDestination(LauncherDestination.HOME)
                        homeBackReturnNonce += 1
                    },
                    onCustomPhotoInvalid = viewModel::fallbackFromInvalidCustomPhoto,
                    onCanOpenScreensaverFromHomeBackChanged = { shellAllowsHomeBackOpen = it },
                )
                        }
                    } // fecha ExpressiveModalBackdropHost

                val menuTarget = uiState.contextMenuTarget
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
                        onToggleFavorite = {
                            viewModel.toggleFavorite(menuTarget.app.packageName)
                            appModalClosedFocusRequester.requestFocusAfterDismiss()
                        },
                        onMove = { viewModel.startMoveMode(menuTarget.app, menuTarget.source) },
                        onMoveToFolder = { viewModel.openMoveToFolderDialog(menuTarget.app) },
                        onToggleHidden = {
                            viewModel.setAppHidden(
                                packageName = menuTarget.app.packageName,
                                hidden = !menuTarget.app.isHidden,
                            )
                            appModalClosedFocusRequester.requestFocusAfterDismiss()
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
                        onClosedFocusRequester = appModalClosedFocusRequester,
                    )
                }

                val infoTarget = io.pureg.launcher.ui.components.resolveLiveAppInfoTarget(
                    fallback = appInfoTarget,
                    allVisibleApps = uiState.allVisibleApps,
                    hiddenApps = uiState.appsByCategory[io.pureg.launcher.feature.apps.AppCategory.HIDDEN].orEmpty(),
                    favoriteApps = uiState.favoriteApps,
                )
                if (infoTarget != null) {
                    val infoVersion by produceState<String?>(initialValue = null, key1 = infoTarget.packageName) {
                        value = withContext(Dispatchers.IO) {
                            runCatching {
                                this@MainActivity.packageManager.getPackageInfo(infoTarget.packageName, 0).versionName
                            }.getOrNull()
                        }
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
                        onClosedFocusRequester = appModalClosedFocusRequester,
                    )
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
                        onClosedFocusRequester = appModalClosedFocusRequester,
                    )
                }

                AnimatedVisibility(
                    visible = showScreensaverOverlay,
                    enter = fadeIn(animationSpec = tween(durationMillis = 650)),
                    exit = fadeOut(animationSpec = tween(durationMillis = 350)),
                ) {
                    PureGScreensaverOverlay(
                        config = uiState.screensaverConfig,
                        weatherState = uiState.weatherState,
                        nowPlaying = uiState.nowPlaying,
                        onDismiss = closeScreensaver,
                        useDialog = !hasLiveDynamicWallpaper,
                        transparentBackground = hasLiveDynamicWallpaper,
                    )
                }

                var checkedAccessibilityRecovery by remember { mutableStateOf(false) }
                // Último estado conhecido do serviço e instante da última queda sustentada:
                // evita falsos pop-ups em rebinds rápidos do Android 14 ou sessões temporárias
                // de UiAutomation (exige 4s contínuos desligado com a Activity em RESUMED).
                var lastKnownAccessibilityEnabled by remember { mutableStateOf<Boolean?>(null) }
                var accessibilityDropStartedMs by remember { mutableStateOf<Long?>(null) }
                val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow.collectAsStateWithLifecycle()
                val isActivityResumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)

                LaunchedEffect(uiState.homeButtonConfig.isServiceEnabledInSystem, isActivityResumed) {
                    val enabledNow = uiState.homeButtonConfig.isServiceEnabledInSystem
                    val wasEnabled = lastKnownAccessibilityEnabled
                    lastKnownAccessibilityEnabled = enabledNow
                    if (enabledNow) {
                        accessibilityDropStartedMs = null
                        showAccessibilityRecoveryDialog = false
                        checkedAccessibilityRecovery = true
                        return@LaunchedEffect
                    }
                    if (!isActivityResumed) {
                        return@LaunchedEffect
                    }
                    if (wasEnabled == true) {
                        val startedAt = accessibilityDropStartedMs ?: SystemClock.elapsedRealtime().also {
                            accessibilityDropStartedMs = it
                        }
                        delay(HomeRedirectPromptPolicy.RECOVERY_GRACE_PERIOD_MS)
                        val stillDisabled = !uiState.homeButtonConfig.isServiceEnabledInSystem
                        val confirmed = HomeRedirectPromptPolicy.shouldReevaluateAfterDrop(
                            serviceEnabledNow = !stillDisabled,
                            isActivityResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED),
                            dropStartedElapsedMs = startedAt,
                            nowElapsedMs = SystemClock.elapsedRealtime(),
                        )
                        if (confirmed) {
                            checkedAccessibilityRecovery = false
                        }
                    } else if (wasEnabled == null) {
                        // Arranque frio com serviço desligado: deixa o LaunchedEffect abaixo avaliar
                        // respeitando o mesmo período de graça (4s).
                        accessibilityDropStartedMs = SystemClock.elapsedRealtime()
                    }
                }

                LaunchedEffect(
                    uiState.onboardingCompleted,
                    uiState.accessibilityDisclosureDeclined,
                    forceShowOnboarding,
                    isActivityResumed,
                    uiState.homeButtonConfig.isServiceEnabledInSystem,
                    uiState.homeButtonConfig.isInterceptEnabled,
                    uiState.homeButtonConfig.isResolvedAsDefaultHome,
                    checkedAccessibilityRecovery,
                ) {
                    if (uiState.homeButtonConfig.isServiceEnabledInSystem) {
                        showAccessibilityRecoveryDialog = false
                        checkedAccessibilityRecovery = true
                        return@LaunchedEffect
                    }
                    if (checkedAccessibilityRecovery || !isActivityResumed || !uiState.onboardingCompleted || forceShowOnboarding) {
                        return@LaunchedEffect
                    }
                    val startedAt = accessibilityDropStartedMs ?: SystemClock.elapsedRealtime().also {
                        accessibilityDropStartedMs = it
                    }
                    val remainingMs = (
                        HomeRedirectPromptPolicy.RECOVERY_GRACE_PERIOD_MS -
                            (SystemClock.elapsedRealtime() - startedAt)
                        ).coerceAtLeast(0L)
                    if (remainingMs > 0L) {
                        delay(remainingMs)
                    }
                    if (
                        !HomeRedirectPromptPolicy.shouldReevaluateAfterDrop(
                            serviceEnabledNow = uiState.homeButtonConfig.isServiceEnabledInSystem,
                            isActivityResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED),
                            dropStartedElapsedMs = startedAt,
                            nowElapsedMs = SystemClock.elapsedRealtime(),
                        )
                    ) {
                        return@LaunchedEffect
                    }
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
                            if (!enabled) {
                                lifecycleScope.launch(Dispatchers.IO) {
                                    if (!RemoteRemapStore.hasAnyMapping(this@MainActivity)) {
                                        LauncherPreferencesRepository.setAccessibilityWasConnectedSync(
                                            this@MainActivity,
                                            false,
                                        )
                                    }
                                }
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
                            lifecycleScope.launch(Dispatchers.IO) {
                                LauncherPreferencesRepository.setHomeRedirectPromptDismissedSync(
                                    this@MainActivity,
                                    true,
                                )
                            }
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
                        themeModeName = uiState.glassDayNightMode.storedValue,
                        languageTag = uiState.selectedLanguageTag,
                        ultraLight = uiState.visualConfig.ultraLightActive,
                    )
                }

                if (showOnboarding) {
                    OnboardingSetupDialog(
                        selectedLanguageTag = uiState.selectedLanguageTag,
                        selectedMenuThemeMode = uiState.menuThemeMode,
                        weatherState = uiState.weatherState,
                        dynamicWallpaper = uiState.dynamicWallpaperUiState,
                        homeButtonConfig = uiState.homeButtonConfig,
                        installedApps = uiState.allVisibleApps,
                        selectedFavoritePackages = remember(uiState.favoriteApps) {
                            uiState.favoriteApps.map { it.packageName }.toSet()
                        },
                        onToggleFavorite = viewModel::toggleFavorite,
                        onLanguageChange = { languageTag ->
                            viewModel.setPreferredLanguageTag(languageTag)
                            val needsRecreate = LocaleHelper.applyLanguage(this@MainActivity, languageTag)
                            if (needsRecreate) {
                                recreate()
                            }
                        },
                        onMenuThemeModeChange = viewModel::setMenuThemeMode,
                        selectedGlassDayNightMode = uiState.glassDayNightMode,
                        onGlassDayNightModeChange = viewModel::setGlassDayNightMode,
                        onDynamicWallpaperSearchCities = viewModel::searchWallpaperCities,
                        onDynamicWallpaperSelectCity = viewModel::selectWallpaperCity,
                        onDynamicWallpaperClearCitySearch = viewModel::clearWallpaperCitySearch,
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
                        isMediaListenerEnabled = uiState.isMediaListenerEnabled,
                        onOpenNotificationListenerSettings = {
                            if (!SystemIntentHelper.openNotificationListenerSettings(this@MainActivity)) {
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
        unregisterSystemStateReceiver()
        screenActiveHandler.removeCallbacksAndMessages(null)
        if (activeInstanceRef?.get() === this) {
            activeInstanceRef = null
        }
        super.onDestroy()
    }

    private fun showShortToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        when (
            screensaverBackKeyInterceptor.onKeyEvent(
                keyCode = event.keyCode,
                action = event.action,
                repeatCount = event.repeatCount,
                isInWindowScreensaverActive = isInWindowScreensaverActive,
                canOpenFromHomeBack = canOpenScreensaverFromHomeBack,
            )
        ) {
            ScreensaverBackKeyDecision.DISMISS_AND_CONSUME -> {
                isInWindowScreensaverActive = false
                dismissInWindowScreensaverAction?.invoke()
                return true
            }
            ScreensaverBackKeyDecision.OPEN_AND_CONSUME -> {
                canOpenScreensaverFromHomeBack = false
                openScreensaverFromHomeBackAction?.invoke()
                return true
            }
            ScreensaverBackKeyDecision.CONSUME_ONLY -> return true
            ScreensaverBackKeyDecision.PASS_THROUGH -> Unit
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        // Pesquisa Global removida: a tecla SEARCH já não abre nenhum diálogo.
        return super.onKeyDown(keyCode, event)
    }

    companion object {
        private const val KEY_PENDING_VPN_HOSTNAME = "pending_vpn_hostname"
        private var activeInstanceRef: WeakReference<MainActivity>? = null
    }
}

internal enum class ScreensaverBackKeyDecision {
    PASS_THROUGH,
    DISMISS_AND_CONSUME,
    OPEN_AND_CONSUME,
    CONSUME_ONLY,
}

/**
 * Interceta `KEYCODE_BACK` e `KEYCODE_ESCAPE` em `dispatchKeyEvent` enquanto o protetor
 * de ecrã in-window está ativo (`useDialog = false`) ou no Início sem modais abertos,
 * garantindo abertura e fecho com 1× BACK mesmo quando o Android 14 (targetSdk 36) tenderia
 * a limpar apenas o foco (`FOCUSED: NONE`) no 1.º toque antes do `BackHandler`.
 */
internal class ScreensaverBackKeyInterceptor {
    private var consumedCloseKeyCode: Int? = null

    fun onKeyEvent(
        keyCode: Int,
        action: Int,
        repeatCount: Int,
        isInWindowScreensaverActive: Boolean,
        canOpenFromHomeBack: Boolean = false,
    ): ScreensaverBackKeyDecision {
        if (keyCode != KeyEvent.KEYCODE_BACK && keyCode != KeyEvent.KEYCODE_ESCAPE) {
            return ScreensaverBackKeyDecision.PASS_THROUGH
        }
        if (consumedCloseKeyCode == keyCode) {
            return when (action) {
                KeyEvent.ACTION_DOWN -> ScreensaverBackKeyDecision.CONSUME_ONLY
                KeyEvent.ACTION_UP -> {
                    consumedCloseKeyCode = null
                    ScreensaverBackKeyDecision.CONSUME_ONLY
                }
                else -> ScreensaverBackKeyDecision.PASS_THROUGH
            }
        }
        if (isInWindowScreensaverActive) {
            return when (action) {
                KeyEvent.ACTION_DOWN -> {
                    if (repeatCount == 0) {
                        consumedCloseKeyCode = keyCode
                        ScreensaverBackKeyDecision.DISMISS_AND_CONSUME
                    } else {
                        ScreensaverBackKeyDecision.CONSUME_ONLY
                    }
                }
                KeyEvent.ACTION_UP -> ScreensaverBackKeyDecision.CONSUME_ONLY
                else -> ScreensaverBackKeyDecision.PASS_THROUGH
            }
        }
        if (canOpenFromHomeBack) {
            return when (action) {
                KeyEvent.ACTION_DOWN -> {
                    if (repeatCount == 0) {
                        consumedCloseKeyCode = keyCode
                        ScreensaverBackKeyDecision.OPEN_AND_CONSUME
                    } else {
                        ScreensaverBackKeyDecision.CONSUME_ONLY
                    }
                }
                KeyEvent.ACTION_UP -> ScreensaverBackKeyDecision.CONSUME_ONLY
                else -> ScreensaverBackKeyDecision.PASS_THROUGH
            }
        }
        return ScreensaverBackKeyDecision.PASS_THROUGH
    }

    fun reset() {
        consumedCloseKeyCode = null
    }
}

@Composable
private fun rememberIsAnyVpnActive(localDnsVpnActive: Boolean): Boolean {
    val context = LocalContext.current
    val cm = remember(context) {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
    }
    var active by remember { mutableStateOf(false) }
    DisposableEffect(cm) {
        if (cm == null) return@DisposableEffect onDispose {}
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
        val vpnNetworks = java.util.Collections.synchronizedSet(mutableSetOf<android.net.Network>())
        val callback = object : android.net.ConnectivityManager.NetworkCallback() {
            private fun publish() {
                val hasVpn = synchronized(vpnNetworks) { vpnNetworks.isNotEmpty() }
                mainHandler.post { active = hasVpn }
            }
            override fun onAvailable(network: android.net.Network) {
                runCatching {
                    vpnNetworks.add(network)
                    publish()
                }
            }
            override fun onLost(network: android.net.Network) {
                runCatching {
                    vpnNetworks.remove(network)
                    publish()
                }
            }
            override fun onCapabilitiesChanged(
                network: android.net.Network,
                networkCapabilities: android.net.NetworkCapabilities,
            ) {
                runCatching {
                    if (networkCapabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN)) {
                        vpnNetworks.add(network)
                    } else {
                        vpnNetworks.remove(network)
                    }
                    publish()
                }
            }
        }
        val req = android.net.NetworkRequest.Builder()
            .addTransportType(android.net.NetworkCapabilities.TRANSPORT_VPN)
            .removeCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()
        runCatching { cm.registerNetworkCallback(req, callback) }
        onDispose {
            mainHandler.removeCallbacksAndMessages(null)
            runCatching { cm.unregisterNetworkCallback(callback) }
            vpnNetworks.clear()
        }
    }
    return active && !localDnsVpnActive
}

@Composable
private fun PureGLauncherShell(
    homeContentFocusRequester: FocusRequester,
    homeModalRestoreFocusRequester: FocusRequester,
    appsItemRestoreFocusRequester: FocusRequester,
    uiState: LauncherUiState,
    activeDestination: LauncherDestination,
    homeBackReturnNonce: Int,
    hasExternalModalOverlay: Boolean,
    debloatFeatureProvider: DebloatFeatureProvider,
    onSelectDestination: (LauncherDestination) -> Unit,
    onMenuThemeModeChange: (MenuThemeMode) -> Unit,
    onNothingDotMatrixClockEnabled: (Boolean) -> Unit,
    onGlassDayNightModeChange: (io.pureg.launcher.ui.theme.GlassDayNightMode) -> Unit,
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
    onOpenNowPlayingApp: () -> Boolean,
    onOpenSettingsSection: (io.pureg.launcher.ui.navigation.SettingsSection) -> Unit = {},
    onOpenWeatherForecast: () -> Unit = {},
    onRefreshWeatherForecast: () -> Unit = {},
    onCloseWeatherForecast: () -> Unit = {},
    weatherDetailState: io.pureg.launcher.feature.weather.WeatherDetailUiState = io.pureg.launcher.feature.weather.WeatherDetailUiState(),
    onOpenAboutSettings: () -> Unit = {},
    onRefreshWatchNext: () -> Unit,
    onRequestWatchNextPermission: () -> Unit,
    onOpenWatchNextPermissionSettings: () -> Unit,
    onOpenWatchNextProgram: (WatchNextProgramItem) -> Unit,
    onOpenWatchNextSettings: () -> Unit,
    onConsumeSettingsNavigationTarget: () -> Unit,
    onUltraLightToggle: (Boolean) -> Unit,
    onMemoryProfileModeChange: (io.pureg.launcher.core.performance.MemoryProfileMode) -> Unit,
    onAppIconShapeChange: (AppIconShape) -> Unit,
    onAppIconSizeChange: (AppIconSize) -> Unit,
    onDominantIconAccentEnabled: (Boolean) -> Unit,
    onShowHomeAppLabels: (Boolean) -> Unit,
    onMediaIslandEnabled: (Boolean) -> Unit,
    onTopBarVpnBadgeEnabled: (Boolean) -> Unit,
    onExpressiveFocusScaleEnabled: (Boolean) -> Unit,
    onStaticWallpaperStyle: (io.pureg.launcher.core.wallpaper.StaticWallpaperStyle) -> Unit,
    onWatchNextIncludeAppChannelsToggle: (Boolean) -> Unit,
    onWatchNextServiceToggle: (String, Boolean) -> Unit,
    onContinueWatchingHeroToggle: (Boolean) -> Unit,
    onWatchNextCardFormatChange: (io.pureg.launcher.feature.watchnext.WatchNextCardFormat) -> Unit,
    onTmdbReadAccessTokenSave: (String) -> Unit,
    onTmdbEnrichmentEnabled: (Boolean) -> Unit,
    onAutoCheckUpdatesOnStartupToggle: (Boolean) -> Unit,
    onAutoDownloadUpdatesToggle: (Boolean) -> Unit = {},
    updaterGateway: UpdaterGateway? = null,
    onPlayContinueWatching: (io.pureg.launcher.feature.watchnext.ContinueWatchingItem) -> Unit,
    onEnrichContinueWatching: suspend (io.pureg.launcher.feature.watchnext.ContinueWatchingItem) -> io.pureg.launcher.feature.watchnext.ContinueWatchingItem,
    onLanguageChange: (String) -> Unit,
    onWeatherCityChange: (String) -> Unit,
    onDynamicWallpaperEnabledToggle: (Boolean) -> Unit,
    onWallpaperSourceModeChange: (WallpaperSourceMode) -> Unit = {},
    onSkyMotionModeChange: (SkyMotionMode) -> Unit = {},
    onCustomPhotoWeatherIntensityChange: (CustomPhotoWeatherIntensity) -> Unit = {},
    onCustomPhotoNightDimmingToggle: (Boolean) -> Unit = {},
    onRemoveCustomPhoto: () -> Unit = {},
    onImportCustomPhotoUri: (android.net.Uri, (CustomPhotoProcessor.ProcessResult) -> Unit) -> Unit = { _, _ -> },
    customPhotoUploadState: UploadServerState = UploadServerState.Idle,
    onStartCustomPhotoUploadServer: () -> Unit = {},
    onStopCustomPhotoUploadServer: () -> Unit = {},
    isScreensaverActive: Boolean,
    onOpenScreensaverPreview: () -> Unit = {},
    wallpaperScrimAlphaProvider: () -> Float = { 0f },
    onDynamicWallpaperRefreshNow: () -> Unit,
    onDynamicWallpaperSearchCities: (String) -> Unit,
    onDynamicWallpaperSelectCity: (OpenMeteoClient.GeocodingCity) -> Unit,
    onDynamicWallpaperClearCitySearch: () -> Unit,
    onRevealPersonalMessage: (String) -> Unit,
    onPersonalMessageForeground: () -> Unit,
    onPersonalMessageDateChanged: (LocalDate) -> Unit,
    onPersonalMessageEnabledToggle: (Boolean) -> Unit,
    onPersonalMessageUrlSave: (String) -> Unit,
    onPersonalMessageTestSync: () -> Unit,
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
    onSetFavorites: (List<String>) -> Unit = {},
    onOpenOnboardingNow: () -> Unit = {},
    onResetOnboardingFlag: () -> Unit = {},
    onExitSettingsToHome: () -> Unit = {},
    onCustomPhotoInvalid: () -> Unit = {},
    onCanOpenScreensaverFromHomeBackChanged: (Boolean) -> Unit = {},
) {
    val shellContext = LocalContext.current
    val topBarTabFocusRequesters = remember {
        LauncherDestination.entries.associateWith { FocusRequester() }
    }
    val settingsIconFocusRequester = topBarTabFocusRequesters.getValue(LauncherDestination.SETTINGS)
    val settingsMenuFocusRequester = remember { FocusRequester() }
    var showUpdateBanner by remember { mutableStateOf(false) }
    var updateBannerShownOnceInSession by remember { mutableStateOf(false) }
    var showBannerUpdaterDialog by remember { mutableStateOf(false) }
    val notificationsFocusRequester = remember { FocusRequester() }
    val watchNextContentFocusRequester = remember { FocusRequester() }
    val watchNextActionsFocusRequester = remember { FocusRequester() }
    val widgetsContentFocusRequester = remember { FocusRequester() }
    val appsFirstFilterFocusRequester = remember { FocusRequester() }
    val homeRightCardFocusRequester = remember { FocusRequester() }
    val homeWeatherFocusRequester = remember { FocusRequester() }
    val dynamicWallpaper = uiState.dynamicWallpaperUiState
    var homeLocalModalActive by remember { mutableStateOf(false) }
    var appsLocalModalActive by remember { mutableStateOf(false) }
    var isSettingsSubpaneOpen by remember { mutableStateOf(false) }
    var isMediaIslandExpanded by remember { mutableStateOf(false) }
    val latestDestination by rememberUpdatedState(activeDestination)

    LaunchedEffect(activeDestination, isSettingsSubpaneOpen) {
        if (activeDestination != LauncherDestination.SETTINGS && isSettingsSubpaneOpen) {
            isSettingsSubpaneOpen = false
        }
        if (activeDestination == LauncherDestination.SETTINGS || isSettingsSubpaneOpen) {
            showUpdateBanner = false
        }
        if (isSettingsSubpaneOpen && showBannerUpdaterDialog) {
            showBannerUpdaterDialog = false
        }
    }

    LaunchedEffect(homeBackReturnNonce) {
        if (homeBackReturnNonce > 0) {
            if (latestDestination == LauncherDestination.HOME) {
                var focused = false
                var attempt = 0
                while (attempt < 6 && !focused) {
                    withFrameNanos { }
                    val target = if (uiState.isFavoritesLoaded && uiState.favoriteApps.isNotEmpty()) {
                        homeContentFocusRequester
                    } else {
                        homeWeatherFocusRequester
                    }
                    focused = runCatching { target.requestFocus() }.isSuccess
                    attempt += 1
                }
                if (!focused) {
                    runCatching { homeWeatherFocusRequester.requestFocus() }
                }
            } else {
                withFrameNanos { }
                runCatching { topBarTabFocusRequesters.getValue(latestDestination).requestFocus() }
            }
        }
    }

    // Banner discreto de atualização: mostrado no máximo uma vez por sessão e nunca
    // por cima das Definições ou do subpainel inline (evita menus sobrepostos e roubo de foco).
    LaunchedEffect(
        uiState.startupUpdateNotice.isUpdateAvailable,
        activeDestination,
        isSettingsSubpaneOpen,
        showBannerUpdaterDialog,
    ) {
        if (
            uiState.startupUpdateNotice.isUpdateAvailable &&
            !updateBannerShownOnceInSession &&
            activeDestination != LauncherDestination.SETTINGS &&
            !isSettingsSubpaneOpen &&
            !showBannerUpdaterDialog
        ) {
            updateBannerShownOnceInSession = true
            showUpdateBanner = true
        }
    }

    BackHandler(
        enabled = BuildConfig.ENABLE_GITHUB_UPDATER &&
            showUpdateBanner &&
            uiState.startupUpdateNotice.isUpdateAvailable &&
            activeDestination != LauncherDestination.SETTINGS &&
            !isSettingsSubpaneOpen &&
            !showBannerUpdaterDialog,
    ) {
        showUpdateBanner = false
        runCatching {
            topBarTabFocusRequesters.getValue(activeDestination).requestFocus()
        }
    }

    var showHomeCityPicker by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        val activeScene = dynamicWallpaper.scene
        val showPostUpdateBanner = BuildConfig.ENABLE_GITHUB_UPDATER &&
            !showBannerUpdaterDialog &&
            activeDestination != LauncherDestination.SETTINGS &&
            !isSettingsSubpaneOpen &&
            uiState.startupUpdateNotice.showPostUpdateConfirmation &&
            !uiState.startupUpdateNotice.lastUpdatedFromVersion.isNullOrBlank() &&
            !uiState.startupUpdateNotice.lastUpdatedToVersion.isNullOrBlank()
        val hasModalOverlay = WallpaperModalOverlayPolicy.hasActiveModal(
            showBannerUpdaterDialog = showBannerUpdaterDialog,
            weatherDetailOpen = weatherDetailState.isOpen,
            showHomeCityPicker = showHomeCityPicker,
            showUpdateBanner = showUpdateBanner,
            showPostUpdateBanner = showPostUpdateBanner,
            hasExternalModalOverlay = hasExternalModalOverlay,
            homeLocalModalActive = homeLocalModalActive,
            appsLocalModalActive = appsLocalModalActive,
            modalBlurActive = LocalModalBlurController.current?.isModalActive == true,
        )
        val isWallpaperAnimationPaused = SkyAnimationPausePolicy.shouldPauseWallpaperAnimation(
            isSettingsOpen = activeDestination == LauncherDestination.SETTINGS,
            hasFullscreenOrModalOverlay = hasModalOverlay,
            isPreviewMode = activeScene?.isPreviewMode == true,
            isScreensaverActive = isScreensaverActive,
        )
        val useCustomPhoto = dynamicWallpaper.isEnabled &&
            dynamicWallpaper.sourceMode == WallpaperSourceMode.CUSTOM_PHOTO
        val useMinimalSky = dynamicWallpaper.isEnabled && !useCustomPhoto
        if (useCustomPhoto) {
            CustomPhotoWeatherLayer(
                weatherState = uiState.weatherState,
                dayPeriod = activeScene?.period ?: uiState.dayPeriod,
                photoUpdatedAt = dynamicWallpaper.customPhotoUpdatedAt,
                weatherIntensity = dynamicWallpaper.customPhotoWeatherIntensity,
                nightDimmingEnabled = dynamicWallpaper.customPhotoNightDimming,
                topLuma = dynamicWallpaper.customPhotoTopLuma,
                bottomLuma = dynamicWallpaper.customPhotoBottomLuma,
                skyMotionMode = dynamicWallpaper.skyMotionMode,
                domainCondition = activeScene?.condition,
                solarElevationDeg = activeScene?.solarElevationDeg ?: Float.NaN,
                isSolarAfternoon = activeScene?.isSolarAfternoon ?: false,
                sunArcProgress = activeScene?.sunArcProgress ?: Float.NaN,
                extraScrimAlphaProvider = wallpaperScrimAlphaProvider,
                showReadabilityScrim = !isScreensaverActive,
                isAnimationPaused = isWallpaperAnimationPaused,
                onPhotoInvalid = onCustomPhotoInvalid,
            )
        } else if (useMinimalSky) {
            MinimalSkyWallpaperLayer(
                weatherState = uiState.weatherState,
                dayPeriod = activeScene?.period ?: uiState.dayPeriod,
                scene = activeScene,
                skyMotionMode = dynamicWallpaper.skyMotionMode,
                extraScrimAlphaProvider = wallpaperScrimAlphaProvider,
                showReadabilityScrim = !isScreensaverActive,
                isAnimationPaused = isWallpaperAnimationPaused,
            )
        } else {
            LauncherWallpaperLayer(
                spec = uiState.wallpaperSpec,
                staticStyle = uiState.staticWallpaperStyle,
                dayPeriod = uiState.dayPeriod,
            )
        }

        val hasHomeRightCard = uiState.personalMessageState.activeMessage != null &&
            uiState.personalMessageState.isEnabled
        val watchNextHasShelves = uiState.watchNextShelves.isNotEmpty()
        val watchNextCanTriggerPermissionGrant = uiState.watchNextData.needsPermissionPrompt &&
            (uiState.watchNextData.canRequestRuntimePermission || uiState.debloatCapability.isCompanionReady)
        val watchNextShowTopActions = watchNextCanTriggerPermissionGrant || !watchNextHasShelves
        // BAIXO na barra superior acompanha a navegação espacial: só desce ao conteúdo
        // quando existe um alvo único e previsível. Aplica-se o mesmo destino aos grupos
        // de abas e ao botão de Definições para o anel de foco ser sempre o visível.
        val activeDownFocusRequester = when (activeDestination) {
            LauncherDestination.HOME -> homeWeatherFocusRequester
            LauncherDestination.WATCH_NEXT -> if (watchNextShowTopActions) {
                watchNextActionsFocusRequester
            } else {
                watchNextContentFocusRequester
            }
            LauncherDestination.APPS -> appsFirstFilterFocusRequester
            LauncherDestination.SETTINGS -> settingsMenuFocusRequester
        }
        val activeSettingsDownRequester = when (activeDestination) {
            LauncherDestination.HOME -> if (hasHomeRightCard) {
                homeRightCardFocusRequester
            } else {
                homeWeatherFocusRequester
            }
            LauncherDestination.WATCH_NEXT -> if (watchNextShowTopActions) {
                watchNextActionsFocusRequester
            } else {
                watchNextContentFocusRequester
            }
            else -> activeDownFocusRequester
        }

        val shellUiAlpha by animateFloatAsState(
            targetValue = if (isScreensaverActive || weatherDetailState.isOpen) 0f else 1f,
            animationSpec = tween(durationMillis = if (weatherDetailState.isOpen) 180 else 450),
            label = "shell_screensaver_ui_alpha",
        )
        val blockBackgroundFocus = isScreensaverActive ||
            weatherDetailState.isOpen ||
            showHomeCityPicker ||
            showBannerUpdaterDialog ||
            hasExternalModalOverlay ||
            homeLocalModalActive ||
            appsLocalModalActive
        val shellAllowsHomeBackOpen = activeDestination == LauncherDestination.HOME &&
            !isScreensaverActive &&
            !weatherDetailState.isOpen &&
            !showHomeCityPicker &&
            !showBannerUpdaterDialog &&
            !hasExternalModalOverlay &&
            !homeLocalModalActive &&
            !appsLocalModalActive &&
            uiState.moveModeState == null &&
            !showUpdateBanner &&
            !showPostUpdateBanner &&
            !isMediaIslandExpanded
        SideEffect {
            onCanOpenScreensaverFromHomeBackChanged(shellAllowsHomeBackOpen)
        }
        DisposableEffect(Unit) {
            onDispose { onCanOpenScreensaverFromHomeBackChanged(false) }
        }
        var wasWeatherDetailOpen by remember { mutableStateOf(false) }
        LaunchedEffect(weatherDetailState.isOpen) {
            if (wasWeatherDetailOpen && !weatherDetailState.isOpen && activeDestination == LauncherDestination.HOME) {
                androidx.compose.runtime.withFrameNanos { }
                runCatching { homeWeatherFocusRequester.requestFocus() }
            }
            wasWeatherDetailOpen = weatherDetailState.isOpen
        }
        var wasScreensaverActive by remember { mutableStateOf(false) }
        LaunchedEffect(isScreensaverActive) {
            if (wasScreensaverActive && !isScreensaverActive) {
                androidx.compose.runtime.withFrameNanos { }
                when (activeDestination) {
                    LauncherDestination.HOME -> {
                        val target = if (uiState.isFavoritesLoaded && uiState.favoriteApps.isNotEmpty()) {
                            homeContentFocusRequester
                        } else {
                            homeWeatherFocusRequester
                        }
                        var focused = false
                        var attempt = 0
                        while (attempt < 6 && !focused) {
                            androidx.compose.runtime.withFrameNanos { }
                            focused = runCatching { target.requestFocus() }.isSuccess
                            if (!focused) {
                                delay(16L)
                            }
                            attempt += 1
                        }
                        if (!focused) {
                            runCatching { homeWeatherFocusRequester.requestFocus() }
                        }
                    }
                    LauncherDestination.SETTINGS -> Unit // Restaurado pelo próprio SettingsScreen
                    else -> runCatching {
                        topBarTabFocusRequesters.getValue(activeDestination).requestFocus()
                    }
                }
            }
            wasScreensaverActive = isScreensaverActive
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .focusProperties { canFocus = !blockBackgroundFocus }
                .graphicsLayer { alpha = shellUiAlpha },
        ) {
            val isEdgeToEdgeWatchNext = activeDestination == LauncherDestination.WATCH_NEXT
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .focusProperties { canFocus = !blockBackgroundFocus }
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
                            val existingOrdered = uiState.favoriteApps
                                .map { it.packageName }
                                .filter { it in selected }
                            val newlyAdded = uiState.allVisibleApps
                                .map { it.packageName }
                                .filter { it in selected && it !in existingOrdered }
                            onSetFavorites(existingOrdered + newlyAdded)
                        },
                        onOpenWatchNextProgram = onOpenWatchNextProgram,
                        onOpenWatchNextTab = { onSelectDestination(LauncherDestination.WATCH_NEXT) },
                        onOpenWeatherForecast = {
                            if (uiState.weatherState.isConfigured) {
                                onOpenWeatherForecast()
                            } else {
                                showHomeCityPicker = true
                            }
                        },
                        topBarFocusRequester = topBarTabFocusRequesters.getValue(LauncherDestination.HOME),
                        firstFavoriteFocusRequester = homeContentFocusRequester,
                        restoreFavoriteFocusRequester = homeModalRestoreFocusRequester,
                        topRightCardFocusRequester = homeRightCardFocusRequester,
                        weatherFocusRequester = homeWeatherFocusRequester,
                        onModalOverlayChanged = { homeLocalModalActive = it },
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
                        onExitToHome = onExitSettingsToHome,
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
                        restoreItemFocusRequester = appsItemRestoreFocusRequester,
                        onModalOverlayChanged = { appsLocalModalActive = it },
                        onExitToHome = onExitSettingsToHome,
                    )

                    LauncherDestination.SETTINGS -> SettingsScreen(
                        uiState = uiState,
                        debloatFeatureProvider = debloatFeatureProvider,
                        onUltraLightToggle = onUltraLightToggle,
                        onMemoryProfileModeChange = onMemoryProfileModeChange,
                        onMenuThemeModeChange = onMenuThemeModeChange,
                        onNothingDotMatrixClockEnabled = onNothingDotMatrixClockEnabled,
                        onGlassDayNightModeChange = onGlassDayNightModeChange,
                        onAppIconShapeChange = onAppIconShapeChange,
                        onAppIconSizeChange = onAppIconSizeChange,
                        onDominantIconAccentEnabled = onDominantIconAccentEnabled,
                        onShowHomeAppLabels = onShowHomeAppLabels,
                        onMediaIslandEnabled = onMediaIslandEnabled,
                        onTopBarVpnBadgeEnabled = onTopBarVpnBadgeEnabled,
                        onExpressiveFocusScaleEnabled = onExpressiveFocusScaleEnabled,
                        onStaticWallpaperStyle = onStaticWallpaperStyle,
                        onWatchNextRequestPermission = onRequestWatchNextPermission,
                        onWatchNextIncludeAppChannelsToggle = onWatchNextIncludeAppChannelsToggle,
                        onWatchNextServiceToggle = onWatchNextServiceToggle,
                        onContinueWatchingHeroToggle = onContinueWatchingHeroToggle,
                        onWatchNextCardFormatChange = onWatchNextCardFormatChange,
                        onTmdbReadAccessTokenSave = onTmdbReadAccessTokenSave,
                        onTmdbEnrichmentEnabled = onTmdbEnrichmentEnabled,
                        onAutoCheckUpdatesOnStartupToggle = onAutoCheckUpdatesOnStartupToggle,
                        onAutoDownloadUpdatesToggle = onAutoDownloadUpdatesToggle,
                        updaterGateway = updaterGateway,
                        onConsumeSettingsNavigationTarget = onConsumeSettingsNavigationTarget,
                        onLanguageChange = onLanguageChange,
                        onWeatherCityChange = onWeatherCityChange,
                        onDynamicWallpaperEnabledToggle = onDynamicWallpaperEnabledToggle,
                        onWallpaperSourceModeChange = onWallpaperSourceModeChange,
                        onSkyMotionModeChange = onSkyMotionModeChange,
                        onCustomPhotoWeatherIntensityChange = onCustomPhotoWeatherIntensityChange,
                        onCustomPhotoNightDimmingToggle = onCustomPhotoNightDimmingToggle,
                        onRemoveCustomPhoto = onRemoveCustomPhoto,
                        onImportCustomPhotoUri = onImportCustomPhotoUri,
                        customPhotoUploadState = customPhotoUploadState,
                        onStartCustomPhotoUploadServer = onStartCustomPhotoUploadServer,
                        onStopCustomPhotoUploadServer = onStopCustomPhotoUploadServer,
                        onDynamicWallpaperRefreshNow = onDynamicWallpaperRefreshNow,
                        onDynamicWallpaperSearchCities = onDynamicWallpaperSearchCities,
                        onDynamicWallpaperSelectCity = onDynamicWallpaperSelectCity,
                        onDynamicWallpaperClearCitySearch = onDynamicWallpaperClearCitySearch,
                        onPersonalMessageEnabledToggle = onPersonalMessageEnabledToggle,
                        onPersonalMessageUrlSave = onPersonalMessageUrlSave,
                        onPersonalMessageTestSync = onPersonalMessageTestSync,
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
                        onExitToHome = onExitSettingsToHome,
                        menuEntryFocusRequester = settingsMenuFocusRequester,
                        topBarSettingsFocusRequester = settingsIconFocusRequester,
                        onSettingsSubpaneActiveChanged = { isSettingsSubpaneOpen = it },
                        onOpenScreensaverPreview = onOpenScreensaverPreview,
                        externalScreensaverActive = isScreensaverActive,
                    )
                }
            }

            val showVpnTopBar = BuildConfig.ENABLE_GITHUB_UPDATER && uiState.topBarVpnBadgeEnabled
            val isVpnActiveTopBar = if (showVpnTopBar) {
                rememberIsAnyVpnActive(false)
            } else {
                false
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
                showNotificationsButton = true,
                onNotificationsClick = {
                    val pm = shellContext.packageManager
                    val playIntent = pm.getLeanbackLaunchIntentForPackage("com.android.vending")
                        ?: pm.getLaunchIntentForPackage("com.android.vending")
                    if (playIntent != null) {
                        playIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        val launched = runCatching {
                            shellContext.startActivity(playIntent)
                            true
                        }.getOrDefault(false)
                        if (!launched) onActionUnavailable()
                    } else {
                        onActionUnavailable()
                    }
                },
                notificationsFocusRequester = notificationsFocusRequester,
                notificationsBadgeCount = 0,
                showVpnButton = showVpnTopBar,
                isVpnActive = isVpnActiveTopBar,
                isWatchNextEdgeToEdge = isEdgeToEdgeWatchNext &&
                    uiState.continueWatchingHeroEnabled &&
                    io.pureg.launcher.ui.theme.resolveDesignProfile(uiState.menuThemeMode) ==
                        io.pureg.launcher.ui.theme.PureGDesignProfile.GLASS_CRISTAL &&
                    uiState.watchNextShelves.isNotEmpty() &&
                    !uiState.visualConfig.ultraLightActive,
                hasAvailableUpdateBadge = uiState.startupUpdateNotice.isUpdateAvailable,
                isSettingsSubpaneOpen = isSettingsSubpaneOpen &&
                    activeDestination == LauncherDestination.SETTINGS,
                onBackKey = if (
                    activeDestination != LauncherDestination.HOME &&
                    !hasExternalModalOverlay &&
                    !appsLocalModalActive &&
                    !homeLocalModalActive &&
                    !isSettingsSubpaneOpen &&
                    !showUpdateBanner &&
                    !showBannerUpdaterDialog &&
                    !weatherDetailState.isOpen &&
                    !isScreensaverActive
                ) {
                    {
                        onExitSettingsToHome()
                        true
                    }
                } else {
                    null
                },
                onMediaIslandExpandedChanged = { isMediaIslandExpanded = it },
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
                        val opened = runCatching {
                            shellContext.startActivity(
                                Intent(android.provider.Settings.ACTION_VPN_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                            true
                        }.getOrDefault(false)
                        if (!opened) {
                            onActionUnavailable()
                        }
                    }
                },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .focusProperties { canFocus = !blockBackgroundFocus },
            )

            if (
                BuildConfig.ENABLE_GITHUB_UPDATER && showUpdateBanner &&
                uiState.startupUpdateNotice.isUpdateAvailable &&
                activeDestination != LauncherDestination.SETTINGS &&
                !isSettingsSubpaneOpen &&
                !showBannerUpdaterDialog
            ) {
                val targetTag = uiState.startupUpdateNotice.targetVersionName
                    ?: uiState.startupUpdateNotice.availableVersionTag.orEmpty()
                UpdateAvailableBanner(
                    versionTag = targetTag,
                    readyToInstall = !uiState.startupUpdateNotice.readyToInstallVersion.isNullOrBlank(),
                    onUpdate = {
                        showUpdateBanner = false
                        updaterGateway?.prepareForImmediateOpen(autoStartIfAvailable = true)
                        showBannerUpdaterDialog = true
                    },
                    onLater = {
                        showUpdateBanner = false
                        runCatching {
                            topBarTabFocusRequesters.getValue(activeDestination).requestFocus()
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            } else if (
                BuildConfig.ENABLE_GITHUB_UPDATER &&
                !showBannerUpdaterDialog &&
                activeDestination != LauncherDestination.SETTINGS &&
                !isSettingsSubpaneOpen &&
                uiState.startupUpdateNotice.showPostUpdateConfirmation &&
                !uiState.startupUpdateNotice.lastUpdatedFromVersion.isNullOrBlank() &&
                !uiState.startupUpdateNotice.lastUpdatedToVersion.isNullOrBlank()
            ) {
                PostUpdateConfirmedBanner(
                    fromVersion = uiState.startupUpdateNotice.lastUpdatedFromVersion.orEmpty(),
                    toVersion = uiState.startupUpdateNotice.lastUpdatedToVersion.orEmpty(),
                    onDismiss = {
                        updaterGateway?.acknowledgePostUpdateConfirmation()
                        runCatching {
                            topBarTabFocusRequesters.getValue(activeDestination).requestFocus()
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }

            if (
                BuildConfig.ENABLE_GITHUB_UPDATER && showBannerUpdaterDialog &&
                updaterGateway?.isSupported == true &&
                !isSettingsSubpaneOpen
            ) {
                updaterGateway.UpdaterDialog(
                    onDismiss = { showBannerUpdaterDialog = false },
                )
            }
        }

        if (weatherDetailState.isOpen) {
            io.pureg.launcher.ui.components.WeatherForecastSideSheet(
                state = weatherDetailState,
                dynamicWallpaperUiState = uiState.dynamicWallpaperUiState,
                onRefresh = onRefreshWeatherForecast,
                onSearchCities = onDynamicWallpaperSearchCities,
                onClearCitySearch = onDynamicWallpaperClearCitySearch,
                onClearSavedCity = { onWeatherCityChange("") },
                onSelectCity = onDynamicWallpaperSelectCity,
                onDismiss = onCloseWeatherForecast,
                onClosedFocusRequester = homeWeatherFocusRequester,
            )
        }

        if (showHomeCityPicker) {
            io.pureg.launcher.ui.components.WeatherCityDialog(
                currentCity = uiState.dynamicWallpaperUiState.cityName,
                searchResults = uiState.dynamicWallpaperUiState.citySearchResults,
                isSearching = uiState.dynamicWallpaperUiState.isSearchingCities,
                searchError = uiState.dynamicWallpaperUiState.citySearchError,
                onSearch = onDynamicWallpaperSearchCities,
                onClearSearch = onDynamicWallpaperClearCitySearch,
                onSelectCity = { city ->
                    onDynamicWallpaperSelectCity(city)
                    showHomeCityPicker = false
                },
                onClearCity = {
                    onWeatherCityChange("")
                    onDynamicWallpaperClearCitySearch()
                    showHomeCityPicker = false
                },
                onDismiss = { showHomeCityPicker = false },
                onClosedFocusRequester = homeWeatherFocusRequester,
            )
        }
    }
}

/** Mapeia a navegação ativa para a enumeração pura da progressão de scrim. */
private fun LauncherDestination.toScrimDestination(): WallpaperScrimProgression.LauncherDestinationLike =
    when (this) {
        LauncherDestination.HOME -> WallpaperScrimProgression.LauncherDestinationLike.HOME
        LauncherDestination.WATCH_NEXT -> WallpaperScrimProgression.LauncherDestinationLike.WATCH_NEXT
        LauncherDestination.APPS -> WallpaperScrimProgression.LauncherDestinationLike.APPS
        LauncherDestination.SETTINGS -> WallpaperScrimProgression.LauncherDestinationLike.SETTINGS
    }
