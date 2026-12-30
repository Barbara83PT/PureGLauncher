package io.pureg.launcher.ui.themes.nothing

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.ui.components.DpadConfirmKeyGuard
import io.pureg.launcher.ui.components.verticalFadingEdges
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.TvFocusDefaults
import kotlinx.coroutines.delay

/**
 * Painel lateral modular do tema **PureG Nothing** (Stitch `nothing_os_side_sheet_modular`
 * e `nothing_os_home_menu_contextual`): painel `12.dp` ancorado à direita dentro da zona
 * segura de overscan (`48.dp` horizontal / `27.dp` vertical), grelha *dot-matrix* `8.dp`
 * (condicional a `!ultraLightActive`), título técnico MAIÚSCULAS, divisores `1.dp` subtis em
 * repouso e rodapé D-Pad. Fecho sempre por BACK (nunca botão "Fechar" proeminente).
 */
@Composable
internal fun NothingSideSheetPanel(
    title: String,
    subtitle: String?,
    confirmKeyGuard: DpadConfirmKeyGuard?,
    onDismiss: () -> Unit,
    onClosedFocusRequester: FocusRequester?,
    modifier: Modifier = Modifier,
    fillMaxSafeHeight: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val panelShape = nothingPanelShape(scheme)

    fun dismissAndRestoreFocus() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }

    BackHandler { dismissAndRestoreFocus() }

    Dialog(
        onDismissRequest = { dismissAndRestoreFocus() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp, vertical = 27.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Column(
                modifier = modifier
                    .width(460.dp)
                    .heightIn(max = 470.dp)
                    .then(if (fillMaxSafeHeight) Modifier.fillMaxHeight() else Modifier)
                    .background(scheme.sheetSurface, panelShape)
                    .border(1.dp, scheme.sheetBorder, panelShape)
                    .then(
                        if (confirmKeyGuard != null) {
                            Modifier.onPreviewKeyEvent(confirmKeyGuard::onPreviewKeyEvent)
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DotIndicator(
                        color = rememberNothingDotTokens().focusDot,
                        sizeDp = 8.dp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = title.uppercase(),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = scheme.headlineFont,
                                fontSize = 20.sp,
                                lineHeight = 24.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                            ),
                            color = scheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle.uppercase(),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = scheme.labelFont,
                                    fontSize = 11.sp,
                                    letterSpacing = 0.6.sp,
                                ),
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(scheme.dividerSubtle),
                )

                content()
            }
        }
    }
}

/** Rodapé técnico Nothing: `D-PAD ↑↓ navegar` à esquerda, `OK confirmar · BACK fechar` à direita. */
@Composable
internal fun NothingSheetFooter(modifier: Modifier = Modifier) {
    val scheme = LocalPureGVisualScheme.current
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(scheme.dividerSubtle),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NothingMonoLabel(
                text = stringResource(R.string.nothing_menu_dpad_nav),
                color = scheme.onSurfaceVariant,
                fontSizeSp = 11,
            )
            Box(modifier = Modifier.weight(1f))
            NothingMonoLabel(
                text = stringResource(R.string.nothing_menu_dpad_actions),
                color = scheme.onSurfaceVariant,
                fontSizeSp = 11,
            )
        }
    }
}

/**
 * Menu contextual da aplicação Nothing (Stitch `nothing_os_home_menu_contextual`):
 * ações em letra dot-matrix MAIÚSCULAS com foco D-Pad invertido monocromático + anel
 * `2.5.dp` + ponto cirúrgico `#D71921`. Preserva 100% os callbacks, o guarda de teclas
 * de confirmação e o restauro de foco do `AppContextMenuDialog` partilhado.
 */
@Composable
internal fun NothingAppContextMenuSheet(
    app: InstalledApp,
    currentFolderName: String?,
    confirmKeyGuard: DpadConfirmKeyGuard,
    onDismiss: () -> Unit,
    onOpenApp: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMove: () -> Unit,
    onMoveToFolder: () -> Unit,
    onToggleHidden: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onUninstall: () -> Unit,
    showMoveAction: Boolean,
    onClosedFocusRequester: FocusRequester?,
) {
    val firstActionFocusRequester = remember(app.packageName) { FocusRequester() }

    LaunchedEffect(app.packageName) {
        delay(60)
        runCatching { firstActionFocusRequester.requestFocus() }
    }

    NothingSideSheetPanel(
        title = "${app.label} // ${stringResource(R.string.app_menu_title)}",
        subtitle = app.packageName,
        confirmKeyGuard = confirmKeyGuard,
        onDismiss = onDismiss,
        onClosedFocusRequester = onClosedFocusRequester,
    ) {
        val ultraLight = LocalPerformanceProfile.current.ultraLightActive
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalFadingEdges(
                    topHeight = if (scrollState.canScrollBackward) 12.dp else 0.dp,
                    bottomHeight = if (scrollState.canScrollForward) 16.dp else 0.dp,
                    enabled = !ultraLight,
                )
                .verticalScroll(scrollState)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            var actionIndex = 1
            NothingMenuRow(
                label = stringResource(R.string.app_menu_open),
                iconVector = Icons.Rounded.PlayArrow,
                code = String.format("%02d", actionIndex++),
                labelSp = 14,
                minRowHeight = 38.dp,
                onClick = onOpenApp,
                modifier = Modifier.focusRequester(firstActionFocusRequester),
            )
            NothingMenuRow(
                label = if (app.isFavorite) {
                    stringResource(R.string.app_menu_remove_favorite)
                } else {
                    stringResource(R.string.app_menu_add_favorite)
                },
                iconVector = Icons.Rounded.Star,
                code = String.format("%02d", actionIndex++),
                labelSp = 14,
                minRowHeight = 38.dp,
                onClick = onToggleFavorite,
            )
            if (showMoveAction) {
                NothingMenuRow(
                    label = stringResource(R.string.app_menu_move),
                    iconRes = R.drawable.ic_move,
                    code = String.format("%02d", actionIndex++),
                    labelSp = 14,
                    minRowHeight = 38.dp,
                    onClick = onMove,
                )
            }
            if (!app.isHidden) {
                NothingMenuRow(
                    label = stringResource(R.string.app_menu_move_to_folder),
                    iconRes = R.drawable.ic_folder,
                    code = String.format("%02d", actionIndex++),
                    labelSp = 14,
                    minRowHeight = 38.dp,
                    onClick = onMoveToFolder,
                )
            }
            NothingMenuRow(
                label = if (app.isHidden) {
                    stringResource(R.string.app_menu_unhide)
                } else {
                    stringResource(R.string.app_menu_hide)
                },
                iconRes = R.drawable.ic_visibility_off,
                code = String.format("%02d", actionIndex++),
                labelSp = 14,
                minRowHeight = 38.dp,
                onClick = onToggleHidden,
            )
            NothingMenuRow(
                label = stringResource(R.string.app_menu_info),
                iconVector = Icons.Rounded.Settings,
                code = String.format("%02d", actionIndex++),
                labelSp = 14,
                minRowHeight = 38.dp,
                onClick = onOpenAppInfo,
            )
            NothingMenuRow(
                label = stringResource(R.string.app_menu_uninstall),
                iconVector = Icons.Rounded.Delete,
                code = String.format("%02d", actionIndex),
                labelSp = 14,
                minRowHeight = 38.dp,
                onClick = onUninstall,
            )
        }

        NothingSheetFooter()
    }
}

/** Linha de ação Nothing: repouso discreto sobre superfície `#1A1A1F`, foco invertido + ponto vermelho. */
@Composable
internal fun NothingMenuRow(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconRes: Int? = null,
    iconVector: ImageVector? = null,
    code: String? = null,
    labelSp: Int = 16,
    minRowHeight: androidx.compose.ui.unit.Dp = 52.dp,
) {
    val scheme = LocalPureGVisualScheme.current
    val tokens = rememberNothingDotTokens()
    var isFocused by remember { mutableStateOf(false) }
    val rowShape = nothingChipShape(scheme)

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minRowHeight)
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = rowShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = scheme.surfaceContainer,
            contentColor = scheme.onSurface,
            focusedContainerColor = tokens.focusSurface,
            focusedContentColor = tokens.focusContent,
            pressedContainerColor = tokens.focusSurface,
            pressedContentColor = tokens.focusContent,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, scheme.sheetBorder),
                shape = rowShape,
            ),
            focusedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, tokens.focusRing),
                shape = rowShape,
            ),
            pressedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, tokens.focusRing),
                shape = rowShape,
            ),
        ),
        scale = TvFocusDefaults.cardScale(isListRow = true),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = if (minRowHeight <= 42.dp) 8.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (code != null) {
                Text(
                    text = code,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = scheme.labelFont,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = if (isFocused) tokens.focusContent.copy(alpha = 0.72f) else scheme.onSurfaceVariant,
                )
            }
            if (isFocused) {
                DotIndicator(color = tokens.focusDot, sizeDp = 8.dp)
            } else {
                val iconTint = scheme.onSurfaceVariant
                when {
                    iconRes != null -> Icon(
                        painter = painterResource(id = iconRes),
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp),
                    )

                    iconVector != null -> Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = scheme.headlineFont,
                    fontSize = labelSp.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                ),
                color = if (isFocused) tokens.focusContent else scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
