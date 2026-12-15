package io.pureg.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.layout.ContentScale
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
import coil3.compose.AsyncImage
import io.pureg.launcher.R
import io.pureg.launcher.feature.apps.AppIconRequest
import io.pureg.launcher.feature.apps.InstalledApp
import io.pureg.launcher.ui.glass.PureGSideSheet
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGDesignProfile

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
    val isMonochromeAdaptive = scheme.profile == PureGDesignProfile.GLASS_MONOCHROME ||
        scheme.profile == PureGDesignProfile.NOTHING_MONO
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
        runCatching { onClosedFocusRequester?.requestFocus() }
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

    PureGSideSheet(
        title = stringResource(R.string.home_favorites_title),
        subtitle = stringResource(R.string.settings_favorites_instant_hint),
        onDismiss = { close() },
        fillMaxSafeHeight = true,
        onClosedFocusRequester = onClosedFocusRequester,
        footerContent = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PureGFilterChip(
                    label = stringResource(R.string.onboarding_finish),
                    selected = true,
                    onClick = { onApply(selectedPackages) },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(applyFocusRequester),
                )
                PureGFilterChip(
                    label = stringResource(R.string.onboarding_back),
                    selected = false,
                    onClick = { close() },
                    modifier = Modifier.weight(1f),
                )
            }
        },
    ) {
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
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                items(sortedApps, key = { it.packageName }) { app ->
                    val isFirstApp = sortedApps.firstOrNull()?.packageName == app.packageName
                    val isSelected = app.packageName in selectedPackages
                    val shape = RoundedCornerShape(scheme.cardRadius)
                    Surface(
                        onClick = {
                            selectedPackages = if (isSelected) {
                                selectedPackages - app.packageName
                            } else {
                                selectedPackages + app.packageName
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .then(
                                if (isFirstApp) Modifier.focusRequester(firstAppFocusRequester) else Modifier,
                            ),
                        shape = ClickableSurfaceDefaults.shape(shape = shape),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = if (isSelected) {
                                scheme.itemSelectedBg
                            } else {
                                scheme.itemNormalBg.copy(alpha = 0.55f)
                            },
                            focusedContainerColor = scheme.itemFocusedBg,
                            contentColor = if (isSelected) scheme.itemSelectedText else scheme.onSurface,
                            focusedContentColor = scheme.itemFocusedText,
                        ),
                        border = ClickableSurfaceDefaults.border(
                            border = if (isSelected) {
                                Border(
                                    BorderStroke(scheme.selectedBorderWidth, scheme.itemSelectedBorder),
                                    shape = shape,
                                )
                            } else {
                                Border.None
                            },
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
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                            )
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 14.sp,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected) {
                                Text(
                                    text = "✓",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                    ),
                                    color = scheme.accent,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
