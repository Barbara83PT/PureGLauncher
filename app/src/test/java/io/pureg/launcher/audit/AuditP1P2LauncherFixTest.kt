package io.pureg.launcher.audit

import io.pureg.launcher.feature.homebutton.HomeButtonServiceParser
import io.pureg.launcher.feature.wallpaper.ui.WallpaperModalOverlayPolicy
import io.pureg.launcher.feature.watchnext.WatchNextAdbCooldownPolicy
import io.pureg.launcher.ui.ColdStartUpdatePolicy
import io.pureg.launcher.ui.screens.AppsGridFocusPolicy
import io.pureg.launcher.ui.screens.AppsScreenBackPolicy
import io.pureg.launcher.ui.screens.HomeFavoritesFocusPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AuditP1P2LauncherFixTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(File(relativePath), File("app/$relativePath"))
        return candidates.first { it.exists() }
    }

    @Test
    fun `A-01 HOME fisico remap e trocas programaticas restauram foco na barra ativa`() {
        val main = appFile("src/main/java/io/pureg/launcher/MainActivity.kt").readText()
        assertTrue(main.contains("viewModel.onHomeButtonPressed()"))
        assertTrue(main.contains("homePressNonce.value += 1L"))
        assertTrue(main.contains("LaunchedEffect(homePressCount)"))
        assertTrue(main.contains("rememberUpdatedState(activeDestination)"))
        assertTrue(main.contains("topBarTabFocusRequesters.getValue(latestDestination).requestFocus()"))
        assertTrue(main.contains("onSelectDestination = { destination ->"))
        assertTrue(main.contains("homeBackReturnNonce += 1"))
        assertTrue(main.contains("withFrameNanos { }"))

        val routeHome = main.substringAfter("PureGHomeAccessibilityService.ROUTE_HOME ->")
            .substringBefore("PureGHomeAccessibilityService.ROUTE_APPS ->")
        assertTrue(routeHome.contains("homeBackReturnNonce += 1"))
        val routeApps = main.substringAfter("PureGHomeAccessibilityService.ROUTE_APPS ->")
            .substringBefore("PureGHomeAccessibilityService.ROUTE_SETTINGS ->")
        assertTrue(routeApps.contains("homeBackReturnNonce += 1"))
        val routeSettings = main.substringAfter("PureGHomeAccessibilityService.ROUTE_SETTINGS ->")
            .substringBefore("PureGHomeAccessibilityService.ROUTE_SCREENSAVER ->")
        assertTrue(routeSettings.contains("homeBackReturnNonce += 1"))
    }

    @Test
    fun `A-02 BACK em Aplicacoes Ocultas restaura foco no botao ou primeira grelha`() {
        assertTrue(AppsScreenBackPolicy.shouldRestoreFocusAfterHiddenClose(true, false))
        assertFalse(AppsScreenBackPolicy.shouldRestoreFocusAfterHiddenClose(true, true))
        assertFalse(AppsScreenBackPolicy.shouldRestoreFocusAfterHiddenClose(false, false))
        assertFalse(AppsScreenBackPolicy.shouldRestoreFocusAfterHiddenClose(false, true))

        val apps = appFile("src/main/java/io/pureg/launcher/ui/screens/AppsScreen.kt").readText()
        assertTrue(apps.contains("shouldRestoreFocusAfterHiddenClose"))
        assertTrue(apps.contains("hiddenButtonFocusRequester.requestFocus()"))
        assertTrue(apps.contains("firstGridItemFocusRequester.requestFocus()"))
        assertTrue(apps.contains("withFrameNanos { }"))
    }

    @Test
    fun `A-03 e A-04 dialogo de pasta restaura foco com fallback e espera colocacao do item 0`() {
        val apps = appFile("src/main/java/io/pureg/launcher/ui/screens/AppsScreen.kt").readText()
        val folder = appFile("src/main/java/io/pureg/launcher/ui/components/AppFolderUi.kt").readText()

        assertTrue(apps.contains("requestFolderCloseFocus"))
        assertTrue(apps.contains("LaunchedEffect(folderDialogCloseNonce)"))
        assertTrue(apps.contains("uiState.appFolders.any { it.id == closedFolderId }"))
        assertTrue(apps.contains("firstGridItemFocusRequester.requestFocus()"))
        assertTrue(apps.contains("requestFolderCloseFocus(openedFolder.id)"))
        val ungroupCallback = apps.substringAfter("onUngroupFolder = { folderId ->")
            .substringBefore("onClosedFocusRequester = folderFocusRequesters[openedFolder.id]")
        assertTrue(ungroupCallback.contains("requestFolderCloseFocus(null)"))
        assertTrue(ungroupCallback.contains("onUngroupFolder(folderId)"))

        assertTrue(folder.contains("var firstAppPlaced by remember(folder.id)"))
        assertTrue(folder.contains("onGloballyPositioned { firstAppPlaced = true }"))
        assertTrue(folder.contains("LaunchedEffect(apps.isEmpty(), firstAppPlaced)"))
        assertTrue(folder.contains("closeFocusRequester.requestFocus()"))
        assertTrue(folder.contains("if (!focused)"))
        assertTrue(folder.contains("onDismiss()\n                                onUngroupFolder(folder.id)"))
        assertTrue(folder.contains("close()\n                                    onLaunchApp(app)"))
    }

    @Test
    fun `A-05 restauro de grelha faz scroll antes do foco e so limpa pending apos sucesso`() {
        assertTrue(AppsGridFocusPolicy.MAX_RESTORE_FOCUS_ATTEMPTS in 2..5)
        val apps = appFile("src/main/java/io/pureg/launcher/ui/screens/AppsScreen.kt").readText()
        assertTrue(apps.contains("targetGridState.scrollToItem(targetIndex)"))
        assertTrue(apps.contains("while (attempt < AppsGridFocusPolicy.MAX_RESTORE_FOCUS_ATTEMPTS && !focused)"))
        assertTrue(apps.contains("focused = runCatching { activeRestoreRequester.requestFocus() }.isSuccess"))
        assertTrue(apps.contains("if (focused) {\n            pendingRestorePackage = null\n        }"))
    }

    @Test
    fun `A-06 menu de contexto e favoritos restauram foco na Home e Apps`() {
        assertTrue(
            HomeFavoritesFocusPolicy.shouldRestoreAfterFavoritesChange(
                previousPackages = setOf("com.example.one"),
                currentPackages = emptySet(),
            ),
        )
        assertTrue(
            HomeFavoritesFocusPolicy.shouldRestoreAfterFavoritesChange(
                previousPackages = setOf("com.example.one", "com.example.two"),
                currentPackages = setOf("com.example.two"),
            ),
        )
        assertFalse(
            HomeFavoritesFocusPolicy.shouldRestoreAfterFavoritesChange(
                previousPackages = setOf("com.example.one"),
                currentPackages = setOf("com.example.one", "com.example.two"),
            ),
        )
        assertFalse(
            HomeFavoritesFocusPolicy.shouldRestoreAfterFavoritesChange(
                previousPackages = emptySet(),
                currentPackages = emptySet(),
            ),
        )

        val main = appFile("src/main/java/io/pureg/launcher/MainActivity.kt").readText()
        val favoriteBlock = main.substringAfter("onToggleFavorite = {\n                            viewModel.toggleFavorite")
            .substringBefore("onMove =")
        assertTrue(favoriteBlock.contains("appModalClosedFocusRequester.requestFocusAfterDismiss()"))
        val hiddenBlock = main.substringAfter("onToggleHidden = {\n                            viewModel.setAppHidden")
            .substringBefore("onOpenAppInfo =")
        assertTrue(hiddenBlock.contains("appModalClosedFocusRequester.requestFocusAfterDismiss()"))

        val home = appFile("src/main/java/io/pureg/launcher/ui/screens/HomeScreen.kt").readText()
        assertTrue(home.contains("HomeFavoritesFocusPolicy.shouldRestoreAfterFavoritesChange"))
        assertTrue(home.contains("firstFavoriteFocusRequester ?: resolvedWeatherFocusRequester"))
        assertTrue(home.contains("resolvedWeatherFocusRequester"))
    }

    @Test
    fun `A-07 bootstrap de atualizacoes a frio nao e cancelado pelo resumeSyncJob`() {
        assertTrue(ColdStartUpdatePolicy.shouldDispatch(isColdStart = true, hasScheduledJob = false))
        assertFalse(ColdStartUpdatePolicy.shouldDispatch(isColdStart = true, hasScheduledJob = true))
        assertFalse(ColdStartUpdatePolicy.shouldDispatch(isColdStart = false, hasScheduledJob = false))

        val vm = appFile("src/main/java/io/pureg/launcher/ui/LauncherViewModel.kt").readText()
        assertTrue(vm.contains("coldStartUpdateCheckJob = viewModelScope.launch"))
        val resumeSyncBlock = vm.substringAfter("resumeSyncJob = viewModelScope.launch")
            .substringBefore("fun refreshSystemModules()")
        assertFalse(resumeSyncBlock.contains("checkForUpdatesOnStartupOnce"))
        val coldJobPrefix = vm.substringAfter("coldStartUpdateCheckJob = viewModelScope.launch")
            .substringBefore("resumeSyncJob?.cancel()")
        assertTrue(coldJobPrefix.contains("checkForUpdatesOnStartupOnce"))
    }

    @Test
    fun `A-08 pausa do wallpaper cobre todos os dialogos e modais ativos`() {
        assertFalse(WallpaperModalOverlayPolicy.hasActiveModal())
        assertTrue(WallpaperModalOverlayPolicy.hasActiveModal(showBannerUpdaterDialog = true))
        assertTrue(WallpaperModalOverlayPolicy.hasActiveModal(weatherDetailOpen = true))
        assertTrue(WallpaperModalOverlayPolicy.hasActiveModal(showHomeCityPicker = true))
        assertTrue(WallpaperModalOverlayPolicy.hasActiveModal(showUpdateBanner = true))
        assertTrue(WallpaperModalOverlayPolicy.hasActiveModal(showPostUpdateBanner = true))
        assertTrue(WallpaperModalOverlayPolicy.hasActiveModal(hasExternalModalOverlay = true))
        assertTrue(WallpaperModalOverlayPolicy.hasActiveModal(homeLocalModalActive = true))
        assertTrue(WallpaperModalOverlayPolicy.hasActiveModal(appsLocalModalActive = true))
        assertTrue(WallpaperModalOverlayPolicy.hasActiveModal(modalBlurActive = true))

        val main = appFile("src/main/java/io/pureg/launcher/MainActivity.kt").readText()
        assertTrue(main.contains("WallpaperModalOverlayPolicy.hasActiveModal"))
        assertTrue(main.contains("hasExternalModalOverlay = uiState.contextMenuTarget != null"))
        assertTrue(main.contains("onModalOverlayChanged = { homeLocalModalActive = it }"))
        assertTrue(main.contains("onModalOverlayChanged = { appsLocalModalActive = it }"))
        assertTrue(main.contains("LocalModalBlurController.current?.isModalActive == true"))

        val home = appFile("src/main/java/io/pureg/launcher/ui/screens/HomeScreen.kt").readText()
        val apps = appFile("src/main/java/io/pureg/launcher/ui/screens/AppsScreen.kt").readText()
        assertTrue(home.contains("onModalOverlayChanged(hasLocalModal)"))
        assertTrue(apps.contains("onModalOverlayChanged(hasFolderDialogOpen)"))
    }

    @Test
    fun `A-09 cache de componentes home respeita TTL mesmo vazia e so refresca pacote relevante`() {
        assertTrue(HomeButtonServiceParser.isRelevantWindowPackage("com.google.android.apps.tv.launcherx", "io.pureg.launcher"))
        assertFalse(HomeButtonServiceParser.isRelevantWindowPackage("io.pureg.launcher", "io.pureg.launcher"))
        assertFalse(HomeButtonServiceParser.isRelevantWindowPackage("io.pureg.launcher.debug", "io.pureg.launcher"))
        assertFalse(HomeButtonServiceParser.isRelevantWindowPackage("com.android.settings", "io.pureg.launcher"))
        assertFalse(HomeButtonServiceParser.isRelevantWindowPackage("com.google.android.tungsten.setupwraith", "io.pureg.launcher"))
        assertFalse(HomeButtonServiceParser.isRelevantWindowPackage("", "io.pureg.launcher"))

        assertTrue(HomeButtonServiceParser.isCacheRefreshDue(true, 5_000L, 5_001L, 30_000L))
        assertTrue(HomeButtonServiceParser.isCacheRefreshDue(false, 0L, 5_000L, 30_000L))
        assertFalse(HomeButtonServiceParser.isCacheRefreshDue(false, 5_000L, 34_999L, 30_000L))
        assertTrue(HomeButtonServiceParser.isCacheRefreshDue(false, 5_000L, 35_000L, 30_000L))

        val a11y = appFile("src/main/java/io/pureg/launcher/feature/homebutton/PureGHomeAccessibilityService.kt").readText()
        assertFalse(a11y.contains("cachedHomeComponents.isNotEmpty()"))
        val eventBlock = a11y.substringAfter("private fun handleAccessibilityEvent")
            .substringBefore("override fun onKeyEvent")
        assertTrue(eventBlock.indexOf("isRelevantWindowPackage") < eventBlock.indexOf("refreshHomeComponentsCacheAsync"))
    }

    @Test
    fun `D-02 cooldown ADB ignora AWAITING_AUTHORIZATION e timeout mas castiga falha real`() {
        assertEquals(WatchNextAdbCooldownPolicy.STATUS_CONNECTED, "CONNECTED")
        assertTrue(WatchNextAdbCooldownPolicy.shouldClearCooldown("CONNECTED"))
        assertTrue(WatchNextAdbCooldownPolicy.shouldClearCooldown(" connected "))
        assertFalse(WatchNextAdbCooldownPolicy.shouldClearCooldown("AWAITING_AUTHORIZATION"))

        assertFalse(
            WatchNextAdbCooldownPolicy.shouldStartCooldown(
                adbStatus = "AWAITING_AUTHORIZATION",
                hasAdbData = false,
            ),
        )
        assertFalse(
            WatchNextAdbCooldownPolicy.shouldStartCooldown(
                adbStatus = "TIMEOUT",
                hasAdbData = false,
            ),
        )
        assertFalse(
            WatchNextAdbCooldownPolicy.shouldStartCooldown(
                adbStatus = "CONNECTED",
                hasAdbData = false,
            ),
        )
        assertFalse(
            WatchNextAdbCooldownPolicy.shouldStartCooldown(
                adbStatus = "DISCONNECTED",
                hasAdbData = true,
            ),
        )
        assertTrue(
            WatchNextAdbCooldownPolicy.shouldStartCooldown(
                adbStatus = "DISCONNECTED",
                hasAdbData = false,
            ),
        )
        assertTrue(
            WatchNextAdbCooldownPolicy.shouldStartCooldown(
                adbStatus = null,
                hasAdbData = false,
            ),
        )
    }
}
