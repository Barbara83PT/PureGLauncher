package io.pureg.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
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
import io.pureg.launcher.feature.updater.LocalTokenBridgeServer
import io.pureg.launcher.feature.updater.UpdatePhase
import io.pureg.launcher.feature.updater.UpdaterErrorKind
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
 * - Cabeçalho comparativo `vAtual → vNova` com tamanho em MB, data e selo SHA-256;
 * - Notas da release limpas (sem secção técnica de hashes) com scroll acessível por D-Pad;
 * - Indicador visual de 4 etapas (`Verificar → Transferir → Validar SHA-256 → Instalar`);
 * - Ações claras (botão primário + ação secundária) e configuração avançada oculta por omissão.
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

    var tokenInput by remember { mutableStateOf("") }
    var showTokenPlaintext by remember { mutableStateOf(false) }
    var showAdvancedConfig by remember { mutableStateOf(false) }
    var repoInput by remember(state.repositorySlug) { mutableStateOf(state.repositorySlug) }
    val primaryActionFocusRequester = remember { FocusRequester() }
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
            controller.stopPhoneTokenBridge()
        }
    }

    val updaterBody: @Composable ColumnScope.() -> Unit = {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.latestRelease?.let { release ->
                item(key = "updater_version_comparison") {
                    UpdaterVersionComparisonHeader(
                        currentVersion = state.currentVersionName,
                        release = release,
                    )
                }
            }

            item(key = "updater_steps_pipeline") {
                UpdaterFourStepPipeline(
                    state = state,
                    ultraLight = ultraLight,
                )
            }

            item(key = "updater_status_card") {
                UpdaterStatusCard(state = state)
            }

            if (state.phase == UpdatePhase.READY_TO_INSTALL) {
                item(key = "updater_restart_notice") {
                    UpdaterRestartNoticeCard()
                }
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
                item(key = "updater_release_notes") {
                    UpdaterReleaseNotesCard(
                        rawNotes = release.notes,
                        ultraLight = ultraLight,
                    )
                }
            }

            if (showAdvancedConfig) {
                item(key = "updater_advanced_divider") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .height(1.dp)
                            .background(scheme.dividerSubtle),
                    )
                }

                item(key = "updater_token_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (scheme.profile.isNothing) {
                                stringResource(R.string.updater_token_title).uppercase()
                            } else {
                                stringResource(R.string.updater_token_title)
                            },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = if (scheme.profile.isNothing) scheme.displayFont else scheme.headlineFont,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = scheme.onSurface,
                        )
                        Text(
                            text = if (state.hasSavedToken) {
                                stringResource(R.string.updater_token_status_saved, state.maskedToken)
                            } else {
                                stringResource(R.string.updater_token_status_missing)
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = scheme.bodyFont,
                                fontSize = 13.sp,
                            ),
                            color = if (state.hasSavedToken) scheme.primary else scheme.onSurfaceVariant,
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
                            text = if (scheme.profile.isNothing) {
                                stringResource(R.string.updater_repo_label).uppercase()
                            } else {
                                stringResource(R.string.updater_repo_label)
                            },
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = if (scheme.profile.isNothing) scheme.displayFont else scheme.headlineFont,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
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
        UpdaterActionFooter(
            state = state,
            showAdvancedConfig = showAdvancedConfig,
            ultraLight = ultraLight,
            primaryFocusRequester = primaryActionFocusRequester,
            onPrimaryAction = {
                when (state.phase) {
                    UpdatePhase.UPDATE_AVAILABLE -> controller.downloadAndInstall()
                    UpdatePhase.READY_TO_INSTALL -> controller.installDownloadedApk()
                    UpdatePhase.DOWNLOADING -> Unit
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
                    UpdatePhase.CHECKING,
                    UpdatePhase.UP_TO_DATE,
                    -> controller.checkForUpdates()
                }
            },
            onSecondaryAction = {
                if (state.phase == UpdatePhase.DOWNLOADING) {
                    controller.cancelDownload()
                } else {
                    close()
                }
            },
            onToggleAdvanced = { showAdvancedConfig = !showAdvancedConfig },
        )
    }

    val titleText = stringResource(R.string.updater_dialog_title)
    val subtitleText = stringResource(R.string.updater_current_version_format, state.currentVersionName)

    when {
        scheme.profile.isNothing -> {
            NothingOverlayCardShell(
                title = titleText,
                subtitle = subtitleText,
                onDismiss = { close() },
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
                onDismiss = { close() },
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
                onDismiss = { close() },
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

@Composable
private fun UpdaterVersionComparisonHeader(
    currentVersion: String,
    release: GitHubReleaseInfo,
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(containerShape)
            .background(cardBg, containerShape)
            .border(BorderStroke(1.dp, cardBorder), containerShape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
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
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isNothing && release.isNewerThanCurrent) {
                    DotIndicator(color = nothingTokens.focusDot, sizeDp = 7.dp)
                }
                Text(
                    text = "$currentFormatted → $targetFormatted",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = if (isNothing) scheme.labelFont else scheme.headlineFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        fontFeatureSettings = "tnum",
                        letterSpacing = if (isNothing) 0.6.sp else 0.sp,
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
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = scheme.onSuccessContainer,
                        modifier = Modifier.size(14.dp),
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
        UpdatePhase.DOWNLOADING -> if (state.downloadProgressPercent >= 100) 2 else 1
        UpdatePhase.READY_TO_INSTALL -> 3
        UpdatePhase.ERROR -> when (state.errorKind) {
            UpdaterErrorKind.SHA256_MISMATCH, UpdaterErrorKind.SHA256_MISSING -> 2
            UpdaterErrorKind.INSTALLER_ERROR, UpdaterErrorKind.UNKNOWN_SOURCES_SETTINGS_UNAVAILABLE -> 3
            else -> if (state.latestRelease != null) 1 else 0
        }
    }
    val completedUpTo = when (state.phase) {
        UpdatePhase.UP_TO_DATE -> 3
        UpdatePhase.UPDATE_AVAILABLE -> 0
        UpdatePhase.DOWNLOADING -> if (state.downloadProgressPercent >= 100) 1 else 0
        UpdatePhase.READY_TO_INSTALL -> 2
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
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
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
                    isDone -> scheme.onPrimary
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
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(dotBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isDone) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = dotFg,
                                modifier = Modifier.size(13.dp),
                            )
                        } else if (isFailed) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = dotFg,
                                modifier = Modifier.size(13.dp),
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
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (state.phase == UpdatePhase.DOWNLOADING) {
            val totalBytes = state.latestRelease?.apkAsset?.sizeBytes ?: 0L
            val pct = state.downloadProgressPercent.coerceIn(0, 100)
            val downloadedBytes = if (totalBytes > 0L) (totalBytes * pct) / 100L else 0L
            val progressText = if (totalBytes > 0L) {
                "${formatApkSizeMb(downloadedBytes)} / ${formatApkSizeMb(totalBytes)} · $pct%"
            } else {
                "$pct%"
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isNothing) {
                            stringResource(R.string.updater_step_download).uppercase()
                        } else {
                            stringResource(R.string.updater_step_download)
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = scheme.labelFont,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = scheme.onSurface,
                    )
                    Text(
                        text = progressText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = scheme.labelFont,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = if (isNothing) nothingTokens.focusDot else scheme.primary,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (ultraLight) 4.dp else 6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(scheme.surfaceContainerHighest),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = (pct / 100f).coerceIn(0.02f, 1f))
                            .fillMaxHeight()
                            .background(
                                color = if (isNothing) nothingTokens.focusDot else scheme.primary,
                                shape = RoundedCornerShape(999.dp),
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun UpdaterStatusCard(state: GitHubUpdaterUiState) {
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
            state.phase == UpdatePhase.UP_TO_DATE -> scheme.success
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

@Composable
private fun UpdaterRestartNoticeCard() {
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
        Text(
            text = stringResource(R.string.updater_restart_notice),
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = scheme.bodyFont,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
            ),
            color = scheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun UpdaterReleaseNotesCard(
    rawNotes: String,
    ultraLight: Boolean,
) {
    val scheme = LocalPureGVisualScheme.current
    val isNothing = scheme.profile.isNothing
    val isGlass = scheme.profile.isGlass
    val glassTokens = rememberGlassTvOsTokens()
    val readableNotes = remember(rawNotes) {
        GitHubReleaseParser.extractReadableReleaseNotes(rawNotes)
    }
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    var isFocused by remember { mutableStateOf(false) }

    val shape = if (isNothing) nothingPanelShape(scheme) else RoundedCornerShape(scheme.cardRadius)
    val cardBg = when {
        isGlass -> if (scheme.isDay) scheme.itemNormalBg else glassTokens.cardRest
        isNothing -> scheme.surfaceContainer
        else -> scheme.surfaceContainerHigh
    }
    val borderColor = if (isFocused) {
        scheme.itemFocusedBorder
    } else if (isGlass) {
        glassTokens.border
    } else if (isNothing) {
        scheme.sheetBorder
    } else {
        scheme.outlineVariant.copy(alpha = 0.45f)
    }
    val borderWidth = if (isFocused) scheme.focusBorderWidth else 1.dp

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
                                val next = (scrollState.value + 72).coerceAtMost(scrollState.maxValue)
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
                                val prev = (scrollState.value - 72).coerceAtLeast(0)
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
            .focusable()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (isNothing) {
            NothingMonoLabel(
                text = stringResource(R.string.updater_notes_title),
                color = scheme.onSurfaceVariant,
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
                color = if (isGlass) glassTokens.textMuted else scheme.onSurfaceVariant,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 120.dp)
                .verticalScroll(scrollState),
        ) {
            Text(
                text = readableNotes.ifBlank { stringResource(R.string.updater_notes_empty) },
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = scheme.bodyFont,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                ),
                color = if (readableNotes.isBlank()) {
                    if (isGlass) glassTokens.textMuted else scheme.onSurfaceVariant
                } else {
                    if (isGlass) glassTokens.text else scheme.onSurface
                },
            )
        }
    }
}

@Composable
private fun UpdaterActionFooter(
    state: GitHubUpdaterUiState,
    showAdvancedConfig: Boolean,
    ultraLight: Boolean,
    primaryFocusRequester: FocusRequester,
    onPrimaryAction: () -> Unit,
    onSecondaryAction: () -> Unit,
    onToggleAdvanced: () -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val isNothing = scheme.profile.isNothing

    val primaryLabel = when (state.phase) {
        UpdatePhase.UPDATE_AVAILABLE -> stringResource(R.string.updater_action_update_now)
        UpdatePhase.READY_TO_INSTALL -> stringResource(R.string.updater_install_ready_button)
        UpdatePhase.DOWNLOADING -> "${state.downloadProgressPercent}%"
        UpdatePhase.ERROR -> stringResource(R.string.updater_action_retry)
        UpdatePhase.CHECKING -> stringResource(R.string.updater_step_check)
        UpdatePhase.IDLE, UpdatePhase.UP_TO_DATE -> stringResource(R.string.updater_check_button)
    }

    val secondaryLabel = when (state.phase) {
        UpdatePhase.DOWNLOADING -> stringResource(R.string.onboarding_back)
        UpdatePhase.UPDATE_AVAILABLE, UpdatePhase.READY_TO_INSTALL ->
            stringResource(R.string.update_banner_action_later)
        else -> stringResource(R.string.app_menu_close)
    }

    if (isNothing) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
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
            NothingOverlayActionButton(
                label = stringResource(R.string.settings_updater_advanced_title),
                primary = showAdvancedConfig,
                onClick = onToggleAdvanced,
            )
        }
        return
    }

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        UpdaterPrimaryButton(
            label = primaryLabel,
            ultraLight = ultraLight,
            onClick = onPrimaryAction,
            modifier = Modifier.focusRequester(primaryFocusRequester),
        )
        PureGFilterChip(
            label = secondaryLabel,
            selected = false,
            onClick = onSecondaryAction,
        )
        PureGFilterChip(
            label = stringResource(R.string.settings_updater_advanced_title),
            selected = showAdvancedConfig,
            onClick = onToggleAdvanced,
        )
    }
}

@Composable
private fun UpdaterPrimaryButton(
    label: String,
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
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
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

private fun formatReleaseDate(publishedAt: String): String {
    val trimmed = publishedAt.trim()
    return if (trimmed.length >= 10) trimmed.substring(0, 10) else trimmed
}
