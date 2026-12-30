package io.pureg.launcher.ui.themes.material

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import io.pureg.launcher.ui.components.DpadConfirmKeyGuard
import io.pureg.launcher.ui.components.verticalFadingEdges
import io.pureg.launcher.ui.glass.PureGSideSheet
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Lote 1 — Info da App Material como gaveta lateral direita tonal (16dp, foco inicial
 * no primeiro item acionável, sem botão Fechar proeminente — BACK fecha).
 * Usada apenas pelo tema Material; Glass/Nothing mantêm o diálogo existente.
 */
@Composable
fun MaterialAppInfoSheet(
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
    val scheme = LocalPureGVisualScheme.current
    val firstFocus = remember(app.packageName) { FocusRequester() }
    val confirmKeyGuard = remember(app.packageName) { DpadConfirmKeyGuard() }
    var confirmingUninstall by remember(app.packageName) { mutableStateOf(false) }

    LaunchedEffect(app.packageName, confirmingUninstall) {
        runCatching { firstFocus.requestFocus() }
    }

    val handleDismissOrBack = {
        if (confirmingUninstall) {
            confirmingUninstall = false
        } else {
            onDismiss()
        }
    }

    BackHandler(enabled = confirmingUninstall) {
        confirmingUninstall = false
    }

    PureGSideSheet(
        title = app.label,
        subtitle = app.packageName,
        onDismiss = handleDismissOrBack,
        width = 416.dp,
        fillMaxSafeHeight = true,
        onClosedFocusRequester = if (confirmingUninstall) null else onClosedFocusRequester,
    ) {
        val ultraLight = LocalPerformanceProfile.current.ultraLightActive
        val infoScrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onPreviewKeyEvent(confirmKeyGuard::onPreviewKeyEvent)
                .verticalFadingEdges(
                    topHeight = if (infoScrollState.canScrollBackward) 12.dp else 0.dp,
                    bottomHeight = if (infoScrollState.canScrollForward) 16.dp else 0.dp,
                    enabled = !ultraLight,
                )
                .verticalScroll(infoScrollState)
                .padding(horizontal = 6.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!versionName.isNullOrBlank()) {
                Text(
                    text = "${stringResource(R.string.app_info_version_label)}: $versionName",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = scheme.bodyFont,
                        fontSize = 14.sp,
                    ),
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
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    text = stringResource(R.string.app_info_uninstall_confirm_desc),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont, fontSize = 14.sp),
                    color = scheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Visible,
                )
                MaterialInfoActionRow(
                    title = stringResource(R.string.app_info_uninstall),
                    subtitle = app.packageName,
                    icon = { tint -> Icon(Icons.Rounded.Delete, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) },
                    accent = scheme.error,
                    onClick = onUninstallConfirmed,
                    modifier = Modifier.focusRequester(firstFocus),
                )
                MaterialInfoActionRow(
                    title = stringResource(R.string.app_menu_close),
                    subtitle = app.label,
                    icon = { tint -> Icon(Icons.Rounded.Close, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) },
                    accent = scheme.onSurfaceVariant,
                    onClick = { confirmingUninstall = false },
                )
            } else {
                MaterialInfoActionRow(
                    title = stringResource(R.string.app_info_open),
                    subtitle = stringResource(R.string.app_menu_open_desc, app.label),
                    icon = { tint -> Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) },
                    accent = scheme.primary,
                    onClick = onOpenApp,
                    modifier = Modifier.focusRequester(firstFocus),
                )
                MaterialInfoActionRow(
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
                MaterialInfoActionRow(
                    title = if (app.isHidden) {
                        stringResource(R.string.app_info_unhide)
                    } else {
                        stringResource(R.string.app_info_hide)
                    },
                    subtitle = "",
                    icon = { tint -> Icon(painter = painterResource(R.drawable.ic_visibility_off), contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) },
                    accent = scheme.tertiary,
                    onClick = onToggleHidden,
                )
                MaterialInfoActionRow(
                    title = stringResource(R.string.app_info_system),
                    subtitle = stringResource(R.string.app_menu_info_desc),
                    icon = { tint -> Icon(Icons.Rounded.Settings, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) },
                    accent = scheme.onSurfaceVariant,
                    onClick = onOpenSystemInfo,
                )
                if (!app.isSystemApp) {
                    MaterialInfoActionRow(
                        title = stringResource(R.string.app_info_uninstall),
                        subtitle = app.packageName,
                        icon = { tint -> Icon(Icons.Rounded.Delete, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) },
                        accent = scheme.error,
                        onClick = { confirmingUninstall = true },
                    )
                }
            }
        }
    }
}

@Composable
private fun MaterialInfoActionRow(
    title: String,
    subtitle: String,
    icon: @Composable (Color) -> Unit,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(scheme.chipRadius)
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = scheme.onSurface,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = if (ultraLight) 1.0f else scheme.focusScale),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(
                        color = if (isFocused) scheme.itemFocusedText.copy(alpha = 0.16f) else accent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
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
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont, fontSize = 14.sp),
                        color = if (isFocused) scheme.itemFocusedText.copy(alpha = 0.85f) else scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Visible,
                    )
                }
            }
        }
    }
}
