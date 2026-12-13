package io.pureg.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.feature.profiles.NotificationKind
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Centro de Notificações temático (Stitch `notifica_es_atualiza_es_*`) alimentado
 * apenas por estados reais. Dispensar é só para a sessão atual (remember).
 */
@Composable
fun NotificationsCenterDialog(
    kinds: List<NotificationKind>,
    nowPlayingTitle: String?,
    updateVersionTag: String?,
    onOpenKind: (NotificationKind) -> Unit,
    onDismiss: () -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    var dismissed by remember { mutableStateOf<Set<NotificationKind>>(emptySet()) }
    val visible = kinds.filterNot { it in dismissed }
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) { runCatching { firstFocus.requestFocus() } }

    fun close() {
        onDismiss()
        runCatching { onClosedFocusRequester?.requestFocus() }
    }

    BackHandler { close() }

    Dialog(
        onDismissRequest = { close() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false),
    ) {
        Box(modifier = Modifier.padding(horizontal = 48.dp, vertical = 27.dp)) {
            PureGGlassDialogSurface(
                shape = RoundedCornerShape(scheme.cardRadius),
                cornerRadius = scheme.cardRadius,
                fallbackContainerColor = scheme.sheetSurface,
                modifier = Modifier.widthIn(min = 560.dp, max = 860.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.notifications_title),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = scheme.headlineFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                            ),
                            color = scheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Visible,
                            modifier = Modifier.weight(1f),
                        )
                        NotificationsChip(
                            label = stringResource(R.string.notifications_clear_all),
                            onClick = { dismissed = kinds.toSet() },
                        )
                        NotificationsChip(
                            label = stringResource(R.string.app_menu_close),
                            onClick = { close() },
                            modifier = Modifier.focusRequester(firstFocus),
                        )
                    }

                    if (visible.isEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.notifications_empty_title),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = scheme.headlineFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp,
                                ),
                                color = scheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.notifications_empty_desc),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont, fontSize = 14.sp),
                                color = scheme.onSurfaceVariant,
                                maxLines = 4,
                                overflow = TextOverflow.Visible,
                            )
                        }
                    } else {
                        visible.forEach { kind ->
                            val (title, desc) = when (kind) {
                                NotificationKind.NOW_PLAYING -> stringResource(R.string.notifications_nowplaying_title) to
                                    (nowPlayingTitle ?: stringResource(R.string.home_now_playing_title))
                                NotificationKind.CONTINUE_WATCHING_PERMISSION -> stringResource(R.string.notifications_continue_title) to
                                    stringResource(R.string.notifications_continue_desc)
                                NotificationKind.SIMKL_NOT_CONNECTED -> stringResource(R.string.notifications_simkl_title) to
                                    stringResource(R.string.notifications_simkl_not_connected)
                                NotificationKind.ACCESSIBILITY -> stringResource(R.string.notifications_accessibility_title) to
                                    stringResource(R.string.notifications_accessibility_desc)
                                NotificationKind.UPDATE_AVAILABLE -> stringResource(R.string.notifications_update_title) to
                                    (updateVersionTag ?: "")
                                NotificationKind.DEBLOAT_BRIDGE -> stringResource(R.string.notifications_debloat_title) to
                                    stringResource(R.string.notifications_debloat_desc)
                            }
                            NotificationsRow(
                                title = title,
                                description = desc,
                                onOpen = {
                                    close()
                                    onOpenKind(kind)
                                },
                                onDismissKind = { dismissed = dismissed + kind },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationsChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(999.dp)
    Surface(
        onClick = onClick,
        modifier = modifier.onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = scheme.itemNormalBg,
            contentColor = scheme.itemNormalText,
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
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = scheme.labelFont, fontSize = 13.sp),
            color = if (isFocused) scheme.itemFocusedText else scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Visible,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
        )
    }
}

@Composable
private fun NotificationsRow(
    title: String,
    description: String,
    onOpen: () -> Unit,
    onDismissKind: () -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    var isFocused by remember(title) { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(scheme.cardSurface, shape)
            .border(1.dp, scheme.sheetBorder, shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = scheme.headlineFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                ),
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Visible,
            )
            if (description.isNotBlank()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont, fontSize = 13.sp),
                    color = scheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Visible,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NotificationsChip(label = stringResource(R.string.search_open), onClick = onOpen)
            NotificationsChip(label = stringResource(R.string.notifications_dismiss), onClick = onDismissKind)
        }
        if (isFocused) {
            Box(modifier = Modifier.fillMaxWidth())
        }
    }
}
