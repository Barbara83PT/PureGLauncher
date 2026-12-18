package io.pureg.launcher.ui.components

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.feature.homebutton.PureGHomeAccessibilityService
import io.pureg.launcher.feature.homebutton.RemoteKeyAction
import io.pureg.launcher.feature.homebutton.RemoteKeyMapping
import io.pureg.launcher.feature.homebutton.RemoteRemapStore
import io.pureg.launcher.ui.glass.PureGSideSheet
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.themes.glass.GlassOverlayCardShell
import io.pureg.launcher.ui.themes.nothing.NothingOverlayCardShell

private data class DetectedRemoteKey(
    val keyCode: Int,
    val scanCode: Int,
    val label: String,
)

private enum class RemapGestureSlot {
    SINGLE,
    DOUBLE,
    LONG,
}

/**
 * Diálogo simples e direto para remapear teclas do comando:
 * 1) Carregar em "Detetar tecla" -> premir a tecla física no comando -> avança automaticamente;
 * 2) Escolher o que fazer com essa tecla (Toque simples, Duplo toque ou Pressão longa).
 */
@Composable
fun RemoteRemapDialog(
    installedApps: List<InstalledApp>,
    isAccessibilityEnabled: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onDismiss: () -> Unit,
    onAccessibilityDisclosureDeclined: () -> Unit = {},
    onClosedFocusRequester: FocusRequester? = null,
) {
    val context = LocalContext.current
    val scheme = LocalPureGVisualScheme.current
    val detectFocusRequester = remember { FocusRequester() }
    val actionsFocusRequester = remember { FocusRequester() }
    var showAccessibilityDisclosure by remember { mutableStateOf(false) }

    val keyStarLabel = stringResource(R.string.remote_remap_key_star)
    val keyTvInputLabel = stringResource(R.string.remote_remap_key_tv_input)
    val keyMenuLabel = stringResource(R.string.remote_remap_key_menu)
    val keyGuideLabel = stringResource(R.string.remote_remap_key_guide)
    val keyMuteLabel = stringResource(R.string.remote_remap_key_mute)
    val keyRedLabel = stringResource(R.string.remote_remap_key_red)
    val keyGreenLabel = stringResource(R.string.remote_remap_key_green)
    val keyYellowLabel = stringResource(R.string.remote_remap_key_yellow)
    val keyBlueLabel = stringResource(R.string.remote_remap_key_blue)

    var savedMappings by remember { mutableStateOf(RemoteRemapStore.loadAll(context)) }
    var detectedKey by remember { mutableStateOf<DetectedRemoteKey?>(null) }
    var isLearningKey by remember { mutableStateOf(false) }
    var gestureSlot by remember { mutableStateOf(RemapGestureSlot.SINGLE) }
    fun close() {
        onDismiss()
        runCatching { onClosedFocusRequester?.requestFocus() }
    }

    val currentMapping = remember(detectedKey, savedMappings) {
        val key = detectedKey ?: return@remember null
        savedMappings.firstOrNull {
            (key.keyCode != KeyEvent.KEYCODE_UNKNOWN && it.keyCode == key.keyCode) ||
                (key.scanCode > 0 && it.scanCode == key.scanCode)
        } ?: RemoteKeyMapping(
            keyCode = key.keyCode,
            scanCode = key.scanCode,
            label = key.label,
        )
    }

    val actDefaultLabel = stringResource(R.string.remote_remap_action_default)
    val actHomeLabel = stringResource(R.string.remote_remap_action_home)
    val actAppsLabel = stringResource(R.string.remote_remap_action_apps)
    val actScreensaverLabel = stringResource(R.string.remote_remap_action_screensaver)
    val actSettingsLabel = stringResource(R.string.remote_remap_action_settings)
    val actDisableLabel = stringResource(R.string.remote_remap_action_disable)
    val actAppPrefix = stringResource(R.string.remote_remap_action_app_prefix)

    val builtInActions = remember(
        actDefaultLabel, actHomeLabel, actAppsLabel, actScreensaverLabel, actSettingsLabel, actDisableLabel,
    ) {
        listOf(
            RemoteKeyAction.Default to actDefaultLabel,
            RemoteKeyAction.OpenPureGHome to actHomeLabel,
            RemoteKeyAction.OpenPureGApps to actAppsLabel,
            RemoteKeyAction.OpenScreensaver to actScreensaverLabel,
            RemoteKeyAction.OpenPureGSettings to actSettingsLabel,
            RemoteKeyAction.DisableButton to actDisableLabel,
        )
    }

    val appActions = remember(installedApps, actAppPrefix) {
        installedApps
            .sortedBy { it.label.lowercase() }
            .map { RemoteKeyAction.LaunchApp(it.packageName) to "$actAppPrefix ${it.label}" }
    }

    val allActions = remember(builtInActions, appActions) { builtInActions + appActions }

    LaunchedEffect(isAccessibilityEnabled) {
        if (!isAccessibilityEnabled) {
            isLearningKey = false
        }
    }

    LaunchedEffect(detectedKey) {
        if (detectedKey == null) {
            runCatching { detectFocusRequester.requestFocus() }
        } else {
            runCatching { actionsFocusRequester.requestFocus() }
        }
    }

    DisposableEffect(isLearningKey) {
        if (isLearningKey) {
            PureGHomeAccessibilityService.setKeyLearningCallback { keyCode, scanCode ->
                val pretty = when (keyCode) {
                    KeyEvent.KEYCODE_BOOKMARK, KeyEvent.KEYCODE_MACRO_1 -> keyStarLabel
                    KeyEvent.KEYCODE_TV_INPUT -> keyTvInputLabel
                    KeyEvent.KEYCODE_MENU -> keyMenuLabel
                    KeyEvent.KEYCODE_GUIDE -> keyGuideLabel
                    KeyEvent.KEYCODE_VOLUME_MUTE, KeyEvent.KEYCODE_MUTE -> keyMuteLabel
                    KeyEvent.KEYCODE_PROG_RED -> keyRedLabel
                    KeyEvent.KEYCODE_PROG_GREEN -> keyGreenLabel
                    KeyEvent.KEYCODE_PROG_YELLOW -> keyYellowLabel
                    KeyEvent.KEYCODE_PROG_BLUE -> keyBlueLabel
                    KeyEvent.KEYCODE_UNKNOWN -> "Scan #$scanCode"
                    else -> KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
                }
                isLearningKey = false
                gestureSlot = RemapGestureSlot.SINGLE
                // Passa automaticamente para a opção de escolher o que fazer com a tecla
                detectedKey = DetectedRemoteKey(keyCode = keyCode, scanCode = scanCode, label = pretty)
            }
        } else {
            PureGHomeAccessibilityService.setKeyLearningCallback(null)
        }
        onDispose { PureGHomeAccessibilityService.setKeyLearningCallback(null) }
    }

    val remapColumn: @Composable () -> Unit = {
            Column(
                modifier = Modifier.padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val activeKey = detectedKey
                val activeMap = currentMapping

                if (activeKey == null || activeMap == null) {
                    // PASSO 1: Detetar tecla (ou escolher uma já configurada)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_remote_remap_title),
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = scheme.headlineFont,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = scheme.onSurface,
                            )
                            Text(
                                text = if (!isAccessibilityEnabled) {
                                    stringResource(R.string.remote_remap_need_accessibility)
                                } else {
                                    stringResource(R.string.settings_remote_remap_desc)
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont),
                                color = if (!isAccessibilityEnabled) scheme.error else scheme.onSurfaceVariant,
                            )
                        }
                        RemapActionButton(
                            label = stringResource(R.string.onboarding_finish),
                            highlighted = false,
                            onClick = { close() },
                        )
                    }

                    RemapActionButton(
                        label = if (isLearningKey) {
                            stringResource(R.string.remote_remap_learning_wait)
                        } else {
                            stringResource(R.string.remote_remap_detect_key)
                        },
                        highlighted = isLearningKey,
                        onClick = {
                            if (isAccessibilityEnabled) {
                                isLearningKey = !isLearningKey
                            } else {
                                showAccessibilityDisclosure = true
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(detectFocusRequester),
                    )

                    if (savedMappings.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.remote_remap_keys_header),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = scheme.onSurfaceVariant,
                        )
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 4.dp),
                        ) {
                            items(savedMappings, key = { it.storageKey }) { item ->
                                RemapSelectableRow(
                                    title = item.label,
                                    badge = "●",
                                    selected = false,
                                    onClick = {
                                        detectedKey = DetectedRemoteKey(
                                            keyCode = item.keyCode,
                                            scanCode = item.scanCode,
                                            label = item.label,
                                        )
                                    },
                                )
                            }
                        }
                    } else {
                        Box(modifier = Modifier.weight(1f))
                    }
                } else {
                    // PASSO 2: Tecla detetada -> Escolher o que fazer com ela
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeKey.label,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontFamily = scheme.headlineFont,
                                    fontWeight = FontWeight.ExtraBold,
                                ),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.remote_remap_detected_hint),
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont),
                                color = scheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Visible,
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RemapActionButton(
                                label = stringResource(R.string.onboarding_back),
                                highlighted = false,
                                onClick = { detectedKey = null },
                            )
                            RemapActionButton(
                                label = stringResource(R.string.onboarding_finish),
                                highlighted = false,
                                onClick = { close() },
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val singleMark = if (activeMap.singleAction != RemoteKeyAction.Default) " •" else ""
                        val doubleMark = if (activeMap.doubleAction != RemoteKeyAction.Default) " •" else ""
                        val longMark = if (activeMap.longAction != RemoteKeyAction.Default) " •" else ""
                        RemapActionButton(
                            label = stringResource(R.string.remote_remap_gesture_single) + singleMark,
                            highlighted = gestureSlot == RemapGestureSlot.SINGLE,
                            onClick = { gestureSlot = RemapGestureSlot.SINGLE },
                        )
                        RemapActionButton(
                            label = stringResource(R.string.remote_remap_gesture_double) + doubleMark,
                            highlighted = gestureSlot == RemapGestureSlot.DOUBLE,
                            onClick = { gestureSlot = RemapGestureSlot.DOUBLE },
                        )
                        RemapActionButton(
                            label = stringResource(R.string.remote_remap_gesture_long) + longMark,
                            highlighted = gestureSlot == RemapGestureSlot.LONG,
                            onClick = { gestureSlot = RemapGestureSlot.LONG },
                        )
                    }

                    val activeAction = when (gestureSlot) {
                        RemapGestureSlot.SINGLE -> activeMap.singleAction
                        RemapGestureSlot.DOUBLE -> activeMap.doubleAction
                        RemapGestureSlot.LONG -> activeMap.longAction
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        items(allActions, key = { it.first.rawValue }) { (action, label) ->
                            RemapSelectableRow(
                                title = label,
                                badge = if (activeAction == action) "✓" else null,
                                selected = activeAction == action,
                                onClick = {
                                    val updated = when (gestureSlot) {
                                        RemapGestureSlot.SINGLE -> activeMap.copy(singleAction = action)
                                        RemapGestureSlot.DOUBLE -> activeMap.copy(doubleAction = action)
                                        RemapGestureSlot.LONG -> activeMap.copy(longAction = action)
                                    }
                                    RemoteRemapStore.saveMapping(context, updated)
                                    savedMappings = RemoteRemapStore.loadAll(context)
                                },
                                modifier = if (action == RemoteKeyAction.Default) {
                                    Modifier.focusRequester(actionsFocusRequester)
                                } else {
                                    Modifier
                                },
                            )
                        }
                    }
                }
            }
    }

    when {
        scheme.profile.isMaterial -> {
            PureGSideSheet(
                title = "",
                onDismiss = {
                    if (isLearningKey) {
                        isLearningKey = false
                    } else {
                        close()
                    }
                },
                fillMaxSafeHeight = true,
                onClosedFocusRequester = onClosedFocusRequester,
            ) {
                remapColumn()
            }
        }

        scheme.profile.isGlass -> {
            // Lote 2B — Glass (Apple tvOS): cartão flutuante à direita; BACK cancela a captação de tecla antes de sair.
            GlassOverlayCardShell(
                title = "",
                onDismiss = { close() },
                fillMaxSafeHeight = true,
                onClosedFocusRequester = onClosedFocusRequester,
                onBack = {
                    if (isLearningKey) {
                        isLearningKey = false
                    } else {
                        close()
                    }
                },
            ) { remapColumn() }
        }

        scheme.profile.isNothing -> {
            // Lote 2B — Nothing (Dot-Matrix Modular): side-sheet técnico à direita;
            // BACK cancela a captação de tecla antes de sair (política idêntica à do Glass).
            NothingOverlayCardShell(
                title = "",
                onDismiss = { close() },
                fillMaxSafeHeight = true,
                onClosedFocusRequester = onClosedFocusRequester,
                onBack = {
                    if (isLearningKey) {
                        isLearningKey = false
                    } else {
                        close()
                    }
                },
            ) { remapColumn() }
        }

        else -> {
            Dialog(
                onDismissRequest = {
                    if (isLearningKey) {
                        isLearningKey = false
                    } else {
                        onDismiss()
                    }
                },
                properties = DialogProperties(usePlatformDefaultWidth = false),
            ) {
                BackHandler(enabled = isLearningKey) {
                    isLearningKey = false
                }
                val dialogScheme = LocalPureGVisualScheme.current
                val dialogShape = RoundedCornerShape(dialogScheme.cardRadius)
                Box(
                    modifier = Modifier.padding(horizontal = 48.dp, vertical = 27.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    PureGGlassDialogSurface(
                        shape = dialogShape,
                        cornerRadius = dialogScheme.cardRadius,
                        fallbackContainerColor = dialogScheme.sheetSurface,
                        modifier = Modifier.widthIn(max = 780.dp).fillMaxWidth().fillMaxHeight(),
                    ) {
                        remapColumn()
                    }
                }
            }
        }
    }

    if (showAccessibilityDisclosure) {
        AccessibilityDisclosureDialog(
            onClosedFocusRequester = detectFocusRequester,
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
private fun RemapSelectableRow(
    title: String,
    badge: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val shape = RoundedCornerShape(scheme.cardRadius)
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = when {
                selected && scheme.profile.isMaterial -> scheme.surfaceContainerHigh
                selected -> scheme.itemSelectedBg
                scheme.profile.isMaterial -> androidx.compose.ui.graphics.Color.Transparent
                else -> scheme.itemNormalBg
            },
            focusedContainerColor = scheme.itemFocusedBg,
            contentColor = if (selected) scheme.itemSelectedText else scheme.onSurface,
            focusedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                BorderStroke(
                    if (selected) scheme.selectedBorderWidth else 1.dp,
                    if (selected) scheme.itemSelectedBorder else scheme.itemNormalBorder,
                ),
                shape = shape,
            ),
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 13.sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (badge != null) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
        }
    }
}

@Composable
private fun RemapActionButton(
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val shape = RoundedCornerShape(scheme.pillRadius)
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = when {
                highlighted && scheme.profile.isMaterial -> scheme.surfaceContainerHigh
                highlighted -> scheme.itemSelectedBg
                scheme.profile.isMaterial -> androidx.compose.ui.graphics.Color.Transparent
                else -> scheme.itemNormalBg
            },
            focusedContainerColor = scheme.itemFocusedBg,
            contentColor = if (highlighted) scheme.itemSelectedText else scheme.onSurface,
            focusedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                BorderStroke(
                    width = if (highlighted) scheme.selectedBorderWidth else 1.dp,
                    color = if (highlighted) scheme.itemSelectedBorder else scheme.itemNormalBorder,
                ),
                shape = shape,
            ),
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
        ),
        modifier = modifier,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
