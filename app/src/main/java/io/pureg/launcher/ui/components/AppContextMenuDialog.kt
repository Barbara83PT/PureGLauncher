package io.pureg.launcher.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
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
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.glass.PureGTvDialog
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGVisualScheme
import kotlinx.coroutines.delay

/**
 * Modal de opções da aplicação aberto ao manter premido OK (ou premir Menu).
 * Contém: Abrir, Favoritos, Mover, Mover para pasta, Info da app, Ocultar/Mostrar e Desinstalar.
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
    fun close() {
        onDismiss()
        runCatching { onClosedFocusRequester?.requestFocus() }
    }
    val firstActionFocusRequester = remember(app.packageName) { FocusRequester() }
    val confirmKeyGuard = remember(app.packageName) { DpadConfirmKeyGuard() }
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive

    LaunchedEffect(app.packageName) {
        delay(60)
        runCatching { firstActionFocusRequester.requestFocus() }
    }

    PureGTvDialog(onDismissRequest = { close() }) {
        PureGGlassDialogSurface(
            shape = RoundedCornerShape(scheme.cardRadius),
            cornerRadius = scheme.cardRadius,
            fallbackContainerColor = scheme.sheetSurface,
            modifier = Modifier
                .widthIn(min = 400.dp, max = 540.dp)
                .onPreviewKeyEvent(confirmKeyGuard::onPreviewKeyEvent),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = scheme.headlineFont,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Visible,
                    )
                    Text(
                        text = "${stringResource(R.string.app_menu_title)} · ${app.packageName}",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = scheme.bodyFont,
                        ),
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Visible,
                    )
                }

                AppContextMenuActionRow(
                    title = stringResource(R.string.app_menu_open),
                    subtitle = stringResource(R.string.app_menu_open_desc, app.label),
                    iconVector = Icons.Rounded.PlayArrow,
                    accentColor = scheme.primary,
                    scheme = scheme,
                    ultraLight = ultraLight,
                    onClick = onOpenApp,
                    modifier = Modifier.focusRequester(firstActionFocusRequester),
                )

                AppContextMenuActionRow(
                    title = if (app.isFavorite) {
                        stringResource(R.string.app_menu_remove_favorite)
                    } else {
                        stringResource(R.string.app_menu_add_favorite)
                    },
                    subtitle = stringResource(R.string.home_favorites_title),
                    iconVector = Icons.Rounded.Star,
                    accentColor = scheme.secondary,
                    scheme = scheme,
                    ultraLight = ultraLight,
                    onClick = onToggleFavorite,
                )

                if (showMoveAction) {
                    AppContextMenuActionRow(
                        title = stringResource(R.string.app_menu_move),
                        subtitle = stringResource(R.string.app_menu_move_desc),
                        iconRes = R.drawable.ic_move,
                        accentColor = scheme.primary,
                        scheme = scheme,
                        ultraLight = ultraLight,
                        onClick = onMove,
                    )
                }

                if (!app.isHidden) {
                    AppContextMenuActionRow(
                        title = stringResource(R.string.app_menu_move_to_folder),
                        subtitle = if (!currentFolderName.isNullOrBlank()) {
                            stringResource(R.string.app_menu_current_folder_format, currentFolderName)
                        } else {
                            stringResource(R.string.app_menu_move_to_folder_desc)
                        },
                        iconRes = R.drawable.ic_folder,
                        accentColor = scheme.primary,
                        scheme = scheme,
                        ultraLight = ultraLight,
                        onClick = onMoveToFolder,
                    )
                }

                AppContextMenuActionRow(
                    title = if (app.isHidden) {
                        stringResource(R.string.app_menu_unhide)
                    } else {
                        stringResource(R.string.app_menu_hide)
                    },
                    subtitle = stringResource(R.string.apps_tab_hidden),
                    iconRes = R.drawable.ic_visibility_off,
                    accentColor = scheme.tertiary,
                    scheme = scheme,
                    ultraLight = ultraLight,
                    onClick = onToggleHidden,
                )

                AppContextMenuActionRow(
                    title = stringResource(R.string.app_menu_info),
                    subtitle = stringResource(R.string.app_menu_info_desc),
                    iconVector = Icons.Rounded.Settings,
                    accentColor = scheme.onSurfaceVariant,
                    scheme = scheme,
                    ultraLight = ultraLight,
                    onClick = onOpenAppInfo,
                )

                AppContextMenuActionRow(
                    title = stringResource(R.string.app_menu_uninstall),
                    subtitle = app.packageName,
                    iconVector = Icons.Rounded.Delete,
                    accentColor = scheme.error,
                    scheme = scheme,
                    ultraLight = ultraLight,
                    onClick = onUninstall,
                )

                AppContextMenuActionRow(
                    title = stringResource(R.string.app_menu_close),
                    subtitle = app.label,
                    iconVector = Icons.Rounded.Close,
                    accentColor = scheme.onSurfaceVariant,
                    scheme = scheme,
                    ultraLight = ultraLight,
                    onClick = { close() },
                )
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
    val rowShape = RoundedCornerShape(scheme.cardRadius)
    val fg = if (isFocused) scheme.itemFocusedText else scheme.onSurface
    val mutedFg = if (isFocused) scheme.itemFocusedText.copy(alpha = 0.85f) else scheme.onSurfaceVariant

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = rowShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = scheme.cardSurface,
            contentColor = scheme.onSurface,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, scheme.itemNormalBorder),
                shape = rowShape,
            ),
            focusedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = rowShape,
            ),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(
                        color = if (isFocused) scheme.itemFocusedText.copy(alpha = 0.16f) else accentColor.copy(alpha = 0.16f),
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
                    ),
                    color = fg,
                    maxLines = 2,
                    overflow = TextOverflow.Visible,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = scheme.bodyFont,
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
