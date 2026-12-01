package io.pureg.launcher.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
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
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.widgets.VerifiedWidgetCardData
import io.pureg.launcher.feature.widgets.WidgetEntitlementStatus
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.components.PureGStatusPill
import io.pureg.launcher.ui.components.expressiveFocusChrome
import io.pureg.launcher.ui.glass.liquidGlassBackground
import io.pureg.launcher.ui.theme.LocalExpressiveVisualConfig
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.TvFocusDefaults

/**
 * Ecrã dedicado para extensões modulares `PureGLauncherWidget` validadas por SHA-256.
 */
@Composable
fun WidgetsScreen(
    uiState: LauncherUiState,
    onRefreshWidgets: () -> Unit,
    onOpenWidget: (VerifiedWidgetCardData) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hostState = uiState.widgetHostState
    val widgets = hostState.widgets

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 48.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.nav_widgets),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 28.sp,
                    shadow = PureGTokens.TextShadow,
                ),
                color = PureGTokens.WallpaperText,
            )

            WidgetsRefreshButton(
                label = stringResource(R.string.widgets_refresh),
                onClick = onRefreshWidgets,
            )
        }

        if (hostState.rejectedPluginCount > 0) {
            WidgetsSecurityNoticeBar(
                text = stringResource(
                    R.string.widgets_host_rejected_notice,
                    hostState.rejectedPluginCount,
                ),
            )
        }

        if (widgets.isEmpty()) {
            WidgetsEmptyHostCard(
                onRefreshWidgets = onRefreshWidgets,
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 260.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(top = 4.dp, bottom = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(
                    items = widgets,
                    key = { it.widgetId },
                ) { widget ->
                    VerifiedWidgetGridCard(
                        widget = widget,
                        onClick = { onOpenWidget(widget) },
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetsRefreshButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val buttonShape = CircleShape

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape = buttonShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = PureGTokens.SurfaceElevated,
            contentColor = PureGTokens.OnSurface,
            focusedContainerColor = PureGTokens.FocusSurface,
            focusedContentColor = PureGTokens.FocusContent,
            pressedContainerColor = PureGTokens.FocusSurface,
            pressedContentColor = PureGTokens.FocusContent,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, PureGTokens.BorderSubtle),
                shape = buttonShape,
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, PureGTokens.BorderFocused),
                shape = buttonShape,
            ),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else 1.04f,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
    }
}

@Composable
private fun VerifiedWidgetGridCard(
    widget: VerifiedWidgetCardData,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val widgetShape = RoundedCornerShape(20.dp)
    val useGlass = LocalExpressiveVisualConfig.current.enableLiquidGlassShader
    var isFocused by remember { mutableStateOf(false) }
    val subtitleText = when (widget.entitlementStatus) {
        WidgetEntitlementStatus.GRANTED ->
            widget.primaryValue ?: widget.subtitle

        WidgetEntitlementStatus.REQUIRES_PURCHASE,
        WidgetEntitlementStatus.BILLING_NOT_CONNECTED,
        -> stringResource(R.string.widgets_host_billing_pending)
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(136.dp)
            .onFocusChanged { isFocused = it.isFocused }
            .then(
                if (useGlass && !isFocused) {
                    Modifier.liquidGlassBackground(
                        shape = widgetShape,
                        cornerRadius = 20.dp,
                        fallbackColor = PureGColors.SurfaceContainer,
                        baseTintColor = PureGColors.SurfaceLow,
                        interiorAlpha = 0.82f,
                        interiorMix = 0.50f,
                        bezelDp = 12.dp,
                    )
                } else {
                    Modifier
                },
            )
            .expressiveFocusChrome(
                isFocused = isFocused,
                cornerRadius = 20.dp,
                accentPrimary = PureGColors.Primary,
                accentSecondary = PureGColors.Secondary,
                drawUnfocusedHairline = !useGlass,
            ),
        shape = ClickableSurfaceDefaults.shape(shape = widgetShape),
        colors = TvFocusDefaults.cardColors(
            containerColor = if (useGlass) Color.Transparent else PureGColors.SurfaceContainer,
            focusedContainerColor = PureGColors.SurfaceHigh,
        ),
        border = TvFocusDefaults.expressiveCardBorder(shape = widgetShape),
        scale = TvFocusDefaults.cardScale(isBanner = false),
        glow = TvFocusDefaults.cardGlow(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_apps_grid),
                    contentDescription = null,
                    tint = PureGColors.Primary,
                    modifier = Modifier.size(22.dp),
                )
                if (widget.primaryValue != null) {
                    PureGStatusPill(
                        text = stringResource(R.string.widgets_host_security_badge),
                        containerColor = PureGColors.SurfaceLow,
                        contentColor = PureGColors.Primary,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = widget.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = PureGColors.OnBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                    ),
                    color = PureGColors.OnSurfaceMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun WidgetsEmptyHostCard(
    onRefreshWidgets: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val useGlass = LocalExpressiveVisualConfig.current.enableLiquidGlassShader
    val emptyShape = RoundedCornerShape(24.dp)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .then(
                if (useGlass) {
                    Modifier.liquidGlassBackground(
                        shape = emptyShape,
                        cornerRadius = 24.dp,
                        fallbackColor = PureGColors.SurfaceContainer.copy(alpha = 0.65f),
                        baseTintColor = PureGColors.SurfaceLow,
                        interiorAlpha = 0.80f,
                        interiorMix = 0.52f,
                        bezelDp = 16.dp,
                    )
                } else {
                    Modifier
                },
            ),
        shape = emptyShape,
        colors = SurfaceDefaults.colors(
            containerColor = if (useGlass) Color.Transparent else PureGTokens.SurfacePanelScrim,
            contentColor = PureGTokens.OnSurface,
        ),
        border = Border(
            border = BorderStroke(1.dp, PureGTokens.BorderSubtle),
            shape = emptyShape,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .background(
                        color = PureGColors.PrimaryContainer.copy(alpha = 0.40f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_apps_grid),
                    contentDescription = null,
                    tint = PureGColors.Primary,
                    modifier = Modifier.size(28.dp),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.widgets_host_empty_title),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 19.sp,
                ),
                color = PureGColors.OnBackground,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.widgets_host_empty_desc),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 14.sp,
                ),
                color = PureGColors.OnSurfaceMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 580.dp),
            )

            Spacer(modifier = Modifier.height(18.dp))

            PureGStatusPill(
                text = stringResource(R.string.widgets_host_security_badge),
                containerColor = PureGColors.Primary.copy(alpha = 0.16f),
                contentColor = PureGColors.Primary,
            )

            Spacer(modifier = Modifier.height(14.dp))

            WidgetsRefreshButton(
                label = stringResource(R.string.widgets_refresh),
                onClick = onRefreshWidgets,
            )
        }
    }
}

@Composable
private fun WidgetsSecurityNoticeBar(
    text: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = SurfaceDefaults.colors(
            containerColor = PureGColors.SurfaceContainer.copy(alpha = 0.55f),
            contentColor = PureGColors.OnSurfaceMuted,
        ),
        border = Border.None,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_shield_clean),
                contentDescription = null,
                tint = PureGColors.Error,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = PureGColors.OnSurfaceMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
