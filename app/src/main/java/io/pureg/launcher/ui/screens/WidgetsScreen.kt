package io.pureg.launcher.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.dns.PrivateDnsLabels
import io.pureg.launcher.feature.dns.PrivateDnsMode
import io.pureg.launcher.feature.widgets.CpuThermalState
import io.pureg.launcher.feature.widgets.SystemNetworkType
import io.pureg.launcher.feature.widgets.SystemTelemetryCalculator
import io.pureg.launcher.feature.widgets.SystemTelemetryMonitor
import io.pureg.launcher.feature.widgets.SystemTelemetrySnapshot
import io.pureg.launcher.ui.LauncherUiState
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.PureGVisualScheme
import io.pureg.launcher.ui.theme.nothingDotMatrixBackground
import io.pureg.launcher.ui.themes.glass.GlassWidgetsTile
import io.pureg.launcher.ui.themes.glass.rememberGlassTvOsTokens
import io.pureg.launcher.ui.themes.nothing.NothingWidgetsTile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Separador Widgets com o catálogo enxuto de 2 widgets embutidos:
 * - **Sistema & Rede** (4 em 1 em tempo real: RAM + Armazenamento com barras de
 *   progresso, CPU em tempo real com fallback térmico e velocidade da net);
 * - **DNS Privado & VPN** (clique abre o painel de presets de DNS Privado;
 *   no flavor `playStore` mostra apenas «DNS Privado & Rede», sem VPN).
 *
 * Relógio, Meteorologia e A Tocar Agora continuam vivos no `HomeScreen`, na
 * Ilha Dinâmica e no Screensaver — nunca aqui.
 */
@Composable
fun WidgetsScreen(
    uiState: LauncherUiState,
    onRefreshWidgets: () -> Unit,
    modifier: Modifier = Modifier,
    onApplyPrivateDns: (PrivateDnsMode, String) -> Unit = { _, _ -> },
    onToggleLocalDnsVpn: (String) -> Unit = {},
    topBarFocusRequester: FocusRequester? = null,
    firstContentFocusRequester: FocusRequester? = null,
    onWidgetLayoutChange: (List<io.pureg.launcher.feature.widgets.WidgetLayoutEntry>) -> Unit = {},
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val context = LocalContext.current

    // Telemetria em tempo real: o polling corre apenas enquanto este ecrã está
    // composto (LaunchedEffect) — 1500ms em modo normal, 4000ms no Ultra-Leve.
    val telemetryMonitor = remember { SystemTelemetryMonitor(context) }
    var telemetry by remember { mutableStateOf(SystemTelemetrySnapshot()) }
    LaunchedEffect(ultraLight) {
        val intervalMillis = if (ultraLight) 4000L else 1500L
        while (true) {
            telemetry = withContext(Dispatchers.IO) { telemetryMonitor.sample() }
            delay(intervalMillis)
        }
    }

    var showManageWidgets by remember { mutableStateOf(false) }
    var showPrivateDnsDialog by remember { mutableStateOf(false) }
    val manageWidgetsFocusRequester = remember { FocusRequester() }
    val dnsCardFocusRequester = remember { FocusRequester() }

    val visibleWidgetIds = remember(uiState.widgetLayout) {
        uiState.widgetLayout.filter { it.enabled }.map { it.id }.toSet()
    }
    val orderedActiveWidgets = remember(uiState.widgetLayout) {
        uiState.widgetLayout.filter { it.enabled }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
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
            WidgetsRefreshButton(
                label = stringResource(R.string.widgets_manage_title),
                iconRes = R.drawable.ic_widgets,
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
            val systemNetworkCard: @Composable (Modifier) -> Unit = { m ->
                WidgetsTelemetryTile(
                    tag = stringResource(R.string.widgets_system_network_title),
                    headline = "",
                    subtitle = "",
                    accentColor = scheme.primary,
                    scheme = scheme,
                    ultraLight = ultraLight,
                    onClick = onRefreshWidgets,
                    modifier = m,
                    customContent = { isFocused ->
                        SystemNetworkCardContent(
                            telemetry = telemetry,
                            isFocused = isFocused,
                            scheme = scheme,
                        )
                    },
                )
            }
            val dnsCard: @Composable (Modifier) -> Unit = { m ->
                DnsPrivateVpnCard(
                    uiState = uiState,
                    scheme = scheme,
                    ultraLight = ultraLight,
                    onClick = { showPrivateDnsDialog = true },
                    modifier = m.focusRequester(dnsCardFocusRequester),
                )
            }
            val widgetTileById: Map<io.pureg.launcher.feature.widgets.BuiltinWidgetId, @Composable (Modifier) -> Unit> = mapOf(
                io.pureg.launcher.feature.widgets.BuiltinWidgetId.SYSTEM_NETWORK to systemNetworkCard,
                io.pureg.launcher.feature.widgets.BuiltinWidgetId.DNS to dnsCard,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Grelha responsiva ordenada pela ordem real persistida (sem buracos):
                // Compacto = 1 coluna (span 1/2), Largo = linha inteira (span 2/2). Envolve para a linha seguinte.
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
                                tile(entryModifier)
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
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = scheme.labelFont,
                            fontSize = 12.sp,
                        ),
                        color = scheme.onSurfaceVariant.copy(alpha = 0.78f),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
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

    if (showPrivateDnsDialog) {
        io.pureg.launcher.ui.components.PrivateDnsDialog(
            state = uiState.privateDnsState,
            onDismiss = { showPrivateDnsDialog = false },
            onApplyDns = onApplyPrivateDns,
            onToggleLocalDnsVpn = onToggleLocalDnsVpn,
            onClosedFocusRequester = dnsCardFocusRequester,
        )
    }
}

/** Nome do preset quando o hostname corresponde a um servidor conhecido; senão o hostname. */
@Composable
private fun presetDisplayName(hostname: String?): String {
    if (hostname.isNullOrBlank()) return ""
    return PrivateDnsLabels.labelResForHostname(hostname)?.let { res -> stringResource(res) } ?: hostname
}

/** Cartão clicável do DNS Privado (& VPN no flavor `github`). */
@Composable
private fun DnsPrivateVpnCard(
    uiState: LauncherUiState,
    scheme: PureGVisualScheme,
    ultraLight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dns = uiState.privateDnsState
    val isVpnFlavor = BuildConfig.ENABLE_GITHUB_UPDATER
    val isVpnActive = isVpnFlavor && dns.isLocalVpnSupported && dns.isLocalVpnActive

    val dnsHeadline = when {
        isVpnActive -> presetDisplayName(dns.activeLocalVpnHostname)
        dns.isSystemHostnameActive -> presetDisplayName(dns.systemSpecifier)
        dns.systemMode == "off" -> stringResource(R.string.dns_mode_off)
        else -> stringResource(R.string.dns_preset_automatic)
    }
    val dnsSubtitle = when {
        isVpnActive -> stringResource(R.string.widgets_vpn_active_short, dns.activeLocalVpnHostname.orEmpty())
        dns.isSystemHostnameActive -> stringResource(R.string.widgets_dns_system_state, dns.systemSpecifier.orEmpty())
        else -> stringResource(
            R.string.widgets_dns_system_state,
            stringResource(if (dns.systemMode == "off") R.string.dns_mode_off else R.string.dns_preset_automatic),
        )
    }
    val isProtectionActive = isVpnActive || dns.isSystemHostnameActive

    WidgetsTelemetryTile(
        tag = stringResource(R.string.widgets_dns_tag),
        headline = dnsHeadline,
        subtitle = dnsSubtitle,
        accentColor = if (isProtectionActive) scheme.success else scheme.error,
        scheme = scheme,
        ultraLight = ultraLight,
        onClick = onClick,
        modifier = modifier,
    )
}

/** Conteúdo rico do widget «Sistema & Rede»: barras RAM/Armazenamento + linha CPU & Net. */
@Composable
private fun SystemNetworkCardContent(
    telemetry: SystemTelemetrySnapshot,
    isFocused: Boolean,
    scheme: PureGVisualScheme,
) {
    val locale = Locale.getDefault()
    val isNothing = scheme.profile == PureGDesignProfile.NOTHING_DOT
    val isGlass = scheme.profile == PureGDesignProfile.GLASS_CRISTAL

    val glassTokens = if (isGlass) rememberGlassTvOsTokens() else null
    val contentColor = if (isFocused) {
        scheme.itemFocusedText
    } else {
        glassTokens?.text ?: scheme.onSurface
    }
    val mutedColor = if (isFocused) {
        scheme.focusSubtext
    } else {
        glassTokens?.textMuted ?: scheme.onSurfaceVariant
    }
    val accentColor = if (isFocused) scheme.itemFocusedText else scheme.primary

    val alertThreshold = 0.85f
    val ramFillColor = if (telemetry.ramFraction > alertThreshold) scheme.error else scheme.accent
    val storageFillColor = if (telemetry.storageFraction > alertThreshold) scheme.error else scheme.primary
    val ramHeadline = String.format(locale, "%.1f / %.1f GB", telemetry.ramUsedGb, telemetry.ramTotalGb)
    val storageHeadline = String.format(locale, "%.1f / %.1f GB", telemetry.storageUsedGb, telemetry.storageTotalGb)

    val cpuLabel = when {
        telemetry.cpuPercent != null -> String.format(locale, "CPU %.0f%%", telemetry.cpuPercent)
        telemetry.cpuThermal != null -> "CPU · " + stringResource(telemetry.cpuThermal.labelRes())
        else -> "CPU --"
    }
    val speedLine = "↓ " + SystemTelemetryCalculator.formatRate(telemetry.downloadBytesPerSecond) +
        " · ↑ " + SystemTelemetryCalculator.formatRate(telemetry.uploadBytesPerSecond)
    val networkTypeLabel = when (telemetry.networkType) {
        SystemNetworkType.WIFI -> stringResource(R.string.widgets_network_wifi)
        SystemNetworkType.ETHERNET -> stringResource(R.string.widgets_network_ethernet)
        null -> null
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(accentColor, CircleShape),
            )
            Text(
                text = if (isNothing) {
                    stringResource(R.string.widgets_system_network_title).uppercase()
                } else {
                    stringResource(R.string.widgets_system_network_title)
                },
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = if (isNothing) scheme.displayFont else scheme.labelFont,
                    fontSize = 12.sp,
                    fontWeight = if (isNothing) FontWeight.Bold else FontWeight.SemiBold,
                    letterSpacing = if (isNothing) 1.sp else 0.1.sp,
                ),
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TelemetryBarBlock(
                label = "RAM",
                value = ramHeadline,
                fraction = telemetry.ramFraction,
                fillColor = ramFillColor,
                contentColor = contentColor,
                mutedColor = mutedColor,
                barShape = if (isNothing) RoundedCornerShape(0.dp) else RoundedCornerShape(2.dp),
            )
            TelemetryBarBlock(
                label = stringResource(R.string.widgets_storage_title),
                value = storageHeadline,
                fraction = telemetry.storageFraction,
                fillColor = storageFillColor,
                contentColor = contentColor,
                mutedColor = mutedColor,
                barShape = if (isNothing) RoundedCornerShape(0.dp) else RoundedCornerShape(2.dp),
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = cpuLabel,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = scheme.labelFont,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                color = contentColor,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = if (networkTypeLabel != null) "$networkTypeLabel · $speedLine" else speedLine,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = scheme.bodyFont,
                    fontSize = 13.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = mutedColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Rótulo + valor + barra fina horizontal (cor de alerta acima de 85%). */
@Composable
private fun TelemetryBarBlock(
    label: String,
    value: String,
    fraction: Float,
    fillColor: Color,
    contentColor: Color,
    mutedColor: Color,
    barShape: RoundedCornerShape,
) {
    val scheme = LocalPureGVisualScheme.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = scheme.labelFont,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = mutedColor,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = scheme.bodyFont,
                    fontSize = 13.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .background(scheme.onSurface.copy(alpha = if (scheme.profile == PureGDesignProfile.GLASS_CRISTAL) 0.14f else 0.10f), barShape),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(fillColor, barShape),
            )
        }
    }
}

@Composable
private fun CpuThermalState.labelRes(): Int = when (this) {
    CpuThermalState.NORMAL -> R.string.widgets_cpu_thermal_normal
    CpuThermalState.WARM -> R.string.widgets_cpu_thermal_warm
    CpuThermalState.HOT -> R.string.widgets_cpu_thermal_hot
    CpuThermalState.CRITICAL -> R.string.widgets_cpu_thermal_critical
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
    customContent: (@Composable (Boolean) -> Unit)? = null,
) {
    val cardShape = RoundedCornerShape(scheme.cardRadius)
    var isFocused by remember { mutableStateOf(false) }
    if (scheme.profile.isGlass) {
        // Lote 1 — Glass (Apple tvOS): bloco de vidro tvOS com foco branco luminoso.
        GlassWidgetsTile(
            tag = tag,
            headline = headline,
            subtitle = subtitle,
            accentColor = accentColor,
            headlineLarge = headlineLarge,
            onClick = onClick,
            modifier = modifier,
            customContent = customContent,
        )
        return
    }
    if (scheme.profile.isNothing) {
        // Lote 1 — Stitch Nothing: módulo bento 12dp com grelha dot-matrix 8dp e foco invertido.
        NothingWidgetsTile(
            tag = tag,
            headline = headline,
            subtitle = subtitle,
            accentColor = accentColor,
            headlineLarge = headlineLarge,
            ultraLight = ultraLight,
            onClick = onClick,
            modifier = modifier,
            customContent = customContent,
        )
        return
    }
    val normalBg = if (scheme.profile == PureGDesignProfile.MATERIAL_TONAL) scheme.cardSurface else scheme.sheetSurface
    val normalFg = scheme.onSurface
    val normalMuted = scheme.onSurfaceVariant
    val resolvedFg = if (isFocused) scheme.itemFocusedText else normalFg
    val resolvedMuted = if (isFocused) scheme.focusSubtext else normalMuted
    val resolvedAccent = if (isFocused) scheme.itemFocusedText else accentColor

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
            border = if (scheme.profile.isGlass || scheme.profile.isNothing) {
                Border(BorderStroke(1.dp, scheme.sheetBorder), shape = cardShape)
            } else {
                Border.None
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
                .padding(horizontal = 22.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            if (customContent != null) {
                customContent(isFocused)
                return@Column
            }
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
                        fontWeight = FontWeight.SemiBold,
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
                    fontSize = if (headlineLarge) 40.sp else 24.sp,
                    fontWeight = FontWeight.SemiBold,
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
                    fontSize = 14.sp,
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
    @androidx.annotation.DrawableRes iconRes: Int? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val buttonShape = if (scheme.profile.isMaterial) RoundedCornerShape(scheme.chipRadius) else RoundedCornerShape(scheme.pillRadius)

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = ClickableSurfaceDefaults.shape(shape = buttonShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (scheme.profile.isMaterial) scheme.surfaceContainerHigh else scheme.topBarFloatingBackground,
            contentColor = scheme.onSurface,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border.None,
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
            if (iconRes != null) {
                Icon(
                    painter = androidx.compose.ui.res.painterResource(id = iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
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
