package io.pureg.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/** Estados vazios temáticos reutilizáveis (Stitch `estados_vazios_sem_liga_o_*`), sem botões falsos. */

@Composable
fun OfflineEmptyState(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    firstFocusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null,
) {
    EmptyStateCard(
        title = stringResource(R.string.empty_offline_title),
        description = stringResource(R.string.empty_offline_desc),
        icon = Icons.Rounded.Home,
        actionLabel = stringResource(R.string.empty_offline_retry),
        onAction = onRetry,
        modifier = modifier,
        firstFocusRequester = firstFocusRequester,
        upFocusRequester = upFocusRequester,
    )
}

@Composable
fun HistoryEmptyState(
    onBrowseApps: () -> Unit,
    modifier: Modifier = Modifier,
    firstFocusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null,
) {
    EmptyStateCard(
        title = stringResource(R.string.empty_history_title),
        description = stringResource(R.string.empty_history_desc),
        icon = Icons.Rounded.PlayArrow,
        actionLabel = stringResource(R.string.empty_history_browse),
        onAction = onBrowseApps,
        modifier = modifier,
        firstFocusRequester = firstFocusRequester,
        upFocusRequester = upFocusRequester,
    )
}

@Composable
fun FavoritesEmptyState(
    onBrowseApps: () -> Unit,
    modifier: Modifier = Modifier,
    firstFocusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null,
) {
    EmptyStateCard(
        title = stringResource(R.string.empty_favorites_title),
        description = stringResource(R.string.empty_favorites_desc),
        icon = Icons.Rounded.Home,
        actionLabel = stringResource(R.string.empty_favorites_browse),
        onAction = onBrowseApps,
        modifier = modifier,
        firstFocusRequester = firstFocusRequester,
        upFocusRequester = upFocusRequester,
    )
}

/**
 * Cartão de estado vazio com alvo de foco **efetivamente focável**.
 *
 * O `firstFocusRequester` NÃO pode viver num `Surface` sem `onClick` (sem nó de foco,
 * o pedido de foco falha em silêncio e a tecla BAIXO da barra superior fica morta na
 * Home vazia). Por isso o requester é aplicado ao botão de ação (focável) e o cartão
 * inteiro continua a reagir visualmente ao foco do botão.
 */
@Composable
fun EmptyStateCard(
    title: String,
    description: String,
    icon: ImageVector,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    firstFocusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val shape = RoundedCornerShape(scheme.cardRadius)
    var focused by remember { mutableStateOf(false) }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (upFocusRequester != null) Modifier.focusProperties { up = upFocusRequester } else Modifier),
        shape = shape,
        colors = SurfaceDefaults.colors(
            containerColor = scheme.sheetSurface,
            contentColor = scheme.onSurface,
        ),
        border = Border(BorderStroke(1.dp, scheme.sheetBorder), shape = shape),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .background(
                        color = if (focused) scheme.itemFocusedBg else scheme.primaryContainer,
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (focused) scheme.itemFocusedText else scheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = scheme.headlineFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 19.sp,
                ),
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Visible,
                modifier = Modifier.padding(top = 14.dp),
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = scheme.bodyFont,
                    fontSize = 14.sp,
                ),
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Visible,
                modifier = Modifier.padding(top = 6.dp),
            )
            EmptyStateActionButton(
                label = actionLabel,
                onClick = onAction,
                focusRequester = firstFocusRequester,
                onFocusChanged = { focused = it },
                modifier = Modifier.padding(top = 18.dp),
            )
        }
    }
}

@Composable
private fun EmptyStateActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(999.dp)
    Surface(
        onClick = onClick,
        modifier = modifier
            .semantics { testTag = "empty_state_action" }
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged {
                isFocused = it.isFocused
                onFocusChanged?.invoke(it.isFocused)
            },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = scheme.itemSelectedBg,
            contentColor = scheme.itemSelectedText,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(scheme.selectedBorderWidth, scheme.itemSelectedBorder), shape = shape),
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = scheme.focusScale),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                tint = if (isFocused) scheme.itemFocusedText else scheme.itemSelectedText,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = scheme.labelFont, fontSize = 14.sp),
                color = if (isFocused) scheme.itemFocusedText else scheme.itemSelectedText,
                maxLines = 2,
                overflow = TextOverflow.Visible,
            )
        }
    }
}
