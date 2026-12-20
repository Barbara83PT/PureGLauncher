package io.pureg.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.feature.updater.ApkConfirmIntentBus
import io.pureg.launcher.feature.updater.GitHubUpdaterController
import io.pureg.launcher.feature.updater.GitHubUpdaterUiState
import io.pureg.launcher.feature.updater.LocalTokenBridgeServer
import io.pureg.launcher.feature.updater.UpdatePhase
import io.pureg.launcher.feature.updater.UpdaterErrorKind
import io.pureg.launcher.ui.glass.PureGSideSheet
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.themes.nothing.NothingOverlayCardShell

/**
 * Painel lateral estilo TV exclusivo do flavor `github` para procurar e instalar novas versões.
 * Mostra primeiro o cartão simples de versão e ação principal, ocultando Token/Bridge/Repo
 * atrás do botão «Configuração Avançada».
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

    var tokenInput by remember { mutableStateOf("") }
    var showTokenPlaintext by remember { mutableStateOf(false) }
    var showAdvancedConfig by remember { mutableStateOf(false) }
    var repoInput by remember(state.repositorySlug) { mutableStateOf(state.repositorySlug) }
    val checkButtonFocusRequester = remember { FocusRequester() }
    val saveTokenFocusRequester = remember { FocusRequester() }

    val bridgeCopy = LocalTokenBridgeServer.BridgeUiCopy(
        pageTitle = stringResource(R.string.updater_bridge_page_title),
        pageSubtitle = stringResource(R.string.updater_bridge_page_subtitle),
        pinLabel = stringResource(R.string.updater_bridge_pin_label),
        tokenLabel = stringResource(R.string.updater_bridge_token_label),
        submitLabel = stringResource(R.string.updater_bridge_submit),
        successMessage = stringResource(R.string.updater_bridge_success),
        invalidPinMessage = stringResource(R.string.updater_bridge_invalid_pin),
        emptyTokenMessage = stringResource(R.string.updater_bridge_empty_token),
        saveFailedMessageFormat = stringResource(R.string.updater_bridge_save_failed),
    )

    fun close() {
        controller.stopPhoneTokenBridge()
        onDismiss()
        runCatching { onClosedFocusRequester?.requestFocus() }
    }

    LaunchedEffect(Unit) {
        controller.refreshCapabilities()
        runCatching { checkButtonFocusRequester.requestFocus() }
    }

    DisposableEffect(Unit) {
        ApkConfirmIntentBus.hasForegroundHandler = true
        onDispose {
            ApkConfirmIntentBus.hasForegroundHandler = false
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
            controller.stopPhoneTokenBridge()
        }
    }

    val updaterBody: @Composable ColumnScope.() -> Unit = {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "updater_status_banner") {
                UpdaterSummaryStatus(state = state)
            }

            if (!state.canRequestPackageInstalls) {
                item(key = "updater_install_permission") {
                    PureGActionRowCard(
                        title = stringResource(R.string.updater_permission_needed_title),
                        subtitle = stringResource(R.string.updater_permission_needed_desc),
                        iconRes = R.drawable.ic_shield_clean,
                        accentColor = scheme.tertiary,
                        trailingText = stringResource(R.string.updater_permission_open_settings),
                        onClick = controller::openUnknownSourcesPermission,
                    )
                }
            }

            state.latestRelease?.let { release ->
                val showActionCard = release.isNewerThanCurrent ||
                    state.downloadedApkPath != null ||
                    state.phase == UpdatePhase.UP_TO_DATE
                if (showActionCard) {
                    item(key = "updater_release_action") {
                        val isReadyToInstall = state.downloadedApkPath != null &&
                            state.phase == UpdatePhase.READY_TO_INSTALL
                        val isDownloading = state.phase == UpdatePhase.DOWNLOADING
                        val releaseTitle = "${state.currentVersionName} → ${release.tagName}"
                        val releaseDesc = release.notes.lines()
                            .take(2)
                            .joinToString(" · ")
                            .ifBlank { release.apkAsset.name }
                        val actionLabel = when {
                            isDownloading -> "${state.downloadProgressPercent}%"
                            isReadyToInstall -> stringResource(R.string.updater_install_ready_button)
                            release.isNewerThanCurrent ->
                                stringResource(R.string.settings_updater_install_update_btn)
                            else -> stringResource(R.string.updater_reinstall_button)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PureGSectionCard(
                                title = releaseTitle,
                                description = releaseDesc,
                                iconRes = R.drawable.ic_refresh,
                                accentColor = if (release.isNewerThanCurrent) scheme.secondary else scheme.primary,
                                descriptionMaxLines = 3,
                            )
                            PureGFilterChip(
                                label = actionLabel,
                                selected = isReadyToInstall || release.isNewerThanCurrent || isDownloading,
                                onClick = {
                                    when {
                                        isDownloading -> Unit
                                        isReadyToInstall -> controller.installDownloadedApk()
                                        else -> controller.downloadAndInstall()
                                    }
                                },
                            )
                        }
                    }
                }
            }

            if (showAdvancedConfig) {
                item(key = "updater_advanced_divider") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .height(1.dp)
                            .background(scheme.outlineVariant.copy(alpha = 0.25f)),
                    )
                }

                item(key = "updater_token_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.updater_token_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                            color = scheme.onSurface,
                        )
                        Text(
                            text = if (state.hasSavedToken) {
                                stringResource(R.string.updater_token_status_saved, state.maskedToken)
                            } else {
                                stringResource(R.string.updater_token_status_missing)
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                            color = if (state.hasSavedToken) scheme.secondary else scheme.onSurfaceVariant,
                        )
                        PureGTvTextField(
                            value = tokenInput,
                            onValueChange = { tokenInput = it },
                            placeholder = stringResource(R.string.updater_token_placeholder),
                            isSecret = !showTokenPlaintext,
                            keyboardType = KeyboardType.Password,
                            onImeDone = {
                                if (tokenInput.isNotBlank()) {
                                    controller.saveToken(tokenInput)
                                    tokenInput = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PureGFilterChip(
                                label = if (showTokenPlaintext) {
                                    stringResource(R.string.updater_token_hide)
                                } else {
                                    stringResource(R.string.updater_token_show)
                                },
                                selected = showTokenPlaintext,
                                onClick = { showTokenPlaintext = !showTokenPlaintext },
                            )
                            PureGFilterChip(
                                label = stringResource(R.string.updater_token_save),
                                selected = true,
                                onClick = {
                                    if (tokenInput.isNotBlank()) {
                                        controller.saveToken(tokenInput)
                                        tokenInput = ""
                                    }
                                },
                                modifier = Modifier.focusRequester(saveTokenFocusRequester),
                            )
                            if (state.hasSavedToken) {
                                PureGFilterChip(
                                    label = stringResource(R.string.updater_token_clear),
                                    selected = false,
                                    onClick = {
                                        runCatching { saveTokenFocusRequester.requestFocus() }
                                        controller.clearToken()
                                    },
                                )
                            }
                            val bridgeRunning = state.bridgeState.isRunning
                            PureGFilterChip(
                                label = stringResource(
                                    if (bridgeRunning) R.string.updater_bridge_stop else R.string.updater_bridge_start,
                                ),
                                selected = bridgeRunning,
                                onClick = {
                                    if (bridgeRunning) {
                                        controller.stopPhoneTokenBridge()
                                    } else {
                                        controller.startPhoneTokenBridge(bridgeCopy)
                                    }
                                },
                            )
                        }

                        if (state.bridgeState.isRunning) {
                            val urls = state.bridgeState.accessUrls.joinToString("\n")
                            PureGSectionCard(
                                title = stringResource(R.string.updater_bridge_title),
                                description = if (urls.isNotEmpty()) {
                                    stringResource(
                                        R.string.updater_bridge_instructions,
                                        urls,
                                        state.bridgeState.pinCode,
                                    )
                                } else {
                                    stringResource(R.string.updater_bridge_no_lan_ip)
                                },
                                accentColor = scheme.primary,
                                descriptionMaxLines = 4,
                            )
                        }
                    }
                }

                item(key = "updater_repo_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(R.string.updater_repo_label),
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                            color = scheme.onSurface,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PureGTvTextField(
                                value = repoInput,
                                onValueChange = { repoInput = it },
                                placeholder = stringResource(R.string.updater_repo_placeholder),
                                keyboardType = KeyboardType.Uri,
                                onImeDone = { controller.saveRepositorySlug(repoInput) },
                                modifier = Modifier.weight(1f),
                            )
                            PureGFilterChip(
                                label = stringResource(R.string.updater_repo_save),
                                selected = false,
                                onClick = { controller.saveRepositorySlug(repoInput) },
                            )
                        }
                    }
                }
            }
        }
    }

    val updaterFooter: @Composable ColumnScope.() -> Unit = {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PureGFilterChip(
                label = stringResource(R.string.updater_check_button),
                selected = state.phase != UpdatePhase.UPDATE_AVAILABLE &&
                    state.phase != UpdatePhase.READY_TO_INSTALL,
                onClick = controller::checkForUpdates,
                modifier = Modifier.focusRequester(checkButtonFocusRequester),
            )
            PureGFilterChip(
                label = stringResource(R.string.settings_updater_advanced_title),
                selected = showAdvancedConfig,
                onClick = { showAdvancedConfig = !showAdvancedConfig },
            )
            if (!scheme.profile.isNothing) {
                PureGFilterChip(
                    label = stringResource(R.string.app_menu_close),
                    selected = false,
                    onClick = { close() },
                )
            }
        }
    }

    if (scheme.profile.isNothing) {
        // Lote 2B — Nothing (Dot-Matrix Modular): side-sheet técnico à direita;
        // BACK fecha (sem chip «Fechar» proeminente no rodapé).
        NothingOverlayCardShell(
            title = stringResource(R.string.updater_dialog_title),
            subtitle = stringResource(R.string.updater_current_version_format, state.currentVersionName),
            onDismiss = { close() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
            footerContent = updaterFooter,
        ) {
            updaterBody()
        }
        return
    }

    PureGSideSheet(
        title = stringResource(R.string.updater_dialog_title),
        subtitle = stringResource(R.string.updater_current_version_format, state.currentVersionName),
        onDismiss = { close() },
        fillMaxSafeHeight = true,
        onClosedFocusRequester = onClosedFocusRequester,
        footerContent = updaterFooter,
    ) {
        updaterBody()
    }
}

@Composable
private fun UpdaterSummaryStatus(state: GitHubUpdaterUiState) {
    val scheme = LocalPureGVisualScheme.current
    val errorText = when (state.errorKind) {
        UpdaterErrorKind.MISSING_TOKEN_OR_UNAUTHORIZED -> stringResource(R.string.updater_error_auth)
        UpdaterErrorKind.RATE_LIMITED -> stringResource(R.string.updater_error_rate_limit)
        UpdaterErrorKind.REPO_NOT_FOUND -> stringResource(R.string.updater_error_not_found)
        UpdaterErrorKind.REPO_ACCESS_DENIED -> stringResource(R.string.updater_error_repo_access)
        UpdaterErrorKind.INVALID_REPO -> stringResource(R.string.updater_error_invalid_repo)
        UpdaterErrorKind.NO_COMPATIBLE_ASSET -> stringResource(R.string.updater_error_no_asset)
        UpdaterErrorKind.SHA256_MISMATCH -> stringResource(R.string.updater_error_sha256)
        UpdaterErrorKind.SHA256_MISSING -> stringResource(R.string.updater_error_sha256_missing)
        UpdaterErrorKind.TOKEN_SAVE_FAILED -> stringResource(R.string.updater_error_token_save)
        UpdaterErrorKind.NETWORK_OR_IO -> stringResource(R.string.updater_error_network)
        UpdaterErrorKind.INSTALLER_ERROR -> stringResource(R.string.updater_error_installer)
        UpdaterErrorKind.UNKNOWN_SOURCES_SETTINGS_UNAVAILABLE ->
            stringResource(R.string.updater_error_unknown_sources)
        null -> null
    }

    val statusText = when {
        errorText != null -> errorText
        state.phase == UpdatePhase.CHECKING -> stringResource(R.string.updater_status_checking)
        state.phase == UpdatePhase.UP_TO_DATE -> stringResource(
            R.string.updater_status_up_to_date,
            state.latestRelease?.tagName ?: state.currentVersionName,
        )
        state.phase == UpdatePhase.UPDATE_AVAILABLE -> stringResource(
            R.string.updater_status_available,
            state.latestRelease?.tagName.orEmpty(),
            state.latestRelease?.apkAsset?.name.orEmpty(),
        )
        state.phase == UpdatePhase.DOWNLOADING -> stringResource(
            R.string.updater_status_downloading,
            state.downloadProgressPercent,
        )
        state.phase == UpdatePhase.READY_TO_INSTALL -> stringResource(
            R.string.updater_status_ready_install,
            state.latestRelease?.apkAsset?.name.orEmpty(),
        )
        else -> stringResource(R.string.updater_status_idle)
    }

    val accent = when {
        errorText != null -> scheme.error
        state.phase == UpdatePhase.UPDATE_AVAILABLE ||
            state.phase == UpdatePhase.READY_TO_INSTALL ||
            state.phase == UpdatePhase.UP_TO_DATE -> scheme.secondary
        else -> scheme.primary
    }

    val detail = state.errorDetail?.takeIf { errorText != null && it.isNotBlank() }
        ?.let { stringResource(R.string.updater_error_detail_format, it) }
        .orEmpty()

    PureGSectionCard(
        title = statusText,
        description = detail,
        iconRes = R.drawable.ic_refresh,
        accentColor = accent,
        descriptionMaxLines = 3,
    )
}
