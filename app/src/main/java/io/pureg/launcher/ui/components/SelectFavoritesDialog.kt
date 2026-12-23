package io.pureg.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.ui.layout.ContentScale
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
import coil3.compose.AsyncImage
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.apps.AppIconRequest
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.ui.glass.PureGSideSheet
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.themes.nothing.NothingOverlayCardShell

/**
 * Painel lateral estilo TV para selecionar e alternar aplicações favoritas numa lista vertical,
 * com confirmação fixa no rodapé (sem obrigar a subir ao topo para concluir).
 */
@Composable
fun SelectFavoritesDialog(
    allActiveApps: List<InstalledApp>,
    initialFavoritePackages: Set<String>,
    onApply: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val firstAppFocusRequester = remember { FocusRequester() }
    val applyFocusRequester = remember { FocusRequester() }
    var selectedPackages by remember(initialFavoritePackages) {
        mutableStateOf(initialFavoritePackages)
    }

    val sortedApps = remember(allActiveApps) {
        allActiveApps.sortedWith(compareBy { it.label.lowercase() })
    }

    fun close() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }

    LaunchedEffect(sortedApps.isNotEmpty()) {
        runCatching {
            if (sortedApps.isNotEmpty()) {
                firstAppFocusRequester.requestFocus()
            } else {
                applyFocusRequester.requestFocus()
            }
        }
    }

    val favoritesFooter: @Composable ColumnScope.() -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PureGFilterChip(
                label = stringResource(R.string.onboarding_finish),
                selected = true,
                onClick = {
                    onApply(selectedPackages)
                    onClosedFocusRequester.requestFocusAfterDismiss()
                },
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(applyFocusRequester),
            )
            if (!scheme.profile.isNothing) {
                PureGFilterChip(
                    label = stringResource(R.string.onboarding_back),
                    selected = false,
                    onClick = { close() },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    if (scheme.profile.isNothing) {
        // Lote 2B — Nothing (Dot-Matrix Modular): side-sheet técnico à direita;
        // BACK fecha sem aplicar (sem chip «Back» redundante no rodapé).
        NothingOverlayCardShell(
            title = stringResource(R.string.home_favorites_title),
            subtitle = stringResource(R.string.settings_favorites_instant_hint),
            onDismiss = { close() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
            footerContent = favoritesFooter,
        ) {
            SelectFavoritesContent(
                sortedApps = sortedApps,
                selectedPackages = selectedPackages,
                firstAppFocusRequester = firstAppFocusRequester,
                onToggle = { app ->
                    selectedPackages = if (app.packageName in selectedPackages) {
                        selectedPackages - app.packageName
                    } else {
                        selectedPackages + app.packageName
                    }
                },
            )
        }
        return
    }

    PureGSideSheet(
        title = stringResource(R.string.home_favorites_title),
        subtitle = stringResource(R.string.settings_favorites_instant_hint),
        onDismiss = { close() },
        fillMaxSafeHeight = true,
        onClosedFocusRequester = onClosedFocusRequester,
        footerContent = favoritesFooter,
    ) {
        SelectFavoritesContent(
            sortedApps = sortedApps,
            selectedPackages = selectedPackages,
            firstAppFocusRequester = firstAppFocusRequester,
            onToggle = { app ->
                selectedPackages = if (app.packageName in selectedPackages) {
                    selectedPackages - app.packageName
                } else {
                    selectedPackages + app.packageName
                }
            },
        )
    }
}

@Composable
private fun ColumnScope.SelectFavoritesContent(
    sortedApps: List<InstalledApp>,
    selectedPackages: Set<String>,
    firstAppFocusRequester: FocusRequester,
    onToggle: (InstalledApp) -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    if (sortedApps.isEmpty()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = stringResource(R.string.empty_favorites_title),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                color = scheme.onSurfaceVariant,
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalFadingEdges(enabled = !ultraLight),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
        ) {
            items(sortedApps, key = { it.packageName }) { app ->
                val isFirstApp = sortedApps.firstOrNull()?.packageName == app.packageName
                val isSelected = app.packageName in selectedPackages
                val rowRadius = if (scheme.profile.isGlass) 16.dp else scheme.chipRadius
                val shape = RoundedCornerShape(rowRadius)
                Surface(
                    onClick = { onToggle(app) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .then(
                            if (isFirstApp) Modifier.focusRequester(firstAppFocusRequester) else Modifier,
                        ),
                    shape = ClickableSurfaceDefaults.shape(shape = shape),
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = when {
                            isSelected && scheme.profile.isMaterial -> scheme.surfaceContainerHigh
                            isSelected -> scheme.itemSelectedBg
                            scheme.profile.isMaterial -> androidx.compose.ui.graphics.Color.Transparent
                            else -> scheme.itemNormalBg
                        },
                        focusedContainerColor = scheme.itemFocusedBg,
                        contentColor = if (isSelected) scheme.itemSelectedText else scheme.onSurface,
                        focusedContentColor = scheme.itemFocusedText,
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AsyncImage(
                            model = AppIconRequest(
                                packageName = app.packageName,
                                activityName = app.activityName,
                                preferBanner = false,
                                targetWidthPx = 96,
                                targetHeightPx = 96,
                                preferRgb565 = false,
                            ),
                            contentDescription = app.label,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp)),
                        )
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = 14.sp,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
