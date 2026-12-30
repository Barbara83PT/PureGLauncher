package io.pureg.launcher.ui.themes.nothing

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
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
import coil3.compose.AsyncImage
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.ui.components.DpadConfirmKeyGuard
import io.pureg.launcher.ui.components.verticalFadingEdges
import io.pureg.launcher.feature.apps.AppIconRequest
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.TvFocusDefaults

/**
 * Folha `Info da App` do tema **PureG Nothing** (Stitch `nothing_os_info_da_app`):
 * resumo técnico à esquerda (ícone real, versão/pacote, estado favorita/oculta) e ações
 * reais à direita com foco D-Pad invertido monocromático + ponto `#D71921`. Desinstalação
 * mantém a confirmação em dois passos do `AppInfoDialog` partilhado; BACK fecha e devolve
 * o foco ao elemento abridor.
 */
@Composable
internal fun NothingAppInfoSheet(
    app: InstalledApp,
    versionName: String?,
    onDismiss: () -> Unit,
    onOpenApp: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleHidden: () -> Unit,
    onOpenSystemInfo: () -> Unit,
    onUninstallConfirmed: () -> Unit,
    onClosedFocusRequester: FocusRequester?,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val tokens = rememberNothingDotTokens()
    val panelShape = nothingPanelShape(scheme)
    val firstFocus = remember(app.packageName) { FocusRequester() }
    val confirmKeyGuard = remember(app.packageName) { DpadConfirmKeyGuard() }
    var confirmingUninstall by remember(app.packageName) { mutableStateOf(false) }

    fun close() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }

    fun handleBack() {
        if (confirmingUninstall) {
            confirmingUninstall = false
        } else {
            close()
        }
    }

    LaunchedEffect(app.packageName, confirmingUninstall) {
        runCatching { firstFocus.requestFocus() }
    }

    BackHandler { handleBack() }

    Dialog(
        onDismissRequest = { handleBack() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp, vertical = 27.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .heightIn(max = 470.dp)
                    .background(scheme.sheetSurface, panelShape)
                    .border(1.dp, scheme.sheetBorder, panelShape)
                    .onPreviewKeyEvent(confirmKeyGuard::onPreviewKeyEvent)
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DotIndicator(
                        color = tokens.focusDot,
                        sizeDp = 8.dp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    Text(
                        text = "${app.label} // ${stringResource(R.string.app_info_title)}".uppercase(),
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
                        modifier = Modifier.weight(1f),
                    )
                    NothingMonoLabel(
                        text = "${app.packageName} · v${versionName ?: "--"}",
                        color = scheme.onSurfaceVariant,
                        fontSizeSp = 11,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(scheme.dividerSubtle),
                )

                if (confirmingUninstall) {
                    val confirmScrollState = rememberScrollState()
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalFadingEdges(
                                topHeight = if (confirmScrollState.canScrollBackward) 12.dp else 0.dp,
                                bottomHeight = if (confirmScrollState.canScrollForward) 16.dp else 0.dp,
                                enabled = !ultraLight,
                            )
                            .verticalScroll(confirmScrollState)
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.app_info_uninstall_confirm_title, app.label).uppercase(),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = scheme.headlineFont,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                            ),
                            color = scheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.app_info_uninstall_confirm_desc),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = scheme.bodyFont,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                            ),
                            color = scheme.onSurfaceVariant,
                        )
                        NothingMenuRow(
                            label = stringResource(R.string.app_info_uninstall),
                            onClick = onUninstallConfirmed,
                            labelSp = 15,
                            minRowHeight = 56.dp,
                            modifier = Modifier.focusRequester(firstFocus),
                        )
                        NothingMenuRow(
                            label = stringResource(R.string.app_menu_close),
                            onClick = { confirmingUninstall = false },
                            labelSp = 15,
                            minRowHeight = 56.dp,
                        )
                    }
                } else {
                    val infoScrollState = rememberScrollState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalFadingEdges(
                                topHeight = if (infoScrollState.canScrollBackward) 12.dp else 0.dp,
                                bottomHeight = if (infoScrollState.canScrollForward) 16.dp else 0.dp,
                                enabled = !ultraLight,
                            )
                            .verticalScroll(infoScrollState)
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        NothingAppSummaryCard(
                            app = app,
                            versionName = versionName,
                            modifier = Modifier.weight(0.42f),
                        )
                        Column(
                            modifier = Modifier.weight(0.58f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            NothingMenuRow(
                                label = stringResource(R.string.app_info_open),
                                code = "01",
                                onClick = onOpenApp,
                                labelSp = 14,
                                minRowHeight = 44.dp,
                                modifier = Modifier.focusRequester(firstFocus),
                            )
                            NothingMenuRow(
                                label = if (app.isFavorite) {
                                    stringResource(R.string.app_info_favorite_remove)
                                } else {
                                    stringResource(R.string.app_info_favorite_add)
                                },
                                code = "02",
                                onClick = onToggleFavorite,
                                labelSp = 14,
                                minRowHeight = 44.dp,
                            )
                            NothingMenuRow(
                                label = if (app.isHidden) {
                                    stringResource(R.string.app_info_unhide)
                                } else {
                                    stringResource(R.string.app_info_hide)
                                },
                                code = "03",
                                onClick = onToggleHidden,
                                labelSp = 14,
                                minRowHeight = 44.dp,
                            )
                            NothingMenuRow(
                                label = stringResource(R.string.app_info_system),
                                code = "04",
                                onClick = onOpenSystemInfo,
                                labelSp = 14,
                                minRowHeight = 44.dp,
                            )
                            if (!app.isSystemApp) {
                                NothingMenuRow(
                                    label = stringResource(R.string.app_info_uninstall),
                                    code = "05",
                                    onClick = { confirmingUninstall = true },
                                    labelSp = 14,
                                    minRowHeight = 44.dp,
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(scheme.dividerSubtle),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NothingMonoLabel(
                        text = stringResource(R.string.nothing_menu_dpad_actions),
                        color = scheme.onSurfaceVariant,
                        fontSizeSp = 11,
                    )
                    Box(modifier = Modifier.weight(1f))
                    NothingMonoLabel(
                        text = stringResource(R.string.nothing_overlay_footer_close),
                        color = scheme.onSurfaceVariant,
                        fontSizeSp = 11,
                    )
                }
            }
        }
    }
}

/** Cartão-resumo técnico Nothing: ícone real da app + etiqueta dot-matrix + estado (só dados reais). */
@Composable
private fun NothingAppSummaryCard(
    app: InstalledApp,
    versionName: String?,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val performanceProfile = LocalPerformanceProfile.current
    val cardShape = RoundedCornerShape(scheme.cardRadius)
    val iconShape = RoundedCornerShape(scheme.chipRadius)
    val iconRequest = remember(app.packageName, app.activityName, performanceProfile.preferRgb565) {
        AppIconRequest(
            packageName = app.packageName,
            activityName = app.activityName,
            preferBanner = false,
            targetWidthPx = 96,
            targetHeightPx = 96,
            preferRgb565 = performanceProfile.preferRgb565,
            padNonAdaptiveIcon = true,
        )
    }

    Column(
        modifier = modifier
            .background(scheme.surfaceContainer, cardShape)
            .border(1.dp, scheme.sheetBorder, cardShape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(scheme.surfaceContainerHighest, iconShape)
                .border(1.dp, scheme.sheetBorder, iconShape)
                .padding(8.dp),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = iconRequest,
                contentDescription = app.label,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Text(
            text = app.label.uppercase(),
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = scheme.headlineFont,
                fontSize = 17.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
            ),
            color = scheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        NothingMonoLabel(
            text = "v${versionName ?: "--"}",
            color = scheme.onSurfaceVariant,
            fontSizeSp = 11,
        )
        NothingMonoLabel(
            text = "${stringResource(R.string.app_info_package_label)}: ${app.packageName}",
            color = scheme.onSurfaceVariant,
            fontSizeSp = 11,
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(scheme.dividerSubtle),
        )

        val stateLines = buildList {
            if (app.isFavorite) add(stringResource(R.string.home_favorites_title))
            if (app.isHidden) add(stringResource(R.string.apps_tab_hidden))
        }
        if (stateLines.isNotEmpty()) {
            NothingMonoLabel(
                text = stateLines.joinToString(" · "),
                color = scheme.onSurface,
                fontSizeSp = 12,
            )
        }
    }
}
