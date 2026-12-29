package io.pureg.launcher.feature.debloat

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.google.zxing.common.BitMatrix
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.core.qr.PureGQrWriter
import io.pureg.launcher.core.system.SystemIntentHelper
import io.pureg.launcher.feature.homebutton.HomeButtonConfig
import io.pureg.launcher.feature.updater.ApkConfirmIntentBus
import io.pureg.launcher.ui.components.AccessibilityDisclosureDialog
import io.pureg.launcher.ui.components.HomeButtonConfigDialog
import io.pureg.launcher.ui.components.PureGActionRowCard
import io.pureg.launcher.ui.components.PureGFilterChip
import io.pureg.launcher.ui.components.PureGSectionCard
import io.pureg.launcher.ui.components.verticalFadingEdges
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.glass.PureGTvDialog
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.screens.SettingsActionCard
import io.pureg.launcher.ui.screens.settingsRightPanelItemFocus
import io.pureg.launcher.ui.themes.glass.GlassOverlayCardShell
import io.pureg.launcher.ui.themes.nothing.NothingOverlayCardShell
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
internal fun CleanYourTvSettingsSectionContent(
    client: CleanYourTvCompanionClient,
    installerGateway: CompanionAppInstallerGateway,
    firstItemFocusRequester: FocusRequester,
    backToLeftFocusRequester: FocusRequester,
    themeModeName: String,
    languageTag: String,
    ultraLight: Boolean,
    onSystemPermissionUpdated: () -> Unit,
    onFirstItemPlaced: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val scheme = LocalPureGVisualScheme.current
    val status by client.statusFlow.collectAsStateWithLifecycle()
    val installState by installerGateway.uiState.collectAsStateWithLifecycle()
    val pendingConfirmIntent by ApkConfirmIntentBus.pendingIntent.collectAsStateWithLifecycle()
    var isBusy by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }

    fun revalidateBridgeAndTheme() {
        scope.launch {
            val updated = client.refreshStatus()
            installerGateway.refreshInstallState(updated.isInstalled)
            if (updated.isReady) {
                runCatching { client.syncAppearance(scheme.profile.name, themeModeName) }
                onSystemPermissionUpdated()
            } else {
                onSystemPermissionUpdated()
            }
        }
    }

    LaunchedEffect(Unit) {
        val updated = client.refreshStatus()
        installerGateway.refreshInstallState(updated.isInstalled)
    }

    DisposableEffect(Unit) {
        ApkConfirmIntentBus.registerForegroundHandler()
        onDispose {
            ApkConfirmIntentBus.unregisterForegroundHandler()
        }
    }

    LaunchedEffect(pendingConfirmIntent) {
        val intent = pendingConfirmIntent ?: return@LaunchedEffect
        ApkConfirmIntentBus.consume(intent)
        runCatching { context.startActivity(intent) }
    }

    DisposableEffect(lifecycleOwner, scheme.profile, themeModeName) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                revalidateBridgeAndTheme()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    fun launchCleanYourTv(tab: String = CleanYourTvBridgeContract.TAB_OVERVIEW) {
        scope.launch {
            val intent = client.buildOpenPanelIntent(
                initialTab = tab,
                themeProfile = scheme.profile.name,
                themeMode = themeModeName,
                languageTag = languageTag,
                ultraLight = ultraLight,
            )
            if (intent == null || runCatching { context.startActivity(intent) }.isFailure) {
                Toast.makeText(
                    context,
                    resources.getString(R.string.settings_action_unavailable),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .verticalFadingEdges(
                topHeight = if (listState.canScrollBackward) 14.dp else 0.dp,
                bottomHeight = if (listState.canScrollForward) 24.dp else 0.dp,
                enabled = !ultraLight,
            ),
        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (status.isReady) {
            item(key = "cy_status") {
                val ver = status.companionVersionName.ifBlank { "1.0" }
                val adbLabel = stringResource(
                    CompanionAdbStatusFormatter.resolveStatusLabelRes(status.adbStatus),
                )
                SettingsActionCard(
                    title = stringResource(R.string.companion_open_app_btn),
                    subtitle = stringResource(R.string.companion_connected_desc, ver, adbLabel),
                    iconRes = R.drawable.ic_shield_clean,
                    accentColor = if (status.isConnected) scheme.secondary else scheme.primary,
                    trailingBadge = if (status.isConnected) {
                        stringResource(R.string.common_active)
                    } else {
                        null
                    },
                    subtitleMaxLines = Int.MAX_VALUE,
                    showChevron = true,
                    onClick = { launchCleanYourTv(CleanYourTvBridgeContract.TAB_OVERVIEW) },
                    modifier = Modifier.settingsRightPanelItemFocus(
                        isFirstItem = true,
                        isLastItem = false,
                        rightPanelFirstItemRequester = firstItemFocusRequester,
                        activeCategoryRequester = backToLeftFocusRequester,
                        onFirstItemPlaced = onFirstItemPlaced,
                    ),
                )
            }


            item(key = "cy_sync") {
                SettingsActionCard(
                    title = stringResource(R.string.companion_sync_status_btn),
                    subtitle = stringResource(R.string.companion_sync_status_desc),
                    iconRes = R.drawable.ic_refresh,
                    accentColor = scheme.secondary,
                    subtitleMaxLines = Int.MAX_VALUE,
                    showChevron = false,
                    onClick = {
                        if (!isBusy) {
                            scope.launch {
                                isBusy = true
                                client.refreshStatus()
                                onSystemPermissionUpdated()
                                isBusy = false
                            }
                        }
                    },
                    modifier = Modifier.settingsRightPanelItemFocus(
                        isFirstItem = false,
                        isLastItem = false,
                        rightPanelFirstItemRequester = firstItemFocusRequester,
                        activeCategoryRequester = backToLeftFocusRequester,
                    ),
                )
            }

            item(key = "cy_grant_watch_next") {
                SettingsActionCard(
                    title = stringResource(R.string.companion_grant_watch_next_btn),
                    subtitle = stringResource(R.string.companion_grant_watch_next_desc),
                    iconRes = R.drawable.ic_play_tv,
                    accentColor = if (status.hasReadTvListings) scheme.secondary else scheme.primary,
                    trailingBadge = if (status.hasReadTvListings) {
                        stringResource(R.string.common_active)
                    } else {
                        null
                    },
                    subtitleMaxLines = Int.MAX_VALUE,
                    showChevron = false,
                    onClick = {
                        if (!isBusy) {
                            scope.launch {
                                isBusy = true
                                val granted = client.grantReadTvListings()
                                if (granted) {
                                    io.pureg.launcher.core.preferences.LauncherPreferencesRepository
                                        .setWatchNextGrantedViaAdb(context, true)
                                }
                                onSystemPermissionUpdated()
                                isBusy = false
                            }
                        }
                    },
                    modifier = Modifier.settingsRightPanelItemFocus(
                        isFirstItem = false,
                        isLastItem = false,
                        rightPanelFirstItemRequester = firstItemFocusRequester,
                        activeCategoryRequester = backToLeftFocusRequester,
                    ),
                )
            }

            item(key = "cy_pin_home") {
                SettingsActionCard(
                    title = stringResource(R.string.companion_pin_home_btn),
                    subtitle = stringResource(R.string.companion_pin_home_desc),
                    iconRes = R.drawable.ic_remote,
                    accentColor = if (status.isPureGDefaultHome) scheme.secondary else scheme.primary,
                    trailingBadge = if (status.isPureGDefaultHome) {
                        stringResource(R.string.common_active)
                    } else {
                        null
                    },
                    subtitleMaxLines = Int.MAX_VALUE,
                    showChevron = false,
                    onClick = {
                        if (!isBusy) {
                            scope.launch {
                                isBusy = true
                                client.pinDefaultHome()
                                onSystemPermissionUpdated()
                                isBusy = false
                            }
                        }
                    },
                    modifier = Modifier.settingsRightPanelItemFocus(
                        isFirstItem = false,
                        isLastItem = true,
                        rightPanelFirstItemRequester = firstItemFocusRequester,
                        activeCategoryRequester = backToLeftFocusRequester,
                    ),
                )
            }
        } else if (status.isInstalled) {
            item(key = "cy_untrusted") {
                val pkg = status.companionPackage ?: CleanYourTvBridgeContract.PACKAGE_RELEASE
                PureGSectionCard(
                    title = stringResource(R.string.companion_installed_untrusted_title),
                    description = stringResource(R.string.companion_installed_untrusted_desc, pkg),
                    iconRes = R.drawable.ic_shield_clean,
                    accentColor = scheme.error,
                    descriptionMaxLines = Int.MAX_VALUE,
                )
            }
            item(key = "cy_untrusted_qr") {
                SettingsActionCard(
                    title = stringResource(R.string.companion_show_qr_btn),
                    subtitle = installerGateway.releasesUrl,
                    iconRes = R.drawable.ic_tv_box,
                    accentColor = scheme.secondary,
                    showChevron = true,
                    onClick = { showQrDialog = true },
                    modifier = Modifier.settingsRightPanelItemFocus(
                        isFirstItem = true,
                        isLastItem = true,
                        rightPanelFirstItemRequester = firstItemFocusRequester,
                        activeCategoryRequester = backToLeftFocusRequester,
                        onFirstItemPlaced = onFirstItemPlaced,
                    ),
                )
            }
        } else {
            item(key = "cy_missing_info") {
                PureGSectionCard(
                    title = stringResource(R.string.companion_missing_title),
                    description = stringResource(R.string.companion_missing_desc),
                    iconRes = R.drawable.ic_shield_clean,
                    accentColor = scheme.primary,
                    descriptionMaxLines = Int.MAX_VALUE,
                )
            }

            if (installerGateway.isDirectInstallSupported && installState.phase != CompanionInstallPhase.IDLE) {
                item(key = "cy_install_progress") {
                    CompanionDirectInstallProgressCard(state = installState)
                }
            }

            if (installerGateway.isDirectInstallSupported) {
                val isBusyPhase = installState.phase == CompanionInstallPhase.CHECKING ||
                    installState.phase == CompanionInstallPhase.DOWNLOADING ||
                    installState.phase == CompanionInstallPhase.VERIFYING
                val isReadyOrWaiting = installState.phase == CompanionInstallPhase.READY_TO_INSTALL ||
                    installState.phase == CompanionInstallPhase.WAITING_INSTALLER

                item(key = "cy_install_primary") {
                    val primaryTitle = when {
                        isBusyPhase -> stringResource(R.string.companion_install_cancel_btn)
                        isReadyOrWaiting -> stringResource(R.string.companion_install_reopen_btn)
                        else -> stringResource(R.string.companion_install_direct_btn)
                    }
                    val primarySubtitle = when {
                        isBusyPhase -> companionPhaseStatusText(installState)
                        installState.phase == CompanionInstallPhase.WAITING_INSTALLER ->
                            stringResource(R.string.companion_install_waiting_installer)
                        !installState.canRequestPackageInstalls && isReadyOrWaiting ->
                            stringResource(R.string.companion_install_permission_needed)
                        else -> stringResource(R.string.companion_install_direct_desc)
                    }
                    SettingsActionCard(
                        title = primaryTitle,
                        subtitle = primarySubtitle,
                        iconRes = R.drawable.ic_shield_clean,
                        accentColor = if (isBusyPhase) scheme.error else scheme.primary,
                        showChevron = false,
                        onClick = {
                            when {
                                isBusyPhase -> installerGateway.cancelInstallFlow()
                                !installState.canRequestPackageInstalls && isReadyOrWaiting ->
                                    installerGateway.openUnknownSourcesSettings()
                                isReadyOrWaiting -> installerGateway.relaunchInstaller()
                                else -> installerGateway.startInstallFlow()
                            }
                        },
                        modifier = Modifier.settingsRightPanelItemFocus(
                            isFirstItem = true,
                            isLastItem = false,
                            rightPanelFirstItemRequester = firstItemFocusRequester,
                            activeCategoryRequester = backToLeftFocusRequester,
                            onFirstItemPlaced = onFirstItemPlaced,
                        ),
                    )
                }
            }

            item(key = "cy_missing_qr") {
                SettingsActionCard(
                    title = stringResource(R.string.companion_show_qr_btn),
                    subtitle = stringResource(R.string.companion_show_qr_desc),
                    iconRes = R.drawable.ic_tv_box,
                    accentColor = scheme.secondary,
                    showChevron = true,
                    onClick = { showQrDialog = true },
                    modifier = Modifier.settingsRightPanelItemFocus(
                        isFirstItem = !installerGateway.isDirectInstallSupported,
                        isLastItem = true,
                        rightPanelFirstItemRequester = firstItemFocusRequester,
                        activeCategoryRequester = backToLeftFocusRequester,
                        onFirstItemPlaced = if (!installerGateway.isDirectInstallSupported) {
                            onFirstItemPlaced
                        } else {
                            {}
                        },
                    ),
                )
            }
        }
    }

    if (showQrDialog) {
        CompanionQrDialog(
            releasesUrl = installerGateway.releasesUrl,
            onDismiss = { showQrDialog = false },
            onClosedFocusRequester = firstItemFocusRequester,
        )
    }
}

@Composable
internal fun CleanYourTvCompanionDialog(
    client: CleanYourTvCompanionClient,
    installerGateway: CompanionAppInstallerGateway,
    themeModeName: String,
    languageTag: String,
    ultraLight: Boolean,
    onDismiss: () -> Unit,
    onSystemPermissionUpdated: () -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val status by client.statusFlow.collectAsStateWithLifecycle()
    val installState by installerGateway.uiState.collectAsStateWithLifecycle()
    val pendingConfirmIntent by ApkConfirmIntentBus.pendingIntent.collectAsStateWithLifecycle()
    val firstFocusRequester = remember { FocusRequester() }
    val dialogTitle = stringResource(R.string.companion_dialog_title)
    val scrollState = rememberScrollState()
    var showQrDialog by remember { mutableStateOf(false) }

    fun close() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }

    val scheme = LocalPureGVisualScheme.current

    LaunchedEffect(Unit) {
        val updated = client.refreshStatus()
        installerGateway.refreshInstallState(updated.isInstalled)
        runCatching { firstFocusRequester.requestFocus() }
    }

    DisposableEffect(Unit) {
        ApkConfirmIntentBus.registerForegroundHandler()
        onDispose {
            ApkConfirmIntentBus.unregisterForegroundHandler()
        }
    }

    LaunchedEffect(pendingConfirmIntent) {
        val intent = pendingConfirmIntent ?: return@LaunchedEffect
        ApkConfirmIntentBus.consume(intent)
        runCatching { context.startActivity(intent) }
    }

    DisposableEffect(lifecycleOwner, scheme.profile, themeModeName) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch {
                    val updated = client.refreshStatus()
                    installerGateway.refreshInstallState(updated.isInstalled)
                    if (updated.isReady) {
                        runCatching { client.syncAppearance(scheme.profile.name, themeModeName) }
                    }
                    onSystemPermissionUpdated()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    if (scheme.profile.isGlass) {
        // Lote 2B — Glass (Apple tvOS): cartão flutuante à direita (não colado à margem).
        GlassOverlayCardShell(
            title = dialogTitle,
            onDismiss = { close() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalFadingEdges(
                        topHeight = if (scrollState.canScrollBackward) 12.dp else 0.dp,
                        bottomHeight = if (scrollState.canScrollForward) 16.dp else 0.dp,
                        enabled = !ultraLight,
                    )
                    .verticalScroll(scrollState)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CompanionDialogBody(
                    status = status,
                    installState = installState,
                    installerGateway = installerGateway,
                    client = client,
                    context = context,
                    scope = scope,
                    firstFocusRequester = firstFocusRequester,
                    themeModeName = themeModeName,
                    languageTag = languageTag,
                    ultraLight = ultraLight,
                    onOpenQr = { showQrDialog = true },
                    onSystemPermissionUpdated = onSystemPermissionUpdated,
                    onDismiss = { close() },
                )
            }
        }
        if (showQrDialog) {
            CompanionQrDialog(
                releasesUrl = installerGateway.releasesUrl,
                onDismiss = { showQrDialog = false },
                onClosedFocusRequester = firstFocusRequester,
            )
        }
        return
    }

    if (scheme.profile.isNothing) {
        // Lote 2B — Nothing (Dot-Matrix Modular): painel técnico à direita para o CleanYourTV.
        NothingOverlayCardShell(
            title = dialogTitle,
            onDismiss = { close() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalFadingEdges(
                        topHeight = if (scrollState.canScrollBackward) 12.dp else 0.dp,
                        bottomHeight = if (scrollState.canScrollForward) 16.dp else 0.dp,
                        enabled = !ultraLight,
                    )
                    .verticalScroll(scrollState)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CompanionDialogBody(
                    status = status,
                    installState = installState,
                    installerGateway = installerGateway,
                    client = client,
                    context = context,
                    scope = scope,
                    firstFocusRequester = firstFocusRequester,
                    themeModeName = themeModeName,
                    languageTag = languageTag,
                    ultraLight = ultraLight,
                    onOpenQr = { showQrDialog = true },
                    onSystemPermissionUpdated = onSystemPermissionUpdated,
                    onDismiss = { close() },
                )
            }
        }
        if (showQrDialog) {
            CompanionQrDialog(
                releasesUrl = installerGateway.releasesUrl,
                onDismiss = { showQrDialog = false },
                onClosedFocusRequester = firstFocusRequester,
            )
        }
        return
    }

    PureGTvDialog(onDismissRequest = { close() }) {
        PureGGlassDialogSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .heightIn(max = 470.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalFadingEdges(
                        topHeight = if (scrollState.canScrollBackward) 14.dp else 0.dp,
                        bottomHeight = if (scrollState.canScrollForward) 18.dp else 0.dp,
                        enabled = !ultraLight,
                    )
                    .verticalScroll(scrollState)
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = dialogTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onSurface,
                )

                CompanionDialogBody(
                    status = status,
                    installState = installState,
                    installerGateway = installerGateway,
                    client = client,
                    context = context,
                    scope = scope,
                    firstFocusRequester = firstFocusRequester,
                    themeModeName = themeModeName,
                    languageTag = languageTag,
                    ultraLight = ultraLight,
                    onOpenQr = { showQrDialog = true },
                    onSystemPermissionUpdated = onSystemPermissionUpdated,
                    onDismiss = { close() },
                )
            }
        }
    }
    if (showQrDialog) {
        CompanionQrDialog(
            releasesUrl = installerGateway.releasesUrl,
            onDismiss = { showQrDialog = false },
            onClosedFocusRequester = firstFocusRequester,
        )
    }
}

@Composable
private fun CompanionDialogBody(
    status: CleanYourTvBridgeStatus,
    installState: CompanionInstallUiState,
    installerGateway: CompanionAppInstallerGateway,
    client: CleanYourTvCompanionClient,
    context: Context,
    scope: kotlinx.coroutines.CoroutineScope,
    firstFocusRequester: FocusRequester,
    themeModeName: String,
    languageTag: String,
    ultraLight: Boolean,
    onOpenQr: () -> Unit,
    onSystemPermissionUpdated: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    if (status.isReady) {
        val ver = status.companionVersionName.ifBlank { "1.0" }
        val adbLabel = stringResource(
            CompanionAdbStatusFormatter.resolveStatusLabelRes(status.adbStatus),
        )
        PureGSectionCard(
            title = stringResource(R.string.companion_connected_title),
            description = stringResource(
                R.string.companion_connected_desc,
                ver,
                adbLabel,
            ),
            iconRes = R.drawable.ic_shield_clean,
            accentColor = scheme.secondary,
            descriptionMaxLines = Int.MAX_VALUE,
        )
        PureGActionRowCard(
            title = stringResource(R.string.companion_open_app_btn),
            subtitle = stringResource(R.string.companion_open_app_desc),
            iconRes = R.drawable.ic_shield_clean,
            accentColor = scheme.primary,
            onClick = {
                scope.launch {
                    val intent = client.buildOpenPanelIntent(
                        initialTab = CleanYourTvBridgeContract.TAB_OVERVIEW,
                        themeProfile = scheme.profile.name,
                        themeMode = themeModeName,
                        languageTag = languageTag,
                        ultraLight = ultraLight,
                    )
                    if (intent != null) {
                        runCatching { context.startActivity(intent) }
                    }
                    onDismiss()
                }
            },
            modifier = Modifier.focusRequester(firstFocusRequester),
        )
        PureGActionRowCard(
            title = stringResource(R.string.companion_sync_status_btn),
            subtitle = stringResource(R.string.companion_sync_status_desc),
            iconRes = R.drawable.ic_refresh,
            accentColor = scheme.secondary,
            onClick = {
                scope.launch {
                    client.refreshStatus()
                    onSystemPermissionUpdated()
                }
            },
        )
    } else {
        PureGSectionCard(
            title = stringResource(R.string.companion_missing_title),
            description = stringResource(R.string.companion_missing_desc),
            iconRes = R.drawable.ic_shield_clean,
            accentColor = scheme.primary,
            descriptionMaxLines = Int.MAX_VALUE,
        )
        if (installerGateway.isDirectInstallSupported && installState.phase != CompanionInstallPhase.IDLE) {
            CompanionDirectInstallProgressCard(state = installState)
        }
        if (installerGateway.isDirectInstallSupported) {
            val isBusyPhase = installState.phase == CompanionInstallPhase.CHECKING ||
                installState.phase == CompanionInstallPhase.DOWNLOADING ||
                installState.phase == CompanionInstallPhase.VERIFYING
            val isReadyOrWaiting = installState.phase == CompanionInstallPhase.READY_TO_INSTALL ||
                installState.phase == CompanionInstallPhase.WAITING_INSTALLER
            PureGActionRowCard(
                title = when {
                    isBusyPhase -> stringResource(R.string.companion_install_cancel_btn)
                    isReadyOrWaiting -> stringResource(R.string.companion_install_reopen_btn)
                    else -> stringResource(R.string.companion_install_direct_btn)
                },
                subtitle = when {
                    isBusyPhase -> companionPhaseStatusText(installState)
                    installState.phase == CompanionInstallPhase.WAITING_INSTALLER ->
                        stringResource(R.string.companion_install_waiting_installer)
                    else -> stringResource(R.string.companion_install_direct_desc)
                },
                iconRes = R.drawable.ic_shield_clean,
                accentColor = if (isBusyPhase) scheme.error else scheme.primary,
                onClick = {
                    when {
                        isBusyPhase -> installerGateway.cancelInstallFlow()
                        !installState.canRequestPackageInstalls && isReadyOrWaiting ->
                            installerGateway.openUnknownSourcesSettings()
                        isReadyOrWaiting -> installerGateway.relaunchInstaller()
                        else -> installerGateway.startInstallFlow()
                    }
                },
                modifier = Modifier.focusRequester(firstFocusRequester),
            )
        }
        PureGActionRowCard(
            title = stringResource(R.string.companion_show_qr_btn),
            subtitle = stringResource(R.string.companion_show_qr_desc),
            iconRes = R.drawable.ic_tv_box,
            accentColor = scheme.secondary,
            onClick = onOpenQr,
            modifier = if (!installerGateway.isDirectInstallSupported) {
                Modifier.focusRequester(firstFocusRequester)
            } else {
                Modifier
            },
        )
    }

    PureGActionRowCard(
        title = stringResource(R.string.app_menu_close),
        subtitle = "",
        iconVector = Icons.Rounded.Close,
        accentColor = scheme.onSurfaceVariant,
        onClick = onDismiss,
    )
}

@Composable
internal fun CompanionRestoreStockDialog(
    client: CleanYourTvCompanionClient,
    onDismiss: () -> Unit,
    onFallbackToSystemPicker: () -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    val context = LocalContext.current
    val restoreFailureMessage = stringResource(R.string.settings_action_unavailable)
    val scope = rememberCoroutineScope()
    val status by client.statusFlow.collectAsStateWithLifecycle()
    val firstActionRequester = remember { FocusRequester() }
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val scrollState = rememberScrollState()

    fun close() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }

    LaunchedEffect(Unit) {
        client.refreshStatus()
        runCatching { firstActionRequester.requestFocus() }
    }

    PureGTvDialog(onDismissRequest = { close() }) {
        PureGGlassDialogSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .heightIn(max = 470.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalFadingEdges(
                        topHeight = if (scrollState.canScrollBackward) 14.dp else 0.dp,
                        bottomHeight = if (scrollState.canScrollForward) 18.dp else 0.dp,
                        enabled = !ultraLight,
                    )
                    .verticalScroll(scrollState)
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                val scheme = LocalPureGVisualScheme.current
                Text(
                    text = stringResource(R.string.settings_restore_stock_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.restore_stock_standard_confirm_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
                if (status.isReady) {
                    PureGActionRowCard(
                        title = stringResource(R.string.companion_restore_adb_btn),
                        subtitle = stringResource(R.string.companion_restore_adb_desc),
                        iconRes = R.drawable.ic_shield_clean,
                        accentColor = scheme.secondary,
                        onClick = {
                            scope.launch {
                                val restored = client.restoreStockLauncher(reenableDisabledPackages = true)
                                if (restored) {
                                    close()
                                    onFallbackToSystemPicker()
                                } else {
                                    Toast.makeText(
                                        context,
                                        restoreFailureMessage,
                                        Toast.LENGTH_LONG,
                                    ).show()
                                }
                            }
                        },
                        modifier = Modifier.focusRequester(firstActionRequester),
                    )
                }
                PureGActionRowCard(
                    title = stringResource(R.string.restore_stock_standard_confirm_btn),
                    subtitle = stringResource(R.string.settings_restore_stock_open_picker),
                    iconRes = R.drawable.ic_restore,
                    accentColor = scheme.primary,
                    onClick = {
                        close()
                        onFallbackToSystemPicker()
                    },
                    modifier = if (status.isReady) {
                        Modifier
                    } else {
                        Modifier.focusRequester(firstActionRequester)
                    },
                )
                PureGActionRowCard(
                    title = stringResource(R.string.app_menu_close),
                    subtitle = stringResource(R.string.settings_nav_system),
                    iconVector = Icons.Rounded.Close,
                    accentColor = scheme.onSurfaceVariant,
                    onClick = { close() },
                )
            }
        }
    }
}

@Composable
internal fun CompanionHomeButtonDialog(
    client: CleanYourTvCompanionClient,
    config: HomeButtonConfig,
    onToggleIntercept: (Boolean) -> Unit,
    onSystemModulesChanged: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenAppDetailsSettings: () -> Unit,
    onOpenCleanYourTv: () -> Unit,
    onDismiss: () -> Unit,
    onDontShowAgain: (() -> Unit)? = null,
    onAccessibilityDisclosureDeclined: () -> Unit = {},
    onClosedFocusRequester: FocusRequester? = null,
) {
    val status by client.statusFlow.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    var showAccessibilityDisclosure by remember { mutableStateOf(false) }

    fun close() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }

    if (!status.isReady) {
        HomeButtonConfigDialog(
            config = config,
            onToggleIntercept = onToggleIntercept,
            onOpenAccessibilitySettings = onOpenAccessibilitySettings,
            onOpenAppDetailsSettings = onOpenAppDetailsSettings,
            onDismiss = onDismiss,
            onDontShowAgain = onDontShowAgain,
            onAccessibilityDisclosureDeclined = onAccessibilityDisclosureDeclined,
            onClosedFocusRequester = onClosedFocusRequester,
        )
        return
    }

    val scheme = LocalPureGVisualScheme.current
    val firstFocusRequester = remember { FocusRequester() }
    val accessibilityChipRequester = remember { FocusRequester() }
    val scrollState = rememberScrollState()
    LaunchedEffect(Unit) {
        client.refreshStatus()
        runCatching { firstFocusRequester.requestFocus() }
    }

    val companionHomeBody: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalFadingEdges(
                    topHeight = if (scrollState.canScrollBackward) 14.dp else 0.dp,
                    bottomHeight = if (scrollState.canScrollForward) 18.dp else 0.dp,
                    enabled = !ultraLight,
                )
                .verticalScroll(scrollState)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PureGActionRowCard(
                title = stringResource(R.string.companion_pin_home_btn),
                subtitle = stringResource(R.string.companion_pin_home_desc),
                iconRes = R.drawable.ic_remote,
                accentColor = if (config.isResolvedAsDefaultHome) {
                    scheme.secondary
                } else {
                    scheme.primary
                },
                onClick = {
                    scope.launch {
                        client.pinDefaultHome()
                        onSystemModulesChanged()
                    }
                },
                modifier = Modifier.focusRequester(firstFocusRequester),
            )

            PureGActionRowCard(
                title = stringResource(R.string.companion_open_app_btn),
                subtitle = stringResource(R.string.companion_open_app_desc),
                iconRes = R.drawable.ic_shield_clean,
                accentColor = scheme.secondary,
                onClick = {
                    close()
                    onOpenCleanYourTv()
                },
            )

            io.pureg.launcher.ui.components.PureGToggleRowCard(
                title = stringResource(R.string.home_button_toggle_redirect),
                subtitle = stringResource(R.string.home_button_toggle_redirect_desc),
                checked = config.isInterceptEnabled,
                onCheckedChange = onToggleIntercept,
                iconRes = R.drawable.ic_remote,
            )
        }
    }

    val companionHomeFooter: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PureGFilterChip(
                label = stringResource(R.string.home_button_open_accessibility),
                selected = !config.isServiceEnabledInSystem,
                onClick = { showAccessibilityDisclosure = true },
                modifier = Modifier.focusRequester(accessibilityChipRequester),
            )
            PureGFilterChip(
                label = stringResource(R.string.settings_restore_stock_open_picker),
                selected = false,
                onClick = {
                    SystemIntentHelper.openHomeLauncherSettings(context)
                },
            )
            // Auditoria M4: opção explícita "Não voltar a mostrar" também no
            // fluxo com companion pronto.
            if (onDontShowAgain != null) {
                PureGFilterChip(
                    label = stringResource(R.string.home_button_dont_show_again),
                    selected = false,
                    onClick = onDontShowAgain,
                )
            }
            if (!scheme.profile.isNothing) {
                PureGFilterChip(
                    label = stringResource(R.string.app_menu_close),
                    selected = false,
                    onClick = { close() },
                )
            }
        }
    }

    when {
        scheme.profile.isNothing -> NothingOverlayCardShell(
            title = stringResource(R.string.companion_home_adb_title),
            subtitle = stringResource(R.string.companion_home_adb_desc),
            onDismiss = { close() },
            fillMaxSafeHeight = false,
            onClosedFocusRequester = onClosedFocusRequester,
            footerContent = companionHomeFooter,
            content = companionHomeBody,
        )
        scheme.profile.isGlass -> GlassOverlayCardShell(
            title = stringResource(R.string.companion_home_adb_title),
            subtitle = stringResource(R.string.companion_home_adb_desc),
            onDismiss = { close() },
            fillMaxSafeHeight = false,
            onClosedFocusRequester = onClosedFocusRequester,
            footerContent = companionHomeFooter,
            content = companionHomeBody,
        )
        else -> io.pureg.launcher.ui.glass.PureGSideSheet(
            title = stringResource(R.string.companion_home_adb_title),
            subtitle = stringResource(R.string.companion_home_adb_desc),
            onDismiss = { close() },
            fillMaxSafeHeight = false,
            onClosedFocusRequester = onClosedFocusRequester,
            footerContent = companionHomeFooter,
            content = companionHomeBody,
        )
    }

    if (showAccessibilityDisclosure) {
        AccessibilityDisclosureDialog(
            onClosedFocusRequester = accessibilityChipRequester,
            onAccept = {
                showAccessibilityDisclosure = false
                onOpenAccessibilitySettings()
            },
            onDecline = {
                showAccessibilityDisclosure = false
                onAccessibilityDisclosureDeclined()
            },
        )
    }
}

@Composable
private fun CompanionDirectInstallProgressCard(
    state: CompanionInstallUiState,
) {
    val scheme = LocalPureGVisualScheme.current
    val shape = RoundedCornerShape(scheme.cardRadius)
    val accent = when (state.phase) {
        CompanionInstallPhase.ERROR -> scheme.error
        CompanionInstallPhase.INSTALLED, CompanionInstallPhase.READY_TO_INSTALL -> scheme.secondary
        else -> scheme.primary
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.cardSurface, shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = companionPhaseStatusText(state),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (state.phase == CompanionInstallPhase.ERROR) scheme.error else scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            state.releaseTag?.let { tag ->
                Text(
                    text = tag,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
        }

        if (state.phase == CompanionInstallPhase.CHECKING ||
            state.phase == CompanionInstallPhase.DOWNLOADING ||
            state.phase == CompanionInstallPhase.VERIFYING ||
            state.phase == CompanionInstallPhase.READY_TO_INSTALL ||
            state.phase == CompanionInstallPhase.WAITING_INSTALLER
        ) {
            val fraction = when (state.phase) {
                CompanionInstallPhase.CHECKING -> 0.12f
                CompanionInstallPhase.DOWNLOADING -> state.progress.coerceIn(0.05f, 1f)
                CompanionInstallPhase.VERIFYING,
                CompanionInstallPhase.READY_TO_INSTALL,
                CompanionInstallPhase.WAITING_INSTALLER,
                -> 1f
                else -> 0f
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(scheme.onSurface.copy(alpha = 0.14f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .fillMaxHeight()
                        .background(accent, RoundedCornerShape(999.dp)),
                )
            }
        }

        val metricsLine = when (state.phase) {
            CompanionInstallPhase.DOWNLOADING -> formatCompanionDownloadMetrics(state)
            CompanionInstallPhase.ERROR -> companionErrorDescription(state.error, state.errorDetail)
            CompanionInstallPhase.WAITING_INSTALLER ->
                stringResource(R.string.companion_install_waiting_installer)
            else -> null
        }
        if (!metricsLine.isNullOrBlank()) {
            Text(
                text = metricsLine,
                style = MaterialTheme.typography.bodySmall,
                color = if (state.phase == CompanionInstallPhase.ERROR) scheme.error else scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun companionPhaseStatusText(state: CompanionInstallUiState): String = when (state.phase) {
    CompanionInstallPhase.IDLE -> stringResource(R.string.companion_install_direct_btn)
    CompanionInstallPhase.CHECKING -> stringResource(R.string.companion_install_step_checking)
    CompanionInstallPhase.DOWNLOADING ->
        stringResource(R.string.companion_install_step_downloading, state.progressPercent)
    CompanionInstallPhase.VERIFYING -> stringResource(R.string.companion_install_step_verifying)
    CompanionInstallPhase.READY_TO_INSTALL -> stringResource(R.string.companion_install_step_ready)
    CompanionInstallPhase.WAITING_INSTALLER -> stringResource(R.string.companion_install_waiting_installer)
    CompanionInstallPhase.INSTALLED -> stringResource(R.string.companion_connected_title)
    CompanionInstallPhase.ERROR -> stringResource(R.string.companion_install_step_error)
}

@Composable
private fun companionErrorDescription(
    error: CompanionInstallError?,
    detail: String?,
): String {
    val base = when (error) {
        CompanionInstallError.SHA256_MISMATCH -> stringResource(R.string.companion_install_err_sha256)
        CompanionInstallError.INVALID_APK_PACKAGE -> stringResource(R.string.companion_install_err_package)
        CompanionInstallError.INVALID_APK_SIGNATURE -> stringResource(R.string.companion_install_err_signature)
        CompanionInstallError.INSTALL_PERMISSION_REQUIRED ->
            stringResource(R.string.companion_install_permission_needed)
        CompanionInstallError.NO_COMPATIBLE_ASSET -> stringResource(R.string.companion_install_err_no_asset)
        else -> stringResource(R.string.companion_install_err_network)
    }
    return if (!detail.isNullOrBlank() && error == CompanionInstallError.NETWORK_OR_IO) {
        "$base ($detail)"
    } else {
        base
    }
}

private fun formatCompanionDownloadMetrics(state: CompanionInstallUiState): String {
    val mbDown = state.downloadedBytes / (1024.0 * 1024.0)
    val mbPart = if (state.totalBytes > 0L) {
        val mbTotal = state.totalBytes / (1024.0 * 1024.0)
        String.format(Locale.US, "%.1f / %.1f MB", mbDown, mbTotal)
    } else {
        String.format(Locale.US, "%.1f MB", mbDown)
    }
    val speedPart = when {
        state.speedBytesPerSec >= 1024L * 1024L ->
            String.format(Locale.US, " · %.1f MB/s", state.speedBytesPerSec / (1024.0 * 1024.0))
        state.speedBytesPerSec >= 1024L ->
            String.format(Locale.US, " · %d KB/s", state.speedBytesPerSec / 1024L)
        else -> ""
    }
    return "${state.progressPercent}% · $mbPart$speedPart"
}

@Composable
private fun CompanionQrDialog(
    releasesUrl: String,
    onDismiss: () -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val closeFocusRequester = remember { FocusRequester() }
    var qrMatrix by remember(releasesUrl) { mutableStateOf<BitMatrix?>(null) }

    fun close() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }

    LaunchedEffect(releasesUrl) {
        qrMatrix = withContext(Dispatchers.Default) {
            runCatching {
                PureGQrWriter.encode(releasesUrl, sizePx = 180)
            }.getOrNull()
        }
        runCatching { closeFocusRequester.requestFocus() }
    }

    PureGTvDialog(onDismissRequest = { close() }) {
        PureGGlassDialogSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 540.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = stringResource(R.string.companion_show_qr_btn),
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.companion_show_qr_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
                val matrix = qrMatrix
                if (matrix != null) {
                    Box(
                        modifier = Modifier
                            .size(200.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White)
                            .padding(10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cols = matrix.width.coerceAtLeast(1)
                            val rows = matrix.height.coerceAtLeast(1)
                            val cellW = size.width / cols
                            val cellH = size.height / rows
                            for (y in 0 until rows) {
                                for (x in 0 until cols) {
                                    if (matrix.get(x, y)) {
                                        drawRect(
                                            color = Color.Black,
                                            topLeft = Offset(x * cellW, y * cellH),
                                            size = Size(cellW + 0.5f, cellH + 0.5f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Text(
                    text = releasesUrl,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
                PureGFilterChip(
                    label = stringResource(R.string.app_menu_close),
                    selected = true,
                    onClick = { close() },
                    modifier = Modifier.focusRequester(closeFocusRequester),
                )
            }
        }
    }
}
