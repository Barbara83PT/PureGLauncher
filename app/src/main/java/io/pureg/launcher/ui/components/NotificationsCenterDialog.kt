package io.pureg.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.feature.profiles.NotificationKind
import io.pureg.launcher.ui.glass.PureGSideSheet
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGPillShape
import io.pureg.launcher.ui.themes.glass.GlassOverlayCardShell
import io.pureg.launcher.ui.themes.nothing.NothingOverlayCardShell
import io.pureg.launcher.ui.themes.nothing.NothingOverlayMonoFooter

/**
 * Painel lateral estilo TV para o Centro de Notificações.
 * Dá foco inicial diretamente à 1.ª ação útil quando existem alertas (nunca no botão «Fechar»).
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
    val firstActionFocus = remember { FocusRequester() }
    val closeFocus = remember { FocusRequester() }

    val visible = remember(kinds, dismissed) {
        kinds.filterNot { it in dismissed }
    }

    fun close() {
        onDismiss()
        runCatching { onClosedFocusRequester?.requestFocus() }
    }

    LaunchedEffect(visible.isNotEmpty()) {
        runCatching {
            if (visible.isNotEmpty()) {
                firstActionFocus.requestFocus()
            } else {
                closeFocus.requestFocus()
            }
        }
    }

    val overlayFooter: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            NotificationsChip(
                label = stringResource(R.string.app_menu_close),
                onClick = { close() },
                modifier = Modifier.focusRequester(closeFocus),
            )
        }
    }

    if (scheme.profile.isGlass) {
        // Lote 2B — Glass (Apple tvOS): cartão flutuante à direita (não colado à margem).
        GlassOverlayCardShell(
            title = stringResource(R.string.notifications_title),
            onDismiss = { close() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
            footerContent = overlayFooter,
        ) {
            NotificationsCenterContent(
                visible = visible,
                nowPlayingTitle = nowPlayingTitle,
                updateVersionTag = updateVersionTag,
                firstActionFocus = firstActionFocus,
                onOpen = {
                    close()
                    onOpenKind(it)
                },
                onDismissKind = { dismissed = dismissed + it },
            )
        }
        return
    }

    if (scheme.profile.isNothing) {
        // Lote 2B — Nothing (Dot-Matrix Modular): side-sheet técnico à direita;
        // fecho limpo por BACK com rodapé mono (zero botões «Fechar» proeminentes).
        NothingOverlayCardShell(
            title = stringResource(R.string.notifications_title),
            onDismiss = { close() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
            footerContent = { NothingOverlayMonoFooter() },
        ) {
            NotificationsCenterContent(
                visible = visible,
                nowPlayingTitle = nowPlayingTitle,
                updateVersionTag = updateVersionTag,
                firstActionFocus = firstActionFocus,
                onOpen = {
                    close()
                    onOpenKind(it)
                },
                onDismissKind = { dismissed = dismissed + it },
            )
        }
        return
    }

    PureGSideSheet(
        title = stringResource(R.string.notifications_title),
        onDismiss = { close() },
        fillMaxSafeHeight = true,
        onClosedFocusRequester = onClosedFocusRequester,
        footerContent = overlayFooter,
    ) {
        NotificationsCenterContent(
            visible = visible,
            nowPlayingTitle = nowPlayingTitle,
            updateVersionTag = updateVersionTag,
            firstActionFocus = firstActionFocus,
            onOpen = {
                close()
                onOpenKind(it)
            },
            onDismissKind = { dismissed = dismissed + it },
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.NotificationsCenterContent(
    visible: List<NotificationKind>,
    nowPlayingTitle: String?,
    updateVersionTag: String?,
    firstActionFocus: FocusRequester,
    onOpen: (NotificationKind) -> Unit,
    onDismissKind: (NotificationKind) -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    if (visible.isEmpty()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(
                    if (scheme.profile.isMaterial) androidx.compose.ui.graphics.Color.Transparent else scheme.itemNormalBg,
                    RoundedCornerShape(scheme.cardRadius),
                )
                .padding(horizontal = 18.dp, vertical = 20.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = stringResource(R.string.notifications_empty_desc),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = scheme.bodyFont,
                    fontSize = 14.sp,
                ),
                color = scheme.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(visible, key = { _, kind -> kind.name }) { index, kind ->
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
                    onOpen = { onOpen(kind) },
                    onDismissKind = { onDismissKind(kind) },
                    openButtonModifier = if (index == 0) {
                        Modifier.focusRequester(firstActionFocus)
                    } else {
                        Modifier
                    },
                )
                if (index < visible.lastIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(scheme.dividerSubtle),
                    )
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
    val shape = if (scheme.chipRadius >= 900.dp) PureGPillShape else RoundedCornerShape(scheme.chipRadius)
    Surface(
        onClick = onClick,
        modifier = modifier.onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (scheme.profile.isMaterial) androidx.compose.ui.graphics.Color.Transparent else scheme.itemNormalBg,
            contentColor = if (scheme.profile.isMaterial) scheme.onSurface else scheme.itemNormalText,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border(
                BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = shape,
            ),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = scheme.focusScale),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = scheme.labelFont,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = if (isFocused) scheme.itemFocusedText else scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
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
    openButtonModifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = scheme.headlineFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                ),
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (description.isNotBlank()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = scheme.bodyFont,
                        fontSize = 14.sp,
                    ),
                    color = scheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NotificationsChip(
                label = stringResource(R.string.search_open),
                onClick = onOpen,
                modifier = openButtonModifier,
            )
            NotificationsChip(
                label = stringResource(R.string.notifications_dismiss),
                onClick = onDismissKind,
            )
        }
    }
}
