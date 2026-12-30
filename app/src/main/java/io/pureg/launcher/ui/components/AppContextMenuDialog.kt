package io.pureg.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.ui.glass.PureGSideSheet
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGVisualScheme
import io.pureg.launcher.ui.themes.glass.GlassAppContextMenuSheet
import io.pureg.launcher.ui.themes.nothing.NothingAppContextMenuSheet
import kotlinx.coroutines.delay

/**
 * Painel lateral de opções da aplicação aberto ao manter premido OK (ou premir Menu),
 * transposto do Stitch (`03._in_cio_menu_contextual`) em `PureGSideSheet` à direita
 * deixando o ecrã Início/Aplicações visível à esquerda e dispensável com a tecla BACK.
 */
@Composable
fun AppContextMenuDialog(
    app: InstalledApp,
    currentFolderName: String? = null,
    onDismiss: () -> Unit,
    onOpenApp: () -> Unit = {},
    onToggleFavorite: () -> Unit,
    onMove: () -> Unit,
    onMoveToFolder: () -> Unit,
    onToggleHidden: () -> Unit,
    onOpenAppInfo: () -> Unit = {},
    onUninstall: () -> Unit,
    showMoveAction: Boolean = true,
    onClosedFocusRequester: FocusRequester? = null,
) {
    val firstActionFocusRequester = remember(app.packageName) { FocusRequester() }
    val confirmKeyGuard = remember(app.packageName) { DpadConfirmKeyGuard() }
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive

    if (scheme.profile.isGlass) {
        // Lote 1 — Glass (Apple tvOS): painel flutuante à direita com *White Focus Pill*.
        GlassAppContextMenuSheet(
            app = app,
            currentFolderName = currentFolderName,
            confirmKeyGuard = confirmKeyGuard,
            onDismiss = onDismiss,
            onOpenApp = onOpenApp,
            onToggleFavorite = onToggleFavorite,
            onMove = onMove,
            onMoveToFolder = onMoveToFolder,
            onToggleHidden = onToggleHidden,
            onOpenAppInfo = onOpenAppInfo,
            onUninstall = onUninstall,
            showMoveAction = showMoveAction,
            onClosedFocusRequester = onClosedFocusRequester,
        )
        return
    }

    if (scheme.profile.isNothing) {
        // Lote 1 — Nothing (Dot-Matrix Modular): painel técnico `12.dp` com ações em letra
        // dot-matrix MAIÚSCULAS e foco invertido monocromático + ponto `#D71921`.
        NothingAppContextMenuSheet(
            app = app,
            currentFolderName = currentFolderName,
            confirmKeyGuard = confirmKeyGuard,
            onDismiss = onDismiss,
            onOpenApp = onOpenApp,
            onToggleFavorite = onToggleFavorite,
            onMove = onMove,
            onMoveToFolder = onMoveToFolder,
            onToggleHidden = onToggleHidden,
            onOpenAppInfo = onOpenAppInfo,
            onUninstall = onUninstall,
            showMoveAction = showMoveAction,
            onClosedFocusRequester = onClosedFocusRequester,
        )
        return
    }

    LaunchedEffect(app.packageName) {
        delay(60)
        runCatching { firstActionFocusRequester.requestFocus() }
    }

    // Material (ideia3 · Menu Flutuante Compacto): popover centrado (320.dp, radius 24.dp, padding 12.dp)
    // apenas com rótulos essenciais e zero descrições redundantes — ultra-rápido em 2 GB RAM.
    fun dismissAndRestoreFocus() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }

    BackHandler { dismissAndRestoreFocus() }

    val popoverShape = RoundedCornerShape(24.dp)
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { dismissAndRestoreFocus() },
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 48.dp, vertical = 27.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .width(320.dp)
                    .heightIn(max = 470.dp)
                    .background(scheme.sheetSurface, popoverShape)
                    .padding(12.dp)
                    .onPreviewKeyEvent(confirmKeyGuard::onPreviewKeyEvent),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.headlineFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                    ),
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Visible,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
                val menuListState = rememberLazyListState()
                LazyColumn(
                    state = menuListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    item(key = "ctx_open") {
                        AppContextMenuActionRow(
                            title = stringResource(R.string.app_menu_open),
                            subtitle = "",
                            iconVector = Icons.Rounded.PlayArrow,
                            accentColor = scheme.primary,
                            scheme = scheme,
                            ultraLight = ultraLight,
                            onClick = onOpenApp,
                            modifier = Modifier.focusRequester(firstActionFocusRequester),
                        )
                    }
                    item(key = "ctx_favorite") {
                        AppContextMenuActionRow(
                            title = if (app.isFavorite) {
                                stringResource(R.string.app_menu_remove_favorite)
                            } else {
                                stringResource(R.string.app_menu_add_favorite)
                            },
                            subtitle = "",
                            iconVector = Icons.Rounded.Star,
                            accentColor = scheme.secondary,
                            scheme = scheme,
                            ultraLight = ultraLight,
                            onClick = onToggleFavorite,
                        )
                    }
                    if (showMoveAction) {
                        item(key = "ctx_move") {
                            AppContextMenuActionRow(
                                title = stringResource(R.string.app_menu_move),
                                subtitle = "",
                                iconRes = R.drawable.ic_move,
                                accentColor = scheme.primary,
                                scheme = scheme,
                                ultraLight = ultraLight,
                                onClick = onMove,
                            )
                        }
                    }
                    if (!app.isHidden) {
                        item(key = "ctx_folder") {
                            AppContextMenuActionRow(
                                title = stringResource(R.string.app_menu_move_to_folder),
                                subtitle = "",
                                iconRes = R.drawable.ic_folder,
                                accentColor = scheme.primary,
                                scheme = scheme,
                                ultraLight = ultraLight,
                                onClick = onMoveToFolder,
                            )
                        }
                    }
                    item(key = "ctx_hidden") {
                        AppContextMenuActionRow(
                            title = if (app.isHidden) {
                                stringResource(R.string.app_menu_unhide)
                            } else {
                                stringResource(R.string.app_menu_hide)
                            },
                            subtitle = "",
                            iconRes = R.drawable.ic_visibility_off,
                            accentColor = scheme.tertiary,
                            scheme = scheme,
                            ultraLight = ultraLight,
                            onClick = onToggleHidden,
                        )
                    }
                    item(key = "ctx_info") {
                        AppContextMenuActionRow(
                            title = stringResource(R.string.app_menu_info),
                            subtitle = "",
                            iconVector = Icons.Rounded.Settings,
                            accentColor = scheme.onSurfaceVariant,
                            scheme = scheme,
                            ultraLight = ultraLight,
                            onClick = onOpenAppInfo,
                        )
                    }
                    item(key = "ctx_uninstall") {
                        AppContextMenuActionRow(
                            title = stringResource(R.string.app_menu_uninstall),
                            subtitle = "",
                            iconVector = Icons.Rounded.Delete,
                            accentColor = scheme.error,
                            scheme = scheme,
                            ultraLight = ultraLight,
                            onClick = onUninstall,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppContextMenuActionRow(
    title: String,
    subtitle: String,
    accentColor: Color,
    scheme: PureGVisualScheme,
    ultraLight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null,
    iconVector: ImageVector? = null,
) {
    var isFocused by remember { mutableStateOf(false) }
    val rowRadius = if (scheme.profile.isGlass) 16.dp else scheme.chipRadius
    val rowShape = RoundedCornerShape(rowRadius)
    val fg = if (isFocused) scheme.itemFocusedText else scheme.onSurface
    val mutedFg = if (isFocused) scheme.focusSubtext else scheme.onSurfaceVariant

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (scheme.profile.isMaterial) 42.dp else 52.dp)
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = rowShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (scheme.profile.isMaterial) Color.Transparent else scheme.itemNormalBg,
            contentColor = scheme.onSurface,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = rowShape,
            ),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else scheme.focusScaleLine,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = if (scheme.profile.isMaterial) 6.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(if (scheme.profile.isMaterial) 30.dp else 36.dp)
                    .background(
                        color = if (isFocused) scheme.itemFocusedText.copy(alpha = 0.16f) else accentColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                val iconTint = if (isFocused) scheme.itemFocusedText else accentColor
                when {
                    iconRes != null -> Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp),
                    )

                    iconVector != null -> Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.headlineFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    ),
                    color = fg,
                    maxLines = 2,
                    overflow = TextOverflow.Visible,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = scheme.bodyFont,
                            fontSize = 14.sp,
                        ),
                        color = mutedFg,
                        maxLines = 2,
                        overflow = TextOverflow.Visible,
                    )
                }
            }
        }
    }
}
