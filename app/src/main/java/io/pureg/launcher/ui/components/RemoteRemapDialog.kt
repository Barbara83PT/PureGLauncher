package io.pureg.launcher.ui.components

import android.view.KeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGTokens

private data class PresetRemoteKey(
    val keyCode: Int,
    val label: String,
    val scanCode: Int = 0,
)

private enum class RemapGestureSlot {
    SINGLE,
    DOUBLE,
    LONG,
}

/**
 * Diálogo interativo 100% navegável por D-pad para remapear teclas do comando
 * (TVs e boxes Android TV / Google TV, incluindo ★ Favorito, teclas coloridas e 4 atalhos de streaming).
 */
@Composable
fun RemoteRemapDialog(
    installedApps: List<InstalledApp>,
    isAccessibilityEnabled: Boolean,
    onOpenAccessibilitySettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val firstFocusRequester = remember { FocusRequester() }

    val keyStarLabel = stringResource(R.string.remote_remap_key_star)
    val keyTvInputLabel = stringResource(R.string.remote_remap_key_tv_input)
    val keyMenuLabel = stringResource(R.string.remote_remap_key_menu)
    val keyGuideLabel = stringResource(R.string.remote_remap_key_guide)
    val keyMuteLabel = stringResource(R.string.remote_remap_key_mute)
    val keyRedLabel = stringResource(R.string.remote_remap_key_red)
    val keyGreenLabel = stringResource(R.string.remote_remap_key_green)
    val keyYellowLabel = stringResource(R.string.remote_remap_key_yellow)
    val keyBlueLabel = stringResource(R.string.remote_remap_key_blue)
    val keyStream1Label = stringResource(R.string.remote_remap_key_stream_1)
    val keyStream2Label = stringResource(R.string.remote_remap_key_stream_2)
    val keyStream3Label = stringResource(R.string.remote_remap_key_stream_3)
    val keyStream4Label = stringResource(R.string.remote_remap_key_stream_4)

    val defaultKeys = remember(
        keyStarLabel, keyTvInputLabel, keyMenuLabel, keyGuideLabel, keyMuteLabel,
        keyRedLabel, keyGreenLabel, keyYellowLabel, keyBlueLabel,
        keyStream1Label, keyStream2Label, keyStream3Label, keyStream4Label,
    ) {
        listOf(
            PresetRemoteKey(KeyEvent.KEYCODE_BOOKMARK, keyStarLabel),
            PresetRemoteKey(KeyEvent.KEYCODE_BUTTON_1, keyStream1Label),
            PresetRemoteKey(KeyEvent.KEYCODE_BUTTON_2, keyStream2Label),
            PresetRemoteKey(KeyEvent.KEYCODE_BUTTON_3, keyStream3Label),
            PresetRemoteKey(KeyEvent.KEYCODE_BUTTON_4, keyStream4Label),
            PresetRemoteKey(KeyEvent.KEYCODE_TV_INPUT, keyTvInputLabel),
            PresetRemoteKey(KeyEvent.KEYCODE_MENU, keyMenuLabel),
            PresetRemoteKey(KeyEvent.KEYCODE_GUIDE, keyGuideLabel),
            PresetRemoteKey(KeyEvent.KEYCODE_VOLUME_MUTE, keyMuteLabel),
            PresetRemoteKey(KeyEvent.KEYCODE_PROG_RED, keyRedLabel),
            PresetRemoteKey(KeyEvent.KEYCODE_PROG_GREEN, keyGreenLabel),
            PresetRemoteKey(KeyEvent.KEYCODE_PROG_YELLOW, keyYellowLabel),
            PresetRemoteKey(KeyEvent.KEYCODE_PROG_BLUE, keyBlueLabel),
        )
    }

    var savedMappings by remember { mutableStateOf(RemoteRemapStore.loadAll(context)) }
    var selectedKey by remember { mutableStateOf(defaultKeys.first()) }
    var isLearningKey by remember { mutableStateOf(false) }
    var gestureSlot by remember { mutableStateOf(RemapGestureSlot.SINGLE) }

    val allKeys = remember(defaultKeys, savedMappings) {
        val knownCodes = defaultKeys.map { it.keyCode }.toSet()
        val extraLearned = savedMappings
            .filter { it.keyCode !in knownCodes }
            .map { PresetRemoteKey(it.keyCode, it.label, it.scanCode) }
        defaultKeys + extraLearned
    }

    val currentMapping = remember(selectedKey, savedMappings) {
        savedMappings.firstOrNull {
            (selectedKey.keyCode != KeyEvent.KEYCODE_UNKNOWN && it.keyCode == selectedKey.keyCode) ||
                (selectedKey.scanCode > 0 && it.scanCode == selectedKey.scanCode)
        } ?: RemoteKeyMapping(
            keyCode = selectedKey.keyCode,
            scanCode = selectedKey.scanCode,
            label = selectedKey.label,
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
            .take(40)
            .map { RemoteKeyAction.LaunchApp(it.packageName) to "$actAppPrefix ${it.label}" }
    }

    val allActions = remember(builtInActions, appActions) { builtInActions + appActions }

    LaunchedEffect(Unit) {
        runCatching { firstFocusRequester.requestFocus() }
    }

    DisposableEffect(isLearningKey) {
        if (isLearningKey) {
            PureGHomeAccessibilityService.setKeyLearningCallback { keyCode, scanCode ->
                val pretty = if (keyCode == KeyEvent.KEYCODE_BOOKMARK) {
                    keyStarLabel
                } else if (keyCode != KeyEvent.KEYCODE_UNKNOWN) {
                    KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
                } else {
                    "Scan #$scanCode"
                }
                selectedKey = PresetRemoteKey(keyCode = keyCode, label = pretty, scanCode = scanCode)
                isLearningKey = false
            }
        } else {
            PureGHomeAccessibilityService.setKeyLearningCallback(null)
        }
        onDispose { PureGHomeAccessibilityService.setKeyLearningCallback(null) }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xEE090C11))
                .padding(horizontal = 36.dp, vertical = 28.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(24.dp))
                    .background(PureGColors.SurfaceLow)
                    .border(BorderStroke(1.dp, PureGColors.BorderSubtle), RoundedCornerShape(24.dp))
                    .padding(24.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                // Coluna 1: Imagem do Comando Real PureG + botão Detetar
                Column(
                    modifier = Modifier
                        .width(220.dp)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_pureg_remote_real),
                        contentDescription = stringResource(R.string.settings_remote_remap_title),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp)),
                    )

                    Spacer(modifier = Modifier.height(12.dp))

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
                                onOpenAccessibilitySettings()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(firstFocusRequester),
                    )
                }

                // Coluna 2: Lista de teclas alteráveis do comando
                Column(
                    modifier = Modifier
                        .width(260.dp)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.remote_remap_keys_header),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        items(allKeys, key = { "${it.keyCode}_${it.scanCode}" }) { keyItem ->
                            val isSelected = selectedKey.keyCode == keyItem.keyCode &&
                                selectedKey.scanCode == keyItem.scanCode
                            val mapped = savedMappings.any {
                                (keyItem.keyCode != KeyEvent.KEYCODE_UNKNOWN && it.keyCode == keyItem.keyCode) ||
                                    (keyItem.scanCode > 0 && it.scanCode == keyItem.scanCode)
                            }
                            RemapSelectableRow(
                                title = keyItem.label,
                                badge = if (mapped) "●" else null,
                                selected = isSelected,
                                onClick = { selectedKey = keyItem },
                            )
                        }
                    }
                }

                // Coluna 3: Escolher gesto (Toque Simples / Duplo Toque / Pressão Longa) e Ação
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedKey.label,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (!isAccessibilityEnabled) {
                                    stringResource(R.string.remote_remap_need_accessibility)
                                } else {
                                    "keyCode=${selectedKey.keyCode}" +
                                        if (selectedKey.scanCode > 0) " · scan=${selectedKey.scanCode}" else ""
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = if (!isAccessibilityEnabled) PureGTokens.BrandCoral else PureGTokens.BrandCyan,
                            )
                        }

                        RemapActionButton(
                            label = stringResource(R.string.onboarding_finish),
                            highlighted = false,
                            onClick = onDismiss,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RemapActionButton(
                            label = stringResource(R.string.remote_remap_gesture_single),
                            highlighted = gestureSlot == RemapGestureSlot.SINGLE,
                            onClick = { gestureSlot = RemapGestureSlot.SINGLE },
                        )
                        RemapActionButton(
                            label = stringResource(R.string.remote_remap_gesture_double),
                            highlighted = gestureSlot == RemapGestureSlot.DOUBLE,
                            onClick = { gestureSlot = RemapGestureSlot.DOUBLE },
                        )
                        RemapActionButton(
                            label = stringResource(R.string.remote_remap_gesture_long),
                            highlighted = gestureSlot == RemapGestureSlot.LONG,
                            onClick = { gestureSlot = RemapGestureSlot.LONG },
                        )
                    }

                    val activeAction = when (gestureSlot) {
                        RemapGestureSlot.SINGLE -> currentMapping.singleAction
                        RemapGestureSlot.DOUBLE -> currentMapping.doubleAction
                        RemapGestureSlot.LONG -> currentMapping.longAction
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
                                        RemapGestureSlot.SINGLE -> currentMapping.copy(singleAction = action)
                                        RemapGestureSlot.DOUBLE -> currentMapping.copy(doubleAction = action)
                                        RemapGestureSlot.LONG -> currentMapping.copy(longAction = action)
                                    }
                                    RemoteRemapStore.saveMapping(context, updated)
                                    savedMappings = RemoteRemapStore.loadAll(context)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RemapSelectableRow(
    title: String,
    badge: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (selected) PureGColors.SurfaceSelected else PureGColors.SurfaceContainer,
            focusedContainerColor = PureGColors.SurfaceFocused,
            contentColor = PureGColors.OnSurface,
            focusedContentColor = PureGColors.OnPrimary,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                BorderStroke(1.dp, if (selected) PureGColors.BorderSelected else PureGColors.BorderSubtle),
            ),
            focusedBorder = Border(BorderStroke(2.dp, PureGColors.BorderFocused), shape = shape),
        ),
        modifier = Modifier.fillMaxWidth(),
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
                    color = PureGTokens.BrandCyan,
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
    val shape = RoundedCornerShape(999.dp)
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (highlighted) PureGColors.SurfaceSelected else PureGColors.SurfaceContainer,
            focusedContainerColor = PureGColors.SurfaceFocused,
            contentColor = PureGColors.OnSurface,
            focusedContentColor = PureGColors.OnPrimary,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                BorderStroke(1.dp, if (highlighted) PureGTokens.BrandPink else PureGColors.BorderSubtle),
            ),
            focusedBorder = Border(BorderStroke(2.dp, PureGColors.BorderFocused), shape = shape),
        ),
        modifier = modifier,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
