package io.pureg.launcher.ui.components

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
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.glass.PureGTvDialog
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.themes.glass.GlassAppInfoSheet
import io.pureg.launcher.ui.themes.material.MaterialAppInfoSheet
import io.pureg.launcher.ui.themes.nothing.NothingAppInfoSheet

/**
 * Info da App & Desinstalar (Stitch `info_da_app_desinstalar_*`): pacote/versão visíveis
 * quando disponíveis no modelo, ações Abrir/Favorito/Ocultar/Info do sistema e
 * desinstalação com confirmação via `ACTION_DELETE` padrão do sistema (callback).
 * Herda 100% tema/modo ativos.
 */
@Composable
fun AppInfoDialog(
    app: InstalledApp,
    versionName: String? = null,
    onDismiss: () -> Unit,
    onOpenApp: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleHidden: () -> Unit,
    onOpenSystemInfo: () -> Unit,
    onUninstallConfirmed: () -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    fun close() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }
    val scheme = LocalPureGVisualScheme.current
    if (scheme.profile.isMaterial) {
        MaterialAppInfoSheet(
            app = app,
            versionName = versionName,
            onDismiss = onDismiss,
            onOpenApp = onOpenApp,
            onToggleFavorite = onToggleFavorite,
            onToggleHidden = onToggleHidden,
            onOpenSystemInfo = onOpenSystemInfo,
            onUninstallConfirmed = onUninstallConfirmed,
            onClosedFocusRequester = onClosedFocusRequester,
        )
        return
    }
    if (scheme.profile.isGlass) {
        // Lote 1 — Glass (Apple tvOS): painel flutuante à direita com ícone real e linhas tvOS.
        GlassAppInfoSheet(
            app = app,
            versionName = versionName,
            onDismiss = onDismiss,
            onOpenApp = onOpenApp,
            onToggleFavorite = onToggleFavorite,
            onToggleHidden = onToggleHidden,
            onOpenSystemInfo = onOpenSystemInfo,
            onUninstallConfirmed = onUninstallConfirmed,
            onClosedFocusRequester = onClosedFocusRequester,
        )
        return
    }
    if (scheme.profile.isNothing) {
        // Lote 1 — Nothing (Dot-Matrix Modular): painel técnico com resumo à esquerda
        // e ações MAIÚSCULAS à direita (foco invertido monocromático + ponto `#D71921`).
        NothingAppInfoSheet(
            app = app,
            versionName = versionName,
            onDismiss = onDismiss,
            onOpenApp = onOpenApp,
            onToggleFavorite = onToggleFavorite,
            onToggleHidden = onToggleHidden,
            onOpenSystemInfo = onOpenSystemInfo,
            onUninstallConfirmed = onUninstallConfirmed,
            onClosedFocusRequester = onClosedFocusRequester,
        )
        return
    }
    val firstFocus = remember(app.packageName) { FocusRequester() }
    var confirmingUninstall by remember(app.packageName) { mutableStateOf(false) }

    LaunchedEffect(app.packageName, confirmingUninstall) {
        runCatching { firstFocus.requestFocus() }
    }

    PureGTvDialog(
        onDismissRequest = {
            if (confirmingUninstall) confirmingUninstall = false else close()
        },
    ) {
        PureGGlassDialogSurface(
            shape = RoundedCornerShape(scheme.cardRadius),
            cornerRadius = scheme.cardRadius,
            fallbackContainerColor = scheme.sheetSurface,
            modifier = Modifier.widthIn(min = 440.dp, max = 620.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = scheme.headlineFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                    ),
                    color = scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Visible,
                )
                Text(
                    text = stringResource(R.string.app_info_title),
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = scheme.labelFont),
                    color = scheme.primary,
                )
                Text(
                    text = "${stringResource(R.string.app_info_package_label)}: ${app.packageName}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont, fontSize = 13.sp),
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Visible,
                )
                if (!versionName.isNullOrBlank()) {
                    Text(
                        text = "${stringResource(R.string.app_info_version_label)}: $versionName",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont, fontSize = 13.sp),
                        color = scheme.onSurfaceVariant,
                    )
                }

                if (confirmingUninstall) {
                    Text(
                        text = stringResource(R.string.app_info_uninstall_confirm_title, app.label),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = scheme.headlineFont,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Visible,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    Text(
                        text = stringResource(R.string.app_info_uninstall_confirm_desc),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont, fontSize = 14.sp),
                        color = scheme.onSurfaceVariant,
                        maxLines = 4,
                        overflow = TextOverflow.Visible,
                    )
                    AppInfoActionRow(
                        title = stringResource(R.string.app_info_uninstall),
                        subtitle = app.packageName,
                        icon = { tint -> Icon(Icons.Rounded.Delete, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) },
                        accent = scheme.error,
                        first = true,
                        onClick = onUninstallConfirmed,
                        modifier = Modifier.focusRequester(firstFocus),
                    )
                    AppInfoActionRow(
                        title = stringResource(R.string.app_menu_close),
                        subtitle = app.label,
                        icon = { tint -> Icon(Icons.Rounded.Close, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) },
                        accent = scheme.onSurfaceVariant,
                        onClick = { confirmingUninstall = false },
                    )
                } else {
                    AppInfoActionRow(
                        title = stringResource(R.string.app_info_open),
                        subtitle = stringResource(R.string.app_menu_open_desc, app.label),
                        icon = { tint -> Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) },
                        accent = scheme.primary,
                        first = true,
                        onClick = onOpenApp,
                        modifier = Modifier.focusRequester(firstFocus),
                    )
                    AppInfoActionRow(
                        title = if (app.isFavorite) {
                            stringResource(R.string.app_info_favorite_remove)
                        } else {
                            stringResource(R.string.app_info_favorite_add)
                        },
                        subtitle = stringResource(R.string.home_favorites_title),
                        icon = { tint -> Icon(Icons.Rounded.Star, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) },
                        accent = scheme.secondary,
                        onClick = onToggleFavorite,
                    )
                    AppInfoActionRow(
                        title = if (app.isHidden) {
                            stringResource(R.string.app_info_unhide)
                        } else {
                            stringResource(R.string.app_info_hide)
                        },
                        subtitle = "",
                        icon = { tint -> Icon(Icons.Rounded.Close, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) },
                        accent = scheme.tertiary,
                        onClick = onToggleHidden,
                    )
                    AppInfoActionRow(
                        title = stringResource(R.string.app_info_system),
                        subtitle = stringResource(R.string.app_menu_info_desc),
                        icon = { tint -> Icon(Icons.Rounded.Settings, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) },
                        accent = scheme.onSurfaceVariant,
                        onClick = onOpenSystemInfo,
                    )
                    if (!app.isSystemApp) {
                        AppInfoActionRow(
                            title = stringResource(R.string.app_info_uninstall),
                            subtitle = app.packageName,
                            icon = { tint -> Icon(Icons.Rounded.Delete, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) },
                            accent = scheme.error,
                            onClick = { confirmingUninstall = true },
                        )
                    }
                    AppInfoActionRow(
                        title = stringResource(R.string.app_menu_close),
                        subtitle = app.label,
                        icon = { tint -> Icon(Icons.Rounded.Close, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) },
                        accent = scheme.onSurfaceVariant,
                        onClick = { close() },
                    )
                }
            }
        }
    }
}

@Composable
private fun AppInfoActionRow(
    title: String,
    subtitle: String,
    icon: @Composable (androidx.compose.ui.graphics.Color) -> Unit,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    first: Boolean = false,
) {
    val scheme = LocalPureGVisualScheme.current
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = scheme.cardSurface,
            contentColor = scheme.onSurface,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, scheme.itemNormalBorder), shape = shape),
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = scheme.focusScale),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(
                        color = if (isFocused) scheme.itemFocusedText.copy(alpha = 0.16f) else accent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                icon(if (isFocused) scheme.itemFocusedText else accent)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.headlineFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    ),
                    color = if (isFocused) scheme.itemFocusedText else scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Visible,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont, fontSize = 12.sp),
                        color = if (isFocused) scheme.itemFocusedText.copy(alpha = 0.85f) else scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Visible,
                    )
                }
            }
        }
    }
}
