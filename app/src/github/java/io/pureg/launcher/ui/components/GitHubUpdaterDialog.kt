package io.pureg.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.updater.ApkConfirmIntentBus
import io.pureg.launcher.feature.updater.GitHubReleaseInfo
import io.pureg.launcher.feature.updater.GitHubReleaseParser
import io.pureg.launcher.feature.updater.GitHubUpdaterController
import io.pureg.launcher.feature.updater.GitHubUpdaterUiState
import io.pureg.launcher.feature.updater.UpdatePhase
import io.pureg.launcher.feature.updater.UpdaterErrorKind
import io.pureg.launcher.feature.updater.UpdaterInlinePanePolicy
import io.pureg.launcher.feature.updater.UpdaterVersionSummaryPolicy
import io.pureg.launcher.ui.glass.PureGSideSheet
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.themes.glass.GlassOverlayCardShell
import io.pureg.launcher.ui.themes.glass.rememberGlassTvOsTokens
import io.pureg.launcher.ui.themes.nothing.DotIndicator
import io.pureg.launcher.ui.themes.nothing.NothingMonoLabel
import io.pureg.launcher.ui.themes.nothing.NothingOverlayActionButton
import io.pureg.launcher.ui.themes.nothing.NothingOverlayCardShell
import io.pureg.launcher.ui.themes.nothing.nothingChipShape
import io.pureg.launcher.ui.themes.nothing.nothingPanelShape
import io.pureg.launcher.ui.themes.nothing.rememberNothingDotTokens
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Painel lateral de atualização exclusivo do flavor `github`, adaptado aos 3 temas
 * (**PureG Material**, **PureG Glass** e **PureG Nothing** — modos **Dia** e **Noite**):
 * - Cabeçalho comparativo compacto `vAtual → vNova` com tamanho em MB, data e selo SHA-256;
 * - Indicador visual de 4 etapas (`Verificar → Transferir → Validar SHA-256 → Instalar`)
 *   com progresso integrado durante a transferência;
 * - Notas da release limpas (sem secção técnica de hashes nem Markdown cru) com scroll D-Pad
 *   e desvanecimento vertical suave;
 * - Rodapé numa única linha limpa (`Atualizar agora` + `Mais tarde`).
 */
@Composable
fun GitHubUpdaterDialog(
    controller: GitHubUpdaterController,
    onDismiss: () -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val state by controller.uiState.collectAsStateWithLifecycle()
    val pendingConfirmIntent by ApkConfirmIntentBus.pendingIntent.collectAsStateWithLifecycle()
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive

    val primaryActionFocusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()

    val releaseNoteEntries = remember(state.latestRelease?.notes) {
        GitHubReleaseParser.parseReadableReleaseNoteEntries(state.latestRelease?.notes.orEmpty())
    }

    val showCompactStatusCard = state.errorKind != null ||
        state.phase == UpdatePhase.ERROR ||
        state.phase == UpdatePhase.CHECKING ||
        state.phase == UpdatePhase.IDLE ||
        state.phase == UpdatePhase.VERIFYING_SHA256 ||
        state.phase == UpdatePhase.READY_TO_INSTALL ||
        state.phase == UpdatePhase.WAITING_INSTALLER ||
        (state.phase == UpdatePhase.UP_TO_DATE && state.latestRelease == null)

    val showPostUpdateCard = state.showPostUpdateConfirmation &&
        UpdaterVersionSummaryPolicy.isDistinctVersionTransition(
            fromVersion = state.lastUpdatedFromVersion,
            toVersion = state.lastUpdatedToVersion,
        )

    fun dismissOrMinimize() {
        val activeProgress = state.phase == UpdatePhase.DOWNLOADING ||
            state.phase == UpdatePhase.VERIFYING_SHA256 ||
            state.phase == UpdatePhase.CHECKING ||
            state.phase == UpdatePhase.WAITING_INSTALLER
        if (activeProgress) {
            controller.minimizeToBackground()
        }
        onDismiss()
        runCatching { onClosedFocusRequester?.requestFocus() }
    }

    LaunchedEffect(Unit) {
        controller.prepareForOpen(
            autoStartIfAvailable = true,
            launchIfReady = false,
        )
        withFrameNanos { }
        runCatching { primaryActionFocusRequester.requestFocus() }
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

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                controller.refreshCapabilities()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val updaterBody: @Composable ColumnScope.() -> Unit = {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalFadingEdges(
                    topHeight = if (listState.canScrollBackward) 14.dp else 0.dp,
                    bottomHeight = if (listState.canScrollForward) 18.dp else 0.dp,
                    enabled = !ultraLight,
                ),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (showPostUpdateCard) {
                item(key = "updater_post_update_confirmation") {
                    UpdaterPostUpdateConfirmationCard(
                        fromVersion = state.lastUpdatedFromVersion.orEmpty(),
                        toVersion = state.lastUpdatedToVersion.orEmpty(),
                        onAcknowledge = controller::acknowledgePostUpdateConfirmation,
                    )
                }
            }

            state.latestRelease?.let { release ->
                item(key = "updater_version_comparison") {
                    UpdaterVersionComparisonHeader(
                        currentVersion = state.currentVersionName,
                        release = release,
                        isUpToDate = state.phase == UpdatePhase.UP_TO_DATE,
                    )
                }
            }

            item(key = "updater_steps_pipeline") {
                UpdaterFourStepPipeline(
                    state = state,
                    ultraLight = ultraLight,
                )
            }

            if (showCompactStatusCard) {
                item(key = "updater_status_card") {
                    UpdaterStatusCard(state = state)
                }
            }

            if (state.phase == UpdatePhase.READY_TO_INSTALL || state.phase == UpdatePhase.WAITING_INSTALLER) {
                item(key = "updater_restart_notice") {
                    UpdaterRestartNoticeCard(isWaitingInstaller = state.phase == UpdatePhase.WAITING_INSTALLER)
                }
            }

            if (!state.canRequestPackageInstalls) {
                item(key = "updater_install_permission") {
                    UpdaterInstallPermissionCard(
                        ultraLight = ultraLight,
                        onClick = controller::openUnknownSourcesPermission,
                    )
                }
            }

            if (releaseNoteEntries.isNotEmpty()) {
                item(key = "updater_release_notes") {
                    UpdaterReleaseNotesCard(
                        entries = releaseNoteEntries,
                        ultraLight = ultraLight,
                    )
                }
            }
        }
    }

    val updaterFooter: @Composable ColumnScope.() -> Unit = {
        UpdaterActionFooter(
            state = state,
            ultraLight = ultraLight,
            primaryFocusRequester = primaryActionFocusRequester,
            onPrimaryAction = {
                when (state.phase) {
                    UpdatePhase.UPDATE_AVAILABLE -> controller.downloadAndInstall()
                    UpdatePhase.READY_TO_INSTALL,
                    UpdatePhase.WAITING_INSTALLER,
                    -> controller.installDownloadedApk()
                    UpdatePhase.CHECKING,
                    UpdatePhase.DOWNLOADING,
                    UpdatePhase.VERIFYING_SHA256,
                    -> dismissOrMinimize()
                    UpdatePhase.ERROR -> {
                        if (state.latestRelease?.isNewerThanCurrent == true && state.downloadedApkPath != null) {
                            controller.installDownloadedApk()
                        } else if (state.latestRelease?.isNewerThanCurrent == true &&
                            state.errorKind == UpdaterErrorKind.SHA256_MISMATCH
                        ) {
                            controller.downloadAndInstall()
                        } else {
                            controller.checkForUpdates()
                        }
                    }
                    UpdatePhase.IDLE,
                    UpdatePhase.UP_TO_DATE,
                    -> controller.checkForUpdates()
                }
            },
            onSecondaryAction = {
                when (state.phase) {
                    UpdatePhase.DOWNLOADING,
                    UpdatePhase.VERIFYING_SHA256,
                    -> controller.cancelDownload()
                    UpdatePhase.WAITING_INSTALLER -> controller.cancelWaitingInstaller()
                    UpdatePhase.READY_TO_INSTALL -> dismissOrMinimize()
                    else -> dismissOrMinimize()
                }
            },
        )
    }

    val titleText = stringResource(R.string.updater_dialog_title)
    val activeTargetVersion = state.targetVersionName?.takeIf {
        it.isNotBlank() && state.phase != UpdatePhase.UP_TO_DATE && state.phase != UpdatePhase.IDLE
    }
    val subtitleText = if (activeTargetVersion != null) {
        stringResource(R.string.updater_updating_to_version, formatVersionTag(activeTargetVersion))
    } else {
        stringResource(R.string.updater_current_version_format, state.currentVersionName)
    }

    when {
        scheme.profile.isNothing -> {
            NothingOverlayCardShell(
                title = titleText,
                subtitle = subtitleText,
                onDismiss = { dismissOrMinimize() },
                fillMaxSafeHeight = true,
                onClosedFocusRequester = onClosedFocusRequester,
                footerContent = updaterFooter,
            ) {
                updaterBody()
            }
        }
        scheme.profile.isGlass -> {
            GlassOverlayCardShell(
                title = titleText,
                subtitle = subtitleText,
                onDismiss = { dismissOrMinimize() },
                panelWidth = 480.dp,
                fillMaxSafeHeight = true,
                onClosedFocusRequester = onClosedFocusRequester,
                footerContent = updaterFooter,
            ) {
                updaterBody()
            }
        }
        else -> {
            PureGSideSheet(
                title = titleText,
                subtitle = subtitleText,
                onDismiss = { dismissOrMinimize() },
                width = 480.dp,
                fillMaxSafeHeight = true,
                onClosedFocusRequester = onClosedFocusRequester,
                footerContent = updaterFooter,
            ) {
                updaterBody()
            }
        }
    }
}

/**
 * Painel de atualização GitHub 100% inline dentro do painel direito das Definições:
 * todo o pipeline (`Verificar → Transferir com LinearProgressIndicator, %, MB e velocidade →
 * Validar SHA-256 → Instalar`) decorre dentro do próprio menu sem pop-ups intermédios nem
 * fecho involuntário, com botão Cancelar (limpando `.part`) e retorno determinístico ao cartão
 * `Atualizações (GitHub)` no `BACK`.
 */
@Composable
fun GitHubUpdaterInlinePane(
    controller: GitHubUpdaterController,
    activeCategoryRequester: FocusRequester,
    firstItemFocusRequester: FocusRequester,
    onFirstItemPlaced: () -> Unit,
    onClose: () -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val layoutDirection = LocalLayoutDirection.current
    val state by controller.uiState.collectAsStateWithLifecycle()
    val pendingConfirmIntent by ApkConfirmIntentBus.pendingIntent.collectAsStateWithLifecycle()
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive

    val primaryActionFocusRequester = remember { FocusRequester() }
    val secondaryActionFocusRequester = remember { FocusRequester() }
    val openedAtUptimeMs = remember { android.os.SystemClock.uptimeMillis() }
    var paneHasFocus by remember { mutableStateOf(false) }

    val releaseNoteEntries = remember(state.latestRelease?.notes) {
        GitHubReleaseParser.parseReadableReleaseNoteEntries(state.latestRelease?.notes.orEmpty())
    }

    val showCompactStatusCard = state.errorKind != null ||
        state.phase == UpdatePhase.ERROR ||
        state.phase == UpdatePhase.CHECKING ||
        state.phase == UpdatePhase.IDLE ||
        state.phase == UpdatePhase.VERIFYING_SHA256 ||
        state.phase == UpdatePhase.READY_TO_INSTALL ||
        state.phase == UpdatePhase.WAITING_INSTALLER ||
        (state.phase == UpdatePhase.UP_TO_DATE && state.latestRelease == null)

    val showPostUpdateCard = state.showPostUpdateConfirmation &&
        UpdaterVersionSummaryPolicy.isDistinctVersionTransition(
            fromVersion = state.lastUpdatedFromVersion,
            toVersion = state.lastUpdatedToVersion,
        )

    var consumedBackDown by remember { mutableStateOf(false) }

    fun closeInlinePane() {
        val activeProgress = state.phase == UpdatePhase.DOWNLOADING ||
            state.phase == UpdatePhase.VERIFYING_SHA256 ||
            state.phase == UpdatePhase.CHECKING ||
            state.phase == UpdatePhase.WAITING_INSTALLER
        if (activeProgress) {
            controller.minimizeToBackground()
        }
        onClose()
    }

    BackHandler {
        closeInlinePane()
    }

    LaunchedEffect(Unit) {
        controller.prepareForOpen(
            autoStartIfAvailable = false,
            launchIfReady = false,
        )
        var focusedPrimary = false
        repeat(3) {
            withFrameNanos { }
            if (!focusedPrimary) {
                focusedPrimary = runCatching { primaryActionFocusRequester.requestFocus() }.isSuccess
                if (!focusedPrimary) {
                    kotlinx.coroutines.delay(40L)
                }
            }
        }
        if (!focusedPrimary) {
            runCatching { firstItemFocusRequester.requestFocus() }
        }
    }

    // Se uma transição de estado recriar/remover o botão focado, devolve o foco ao subpainel
    // (evita que o foco caia na barra lateral e o autoSelectOnFocus feche Atualizações).
    LaunchedEffect(state.phase) {
        if (paneHasFocus) return@LaunchedEffect
        withFrameNanos { }
        val focusedPrimary = runCatching { primaryActionFocusRequester.requestFocus() }.isSuccess
        if (!focusedPrimary) {
            runCatching { firstItemFocusRequester.requestFocus() }
        }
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

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                controller.refreshCapabilities()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .focusGroup()
            .onFocusChanged { paneHasFocus = it.hasFocus }
            .onPreviewKeyEvent { keyEvent ->
                val isBackKey = keyEvent.key == Key.Back || keyEvent.key == Key.Escape ||
                    keyEvent.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_BACK
                if (!isBackKey) return@onPreviewKeyEvent false
                when (keyEvent.type) {
                    KeyEventType.KeyDown -> {
                        if (keyEvent.nativeKeyEvent.repeatCount == 0 &&
                            !UpdaterInlinePanePolicy.shouldIgnoreImmediateBackChipDismiss(
                                elapsedSinceOpenMs = android.os.SystemClock.uptimeMillis() - openedAtUptimeMs,
                            )
                        ) {
                            consumedBackDown = true
                            closeInlinePane()
                        }
                        true
                    }
                    KeyEventType.KeyUp -> {
                        val wasConsumed = consumedBackDown
                        consumedBackDown = false
                        wasConsumed
                    }
                    else -> false
                }
            },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            PureGFilterChip(
                label = "← ${stringResource(R.string.settings_nav_advanced_about)}",
                selected = false,
                onClick = {
                    if (!UpdaterInlinePanePolicy.shouldIgnoreImmediateBackChipDismiss(
                            elapsedSinceOpenMs = android.os.SystemClock.uptimeMillis() - openedAtUptimeMs,
                        )
                    ) {
                        closeInlinePane()
                    }
                },
                modifier = Modifier
                    .focusRequester(firstItemFocusRequester)
                    .onGloballyPositioned { coords ->
                        if (coords.isAttached) onFirstItemPlaced()
                    }
                    .focusProperties {
                        up = FocusRequester.Cancel
                        left = FocusRequester.Cancel
                        right = FocusRequester.Cancel
                        applyHorizontalFocus(
                            layoutDirection = layoutDirection,
                            start = FocusRequester.Cancel,
                            end = FocusRequester.Cancel,
                        )
                    },
            )
            Text(
                text = stringResource(R.string.updater_current_version_format, state.currentVersionName),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = scheme.labelFont,
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (showPostUpdateCard) {
            UpdaterPostUpdateConfirmationCard(
                fromVersion = state.lastUpdatedFromVersion.orEmpty(),
                toVersion = state.lastUpdatedToVersion.orEmpty(),
                onAcknowledge = controller::acknowledgePostUpdateConfirmation,
            )
        }

        state.latestRelease?.let { release ->
            UpdaterVersionComparisonHeader(
                currentVersion = state.currentVersionName,
                release = release,
                isUpToDate = state.phase == UpdatePhase.UP_TO_DATE,
            )
        }

        UpdaterFourStepPipeline(
            state = state,
            ultraLight = ultraLight,
        )

        if (showCompactStatusCard) {
            UpdaterStatusCard(state = state)
        }

        if (state.phase == UpdatePhase.READY_TO_INSTALL || state.phase == UpdatePhase.WAITING_INSTALLER) {
            UpdaterRestartNoticeCard(isWaitingInstaller = state.phase == UpdatePhase.WAITING_INSTALLER)
        }

        if (!state.canRequestPackageInstalls) {
            UpdaterInstallPermissionCard(
                ultraLight = ultraLight,
                onClick = controller::openUnknownSourcesPermission,
            )
        }

        UpdaterInlineActionBar(
            state = state,
            ultraLight = ultraLight,
            primaryFocusRequester = primaryActionFocusRequester,
            secondaryFocusRequester = secondaryActionFocusRequester,
            hasItemsBelow = releaseNoteEntries.isNotEmpty(),
            onPrimaryAction = {
                when (state.phase) {
                    UpdatePhase.UPDATE_AVAILABLE -> controller.downloadAndInstall()
                    UpdatePhase.READY_TO_INSTALL,
                    UpdatePhase.WAITING_INSTALLER,
                    -> controller.installDownloadedApk()
                    UpdatePhase.DOWNLOADING,
                    UpdatePhase.VERIFYING_SHA256,
                    -> controller.cancelDownload()
                    UpdatePhase.CHECKING -> Unit
                    UpdatePhase.ERROR -> {
                        if (state.latestRelease?.isNewerThanCurrent == true && state.downloadedApkPath != null) {
                            controller.installDownloadedApk()
                        } else if (state.latestRelease?.isNewerThanCurrent == true &&
                            state.errorKind == UpdaterErrorKind.SHA256_MISMATCH
                        ) {
                            controller.downloadAndInstall()
                        } else {
                            controller.checkForUpdates()
                        }
                    }
                    UpdatePhase.IDLE,
                    UpdatePhase.UP_TO_DATE,
                    -> controller.checkForUpdates()
                }
            },
            onSecondaryAction = {
                when (state.phase) {
                    UpdatePhase.WAITING_INSTALLER -> controller.cancelWaitingInstaller()
                    else -> closeInlinePane()
                }
            },
        )

        if (releaseNoteEntries.isNotEmpty()) {
            UpdaterReleaseNotesCard(
                entries = releaseNoteEntries,
                ultraLight = ultraLight,
                inlineExpand = true,
            )
        }
    }
}

@Composable
private fun UpdaterInlineActionBar(
    state: GitHubUpdaterUiState,
    ultraLight: Boolean,
    primaryFocusRequester: FocusRequester,
    secondaryFocusRequester: FocusRequester,
    hasItemsBelow: Boolean,
    onPrimaryAction: () -> Unit,
    onSecondaryAction: () -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val layoutDirection = LocalLayoutDirection.current
    val isNothing = scheme.profile.isNothing

    val isDownloadingOrVerifying = state.phase == UpdatePhase.DOWNLOADING ||
        state.phase == UpdatePhase.VERIFYING_SHA256

    val primaryLabel = when (state.phase) {
        UpdatePhase.UPDATE_AVAILABLE -> stringResource(R.string.updater_action_update_now)
        UpdatePhase.READY_TO_INSTALL -> stringResource(R.string.updater_install_ready_button)
        UpdatePhase.WAITING_INSTALLER -> stringResource(R.string.updater_action_reopen_installer)
        UpdatePhase.DOWNLOADING,
        UpdatePhase.VERIFYING_SHA256,
        -> stringResource(android.R.string.cancel)
        UpdatePhase.CHECKING -> stringResource(R.string.updater_status_checking)
        UpdatePhase.ERROR -> stringResource(R.string.updater_action_retry)
        UpdatePhase.IDLE, UpdatePhase.UP_TO_DATE -> stringResource(R.string.updater_check_button)
    }

    val secondaryLabel = when (state.phase) {
        UpdatePhase.DOWNLOADING,
        UpdatePhase.VERIFYING_SHA256,
        -> stringResource(R.string.updater_action_background)
        UpdatePhase.WAITING_INSTALLER -> stringResource(R.string.updater_action_cancel_back)
        else -> stringResource(R.string.app_menu_close)
    }

    val primaryModifier = Modifier
        .focusRequester(primaryFocusRequester)
        .focusProperties {
            if (layoutDirection != androidx.compose.ui.unit.LayoutDirection.Rtl) {
                left = FocusRequester.Cancel
            } else {
                right = FocusRequester.Cancel
            }
            applyHorizontalFocus(
                layoutDirection = layoutDirection,
                start = FocusRequester.Cancel,
                end = secondaryFocusRequester,
            )
            if (!hasItemsBelow) {
                down = FocusRequester.Cancel
            }
        }
    val secondaryModifier = Modifier
        .focusRequester(secondaryFocusRequester)
        .focusProperties {
            applyHorizontalFocus(
                layoutDirection = layoutDirection,
                start = primaryFocusRequester,
                end = FocusRequester.Cancel,
            )
            if (!hasItemsBelow) {
                down = FocusRequester.Cancel
            }
        }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isNothing) {
            NothingOverlayActionButton(
                label = primaryLabel,
                primary = !isDownloadingOrVerifying,
                onClick = onPrimaryAction,
                modifier = primaryModifier,
            )
            NothingOverlayActionButton(
                label = secondaryLabel,
                primary = false,
                onClick = onSecondaryAction,
                modifier = secondaryModifier,
            )
        } else {
            UpdaterPrimaryButton(
                label = primaryLabel,
                showIcon = !isDownloadingOrVerifying && state.phase != UpdatePhase.CHECKING,
                ultraLight = ultraLight,
                onClick = onPrimaryAction,
                modifier = primaryModifier,
            )
            PureGFilterChip(
                label = secondaryLabel,
                selected = false,
                onClick = onSecondaryAction,
                modifier = secondaryModifier,
            )
        }
    }
}

@Composable
private fun UpdaterVersionComparisonHeader(
    currentVersion: String,
    release: GitHubReleaseInfo,
    isUpToDate: Boolean,
) {
    val scheme = LocalPureGVisualScheme.current
    val isNothing = scheme.profile.isNothing
    val isGlass = scheme.profile.isGlass
    val glassTokens = rememberGlassTvOsTokens()
    val nothingTokens = rememberNothingDotTokens()

    val currentFormatted = formatVersionTag(currentVersion)
    val targetFormatted = formatVersionTag(release.tagName)
    val sizeLabel = formatApkSizeMb(release.apkAsset.sizeBytes)
    val dateLabel = formatReleaseDate(release.publishedAt)
    val hasShaProtection = !release.apkAsset.expectedSha256.isNullOrBlank() ||
        !release.apkAsset.checksumUrl.isNullOrBlank()

    val containerShape = if (isNothing) nothingPanelShape(scheme) else RoundedCornerShape(scheme.cardRadius)
    val pillShape = if (isNothing) nothingChipShape(scheme) else RoundedCornerShape(scheme.chipRadius)
    val cardBg = when {
        isGlass -> if (scheme.isDay) scheme.itemNormalBg else glassTokens.cardRest
        isNothing -> scheme.surfaceContainer
        else -> scheme.surfaceContainerHigh
    }
    val cardBorder = when {
        isGlass -> glassTokens.border
        isNothing -> scheme.sheetBorder
        else -> scheme.outlineVariant.copy(alpha = 0.45f)
    }

    val versionLabel = if (release.isNewerThanCurrent) {
        "$currentFormatted → $targetFormatted"
    } else {
        targetFormatted.ifBlank { currentFormatted }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(containerShape)
            .background(cardBg, containerShape)
            .border(BorderStroke(1.dp, cardBorder), containerShape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .clip(pillShape)
                    .background(
                        if (release.isNewerThanCurrent) {
                            if (isNothing) scheme.surfaceContainerHigh else scheme.primaryContainer
                        } else {
                            scheme.surfaceContainerLow
                        },
                        pillShape,
                    )
                    .then(
                        if (isNothing && release.isNewerThanCurrent) {
                            Modifier.border(1.dp, nothingTokens.focusDot, pillShape)
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (isNothing && release.isNewerThanCurrent) {
                    DotIndicator(color = nothingTokens.focusDot, sizeDp = 6.dp)
                }
                Text(
                    text = versionLabel,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = if (isNothing) scheme.labelFont else scheme.headlineFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        fontFeatureSettings = "tnum",
                        letterSpacing = if (isNothing) 0.5.sp else 0.sp,
                    ),
                    color = if (release.isNewerThanCurrent && !isNothing) {
                        scheme.onPrimaryContainer
                    } else {
                        scheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (hasShaProtection) {
                Row(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(scheme.successContainer, pillShape)
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = scheme.onSuccessContainer,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = if (isNothing) {
                            stringResource(R.string.updater_sha256_verified_badge).uppercase()
                        } else {
                            stringResource(R.string.updater_sha256_verified_badge)
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = scheme.labelFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                        ),
                        color = scheme.onSuccessContainer,
                        maxLines = 1,
                    )
                }
            }
        }

        val metadataParts = buildList {
            if (isUpToDate && !release.isNewerThanCurrent) {
                add(stringResource(R.string.updater_status_up_to_date, targetFormatted.ifBlank { currentFormatted }))
            }
            if (sizeLabel.isNotBlank()) add(sizeLabel)
            if (dateLabel.isNotBlank()) add(dateLabel)
        }
        if (metadataParts.isNotEmpty()) {
            Text(
                text = metadataParts.joinToString(" · "),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = scheme.labelFont,
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = if (isGlass) glassTokens.textMuted else scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun UpdaterFourStepPipeline(
    state: GitHubUpdaterUiState,
    ultraLight: Boolean,
) {
    val scheme = LocalPureGVisualScheme.current
    val isNothing = scheme.profile.isNothing
    val isGlass = scheme.profile.isGlass
    val glassTokens = rememberGlassTvOsTokens()
    val nothingTokens = rememberNothingDotTokens()

    val activeStepIndex = when (state.phase) {
        UpdatePhase.IDLE -> -1
        UpdatePhase.CHECKING -> 0
        UpdatePhase.UP_TO_DATE, UpdatePhase.UPDATE_AVAILABLE -> 1
        UpdatePhase.DOWNLOADING -> 1
        UpdatePhase.VERIFYING_SHA256 -> 2
        UpdatePhase.READY_TO_INSTALL, UpdatePhase.WAITING_INSTALLER -> 3
        UpdatePhase.ERROR -> when (state.errorKind) {
            UpdaterErrorKind.SHA256_MISMATCH, UpdaterErrorKind.SHA256_MISSING -> 2
            UpdaterErrorKind.INSTALLER_ERROR,
            UpdaterErrorKind.UNKNOWN_SOURCES_SETTINGS_UNAVAILABLE,
            UpdaterErrorKind.VERSION_NOT_NEWER,
            -> 3
            else -> if (state.latestRelease != null) 1 else 0
        }
    }
    val completedUpTo = when (state.phase) {
        UpdatePhase.UP_TO_DATE -> 3
        UpdatePhase.UPDATE_AVAILABLE -> 0
        UpdatePhase.DOWNLOADING -> 0
        UpdatePhase.VERIFYING_SHA256 -> 1
        UpdatePhase.READY_TO_INSTALL, UpdatePhase.WAITING_INSTALLER -> 2
        else -> -1
    }
    val hasError = state.phase == UpdatePhase.ERROR

    val stepLabels = listOf(
        stringResource(R.string.updater_step_check),
        stringResource(R.string.updater_step_download),
        stringResource(R.string.updater_step_verify),
        stringResource(R.string.updater_step_install),
    )

    val containerShape = if (isNothing) nothingPanelShape(scheme) else RoundedCornerShape(scheme.cardRadius)
    val cardBg = when {
        isGlass -> if (scheme.isDay) scheme.itemNormalBg else glassTokens.cardRest
        isNothing -> scheme.surfaceContainer
        else -> scheme.surfaceContainerLow
    }
    val cardBorder = when {
        isGlass -> glassTokens.border
        isNothing -> scheme.sheetBorder
        else -> scheme.outlineVariant.copy(alpha = 0.4f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(containerShape)
            .background(cardBg, containerShape)
            .border(BorderStroke(1.dp, cardBorder), containerShape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            stepLabels.forEachIndexed { index, label ->
                val isDone = !hasError && index <= completedUpTo
                val isCurrent = index == activeStepIndex && !isDone
                val isFailed = hasError && index == activeStepIndex

                val dotBg = when {
                    isFailed -> scheme.error
                    isDone -> scheme.success
                    isCurrent -> if (isNothing) nothingTokens.focusDot else scheme.primary
                    else -> scheme.surfaceContainerHighest
                }
                val dotFg = when {
                    isFailed -> scheme.onError
                    isDone -> scheme.onSuccess
                    isCurrent -> scheme.onPrimary
                    else -> scheme.onSurfaceVariant
                }
                val labelColor = when {
                    isFailed -> scheme.error
                    isCurrent || isDone -> scheme.onSurface
                    else -> if (isGlass) glassTokens.textMuted else scheme.onSurfaceVariant
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(dotBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isDone) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = dotFg,
                                modifier = Modifier.size(12.dp),
                            )
                        } else if (isFailed) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = dotFg,
                                modifier = Modifier.size(12.dp),
                            )
                        } else {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = scheme.labelFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = dotFg,
                            )
                        }
                    }
                    Text(
                        text = if (isNothing) label.uppercase() else label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = if (isNothing) scheme.labelFont else scheme.bodyFont,
                            fontWeight = if (isCurrent || isDone || isFailed) FontWeight.SemiBold else FontWeight.Normal,
                            fontSize = 11.sp,
                        ),
                        color = labelColor,
                        maxLines = 2,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        val accentColor = if (isNothing) nothingTokens.focusDot else scheme.primary
        when (state.phase) {
            UpdatePhase.DOWNLOADING -> {
                val totalBytes = state.totalBytes.takeIf { it > 0L }
                    ?: (state.latestRelease?.apkAsset?.sizeBytes ?: 0L)
                val pct = state.downloadProgressPercent.coerceIn(0, 100)
                val downloadedBytes = state.downloadedBytes.takeIf { it > 0L }
                    ?: if (totalBytes > 0L) (totalBytes * pct) / 100L else 0L
                val speedLabel = formatDownloadSpeed(state.downloadSpeedBytesPerSec)
                val metricsParts = buildList {
                    if (totalBytes > 0L) {
                        add("${formatApkSizeMb(downloadedBytes)} / ${formatApkSizeMb(totalBytes)}")
                    } else if (downloadedBytes > 0L) {
                        add(formatApkSizeMb(downloadedBytes))
                    }
                    if (speedLabel.isNotBlank()) add(speedLabel)
                    add("$pct%")
                }
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (isNothing) {
                                stringResource(R.string.updater_step_download).uppercase()
                            } else {
                                stringResource(R.string.updater_status_downloading, pct)
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = scheme.labelFont,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = metricsParts.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = scheme.labelFont,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = accentColor,
                            maxLines = 1,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (pct / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (ultraLight) 4.dp else 6.dp),
                        color = accentColor,
                        trackColor = scheme.surfaceContainerHighest,
                    )
                }
            }

            UpdatePhase.CHECKING, UpdatePhase.VERIFYING_SHA256 -> {
                IndeterminateLinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (ultraLight) 4.dp else 6.dp),
                    color = accentColor,
                    trackColor = scheme.surfaceContainerHighest,
                    ultraLight = ultraLight,
                )
            }

            else -> Unit
        }
    }
}

@Composable
private fun UpdaterStatusCard(state: GitHubUpdaterUiState) {
    val scheme = LocalPureGVisualScheme.current
    val errorText = when (state.errorKind) {
        UpdaterErrorKind.MISSING_TOKEN_OR_UNAUTHORIZED -> stringResource(R.string.updater_error_auth)
        UpdaterErrorKind.RATE_LIMITED -> stringResource(R.string.updater_error_rate_limit)
        UpdaterErrorKind.NO_COMPATIBLE_ASSET -> stringResource(R.string.updater_error_no_asset)
        UpdaterErrorKind.SHA256_MISMATCH -> stringResource(R.string.updater_error_sha256)
        UpdaterErrorKind.SHA256_MISSING -> stringResource(R.string.updater_error_sha256_missing)
        UpdaterErrorKind.VERSION_NOT_NEWER -> stringResource(R.string.updater_error_version_not_newer)
        UpdaterErrorKind.NETWORK_OR_IO -> stringResource(R.string.updater_error_network)
        UpdaterErrorKind.INSTALLER_ERROR -> stringResource(R.string.updater_error_installer)
        UpdaterErrorKind.UNKNOWN_SOURCES_SETTINGS_UNAVAILABLE ->
            stringResource(R.string.updater_error_unknown_sources)
        null -> null
    }

    val statusText = when {
        errorText != null -> errorText
        state.phase == UpdatePhase.CHECKING -> stringResource(R.string.updater_status_checking)
        state.phase == UpdatePhase.VERIFYING_SHA256 -> stringResource(R.string.updater_status_verifying_sha256)
        state.phase == UpdatePhase.WAITING_INSTALLER -> stringResource(R.string.updater_status_waiting_installer)
        state.phase == UpdatePhase.UP_TO_DATE -> stringResource(
            R.string.updater_status_up_to_date,
            state.latestRelease?.tagName ?: state.currentVersionName,
        )
        state.phase == UpdatePhase.READY_TO_INSTALL -> stringResource(
            R.string.updater_status_ready_install,
            state.latestRelease?.apkAsset?.name.orEmpty(),
        )
        else -> stringResource(R.string.updater_status_idle)
    }

    val accent = when {
        errorText != null -> scheme.error
        state.phase == UpdatePhase.READY_TO_INSTALL ||
            state.phase == UpdatePhase.UP_TO_DATE -> scheme.success
        else -> scheme.primary
    }

    val detail = if (errorText != null && !state.errorDetail.isNullOrBlank()) {
        stringResource(R.string.updater_error_detail_format, state.errorDetail.orEmpty())
    } else {
        ""
    }

    PureGSectionCard(
        title = statusText,
        description = detail,
        iconRes = R.drawable.ic_refresh,
        accentColor = accent,
        descriptionMaxLines = 3,
    )
}

@Composable
private fun UpdaterInstallPermissionCard(
    ultraLight: Boolean,
    onClick: () -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val isNothing = scheme.profile.isNothing
    val isGlass = scheme.profile.isGlass
    val glassTokens = rememberGlassTvOsTokens()
    var isFocused by remember { mutableStateOf(false) }

    val cardShape = if (isNothing) nothingPanelShape(scheme) else RoundedCornerShape(scheme.cardRadius)
    val pillShape = if (isNothing) nothingChipShape(scheme) else RoundedCornerShape(scheme.chipRadius)
    val containerColor = when {
        isGlass -> if (scheme.isDay) scheme.itemNormalBg else glassTokens.cardRest
        isNothing -> scheme.surfaceContainer
        else -> scheme.surfaceContainerHigh
    }
    val restingBorder = when {
        isGlass -> glassTokens.border
        isNothing -> scheme.sheetBorder
        else -> scheme.outlineVariant.copy(alpha = 0.45f)
    }
    val titleColor = if (isFocused) scheme.itemFocusedText else if (isGlass) glassTokens.text else scheme.onSurface
    val bodyColor = if (isFocused) scheme.focusSubtext else if (isGlass) glassTokens.textMuted else scheme.onSurfaceVariant

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .focusProperties {
                left = FocusRequester.Cancel
                right = FocusRequester.Cancel
            }
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = containerColor,
            contentColor = if (isGlass) glassTokens.text else scheme.onSurface,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, restingBorder), shape = cardShape),
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = cardShape),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else scheme.focusScaleLine,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(if (isNothing) nothingChipShape(scheme) else RoundedCornerShape(10.dp))
                        .background(
                            color = if (isFocused) {
                                scheme.itemFocusedText.copy(alpha = 0.16f)
                            } else if (isNothing) {
                                scheme.surfaceContainerHigh
                            } else {
                                scheme.tertiary.copy(alpha = 0.16f)
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_shield_clean),
                        contentDescription = null,
                        tint = if (isFocused) {
                            scheme.itemFocusedText
                        } else if (isNothing) {
                            scheme.onSurface
                        } else {
                            scheme.tertiary
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.updater_permission_needed_title),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = if (isNothing) scheme.displayFont else scheme.headlineFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                        ),
                        color = titleColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.updater_permission_needed_desc),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = scheme.bodyFont,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        ),
                        color = bodyColor,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Box(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(
                            color = if (isFocused) {
                                scheme.itemFocusedText.copy(alpha = 0.16f)
                            } else {
                                scheme.surfaceContainerHighest
                            },
                            shape = pillShape,
                        )
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = if (isNothing) {
                            stringResource(R.string.updater_permission_open_settings).uppercase()
                        } else {
                            stringResource(R.string.updater_permission_open_settings)
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = scheme.labelFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                        ),
                        color = if (isFocused) {
                            scheme.itemFocusedText
                        } else if (isNothing) {
                            scheme.onSurface
                        } else {
                            scheme.primary
                        },
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun UpdaterPostUpdateConfirmationCard(
    fromVersion: String,
    toVersion: String,
    onAcknowledge: () -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val isNothing = scheme.profile.isNothing
    val shape = if (isNothing) nothingPanelShape(scheme) else RoundedCornerShape(scheme.cardRadius)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.successContainer, shape)
            .border(1.dp, scheme.success.copy(alpha = 0.55f), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = scheme.onSuccessContainer,
            modifier = Modifier.size(18.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(R.string.updater_post_update_confirmed, fromVersion, toVersion),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = scheme.bodyFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                ),
                color = scheme.onSuccessContainer,
            )
            Text(
                text = stringResource(R.string.updater_post_update_confirmed_desc),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = scheme.bodyFont,
                    fontSize = 11.sp,
                ),
                color = scheme.onSuccessContainer.copy(alpha = 0.85f),
            )
        }
        PureGFilterChip(
            label = stringResource(R.string.app_menu_close),
            selected = false,
            onClick = onAcknowledge,
            modifier = Modifier.focusProperties {
                left = FocusRequester.Cancel
                right = FocusRequester.Cancel
            },
        )
    }
}

@Composable
private fun UpdaterRestartNoticeCard(
    isWaitingInstaller: Boolean = false,
) {
    val scheme = LocalPureGVisualScheme.current
    val isNothing = scheme.profile.isNothing
    val shape = if (isNothing) nothingPanelShape(scheme) else RoundedCornerShape(scheme.cardRadius)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.warningContainer, shape)
            .border(1.dp, scheme.warning.copy(alpha = 0.5f), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = scheme.warning,
            modifier = Modifier.size(18.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(
                    if (isWaitingInstaller) {
                        R.string.updater_status_waiting_installer
                    } else {
                        R.string.updater_restart_notice
                    },
                ),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = scheme.bodyFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                ),
                color = scheme.onSurface,
            )
            Text(
                text = stringResource(R.string.updater_android_confirm_notice),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = scheme.bodyFont,
                    fontSize = 11.sp,
                ),
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LinearProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color,
    trackColor: Color,
) {
    val clamped = progress().coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(trackColor),
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = clamped)
                    .fillMaxHeight()
                    .background(color = color, shape = RoundedCornerShape(999.dp)),
            )
        }
    }
}

@Composable
private fun IndeterminateLinearProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color,
    trackColor: Color,
    ultraLight: Boolean,
) {
    if (ultraLight) {
        LinearProgressIndicator(
            progress = { 1f },
            modifier = modifier,
            color = color.copy(alpha = 0.65f),
            trackColor = trackColor,
        )
        return
    }
    val transition = rememberInfiniteTransition(label = "updater_indeterminate")
    val fraction by transition.animateFloat(
        initialValue = 0.2f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "updater_indeterminate_bar",
    )
    LinearProgressIndicator(
        progress = { fraction },
        modifier = modifier,
        color = color,
        trackColor = trackColor,
    )
}

@Composable
private fun UpdaterReleaseNotesCard(
    entries: List<GitHubReleaseParser.ReleaseNoteEntry>,
    ultraLight: Boolean,
    inlineExpand: Boolean = false,
) {
    val scheme = LocalPureGVisualScheme.current
    val isNothing = scheme.profile.isNothing
    val isGlass = scheme.profile.isGlass
    val glassTokens = rememberGlassTvOsTokens()
    val nothingTokens = rememberNothingDotTokens()
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val scrollStepPx = with(LocalDensity.current) { 72.dp.roundToPx() }
    var isFocused by remember { mutableStateOf(false) }

    val shape = if (isNothing) nothingPanelShape(scheme) else RoundedCornerShape(scheme.cardRadius)
    val cardBg = when {
        isGlass -> if (scheme.isDay) scheme.itemNormalBg else glassTokens.cardRest
        isNothing -> scheme.surfaceContainer
        else -> scheme.surfaceContainerHigh
    }
    val borderColor = when {
        isFocused -> scheme.itemFocusedBorder
        isGlass -> glassTokens.border
        isNothing -> scheme.sheetBorder
        else -> scheme.outlineVariant.copy(alpha = 0.45f)
    }
    val borderWidth = if (isFocused) scheme.focusBorderWidth else 1.dp
    val titleColor = if (isGlass) glassTokens.textMuted else scheme.onSurfaceVariant
    val bodyColor = if (isGlass) glassTokens.text else scheme.onSurface
    val mutedBodyColor = if (isGlass) glassTokens.textMuted else scheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cardBg, shape)
            .border(BorderStroke(borderWidth, borderColor), shape)
            .onFocusChanged { isFocused = it.isFocused }
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown || scrollState.maxValue <= 0) {
                    return@onPreviewKeyEvent false
                }
                when (keyEvent.key) {
                    Key.DirectionDown -> {
                        if (scrollState.value < scrollState.maxValue) {
                            scope.launch {
                                val next = (scrollState.value + scrollStepPx).coerceAtMost(scrollState.maxValue)
                                if (ultraLight) scrollState.scrollTo(next) else scrollState.animateScrollTo(next)
                            }
                            true
                        } else {
                            false
                        }
                    }
                    Key.DirectionUp -> {
                        if (scrollState.value > 0) {
                            scope.launch {
                                val prev = (scrollState.value - scrollStepPx).coerceAtLeast(0)
                                if (ultraLight) scrollState.scrollTo(prev) else scrollState.animateScrollTo(prev)
                            }
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            }
            .focusProperties {
                left = FocusRequester.Cancel
                right = FocusRequester.Cancel
            }
            .focusable()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (isNothing) {
            NothingMonoLabel(
                text = stringResource(R.string.updater_notes_title),
                color = titleColor,
                fontSizeSp = 11,
            )
        } else {
            Text(
                text = stringResource(R.string.updater_notes_title),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = scheme.labelFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                ),
                color = titleColor,
            )
        }

        Column(
            modifier = if (inlineExpand) {
                Modifier.fillMaxWidth()
            } else {
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 180.dp)
                    .verticalFadingEdges(
                        topHeight = if (scrollState.canScrollBackward) 12.dp else 0.dp,
                        bottomHeight = if (scrollState.canScrollForward) 18.dp else 0.dp,
                        enabled = !ultraLight,
                    )
                    .verticalScroll(scrollState)
            },
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            entries.forEachIndexed { index, entry ->
                when (entry) {
                    is GitHubReleaseParser.ReleaseNoteEntry.Heading -> {
                        Text(
                            text = if (isNothing) entry.text.uppercase() else entry.text,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = if (isNothing) scheme.labelFont else scheme.headlineFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = if (isNothing) 12.sp else 13.sp,
                                lineHeight = 18.sp,
                                letterSpacing = if (isNothing) 0.4.sp else 0.sp,
                            ),
                            color = bodyColor,
                            modifier = if (index > 0) Modifier.padding(top = 4.dp) else Modifier,
                        )
                    }
                    is GitHubReleaseParser.ReleaseNoteEntry.Bullet -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            if (isNothing) {
                                Box(modifier = Modifier.padding(top = 7.dp)) {
                                    DotIndicator(
                                        color = nothingTokens.focusDot,
                                        sizeDp = 5.dp,
                                    )
                                }
                            } else {
                                Text(
                                    text = "•",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = scheme.bodyFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        lineHeight = 19.sp,
                                    ),
                                    color = scheme.primary,
                                )
                            }
                            val formattedText = buildAnnotatedString {
                                if (!entry.lead.isNullOrBlank()) {
                                    withStyle(
                                        SpanStyle(
                                            fontWeight = FontWeight.SemiBold,
                                            color = bodyColor,
                                        ),
                                    ) {
                                        append(entry.lead)
                                        append(": ")
                                    }
                                    withStyle(SpanStyle(color = mutedBodyColor)) {
                                        append(entry.text)
                                    }
                                } else {
                                    withStyle(SpanStyle(color = bodyColor)) {
                                        append(entry.text)
                                    }
                                }
                            }
                            Text(
                                text = formattedText,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = scheme.bodyFont,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                ),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    is GitHubReleaseParser.ReleaseNoteEntry.Paragraph -> {
                        Text(
                            text = entry.text,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = scheme.bodyFont,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                            ),
                            color = bodyColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdaterActionFooter(
    state: GitHubUpdaterUiState,
    ultraLight: Boolean,
    primaryFocusRequester: FocusRequester,
    onPrimaryAction: () -> Unit,
    onSecondaryAction: () -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val isNothing = scheme.profile.isNothing

    val primaryLabel = when (state.phase) {
        UpdatePhase.UPDATE_AVAILABLE -> stringResource(R.string.updater_action_update_now)
        UpdatePhase.READY_TO_INSTALL -> stringResource(R.string.updater_install_ready_button)
        UpdatePhase.WAITING_INSTALLER -> stringResource(R.string.updater_action_reopen_installer)
        UpdatePhase.CHECKING,
        UpdatePhase.DOWNLOADING,
        UpdatePhase.VERIFYING_SHA256,
        -> stringResource(R.string.updater_action_background)
        UpdatePhase.ERROR -> stringResource(R.string.updater_action_retry)
        UpdatePhase.IDLE, UpdatePhase.UP_TO_DATE -> stringResource(R.string.updater_check_button)
    }

    val secondaryLabel = when (state.phase) {
        UpdatePhase.DOWNLOADING,
        UpdatePhase.VERIFYING_SHA256,
        -> stringResource(android.R.string.cancel)
        UpdatePhase.WAITING_INSTALLER -> stringResource(R.string.updater_action_cancel_back)
        UpdatePhase.READY_TO_INSTALL -> stringResource(R.string.updater_action_background)
        UpdatePhase.CHECKING -> stringResource(R.string.app_menu_close)
        UpdatePhase.UPDATE_AVAILABLE -> stringResource(R.string.app_menu_close)
        else -> stringResource(R.string.app_menu_close)
    }

    if (isNothing) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NothingOverlayActionButton(
                label = primaryLabel,
                primary = true,
                onClick = onPrimaryAction,
                modifier = Modifier.focusRequester(primaryFocusRequester),
            )
            NothingOverlayActionButton(
                label = secondaryLabel,
                primary = false,
                onClick = onSecondaryAction,
            )
        }
        return
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UpdaterPrimaryButton(
            label = primaryLabel,
            showIcon = state.phase != UpdatePhase.DOWNLOADING &&
                state.phase != UpdatePhase.VERIFYING_SHA256 &&
                state.phase != UpdatePhase.CHECKING,
            ultraLight = ultraLight,
            onClick = onPrimaryAction,
            modifier = Modifier.focusRequester(primaryFocusRequester),
        )
        PureGFilterChip(
            label = secondaryLabel,
            selected = false,
            onClick = onSecondaryAction,
        )
    }
}

@Composable
private fun UpdaterPrimaryButton(
    label: String,
    showIcon: Boolean = true,
    ultraLight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val shape = RoundedCornerShape(scheme.chipRadius)
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = shape,
            ),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else scheme.focusScaleLine,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (showIcon) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = scheme.labelFont,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun formatVersionTag(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    return if (trimmed.startsWith("v", ignoreCase = true)) trimmed else "v$trimmed"
}

private fun formatApkSizeMb(sizeBytes: Long): String {
    if (sizeBytes <= 0L) return ""
    val mb = sizeBytes.toDouble() / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f MB", mb)
}

private fun formatDownloadSpeed(bytesPerSec: Long): String {
    if (bytesPerSec <= 0L) return ""
    return if (bytesPerSec >= 1024L * 1024L) {
        String.format(Locale.US, "%.1f MB/s", bytesPerSec.toDouble() / (1024.0 * 1024.0))
    } else {
        String.format(Locale.US, "%.0f KB/s", bytesPerSec.toDouble() / 1024.0)
    }
}

private fun formatReleaseDate(publishedAt: String): String {
    val trimmed = publishedAt.trim()
    return if (trimmed.length >= 10) trimmed.substring(0, 10) else trimmed
}
