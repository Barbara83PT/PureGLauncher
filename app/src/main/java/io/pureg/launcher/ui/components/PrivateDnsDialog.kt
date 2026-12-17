package io.pureg.launcher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.R
import io.pureg.launcher.feature.dns.DEFAULT_PRIVATE_DNS_HOST
import io.pureg.launcher.feature.dns.PrivateDnsLabels
import io.pureg.launcher.feature.dns.PrivateDnsMode
import io.pureg.launcher.feature.dns.PrivateDnsState
import io.pureg.launcher.feature.dns.PrivateDnsValidator
import io.pureg.launcher.ui.glass.PureGSideSheet
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.themes.nothing.NothingOverlayCardShell

/**
 * Painel lateral estilo TV para gestão de DNS Privado (`AdGuard DNS`, personalizado ou fallback
 * via VPN DNS local exclusiva do flavor `github`).
 *
 * No flavor `playStore`, instruções técnicas `adb shell` são ocultadas por completo e substituídas
 * por orientação limpa para as Definições do sistema.
 */
@Composable
fun PrivateDnsDialog(
    state: PrivateDnsState,
    onDismiss: () -> Unit,
    onApplyDns: (PrivateDnsMode, String) -> Unit,
    onToggleLocalDnsVpn: (String) -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    val context = LocalContext.current
    val scheme = LocalPureGVisualScheme.current
    var selectedMode by remember(state.configuredMode) { mutableStateOf(state.configuredMode) }
    var customHostInput by remember(state.customHostname) {
        mutableStateOf(state.customHostname.ifBlank { DEFAULT_PRIVATE_DNS_HOST })
    }
    val firstModeFocusRequester = remember { FocusRequester() }

    val normalizedCustom = PrivateDnsValidator.normalizeHostname(customHostInput)
    val isCustomValid = selectedMode != PrivateDnsMode.CUSTOM ||
        PrivateDnsValidator.isValidHostname(normalizedCustom)
    val activeTargetHost = PrivateDnsValidator.resolveTargetHostname(selectedMode, normalizedCustom)

    fun close() {
        onDismiss()
        runCatching { onClosedFocusRequester?.requestFocus() }
    }

    LaunchedEffect(Unit) {
        runCatching { firstModeFocusRequester.requestFocus() }
    }

    val privateDnsContent: @Composable ColumnScope.() -> Unit = {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
        ) {
            item(key = "dns_modes") {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PrivateDnsMode.entries.forEachIndexed { index, mode ->
                        PureGFilterChip(
                            label = stringResource(PrivateDnsLabels.modeLabelRes(mode)),
                            selected = selectedMode == mode,
                            onClick = {
                                selectedMode = mode
                                // Presets aplicam-se de imediato (troca rápida); Personalizado
                                // aguarda o hostname válido + «Aplicar DNS».
                                if (mode != PrivateDnsMode.CUSTOM) {
                                    onApplyDns(mode, customHostInput)
                                }
                            },
                            modifier = if (index == 0) {
                                Modifier.focusRequester(firstModeFocusRequester)
                            } else {
                                Modifier
                            },
                        )
                    }
                }
            }

            if (selectedMode == PrivateDnsMode.CUSTOM) {
                item(key = "dns_custom_host") {
                    PureGTvTextField(
                        value = customHostInput,
                        onValueChange = { customHostInput = it },
                        placeholder = stringResource(R.string.dns_dialog_input_placeholder),
                        isError = !isCustomValid,
                        keyboardType = KeyboardType.Uri,
                        onImeDone = {
                            if (isCustomValid) {
                                onApplyDns(selectedMode, customHostInput)
                                close()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (!isCustomValid) {
                    item(key = "dns_custom_invalid") {
                        Text(
                            text = stringResource(R.string.dns_dialog_invalid_host),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                            color = scheme.error,
                        )
                    }
                }
            }

            if (!state.hasWriteSecureSettings) {
                item(key = "dns_system_guidance") {
                    if (BuildConfig.ENABLE_GITHUB_UPDATER) {
                        PureGSectionCard(
                            title = stringResource(R.string.dns_adb_instructions_title),
                            description = stringResource(
                                R.string.dns_adb_instructions_body,
                                PrivateDnsValidator.buildAdbGrantCommand(context.packageName),
                            ),
                            iconRes = R.drawable.ic_dns,
                            accentColor = scheme.tertiary,
                            descriptionMaxLines = 5,
                        )
                    } else {
                        PureGSectionCard(
                            title = stringResource(R.string.dns_dialog_title),
                            description = stringResource(R.string.settings_private_dns_system_guide),
                            iconRes = R.drawable.ic_dns,
                            accentColor = scheme.tertiary,
                            descriptionMaxLines = 4,
                        )
                    }
                }

                if (BuildConfig.ENABLE_GITHUB_UPDATER &&
                    state.isLocalVpnSupported &&
                    (activeTargetHost != null || state.isLocalVpnActive)
                ) {
                    item(key = "dns_vpn_fallback") {
                        val vpnTarget = activeTargetHost ?: DEFAULT_PRIVATE_DNS_HOST
                        PureGActionRowCard(
                            title = if (state.isLocalVpnActive) {
                                stringResource(R.string.dns_vpn_fallback_disable)
                            } else {
                                stringResource(R.string.dns_vpn_fallback_enable)
                            },
                            subtitle = vpnTarget,
                            iconRes = R.drawable.ic_dns,
                            accentColor = if (state.isLocalVpnActive) {
                                scheme.success
                            } else {
                                scheme.primary
                            },
                            onClick = {
                                if (!state.isLocalVpnActive && activeTargetHost != null) {
                                    onApplyDns(selectedMode, customHostInput)
                                }
                                onToggleLocalDnsVpn(vpnTarget)
                            },
                        )
                    }
                }
            }
        }
    }

    val privateDnsFooter: @Composable ColumnScope.() -> Unit = {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PureGFilterChip(
                label = stringResource(R.string.dns_dialog_save),
                selected = true,
                onClick = {
                    if (isCustomValid) {
                        onApplyDns(selectedMode, customHostInput)
                        close()
                    }
                },
            )
            if (!scheme.profile.isNothing) {
                PureGFilterChip(
                    label = stringResource(R.string.app_menu_close),
                    selected = false,
                    onClick = { close() },
                )
            }
        }
    }

    if (scheme.profile.isNothing) {
        // Lote 2B — Nothing (Dot-Matrix Modular): side-sheet técnico à direita;
        // BACK fecha (sem chip «Fechar» proeminente no rodapé).
        NothingOverlayCardShell(
            title = stringResource(R.string.dns_dialog_title),
            subtitle = stringResource(R.string.dns_dialog_subtitle),
            onDismiss = { close() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
            footerContent = privateDnsFooter,
        ) {
            privateDnsContent()
        }
        return
    }

    PureGSideSheet(
        title = stringResource(R.string.dns_dialog_title),
        subtitle = stringResource(R.string.dns_dialog_subtitle),
        onDismiss = { close() },
        fillMaxSafeHeight = true,
        onClosedFocusRequester = onClosedFocusRequester,
        footerContent = privateDnsFooter,
    ) {
        privateDnsContent()
    }
}
