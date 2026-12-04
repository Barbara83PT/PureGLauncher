package io.pureg.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.glass.PureGTvDialog
import io.pureg.launcher.ui.theme.PureGColors

/**
 * Modal de opções da aplicação aberto ao manter premido OK (ou premir Menu).
 * Contém as ações: Favoritos, Mover, Esconder ícone e Desinstalar.
 */
@Composable
fun AppContextMenuDialog(
    app: InstalledApp,
    currentFolderName: String? = null,
    onDismiss: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMove: () -> Unit,
    onMoveToFolder: () -> Unit,
    onToggleHidden: () -> Unit,
    onUninstall: () -> Unit,
    showMoveAction: Boolean = true,
) {
    val firstActionFocusRequester = remember(app.packageName) { FocusRequester() }
    val confirmKeyGuard = remember(app.packageName) { DpadConfirmKeyGuard() }

    LaunchedEffect(app.packageName) {
        runCatching { firstActionFocusRequester.requestFocus() }
    }

    PureGTvDialog(onDismissRequest = onDismiss) {
        PureGGlassDialogSurface(
            modifier = Modifier
                .widthIn(min = 380.dp, max = 520.dp)
                .onPreviewKeyEvent(confirmKeyGuard::onPreviewKeyEvent),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleLarge,
                        color = PureGColors.OnBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${stringResource(R.string.app_menu_title)} · ${app.packageName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PureGColors.OnSurfaceMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                PureGActionRowCard(
                    title = if (app.isFavorite) {
                        stringResource(R.string.app_menu_remove_favorite)
                    } else {
                        stringResource(R.string.app_menu_add_favorite)
                    },
                    subtitle = stringResource(R.string.home_favorites_title),
                    iconVector = Icons.Rounded.Star,
                    accentColor = PureGColors.Secondary,
                    onClick = onToggleFavorite,
                    modifier = Modifier.focusRequester(firstActionFocusRequester),
                )

                if (showMoveAction) {
                    PureGActionRowCard(
                        title = stringResource(R.string.app_menu_move),
                        subtitle = stringResource(R.string.app_menu_move_desc),
                        iconRes = R.drawable.ic_move,
                        accentColor = PureGColors.Primary,
                        onClick = onMove,
                    )
                }

                if (!app.isHidden) {
                    PureGActionRowCard(
                        title = stringResource(R.string.app_menu_move_to_folder),
                        subtitle = if (!currentFolderName.isNullOrBlank()) {
                            stringResource(R.string.app_menu_current_folder_format, currentFolderName)
                        } else {
                            stringResource(R.string.app_menu_move_to_folder_desc)
                        },
                        iconRes = R.drawable.ic_folder,
                        accentColor = PureGColors.Primary,
                        onClick = onMoveToFolder,
                    )
                }

                PureGActionRowCard(
                    title = if (app.isHidden) {
                        stringResource(R.string.app_menu_unhide)
                    } else {
                        stringResource(R.string.app_menu_hide)
                    },
                    subtitle = stringResource(R.string.apps_tab_hidden),
                    iconRes = R.drawable.ic_visibility_off,
                    accentColor = PureGColors.Tertiary,
                    onClick = onToggleHidden,
                )

                PureGActionRowCard(
                    title = stringResource(R.string.app_menu_uninstall),
                    subtitle = app.packageName,
                    iconVector = Icons.Rounded.Delete,
                    accentColor = PureGColors.Error,
                    onClick = onUninstall,
                )

                PureGActionRowCard(
                    title = stringResource(R.string.app_menu_close),
                    subtitle = app.label,
                    iconVector = Icons.Rounded.Close,
                    accentColor = PureGColors.OnSurfaceMuted,
                    onClick = onDismiss,
                )
            }
        }
    }
}
