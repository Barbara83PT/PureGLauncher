package io.pureg.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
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
import io.pureg.launcher.feature.apps.AppIconRequest
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.ui.theme.LiquidGlassVariant
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGTokens

/**
 * Menu dedicado para escolher rapidamente as aplicações favoritas do ecrã inicial:
 * mostra todas as apps ativas na box/TV, marca/desmarca com um clique e guarda ao carregar em Aplicar.
 */
@Composable
fun SelectFavoritesDialog(
    allActiveApps: List<InstalledApp>,
    initialFavoritePackages: Set<String>,
    onApply: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    fun close() {
        onDismiss()
        runCatching { onClosedFocusRequester?.requestFocus() }
    }
    val applyFocusRequester = remember { FocusRequester() }
    var selectedPackages by remember(initialFavoritePackages) {
        mutableStateOf(initialFavoritePackages)
    }

    val sortedApps = remember(allActiveApps) {
        allActiveApps.sortedBy { it.label.lowercase() }
    }
    val isMonochromeAdaptive = PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS &&
        PureGTokens.activeGlassVariant == LiquidGlassVariant.MONOCHROME_ADAPTIVE

    // Foco inicial na primeira app (nunca em "Concluir": um OK acidental não aplica).
    val firstAppFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { firstAppFocusRequester.requestFocus() }
    }

    Dialog(
        onDismissRequest = { close() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val scheme = LocalPureGVisualScheme.current
        val dialogShape = RoundedCornerShape(scheme.cardRadius)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PureGTokens.Scrim.copy(alpha = 0.52f))
                .padding(horizontal = 44.dp, vertical = 30.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 980.dp)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .clip(dialogShape)
                    .background(scheme.sheetSurface)
                    .border(BorderStroke(1.dp, scheme.sheetBorder), dialogShape)
                    .padding(26.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.home_favorites_title),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = scheme.headlineFont,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = scheme.onSurface,
                        )
                        Text(
                            text = "${selectedPackages.size} / ${sortedApps.size}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = scheme.labelFont),
                            color = scheme.primary,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FavoritesDialogButton(
                            label = stringResource(R.string.onboarding_back),
                            primary = false,
                            onClick = { close() },
                        )
                        FavoritesDialogButton(
                            label = stringResource(R.string.onboarding_finish),
                            primary = true,
                            onClick = { onApply(selectedPackages) },
                            modifier = Modifier.focusRequester(applyFocusRequester),
                        )
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 190.dp),
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    items(sortedApps, key = { it.packageName }) { app ->
                        val isFirstApp = sortedApps.firstOrNull()?.packageName == app.packageName
                        val isSelected = app.packageName in selectedPackages
                        val shape = RoundedCornerShape(14.dp)
                        Surface(
                            onClick = {
                                selectedPackages = if (isSelected) {
                                    selectedPackages - app.packageName
                                } else {
                                    selectedPackages + app.packageName
                                }
                            },
                            modifier = if (isFirstApp) Modifier.focusRequester(firstAppFocusRequester) else Modifier,
                            shape = ClickableSurfaceDefaults.shape(shape = shape),
                            colors = ClickableSurfaceDefaults.colors(
                                containerColor = if (isSelected) scheme.itemSelectedBg else scheme.itemNormalBg,
                                focusedContainerColor = scheme.itemFocusedBg,
                                contentColor = if (isSelected) scheme.itemSelectedText else scheme.onSurface,
                                focusedContentColor = scheme.itemFocusedText,
                            ),
                            border = ClickableSurfaceDefaults.border(
                                border = Border(
                                    BorderStroke(
                                        if (isSelected) scheme.selectedBorderWidth else 1.dp,
                                        if (isSelected) scheme.itemSelectedBorder else scheme.itemNormalBorder,
                                    ),
                                    shape = shape,
                                ),
                                focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AsyncImage(
                                    model = AppIconRequest(
                                        packageName = app.packageName,
                                        activityName = app.activityName,
                                        preferBanner = false,
                                        targetWidthPx = 96,
                                        targetHeightPx = 96,
                                        preferRgb565 = false,
                                        monochromeActive = isMonochromeAdaptive,
                                    ),
                                    contentDescription = app.label,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                )
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 13.sp,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (isSelected) {
                                    Text(
                                        text = "✓",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = PureGTokens.Accent,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoritesDialogButton(
    label: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val shape = RoundedCornerShape(scheme.pillRadius)
    Surface(
        onClick = onClick,
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (primary) scheme.itemSelectedBg else scheme.itemNormalBg,
            focusedContainerColor = scheme.itemFocusedBg,
            contentColor = if (primary) scheme.itemSelectedText else scheme.onSurface,
            focusedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                BorderStroke(
                    if (primary) scheme.selectedBorderWidth else 1.dp,
                    if (primary) scheme.itemSelectedBorder else scheme.itemNormalBorder,
                ),
                shape = shape,
            ),
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
        ),
        modifier = modifier,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
        )
    }
}
