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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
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
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Estados vazios leves, centrados e contextuais sobre o fundo da TV
 * (sem bloco opaco de largura total nem bordas permanentes).
 */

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
        iconRes = R.drawable.ic_dns,
        actionIconVector = Icons.Rounded.Refresh,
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
        iconRes = R.drawable.ic_play_circle,
        actionIconRes = R.drawable.ic_play_circle,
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
        iconRes = R.drawable.ic_apps_grid,
        actionIconRes = R.drawable.ic_apps_grid,
        actionLabel = stringResource(R.string.empty_favorites_browse),
        onAction = onBrowseApps,
        modifier = modifier,
        firstFocusRequester = firstFocusRequester,
        upFocusRequester = upFocusRequester,
    )
}

/**
 * Estado vazio tipográfico limpo e centrado sobre o fundo da TV.
 * O foco é aplicado diretamente ao CTA para garantir navegação D-Pad previsível.
 */
@Composable
fun EmptyStateCard(
    title: String,
    description: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    @DrawableRes iconRes: Int? = null,
    actionIconVector: ImageVector? = icon,
    @DrawableRes actionIconRes: Int? = iconRes,
    firstFocusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    var focused by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(scheme.cardRadius)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (upFocusRequester != null) Modifier.focusProperties { up = upFocusRequester } else Modifier)
            .padding(horizontal = 48.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 580.dp),
            shape = cardShape,
            colors = androidx.tv.material3.SurfaceDefaults.colors(
                containerColor = scheme.sheetSurface,
                contentColor = scheme.onSurface,
            ),
            border = if (scheme.profile.isMaterial) {
                Border.None
            } else {
                Border(BorderStroke(1.dp, scheme.sheetBorder), shape = cardShape)
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .background(
                            color = if (focused) scheme.itemFocusedBg else scheme.primary.copy(alpha = 0.16f),
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    val iconTint = if (focused) scheme.itemFocusedText else scheme.primary
                    when {
                        iconRes != null -> Icon(
                            painter = painterResource(id = iconRes),
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(24.dp),
                        )
                        icon != null -> Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = scheme.headlineFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 20.sp,
                    ),
                    color = scheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Visible,
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .padding(top = 12.dp),
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = scheme.bodyFont,
                        fontSize = 14.sp,
                    ),
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 4,
                    overflow = TextOverflow.Visible,
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .padding(top = 6.dp),
                )
                EmptyStateActionButton(
                    label = actionLabel,
                    actionIconVector = actionIconVector,
                    actionIconRes = actionIconRes,
                    onClick = onAction,
                    focusRequester = firstFocusRequester,
                    onFocusChanged = { focused = it },
                    modifier = Modifier.padding(top = 18.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptyStateActionButton(
    label: String,
    actionIconVector: ImageVector?,
    @DrawableRes actionIconRes: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(scheme.chipRadius)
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
            containerColor = scheme.hudSurface,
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
        scale = ClickableSurfaceDefaults.scale(focusedScale = scheme.focusScale),
    ) {
        val tintColor = if (isFocused) scheme.itemFocusedText else scheme.onSurface
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when {
                actionIconVector != null -> Icon(
                    imageVector = actionIconVector,
                    contentDescription = null,
                    tint = tintColor,
                    modifier = Modifier.size(18.dp),
                )
                actionIconRes != null -> Icon(
                    painter = painterResource(id = actionIconRes),
                    contentDescription = null,
                    tint = tintColor,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = scheme.labelFont, fontSize = 14.sp),
                color = tintColor,
                maxLines = 2,
                overflow = TextOverflow.Visible,
            )
        }
    }
}
