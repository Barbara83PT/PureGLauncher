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
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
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
import androidx.tv.material3.Switch
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.feature.widgets.BuiltinWidgetId
import io.pureg.launcher.feature.widgets.WidgetLayoutEntry
import io.pureg.launcher.feature.widgets.WidgetLayoutPolicy
import io.pureg.launcher.feature.widgets.WidgetSize
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Gerir Widgets (Stitch `gest_o_de_widgets_reordena_o_*`): ativar/desativar com
 * Role.Switch, mover por D-pad (OK agarra/solta, setas trocam, BACK cancela/sai),
 * tamanho compacto/largo e repor predefinição. Persiste via callback imediato.
 * Só widgets reais embutidos — nada fictício.
 */
@Composable
fun ManageWidgetsDialog(
    layout: List<WidgetLayoutEntry>,
    onLayoutChange: (List<WidgetLayoutEntry>) -> Unit,
    onDismiss: () -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    var movingId by remember { mutableStateOf<BuiltinWidgetId?>(null) }
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { firstFocus.requestFocus() }
    }

    fun close() {
        onDismiss()
        runCatching { onClosedFocusRequester?.requestFocus() }
    }

    BackHandler {
        if (movingId != null) {
            movingId = null
        } else {
            close()
        }
    }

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
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.widgets_manage_title),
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
                                text = stringResource(R.string.widgets_manage_move),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont, fontSize = 13.sp),
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        ManageWidgetChip(
                            label = stringResource(R.string.widgets_manage_reset),
                            onClick = {
                                movingId = null
                                onLayoutChange(WidgetLayoutPolicy.reset())
                            },
                        )
                        ManageWidgetChip(
                            label = stringResource(R.string.widgets_manage_done),
                            onClick = { close() },
                            modifier = Modifier.focusRequester(firstFocus),
                        )
                    }

                    layout.forEachIndexed { index, entry ->
                        val titleRes = when (entry.id) {
                            BuiltinWidgetId.CLOCK -> R.string.widgets_clock_title_simple
                            BuiltinWidgetId.WEATHER -> R.string.widgets_weather_title_simple
                            BuiltinWidgetId.MEDIA -> R.string.widgets_media_title_simple
                            BuiltinWidgetId.NETWORK -> R.string.widgets_network_title_simple
                            BuiltinWidgetId.STORAGE -> R.string.widgets_storage_title_simple
                            BuiltinWidgetId.RAM -> R.string.widgets_ram_title_simple
                        }
                        val isMoving = movingId == entry.id
                        ManageWidgetRow(
                            title = stringResource(titleRes),
                            positionLabel = stringResource(R.string.widgets_manage_position, index + 1),
                            enabled = entry.enabled,
                            size = entry.size,
                            moving = isMoving,
                            onToggle = { checked ->
                                onLayoutChange(layout.map { if (it.id == entry.id) it.copy(enabled = checked) else it })
                            },
                            onSizeToggle = {
                                val next = if (entry.size == WidgetSize.COMPACT) WidgetSize.WIDE else WidgetSize.COMPACT
                                onLayoutChange(layout.map { if (it.id == entry.id) it.copy(size = next) else it })
                            },
                            onMoveToggle = {
                                movingId = if (isMoving) null else entry.id
                            },
                            onMoveStep = { delta ->
                                if (isMoving) {
                                    val target = (index + delta).coerceIn(layout.indices)
                                    onLayoutChange(WidgetLayoutPolicy.move(layout, index, target))
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ManageWidgetChip(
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
private fun ManageWidgetRow(
    title: String,
    positionLabel: String,
    enabled: Boolean,
    size: WidgetSize,
    moving: Boolean,
    onToggle: (Boolean) -> Unit,
    onSizeToggle: () -> Unit,
    onMoveToggle: () -> Unit,
    onMoveStep: (Int) -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (moving) scheme.itemSelectedBg else scheme.cardSurface,
                shape,
            )
            .border(
                BorderStroke(if (moving) scheme.selectedBorderWidth else 1.dp, if (moving) scheme.itemSelectedBorder else scheme.sheetBorder),
                shape,
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.headlineFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                    ),
                    color = if (moving) scheme.itemSelectedText else scheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Visible,
                )
                Text(
                    text = positionLabel + " · " + if (size == WidgetSize.WIDE) {
                        stringResource(R.string.widgets_manage_size_wide)
                    } else {
                        stringResource(R.string.widgets_manage_size_compact)
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont, fontSize = 12.sp),
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Visible,
                )
            }
            // Switch com semantica Role.Switch (TalkBack/uiautomator)
            Surface(
                onClick = { onToggle(!enabled) },
                modifier = Modifier.semantics(mergeDescendants = true) {
                    role = Role.Switch
                    toggleableState = ToggleableState(enabled)
                },
                shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(999.dp)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    contentColor = scheme.onSurface,
                    focusedContainerColor = scheme.itemFocusedBg,
                    focusedContentColor = scheme.itemFocusedText,
                ),
            ) {
                Switch(checked = enabled, onCheckedChange = null)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ManageWidgetChip(
                label = stringResource(R.string.widgets_manage_move),
                onClick = onMoveToggle,
            )
            ManageWidgetChip(
                label = if (size == WidgetSize.WIDE) stringResource(R.string.widgets_manage_size_compact) else stringResource(R.string.widgets_manage_size_wide),
                onClick = onSizeToggle,
            )
            if (moving) {
                ManageWidgetChip(label = "↑", onClick = { onMoveStep(-1) })
                ManageWidgetChip(label = "↓", onClick = { onMoveStep(1) })
            }
        }
        if (moving) {
            Text(
                text = stringResource(R.string.widgets_manage_move),
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = scheme.labelFont, fontSize = 12.sp),
                color = scheme.itemSelectedText,
            )
        }
    }
}
