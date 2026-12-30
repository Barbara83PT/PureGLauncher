package io.pureg.launcher.ui.themes.glass

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.apps.AppIconRequest
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.ui.components.DpadConfirmKeyGuard
import io.pureg.launcher.ui.components.verticalFadingEdges
import io.pureg.launcher.ui.glass.AttachModalBackdropBlur
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import kotlinx.coroutines.delay

/**
 * Linha de menu tvOS (*Quiet Until Focused*): repouso transparente com ícone em
 * caixa suave; foco = pílula branca luminosa com inversão automática de tinta.
 */
@Composable
fun GlassTvOsMenuRow(
    title: String,
    subtitle: String,
    accentColor: Color,
    iconVector: ImageVector?,
    iconPainterRes: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    requestFocusOnAttach: FocusRequester? = null,
    compact: Boolean = false,
) {
    val tokens = rememberGlassTvOsTokens()
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val scheme = LocalPureGVisualScheme.current
    var isFocused by remember { mutableStateOf(false) }
    val rowShape = RoundedCornerShape(if (compact) 14.dp else GlassTvOsDimensions.menuRowRadius)

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = if (compact) 40.dp else 52.dp)
            .then(if (requestFocusOnAttach != null) Modifier.focusRequester(requestFocusOnAttach) else Modifier)
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = rowShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = tokens.text,
            focusedContainerColor = tokens.focusBg,
            focusedContentColor = tokens.focusText,
            pressedContainerColor = tokens.focusBg,
            pressedContentColor = tokens.focusText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.focusRingColor), shape = rowShape),
        ),
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow.None,
            focusedGlow = if (ultraLight || !LocalPerformanceProfile.current.enableHeavyShadowsAndGlow) {
                Glow.None
            } else {
                Glow(elevationColor = Color.Black.copy(alpha = 0.50f), elevation = 20.dp)
            },
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else GlassTvOsDimensions.FOCUS_SCALE_CARD,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = if (compact) 12.dp else 16.dp,
                    vertical = if (compact) 6.dp else 14.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 32.dp else 40.dp)
                    .background(
                        color = if (isFocused) tokens.focusText.copy(alpha = 0.10f) else accentColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(if (compact) 10.dp else 12.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                val iconTint = if (isFocused) tokens.focusText else accentColor
                val iconSz = if (compact) 18.dp else 20.dp
                when {
                    iconPainterRes != null -> Icon(
                        painter = painterResource(iconPainterRes),
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(iconSz),
                    )
                    iconVector != null -> Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(iconSz),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.headlineFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (compact) 14.sp else 16.sp,
                    ),
                    color = if (isFocused) tokens.focusText else tokens.text,
                    maxLines = if (compact) 1 else 2,
                    overflow = if (compact) TextOverflow.Ellipsis else TextOverflow.Visible,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = scheme.bodyFont,
                            fontSize = if (compact) 11.sp else 14.sp,
                        ),
                        color = if (isFocused) tokens.focusSubtext else tokens.textMuted,
                        maxLines = if (compact) 1 else 2,
                        overflow = if (compact) TextOverflow.Ellipsis else TextOverflow.Visible,
                    )
                }
            }
        }
    }
}

/**
 * Menu contextual exclusivo Glass (`pureg_glass_menu_contextual_app_2`): painel
 * flutuante à direita (`460.dp`, raio `28.dp`) com as ações reais da app e a
 * *White Focus Pill* tvOS. A guarda de teclas D-Pad (`confirmKeyGuard`) e o
 * restauro de foco são preservados na íntegra.
 */
@Composable
internal fun GlassAppContextMenuSheet(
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
    val scheme = LocalPureGVisualScheme.current
    val firstActionFocusRequester = remember(app.packageName) { FocusRequester() }

    LaunchedEffect(app.packageName) {
        delay(60)
        runCatching { firstActionFocusRequester.requestFocus() }
    }

    // Glass (ideia2 · Cinemático Split 42/58): painel largo translúcido centrado (700.dp, radius 28.dp)
    // com pré-visualização da app à esquerda e ações organizadas à direita.
    val tokens = rememberGlassTvOsTokens()
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val profile = LocalPerformanceProfile.current

    fun dismissAndRestoreFocus() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }

    BackHandler { dismissAndRestoreFocus() }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = { dismissAndRestoreFocus() },
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
        ),
    ) {
        AttachModalBackdropBlur()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 48.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 700.dp)
                    .heightIn(max = 486.dp)
                    .glassTvOsSurface(
                        tokens = tokens,
                        cornerRadius = 28.dp,
                        ultraLight = ultraLight,
                        baseColor = tokens.glassStrong,
                    )
                    .onPreviewKeyEvent(confirmKeyGuard::onPreviewKeyEvent),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Coluna Esquerda (42%): Pré-visualização da app
                    Column(
                        modifier = Modifier.weight(0.42f),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val iconReq = remember(app.packageName, app.activityName, profile.preferRgb565) {
                            AppIconRequest(
                                packageName = app.packageName,
                                activityName = app.activityName,
                                preferBanner = false,
                                targetWidthPx = 160,
                                targetHeightPx = 160,
                                preferRgb565 = profile.preferRgb565,
                                padNonAdaptiveIcon = false,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(tokens.cardRest, RoundedCornerShape(20.dp))
                                .padding(8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            AsyncImage(
                                model = iconReq,
                                contentDescription = app.label,
                                modifier = Modifier
                                    .size(68.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                            )
                        }
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = scheme.displayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 26.sp,
                            ),
                            color = tokens.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = app.packageName,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont),
                            color = tokens.textMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(360.dp)
                            .background(tokens.border),
                    )

                    // Coluna Direita (58%): Todas as 7 ações visíveis sem corte
                    val menuListState = rememberLazyListState()
                    LazyColumn(
                        state = menuListState,
                        modifier = Modifier
                            .weight(0.58f)
                            .heightIn(max = 430.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                    ) {
                        item(key = "ctx_open") {
                            GlassTvOsMenuRow(
                                title = stringResource(R.string.app_menu_open),
                                subtitle = stringResource(R.string.app_menu_open_desc, app.label),
                                accentColor = scheme.primary,
                                iconVector = Icons.Rounded.PlayArrow,
                                iconPainterRes = null,
                                onClick = onOpenApp,
                                requestFocusOnAttach = firstActionFocusRequester,
                                compact = true,
                            )
                        }
                        item(key = "ctx_favorite") {
                            GlassTvOsMenuRow(
                                title = if (app.isFavorite) {
                                    stringResource(R.string.app_menu_remove_favorite)
                                } else {
                                    stringResource(R.string.app_menu_add_favorite)
                                },
                                subtitle = stringResource(R.string.home_favorites_title),
                                accentColor = scheme.secondary,
                                iconVector = Icons.Rounded.Star,
                                iconPainterRes = null,
                                onClick = onToggleFavorite,
                                compact = true,
                            )
                        }
                        if (showMoveAction) {
                            item(key = "ctx_move") {
                                GlassTvOsMenuRow(
                                    title = stringResource(R.string.app_menu_move),
                                    subtitle = stringResource(R.string.app_menu_move_desc),
                                    accentColor = scheme.primary,
                                    iconVector = null,
                                    iconPainterRes = R.drawable.ic_move,
                                    onClick = onMove,
                                    compact = true,
                                )
                            }
                        }
                        if (!app.isHidden) {
                            item(key = "ctx_folder") {
                                GlassTvOsMenuRow(
                                    title = stringResource(R.string.app_menu_move_to_folder),
                                    subtitle = if (!currentFolderName.isNullOrBlank()) {
                                        stringResource(R.string.app_menu_current_folder_format, currentFolderName)
                                    } else {
                                        stringResource(R.string.app_menu_move_to_folder_desc)
                                    },
                                    accentColor = scheme.primary,
                                    iconVector = null,
                                    iconPainterRes = R.drawable.ic_folder,
                                    onClick = onMoveToFolder,
                                    compact = true,
                                )
                            }
                        }
                        item(key = "ctx_hidden") {
                            GlassTvOsMenuRow(
                                title = if (app.isHidden) {
                                    stringResource(R.string.app_menu_unhide)
                                } else {
                                    stringResource(R.string.app_menu_hide)
                                },
                                subtitle = stringResource(R.string.apps_tab_hidden),
                                accentColor = scheme.tertiary,
                                iconVector = null,
                                iconPainterRes = R.drawable.ic_visibility_off,
                                onClick = onToggleHidden,
                                compact = true,
                            )
                        }
                        item(key = "ctx_info") {
                            GlassTvOsMenuRow(
                                title = stringResource(R.string.app_menu_info),
                                subtitle = stringResource(R.string.app_menu_info_desc),
                                accentColor = scheme.onSurfaceVariant,
                                iconVector = Icons.Rounded.Settings,
                                iconPainterRes = null,
                                onClick = onOpenAppInfo,
                                compact = true,
                            )
                        }
                        item(key = "ctx_uninstall") {
                            GlassTvOsMenuRow(
                                title = stringResource(R.string.app_menu_uninstall),
                                subtitle = app.packageName,
                                accentColor = scheme.error,
                                iconVector = Icons.Rounded.Delete,
                                iconPainterRes = null,
                                onClick = onUninstall,
                                compact = true,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Info da App exclusiva Glass (`pureg_glass_info_da_app_2`): painel flutuante à
 * direita (`440.dp`, raio `22.dp`) com ícone real da app, pacote/versão e linhas
 * limpas (sem cartões dentro de cartões nem bordas permanentes) + confirmação de
 * desinstalação inline, mantendo a linha `Fechar` sempre alcançável por D-Pad.
 */
@Composable
fun GlassAppInfoSheet(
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
    val profile = LocalPerformanceProfile.current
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

    val iconRequest = remember(app.packageName, app.activityName, profile.preferRgb565) {
        AppIconRequest(
            packageName = app.packageName,
            activityName = app.activityName,
            preferBanner = false,
            targetWidthPx = 112,
            targetHeightPx = 112,
            preferRgb565 = profile.preferRgb565,
            padNonAdaptiveIcon = true,
        )
    }

    // Glass (ideia2 · Cinemático Split 42/58): diálogo centrado de vidro (700.dp, radius 28.dp)
    // com pré-visualização da app à esquerda e todas as ações visíveis sem corte à direita.
    val tokens = rememberGlassTvOsTokens()
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive

    fun dismissAndRestoreFocus() {
        if (confirmingUninstall) {
            confirmingUninstall = false
        } else {
            onDismiss()
            onClosedFocusRequester.requestFocusAfterDismiss()
        }
    }

    BackHandler { dismissAndRestoreFocus() }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = { dismissAndRestoreFocus() },
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
        ),
    ) {
        AttachModalBackdropBlur()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 48.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 700.dp)
                    .heightIn(max = 470.dp)
                    .glassTvOsSurface(
                        tokens = tokens,
                        cornerRadius = 28.dp,
                        ultraLight = ultraLight,
                        baseColor = tokens.glassStrong,
                    )
                    .onPreviewKeyEvent(confirmKeyGuard::onPreviewKeyEvent),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Coluna Esquerda (42%): Pré-visualização da app + versão/pacote
                    Column(
                        modifier = Modifier.weight(0.42f),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(tokens.cardRest, RoundedCornerShape(20.dp))
                                .padding(8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            AsyncImage(
                                model = iconRequest,
                                contentDescription = app.label,
                                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                            )
                        }
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = scheme.displayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 26.sp,
                            ),
                            color = tokens.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = buildString {
                                append(app.packageName)
                                if (!versionName.isNullOrBlank()) {
                                    append(" · v")
                                    append(versionName)
                                }
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.bodyFont),
                            color = tokens.textMuted,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(340.dp)
                            .background(tokens.border),
                    )

                    // Coluna Direita (58%): Todas as ações visíveis sem corte
                    val infoScrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .weight(0.58f)
                            .heightIn(max = 420.dp)
                            .verticalScroll(infoScrollState),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (confirmingUninstall) {
                            Text(
                                text = stringResource(R.string.app_info_uninstall_confirm_title, app.label),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = scheme.headlineFont,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = tokens.text,
                                maxLines = 2,
                                overflow = TextOverflow.Visible,
                            )
                            Text(
                                text = stringResource(R.string.app_info_uninstall_confirm_desc),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = scheme.bodyFont,
                                    fontSize = 13.sp,
                                ),
                                color = tokens.textMuted,
                                maxLines = 4,
                                overflow = TextOverflow.Visible,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                            GlassTvOsMenuRow(
                                title = stringResource(R.string.app_info_uninstall),
                                subtitle = app.packageName,
                                accentColor = scheme.error,
                                iconVector = Icons.Rounded.Delete,
                                iconPainterRes = null,
                                onClick = onUninstallConfirmed,
                                requestFocusOnAttach = firstFocus,
                                compact = true,
                            )
                            GlassTvOsMenuRow(
                                title = stringResource(R.string.app_menu_close),
                                subtitle = app.label,
                                accentColor = scheme.onSurfaceVariant,
                                iconVector = Icons.Rounded.Close,
                                iconPainterRes = null,
                                onClick = { confirmingUninstall = false },
                                compact = true,
                            )
                        } else {
                            GlassTvOsMenuRow(
                                title = stringResource(R.string.app_info_open),
                                subtitle = stringResource(R.string.app_menu_open_desc, app.label),
                                accentColor = scheme.primary,
                                iconVector = Icons.Rounded.PlayArrow,
                                iconPainterRes = null,
                                onClick = onOpenApp,
                                requestFocusOnAttach = firstFocus,
                                compact = true,
                            )
                            GlassTvOsMenuRow(
                                title = if (app.isFavorite) {
                                    stringResource(R.string.app_info_favorite_remove)
                                } else {
                                    stringResource(R.string.app_info_favorite_add)
                                },
                                subtitle = stringResource(R.string.home_favorites_title),
                                accentColor = scheme.secondary,
                                iconVector = Icons.Rounded.Star,
                                iconPainterRes = null,
                                onClick = onToggleFavorite,
                                compact = true,
                            )
                            GlassTvOsMenuRow(
                                title = if (app.isHidden) {
                                    stringResource(R.string.app_info_unhide)
                                } else {
                                    stringResource(R.string.app_info_hide)
                                },
                                subtitle = stringResource(R.string.apps_tab_hidden),
                                accentColor = scheme.tertiary,
                                iconVector = null,
                                iconPainterRes = R.drawable.ic_visibility_off,
                                onClick = onToggleHidden,
                                compact = true,
                            )
                            GlassTvOsMenuRow(
                                title = stringResource(R.string.app_info_system),
                                subtitle = stringResource(R.string.app_menu_info_desc),
                                accentColor = scheme.onSurfaceVariant,
                                iconVector = Icons.Rounded.Settings,
                                iconPainterRes = null,
                                onClick = onOpenSystemInfo,
                                compact = true,
                            )
                            if (!app.isSystemApp) {
                                GlassTvOsMenuRow(
                                    title = stringResource(R.string.app_info_uninstall),
                                    subtitle = app.packageName,
                                    accentColor = scheme.error,
                                    iconVector = Icons.Rounded.Delete,
                                    iconPainterRes = null,
                                    onClick = { confirmingUninstall = true },
                                    compact = true,
                                )
                            }
                            GlassTvOsMenuRow(
                                title = stringResource(R.string.app_menu_close),
                                subtitle = app.label,
                                accentColor = scheme.onSurfaceVariant,
                                iconVector = Icons.Rounded.Close,
                                iconPainterRes = null,
                                onClick = {
                                    onDismiss()
                                    onClosedFocusRequester.requestFocusAfterDismiss()
                                },
                                compact = true,
                            )
                        }
                    }
                }
            }
        }
    }
}
