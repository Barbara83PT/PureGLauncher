package io.pureg.launcher.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.components.SettingsSystemStatus
import io.pureg.launcher.ui.components.readSettingsSystemStatus
import io.pureg.launcher.ui.theme.LocalClockTickMillisFlow
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.PureGVisualScheme
import io.pureg.launcher.ui.theme.nothingDotMatrixBackground
import io.pureg.launcher.ui.theme.prismaGlassBrush
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Ecrã dedicado de Widgets 100% embutidos na app (Relógio & Data, Meteorologia,
 * A Tocar Agora, VPN/DNS, Armazenamento e Memória RAM) adaptado aos 9 perfis Dia/Noite.
 */
@Composable
fun WidgetsScreen(
    uiState: LauncherUiState,
    onRefreshWidgets: () -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToWatchNext: () -> Unit = {},
    onOpenVpnSettings: () -> Unit = {},
    onOpenNowPlayingApp: () -> Unit = {},
    topBarFocusRequester: FocusRequester? = null,
    firstContentFocusRequester: FocusRequester? = null,
    onWidgetLayoutChange: (List<io.pureg.launcher.feature.widgets.WidgetLayoutEntry>) -> Unit = {},
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val context = LocalContext.current

    var systemStatus by remember { mutableStateOf(SettingsSystemStatus()) }
    LaunchedEffect(uiState.orbitBucketMillis) {
        systemStatus = withContext(Dispatchers.IO) {
            readSettingsSystemStatus(context)
        }
    }

    val locale = Locale.getDefault()
    val weather = uiState.weatherState
    val weatherTemp = weather.temperatureCelsius?.let { "$it°C" } ?: "--"
    val weatherDetail = when {
        !weather.isConfigured -> stringResource(R.string.weather_not_configured)
        weather.isLoading && weather.temperatureCelsius == null -> stringResource(R.string.weather_loading)
        weather.temperatureCelsius == null -> stringResource(R.string.weather_error)
        weather.cityName.isNotBlank() -> "${weather.cityName} · ${stringResource(weather.conditionLabelRes())}"
        else -> stringResource(weather.conditionLabelRes())
    }
    val nowPlaying = uiState.nowPlaying
    val queueCount = remember(uiState.watchNextShelves) { uiState.watchNextShelves.sumOf { it.items.size } }
    val dns = uiState.privateDnsState
    val isProtectionActive = dns.isLocalVpnActive || dns.isSystemHostnameActive
    val dnsHostText = dns.activeLocalVpnHostname ?: dns.systemSpecifier ?: dns.effectiveHostname.orEmpty()
    val freeStorageGb = (systemStatus.storageTotalGb - systemStatus.storageUsedGb).coerceAtLeast(0f)
    val storageHeadline = String.format(locale, "%.1f / %.1f GB", freeStorageGb, systemStatus.storageTotalGb)
    val storageUsedPct = if (systemStatus.storageTotalGb > 0f) {
        ((systemStatus.storageUsedGb / systemStatus.storageTotalGb) * 100f).toInt().coerceIn(0, 100)
    } else 0
    val ramHeadline = String.format(locale, "%.1f / %.1f GB", systemStatus.ramUsedGb, systemStatus.ramTotalGb)
    val ramSummarySub = stringResource(
        if (ultraLight) R.string.widgets_ultra_light_on else R.string.widgets_ultra_light_off,
    )

    val isOled = scheme.profile == PureGDesignProfile.MATERIAL_OLED
    var showManageWidgets by remember { mutableStateOf(false) }
    val manageWidgetsFocusRequester = remember { FocusRequester() }

    val visibleWidgetIds = remember(uiState.widgetLayout) {
        uiState.widgetLayout.filter { it.enabled }.map { it.id }.toSet()
    }
    val widgetSizeById = remember(uiState.widgetLayout) {
        uiState.widgetLayout.associate { it.id to it.size }
    }
    val orderedActiveWidgets = remember(uiState.widgetLayout) {
        uiState.widgetLayout.filter { it.enabled }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .then(if (isOled) Modifier.background(scheme.surfaceDim) else Modifier)
            .then(
                if (scheme.profile == PureGDesignProfile.NOTHING_DOT) {
                    Modifier.nothingDotMatrixBackground(scheme)
                } else {
                    Modifier
                },
            )
            .padding(start = 48.dp, end = 48.dp, top = 8.dp, bottom = 27.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .background(scheme.sheetSurface, CircleShape)
                    .border(1.dp, scheme.sheetBorder, CircleShape)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = if (scheme.profile.isNothing) stringResource(R.string.nav_widgets).uppercase() else stringResource(R.string.nav_widgets),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = scheme.displayFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 24.sp,
                    ),
                    color = scheme.onSurface,
                )
            }

            WidgetsRefreshButton(
                label = stringResource(R.string.widgets_manage_title),
                onClick = { showManageWidgets = true },
                modifier = Modifier.focusRequester(manageWidgetsFocusRequester),
            )

            WidgetsRefreshButton(
                label = stringResource(R.string.widgets_refresh),
                onClick = onRefreshWidgets,
                modifier = Modifier.focusProperties {
                    if (topBarFocusRequester != null) {
                        up = topBarFocusRequester
                    }
                    if (firstContentFocusRequester != null) {
                        down = firstContentFocusRequester
                    }
                },
            )
        }

        if (visibleWidgetIds.isEmpty()) {
            // Sem widgets: o dono do requester de descida da TopBar fica no botão
            // "Gerir Widgets" (focável logo acima) — BAIXO nunca fica sem alvo.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 48.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.widgets_manage_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = scheme.headlineFont, fontSize = 18.sp),
                    color = scheme.onSurfaceVariant,
                )
                if (firstContentFocusRequester != null) {
                    WidgetsRefreshButton(
                        label = stringResource(R.string.widgets_manage_title),
                        onClick = { showManageWidgets = true },
                        modifier = Modifier
                            .focusRequester(firstContentFocusRequester)
                            .focusProperties {
                                if (topBarFocusRequester != null) up = topBarFocusRequester
                            },
                    )
                }
            }
        } else {
        val clockTile: @Composable (Modifier, Color?, Color?) -> Unit = { m, bgOverride, fgOverride ->
            val entryModifier = m
                .then(
                    if (firstContentFocusRequester != null) {
                        Modifier.focusRequester(firstContentFocusRequester)
                    } else {
                        Modifier
                    },
                )
                .then(
                    if (topBarFocusRequester != null) {
                        Modifier.focusProperties { up = topBarFocusRequester }
                    } else {
                        Modifier
                    },
                )
            val clockTickMillis by LocalClockTickMillisFlow.current.collectAsStateWithLifecycle()
            val zonedNow = remember(clockTickMillis) {
                Instant.ofEpochMilli(clockTickMillis).atZone(ZoneId.systemDefault())
            }
            val timeText = remember(zonedNow, locale) {
                zonedNow.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
            }
            val dateText = remember(zonedNow, locale) {
                zonedNow.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale))
                    .replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
            }
            WidgetsTelemetryTile(
                tag = dateText.substringBefore(","),
                headline = timeText,
                subtitle = dateText,
                accentColor = fgOverride ?: scheme.primary,
                scheme = scheme,
                ultraLight = ultraLight,
                headlineLarge = true,
                containerColorOverride = bgOverride,
                contentColorOverride = fgOverride,
                onClick = onRefreshWidgets,
                modifier = entryModifier,
            )
        }
        val weatherTile: @Composable (Modifier, Color?, Color?) -> Unit = { m, bgOverride, fgOverride ->
            WidgetsTelemetryTile(
                tag = weather.cityName.ifBlank { stringResource(R.string.weather_not_configured) },
                headline = weatherTemp,
                subtitle = weatherDetail,
                accentColor = fgOverride ?: scheme.secondary,
                scheme = scheme,
                ultraLight = ultraLight,
                containerColorOverride = bgOverride,
                contentColorOverride = fgOverride,
                onClick = onRefreshWidgets,
                modifier = m,
            )
        }
        val mediaTile: @Composable (Modifier, Color?, Color?) -> Unit = { m, bgOverride, fgOverride ->
            val mediaTitle = nowPlaying?.title
                ?: uiState.watchNextShelves.firstOrNull()?.items?.firstOrNull()?.title
                ?: stringResource(R.string.nav_watch_next)
            val mediaSub = when {
                nowPlaying != null -> nowPlaying.artist.takeIf { it.isNotBlank() } ?: nowPlaying.appLabel
                queueCount > 0 -> stringResource(R.string.watch_next_queue_count_other, queueCount)
                else -> stringResource(R.string.screensaver_toggle_now_playing_desc)
            }
            WidgetsTelemetryTile(
                tag = stringResource(R.string.home_now_playing_title),
                headline = mediaTitle,
                subtitle = mediaSub,
                accentColor = fgOverride ?: scheme.tertiary,
                scheme = scheme,
                ultraLight = ultraLight,
                containerColorOverride = bgOverride,
                contentColorOverride = fgOverride,
                onClick = if (nowPlaying != null) onOpenNowPlayingApp else onNavigateToWatchNext,
                modifier = m,
            )
        }
        val networkTile: @Composable (Modifier, Color?, Color?) -> Unit = { m, bgOverride, fgOverride ->
            WidgetsTelemetryTile(
                tag = stringResource(R.string.top_bar_vpn_label),
                headline = if (isProtectionActive) stringResource(R.string.settings_private_dns_title) else "DNS",
                subtitle = if (dnsHostText.isNotBlank()) dnsHostText else ramSummarySub,
                accentColor = fgOverride ?: if (isProtectionActive) scheme.success else scheme.error,
                scheme = scheme,
                ultraLight = ultraLight,
                containerColorOverride = bgOverride,
                contentColorOverride = fgOverride,
                onClick = onOpenVpnSettings,
                modifier = m,
            )
        }
        val storageTile: @Composable (Modifier, Color?, Color?) -> Unit = { m, bgOverride, fgOverride ->
            WidgetsTelemetryTile(
                tag = stringResource(R.string.widgets_storage_title),
                headline = storageHeadline,
                subtitle = "${stringResource(R.string.widgets_system_box_tag)} · $storageUsedPct%",
                accentColor = fgOverride ?: scheme.primary,
                scheme = scheme,
                ultraLight = ultraLight,
                containerColorOverride = bgOverride,
                contentColorOverride = fgOverride,
                onClick = onRefreshWidgets,
                modifier = m,
            )
        }
        val ramTile: @Composable (Modifier, Color?, Color?) -> Unit = { m, bgOverride, fgOverride ->
            WidgetsTelemetryTile(
                tag = stringResource(R.string.widgets_ram_title),
                headline = ramHeadline,
                subtitle = ramSummarySub,
                accentColor = fgOverride ?: scheme.accent,
                scheme = scheme,
                ultraLight = ultraLight,
                containerColorOverride = bgOverride,
                contentColorOverride = fgOverride,
                onClick = onRefreshWidgets,
                modifier = m,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Grelha responsiva ordenada pela ordem real persistida (sem buracos):
            // Compacto = 1 coluna (span 1/2), Largo = linha inteira (span 2/2). Envolve para a linha seguinte.
            val widgetTileById: Map<io.pureg.launcher.feature.widgets.BuiltinWidgetId, @Composable (Modifier, Color?, Color?) -> Unit> = mapOf(
                io.pureg.launcher.feature.widgets.BuiltinWidgetId.CLOCK to clockTile,
                io.pureg.launcher.feature.widgets.BuiltinWidgetId.WEATHER to weatherTile,
                io.pureg.launcher.feature.widgets.BuiltinWidgetId.MEDIA to mediaTile,
                io.pureg.launcher.feature.widgets.BuiltinWidgetId.NETWORK to networkTile,
                io.pureg.launcher.feature.widgets.BuiltinWidgetId.STORAGE to storageTile,
                io.pureg.launcher.feature.widgets.BuiltinWidgetId.RAM to ramTile,
            )
            fun paletteFor(id: io.pureg.launcher.feature.widgets.BuiltinWidgetId): Pair<Color?, Color?> = when (scheme.profile) {
                PureGDesignProfile.MATERIAL_EXPRESSIVE -> when (id) {
                    io.pureg.launcher.feature.widgets.BuiltinWidgetId.CLOCK -> scheme.tertiaryContainer to scheme.onTertiaryContainer
                    io.pureg.launcher.feature.widgets.BuiltinWidgetId.MEDIA -> scheme.primaryContainer to scheme.onPrimaryContainer
                    io.pureg.launcher.feature.widgets.BuiltinWidgetId.NETWORK,
                    io.pureg.launcher.feature.widgets.BuiltinWidgetId.STORAGE -> scheme.secondaryContainer to scheme.onSecondaryContainer
                    else -> scheme.surfaceContainer to scheme.onSurface
                }
                PureGDesignProfile.MATERIAL_TONAL -> null to null
                PureGDesignProfile.MATERIAL_OLED -> scheme.surfaceContainerLow to scheme.onSurface
                PureGDesignProfile.GLASS_MONOCHROME -> null to null
                PureGDesignProfile.GLASS_CRISTAL -> if (id == io.pureg.launcher.feature.widgets.BuiltinWidgetId.CLOCK) scheme.itemSelectedBg to scheme.itemSelectedText else null to null
                PureGDesignProfile.GLASS_PRISMA -> null to null
                PureGDesignProfile.NOTHING_DOT -> null to null
                PureGDesignProfile.NOTHING_GLYPH -> null to null
                PureGDesignProfile.NOTHING_MONO -> if (id == io.pureg.launcher.feature.widgets.BuiltinWidgetId.CLOCK) scheme.itemSelectedBg to scheme.itemSelectedText else null to null
            }
            val rows = mutableListOf<List<io.pureg.launcher.feature.widgets.WidgetLayoutEntry>>()
            var currentRow = mutableListOf<io.pureg.launcher.feature.widgets.WidgetLayoutEntry>()
            var usedCols = 0
            for (entry in orderedActiveWidgets) {
                val cols = if (entry.size == io.pureg.launcher.feature.widgets.WidgetSize.WIDE) 2 else 1
                if (cols == 2 && usedCols == 1) {
                    rows += currentRow
                    currentRow = mutableListOf()
                    usedCols = 0
                }
                currentRow += entry
                usedCols += cols
                if (usedCols >= 2) {
                    rows += currentRow
                    currentRow = mutableListOf()
                    usedCols = 0
                }
            }
            if (currentRow.isNotEmpty()) rows += currentRow
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                rows.forEach { rowEntries ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        rowEntries.forEach { entry ->
                            val tile = widgetTileById.getValue(entry.id)
                            val (bg, fg) = paletteFor(entry.id)
                            val isFirstActive = orderedActiveWidgets.firstOrNull()?.id == entry.id
                            val entryModifier = Modifier
                                .weight(if (entry.size == io.pureg.launcher.feature.widgets.WidgetSize.WIDE) 2f else 1f)
                                .fillMaxHeight()
                                .then(
                                    if (isFirstActive && firstContentFocusRequester != null) {
                                        Modifier.focusRequester(firstContentFocusRequester)
                                    } else {
                                        Modifier
                                    },
                                )
                                .then(
                                    if (isFirstActive && topBarFocusRequester != null) {
                                        Modifier.focusProperties { up = topBarFocusRequester }
                                    } else {
                                        Modifier
                                    },
                                )
                            tile(entryModifier, bg, fg)
                        }
                    }
                }
            }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    text = stringResource(R.string.widgets_builtin_badge),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = scheme.labelFont),
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier
                        .background(scheme.sheetSurface, CircleShape)
                        .border(1.dp, scheme.sheetBorder, CircleShape)
                        .padding(horizontal = 14.dp, vertical = 5.dp),
                )
            }
        }
    }

    if (showManageWidgets) {
        io.pureg.launcher.ui.components.ManageWidgetsDialog(
            layout = uiState.widgetLayout,
            onLayoutChange = onWidgetLayoutChange,
            onDismiss = { showManageWidgets = false },
            onClosedFocusRequester = manageWidgetsFocusRequester,
        )
    }
}

@Composable
private fun WidgetsTelemetryTile(
    tag: String,
    headline: String,
    subtitle: String,
    accentColor: Color,
    scheme: PureGVisualScheme,
    ultraLight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    headlineLarge: Boolean = false,
    containerColorOverride: Color? = null,
    contentColorOverride: Color? = null,
) {
    val cardShape = RoundedCornerShape(scheme.cardRadius)
    var isFocused by remember { mutableStateOf(false) }
    val normalBg = containerColorOverride ?: scheme.itemNormalBg
    val normalFg = contentColorOverride ?: scheme.onSurface
    val normalMuted = if (contentColorOverride != null) contentColorOverride.copy(alpha = 0.85f) else scheme.onSurfaceVariant
    val resolvedFg = if (isFocused) scheme.itemFocusedText else normalFg
    val resolvedMuted = if (isFocused) scheme.itemFocusedText.copy(alpha = 0.85f) else normalMuted
    val resolvedAccent = if (isFocused) scheme.itemFocusedText else accentColor
    val restingBorderColor = when {
        scheme.profile == PureGDesignProfile.NOTHING_GLYPH -> scheme.onSurface.copy(alpha = 0.45f)
        else -> scheme.itemNormalBorder
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = normalBg,
            contentColor = normalFg,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (scheme.profile == PureGDesignProfile.GLASS_PRISMA) {
                Border(BorderStroke(1.2.dp, prismaGlassBrush(scheme.isDay)), shape = cardShape)
            } else {
                Border(BorderStroke(1.dp, restingBorderColor), shape = cardShape)
            },
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = cardShape),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(resolvedAccent, CircleShape),
                )
                Text(
                    text = if (scheme.profile.isNothing) tag.uppercase() else tag,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = scheme.labelFont,
                        fontSize = 12.sp,
                        letterSpacing = if (scheme.profile.isNothing) 0.8.sp else 0.1.sp,
                    ),
                    color = resolvedAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Text(
                text = headline,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = scheme.displayFont,
                    fontSize = if (headlineLarge) 38.sp else 23.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = resolvedFg,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = scheme.bodyFont,
                    fontSize = 13.sp,
                ),
                color = resolvedMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun WidgetsRefreshButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val buttonShape = RoundedCornerShape(scheme.pillRadius)

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape = buttonShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = scheme.itemNormalBg,
            contentColor = scheme.onSurface,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, scheme.itemNormalBorder),
                shape = buttonShape,
            ),
            focusedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = buttonShape,
            ),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else scheme.focusScale,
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
                    fontFamily = scheme.labelFont,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
    }
}
