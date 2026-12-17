package io.pureg.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.widgets.BuiltinWidgetId
import io.pureg.launcher.feature.widgets.WidgetLayoutEntry
import io.pureg.launcher.feature.widgets.WidgetLayoutPolicy
import io.pureg.launcher.feature.widgets.WidgetSize
import io.pureg.launcher.ui.glass.PureGSideSheet
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.themes.glass.rememberGlassTvOsTokens
import io.pureg.launcher.ui.themes.nothing.NothingOverlayCardShell
import io.pureg.launcher.ui.themes.nothing.NothingOverlayMonoFooter

/**
 * Painel lateral estilo TV para gerir os widgets embutidos:
 * ativar/desativar cada cartão, alternar Compacto/Largo e reordenar por posição.
 */
@Composable
fun ManageWidgetsDialog(
    layout: List<WidgetLayoutEntry>,
    onLayoutChange: (List<WidgetLayoutEntry>) -> Unit,
    onDismiss: () -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    var movingId by remember { mutableStateOf<BuiltinWidgetId?>(null) }
    val scheme = LocalPureGVisualScheme.current
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { firstFocus.requestFocus() }
    }

    fun close() {
        onDismiss()
        runCatching { onClosedFocusRequester?.requestFocus() }
    }

    BackHandler(enabled = movingId != null) {
        movingId = null
    }

    val manageRows: @Composable ColumnScope.() -> Unit = {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
        ) {
            itemsIndexed(
                items = layout,
                key = { _, entry -> entry.id.name },
                contentType = { _, _ -> "manage_widget_row" },
            ) { index, entry ->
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
                    switchModifier = if (index == 0) Modifier.focusRequester(firstFocus) else Modifier,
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
    val actionChips: @Composable RowScope.() -> Unit = {
        PureGFilterChip(
            label = stringResource(R.string.widgets_manage_reset),
            selected = false,
            onClick = {
                movingId = null
                onLayoutChange(WidgetLayoutPolicy.reset())
            },
            modifier = Modifier.weight(1f),
        )
        PureGFilterChip(
            label = stringResource(R.string.widgets_manage_done),
            selected = true,
            onClick = { close() },
            modifier = Modifier.weight(1f),
        )
    }
    if (scheme.profile.isNothing) {
        NothingOverlayCardShell(
            title = stringResource(R.string.widgets_manage_title),
            subtitle = stringResource(R.string.widgets_manage_move),
            onDismiss = { close() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
            footerContent = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    content = actionChips,
                )
                NothingOverlayMonoFooter()
            },
        ) {
            manageRows()
        }
    } else {
        PureGSideSheet(
            title = stringResource(R.string.widgets_manage_title),
            subtitle = stringResource(R.string.widgets_manage_move),
            onDismiss = { close() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
            footerContent = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    content = actionChips,
                )
            },
        ) {
            manageRows()
        }
    }
}

@Composable
private fun ManageWidgetRow(
    title: String,
    positionLabel: String,
    enabled: Boolean,
    size: WidgetSize,
    moving: Boolean,
    switchModifier: Modifier = Modifier,
    onToggle: (Boolean) -> Unit,
    onSizeToggle: () -> Unit,
    onMoveToggle: () -> Unit,
    onMoveStep: (Int) -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val shape = RoundedCornerShape(scheme.cardRadius)
    // Lote 1 — Glass (Apple tvOS): linha em vidro translúcido `card-rest`; o foco fica no switch
    // e a linha reage ao foco interno com o fundo tvOS do esquema + anel 2.5dp (consistente com o tema).
    var rowHasFocus by remember { mutableStateOf(false) }
    val restingBg = when {
        moving -> scheme.itemSelectedBg
        rowHasFocus && scheme.profile.isGlass -> scheme.itemFocusedBg
        scheme.profile.isMaterial -> androidx.compose.ui.graphics.Color.Transparent
        scheme.profile.isGlass -> rememberGlassTvOsTokens().cardRest
        else -> scheme.cardSurface.copy(alpha = 0.50f)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { rowHasFocus = it.hasFocus }
            .background(restingBg, shape)
            .then(
                when {
                    moving -> Modifier.border(
                        BorderStroke(scheme.selectedBorderWidth, scheme.itemSelectedBorder),
                        shape,
                    )
                    rowHasFocus && scheme.profile.isGlass && !ultraLight -> Modifier.border(
                        BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                        shape,
                    )
                    else -> Modifier
                },
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.headlineFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                    ),
                    color = when {
                        moving -> scheme.itemSelectedText
                        rowHasFocus && scheme.profile.isGlass -> scheme.itemFocusedText
                        else -> scheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = positionLabel + " · " + if (size == WidgetSize.WIDE) {
                        stringResource(R.string.widgets_manage_size_wide)
                    } else {
                        stringResource(R.string.widgets_manage_size_compact)
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont, fontSize = 12.sp),
                    color = if (rowHasFocus && scheme.profile.isGlass) scheme.focusSubtext else scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                onClick = { onToggle(!enabled) },
                modifier = switchModifier.semantics(mergeDescendants = true) {
                    role = Role.Switch
                    toggleableState = ToggleableState(enabled)
                },
                shape = ClickableSurfaceDefaults.shape(
                    shape = if (scheme.profile.isNothing) RoundedCornerShape(scheme.chipRadius) else RoundedCornerShape(999.dp),
                ),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    contentColor = scheme.onSurface,
                    focusedContainerColor = if (scheme.profile.isGlass) {
                        androidx.compose.ui.graphics.Color.Transparent
                    } else {
                        scheme.itemFocusedBg
                    },
                    focusedContentColor = scheme.itemFocusedText,
                ),
            ) {
                PureGSwitch(checked = enabled, onCheckedChange = null)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PureGFilterChip(
                label = stringResource(R.string.widgets_manage_move),
                selected = moving,
                onClick = onMoveToggle,
            )
            PureGFilterChip(
                label = if (size == WidgetSize.WIDE) {
                    stringResource(R.string.widgets_manage_size_compact)
                } else {
                    stringResource(R.string.widgets_manage_size_wide)
                },
                selected = false,
                onClick = onSizeToggle,
            )
            if (moving) {
                PureGFilterChip(label = "↑", selected = false, onClick = { onMoveStep(-1) })
                PureGFilterChip(label = "↓", selected = false, onClick = { onMoveStep(1) })
            }
        }
    }
}
