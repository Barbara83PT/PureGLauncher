package io.pureg.launcher.feature.debloat

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.core.system.SystemIntentHelper
import io.pureg.launcher.feature.homebutton.HomeButtonConfig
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
import kotlinx.coroutines.launch

@Composable
internal fun CleanYourTvSettingsSectionContent(
    client: CleanYourTvCompanionClient,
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
    val scope = rememberCoroutineScope()
    val scheme = LocalPureGVisualScheme.current
    val status by client.statusFlow.collectAsStateWithLifecycle()
    var isBusy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        client.refreshStatus()
    }

    fun launchCleanYourTv(tab: String = CleanYourTvBridgeContract.TAB_OVERVIEW) {
        scope.launch {
            val intent = client.buildOpenPanelIntent(
                initialTab = tab,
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

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (status.isReady) {
            item(key = "cy_status") {
                val ver = status.companionVersionName.ifBlank { "1.0" }
                val adbLabel = status.adbStatus.ifBlank {
                    stringResource(R.string.home_button_status_inactive_title)
                }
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
                SettingsActionCard(
                    title = stringResource(R.string.companion_installed_untrusted_title),
                    subtitle = stringResource(R.string.companion_installed_untrusted_desc, pkg),
                    iconRes = R.drawable.ic_shield_clean,
                    accentColor = scheme.error,
                    onClick = { openGitHubReleasesBrowser(context) },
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
                SettingsActionCard(
                    title = stringResource(R.string.companion_missing_title),
                    subtitle = stringResource(R.string.companion_missing_desc),
                    iconRes = R.drawable.ic_shield_clean,
                    accentColor = scheme.primary,
                    onClick = { openGitHubReleasesBrowser(context) },
                    modifier = Modifier.settingsRightPanelItemFocus(
                        isFirstItem = true,
                        isLastItem = false,
                        rightPanelFirstItemRequester = firstItemFocusRequester,
                        activeCategoryRequester = backToLeftFocusRequester,
                        onFirstItemPlaced = onFirstItemPlaced,
                    ),
                )
            }

            item(key = "cy_missing_github") {
                SettingsActionCard(
                    title = stringResource(R.string.companion_open_github_btn),
                    subtitle = stringResource(
                        R.string.companion_open_github_desc,
                        BuildConfig.CLEANYOURTV_RELEASES_URL,
                    ),
                    iconRes = R.drawable.ic_tv_box,
                    accentColor = scheme.secondary,
                    onClick = { openGitHubReleasesBrowser(context) },
                    modifier = Modifier.settingsRightPanelItemFocus(
                        isFirstItem = false,
                        isLastItem = true,
                        rightPanelFirstItemRequester = firstItemFocusRequester,
                        activeCategoryRequester = backToLeftFocusRequester,
                    ),
                )
            }
        }
    }
}

@Composable
internal fun CleanYourTvCompanionDialog(
    client: CleanYourTvCompanionClient,
    themeModeName: String,
    languageTag: String,
    ultraLight: Boolean,
    onDismiss: () -> Unit,
    onSystemPermissionUpdated: () -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val status by client.statusFlow.collectAsStateWithLifecycle()
    val firstFocusRequester = remember { FocusRequester() }
    val dialogTitle = stringResource(R.string.companion_dialog_title)
    val scrollState = rememberScrollState()

    fun close() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }

    LaunchedEffect(Unit) {
        client.refreshStatus()
        runCatching { firstFocusRequester.requestFocus() }
    }

    val scheme = LocalPureGVisualScheme.current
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
                    client = client,
                    context = context,
                    scope = scope,
                    firstFocusRequester = firstFocusRequester,
                    themeModeName = themeModeName,
                    languageTag = languageTag,
                    ultraLight = ultraLight,
                    onSystemPermissionUpdated = onSystemPermissionUpdated,
                    onDismiss = { close() },
                )
            }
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
                    client = client,
                    context = context,
                    scope = scope,
                    firstFocusRequester = firstFocusRequester,
                    themeModeName = themeModeName,
                    languageTag = languageTag,
                    ultraLight = ultraLight,
                    onSystemPermissionUpdated = onSystemPermissionUpdated,
                    onDismiss = { close() },
                )
            }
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
                    client = client,
                    context = context,
                    scope = scope,
                    firstFocusRequester = firstFocusRequester,
                    themeModeName = themeModeName,
                    languageTag = languageTag,
                    ultraLight = ultraLight,
                    onSystemPermissionUpdated = onSystemPermissionUpdated,
                    onDismiss = { close() },
                )
            }
        }
    }
}

@Composable
private fun CompanionDialogBody(
    status: CleanYourTvBridgeStatus,
    client: CleanYourTvCompanionClient,
    context: Context,
    scope: kotlinx.coroutines.CoroutineScope,
    firstFocusRequester: FocusRequester,
    themeModeName: String,
    languageTag: String,
    ultraLight: Boolean,
    onSystemPermissionUpdated: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    if (status.isReady) {
        val ver = status.companionVersionName.ifBlank { "1.0" }
        PureGSectionCard(
            title = stringResource(R.string.companion_connected_title),
            description = stringResource(
                R.string.companion_connected_desc,
                ver,
                status.adbStatus,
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
        PureGActionRowCard(
            title = stringResource(R.string.companion_open_github_btn),
            subtitle = stringResource(
                R.string.companion_open_github_desc,
                BuildConfig.CLEANYOURTV_RELEASES_URL,
            ),
            iconRes = R.drawable.ic_tv_box,
            accentColor = scheme.secondary,
            onClick = { openGitHubReleasesBrowser(context) },
            modifier = Modifier.focusRequester(firstFocusRequester),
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
                                client.restoreStockLauncher(reenableDisabledPackages = true)
                                close()
                                onFallbackToSystemPicker()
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

private fun openGitHubReleasesBrowser(context: Context) {
    val url = BuildConfig.CLEANYOURTV_RELEASES_URL
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (runCatching { context.startActivity(intent) }.isFailure) {
        Toast.makeText(
            context,
            context.getString(R.string.companion_browser_unavailable, url),
            Toast.LENGTH_LONG,
        ).show()
    }
}
