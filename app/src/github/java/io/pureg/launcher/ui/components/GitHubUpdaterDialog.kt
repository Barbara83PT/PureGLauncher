package io.pureg.launcher.ui.components

import io.pureg.launcher.ui.glass.PureGGlassDialogSurface

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.feature.updater.GitHubUpdaterController
import io.pureg.launcher.feature.updater.GitHubUpdaterUiState
import io.pureg.launcher.feature.updater.LocalTokenBridgeServer
import io.pureg.launcher.feature.updater.UpdatePhase
import io.pureg.launcher.feature.updater.UpdaterErrorKind
import io.pureg.launcher.ui.components.PureGFilterChip
import io.pureg.launcher.ui.components.PureGStatusPill
import io.pureg.launcher.ui.components.PureGTvTextField
import io.pureg.launcher.ui.theme.PureGColors

/**
 * Diálogo TV D-Pad para configurar o token cifrado do GitHub (incluindo envio rápido via telemóvel)
 * e procurar/instalar novas versões `debloat` diretamente na box.
 */
@Composable
fun GitHubUpdaterDialog(
    controller: GitHubUpdaterController,
    onDismiss: () -> Unit,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by controller.uiState.collectAsStateWithLifecycle()

    var tokenInput by remember { mutableStateOf("") }
    var showTokenPlaintext by remember { mutableStateOf(false) }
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

    LaunchedEffect(Unit) {
        controller.refreshCapabilities()
        runCatching { checkButtonFocusRequester.requestFocus() }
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

    val scheme = io.pureg.launcher.ui.theme.LocalPureGVisualScheme.current
    Dialog(
        onDismissRequest = {
            controller.stopPhoneTokenBridge()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 48.dp, vertical = 27.dp),
        ) {
            PureGGlassDialogSurface(
                shape = androidx.compose.foundation.shape.RoundedCornerShape(scheme.cardRadius),
                cornerRadius = scheme.cardRadius,
                fallbackContainerColor = scheme.sheetSurface,
                modifier = Modifier.fillMaxSize(),
            ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 28.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.updater_dialog_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = scheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.updater_dialog_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Visible,
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PureGFilterChip(
                            label = stringResource(R.string.updater_check_button),
                            selected = state.phase == UpdatePhase.UPDATE_AVAILABLE,
                            onClick = controller::checkForUpdates,
                            modifier = Modifier.focusRequester(checkButtonFocusRequester),
                        )
                        PureGFilterChip(
                            label = stringResource(R.string.app_menu_close),
                            selected = false,
                            onClick = {
                                controller.stopPhoneTokenBridge()
                                onDismiss()
                            },
                        )
                    }
                }

                UpdaterStatusBanner(state = state)

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (!state.canRequestPackageInstalls) {
                        item(key = "updater_install_permission") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                colors = SurfaceDefaults.colors(
                                    containerColor = PureGColors.SurfaceElevated,
                                    contentColor = PureGColors.OnBackground,
                                ),
                                border = Border(
                                    border = BorderStroke(1.dp, PureGColors.Tertiary),
                                    shape = MaterialTheme.shapes.medium,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.updater_permission_needed_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = PureGColors.Tertiary,
                                        )
                                        Text(
                                            text = stringResource(R.string.updater_permission_needed_desc),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = PureGColors.OnSurfaceMuted,
                                        )
                                    }
                                    PureGFilterChip(
                                        label = stringResource(R.string.updater_permission_open_settings),
                                        selected = true,
                                        onClick = controller::openUnknownSourcesPermission,
                                    )
                                }
                            }
                        }
                    }

                    state.latestRelease?.let { release ->
                        val showActionCard = release.isNewerThanCurrent ||
                            state.downloadedApkPath != null ||
                            state.phase == UpdatePhase.UP_TO_DATE
                        if (showActionCard) {
                            item(key = "updater_release_action") {
                                val accent = if (release.isNewerThanCurrent) {
                                    PureGColors.Secondary
                                } else {
                                    PureGColors.Primary
                                }
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.medium,
                                    colors = SurfaceDefaults.colors(
                                        containerColor = PureGColors.SurfaceElevated,
                                        contentColor = PureGColors.OnBackground,
                                    ),
                                    border = Border(
                                        border = BorderStroke(1.dp, accent),
                                        shape = MaterialTheme.shapes.medium,
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(18.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                text = if (release.isNewerThanCurrent) {
                                                    stringResource(
                                                        R.string.updater_status_available,
                                                        release.tagName,
                                                        release.apkAsset.name,
                                                    )
                                                } else {
                                                    stringResource(
                                                        R.string.updater_status_up_to_date,
                                                        release.tagName,
                                                    )
                                                },
                                                style = MaterialTheme.typography.titleMedium,
                                                color = accent,
                                            )
                                            if (release.notes.isNotBlank()) {
                                                Text(
                                                    text = release.notes.lines().take(3).joinToString(" · "),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = PureGColors.OnSurfaceMuted,
                                                )
                                            }
                                        }

                                        val isReadyToInstall = state.downloadedApkPath != null &&
                                            state.phase == UpdatePhase.READY_TO_INSTALL
                                        val isDownloading = state.phase == UpdatePhase.DOWNLOADING
                                        val actionLabel = when {
                                            isDownloading -> "${state.downloadProgressPercent}%"
                                            isReadyToInstall -> stringResource(R.string.updater_install_ready_button)
                                            release.isNewerThanCurrent ->
                                                stringResource(R.string.updater_download_install_button)
                                            else -> stringResource(R.string.updater_reinstall_button)
                                        }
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
                    }

                    item(key = "updater_token_section") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            colors = SurfaceDefaults.colors(
                                containerColor = PureGColors.SurfaceElevated,
                                contentColor = PureGColors.OnBackground,
                            ),
                            border = Border(
                                border = BorderStroke(1.dp, PureGColors.BorderSubtle),
                                shape = MaterialTheme.shapes.medium,
                            ),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.updater_token_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureGColors.OnBackground,
                                )
                                Text(
                                    text = if (state.hasSavedToken) {
                                        stringResource(R.string.updater_token_status_saved, state.maskedToken)
                                    } else {
                                        stringResource(R.string.updater_token_status_missing)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (state.hasSavedToken) PureGColors.Secondary else PureGColors.OnSurfaceMuted,
                                )
                                Text(
                                    text = stringResource(R.string.updater_token_help),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PureGColors.OnSurfaceMuted,
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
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
                                        modifier = Modifier.weight(1f),
                                    )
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
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val bridgeRunning = state.bridgeState.isRunning
                                    PureGFilterChip(
                                        label = stringResource(
                                            if (bridgeRunning) {
                                                R.string.updater_bridge_stop
                                            } else {
                                                R.string.updater_bridge_start
                                            },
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

                                    if (state.bridgeState.receivedFromPhone) {
                                        Text(
                                            text = stringResource(R.string.updater_bridge_received),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = PureGColors.Secondary,
                                        )
                                    }
                                }

                                if (state.bridgeState.isRunning) {
                                    val urls = state.bridgeState.accessUrls.joinToString("\n")
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = MaterialTheme.shapes.medium,
                                        colors = SurfaceDefaults.colors(
                                            containerColor = PureGColors.Surface,
                                            contentColor = PureGColors.OnBackground,
                                        ),
                                        border = Border(
                                            border = BorderStroke(1.dp, PureGColors.Primary),
                                            shape = MaterialTheme.shapes.medium,
                                        ),
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.updater_bridge_title),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = PureGColors.Primary,
                                            )
                                            Text(
                                                text = if (urls.isNotEmpty()) {
                                                    stringResource(
                                                        R.string.updater_bridge_instructions,
                                                        urls,
                                                        state.bridgeState.pinCode,
                                                    )
                                                } else {
                                                    stringResource(R.string.updater_bridge_no_lan_ip)
                                                },
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = PureGColors.OnBackground,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "updater_repo_section") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            colors = SurfaceDefaults.colors(
                                containerColor = PureGColors.SurfaceElevated,
                                contentColor = PureGColors.OnBackground,
                            ),
                            border = Border(
                                border = BorderStroke(1.dp, PureGColors.BorderSubtle),
                                shape = MaterialTheme.shapes.medium,
                            ),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.updater_repo_label),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PureGColors.OnBackground,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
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
            }
        }
    }
}

@Composable
private fun UpdaterStatusBanner(state: GitHubUpdaterUiState) {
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

    val containerColor = when {
        errorText != null -> PureGColors.ErrorContainer
        state.phase == UpdatePhase.UPDATE_AVAILABLE ||
            state.phase == UpdatePhase.READY_TO_INSTALL ||
            state.phase == UpdatePhase.UP_TO_DATE -> PureGColors.SecondaryContainer
        else -> PureGColors.SurfaceElevated
    }

    val contentColor = when {
        errorText != null -> PureGColors.OnErrorContainer
        state.phase == UpdatePhase.UPDATE_AVAILABLE ||
            state.phase == UpdatePhase.READY_TO_INSTALL ||
            state.phase == UpdatePhase.UP_TO_DATE -> PureGColors.Secondary
        else -> PureGColors.Primary
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.weight(1f),
            shape = MaterialTheme.shapes.medium,
            colors = SurfaceDefaults.colors(
                containerColor = containerColor,
                contentColor = contentColor,
            ),
            border = Border(
                border = BorderStroke(1.dp, contentColor.copy(alpha = 0.45f)),
                shape = MaterialTheme.shapes.medium,
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor,
                    maxLines = 3,
                )
                val detail = state.errorDetail
                if (errorText != null && !detail.isNullOrBlank()) {
                    Text(
                        text = stringResource(R.string.updater_error_detail_format, detail),
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.85f),
                        maxLines = 2,
                    )
                }
            }
        }
        PureGStatusPill(
            text = stringResource(R.string.updater_current_version_format, state.currentVersionName),
            containerColor = PureGColors.SurfaceElevated,
            contentColor = PureGColors.OnBackground,
        )
    }
}
