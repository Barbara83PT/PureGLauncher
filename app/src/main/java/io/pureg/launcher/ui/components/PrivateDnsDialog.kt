package io.pureg.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.tv.material3.Border
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.feature.dns.DEFAULT_PRIVATE_DNS_HOST
import io.pureg.launcher.feature.dns.PrivateDnsMode
import io.pureg.launcher.feature.dns.PrivateDnsState
import io.pureg.launcher.feature.dns.PrivateDnsValidator
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.glass.PureGTvDialog
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Modal de gestão de DNS Privado: AdGuard DNS por defeito (`dns.adguard-dns.com`),
 * servidor personalizado ou fallback via VPN DNS local quando falta `WRITE_SECURE_SETTINGS`.
 */
@Composable
fun PrivateDnsDialog(
    state: PrivateDnsState,
    onDismiss: () -> Unit,
    onApplyDns: (PrivateDnsMode, String) -> Unit,
    onToggleLocalDnsVpn: (String) -> Unit,
) {
    val context = LocalContext.current
    val scheme = LocalPureGVisualScheme.current
    var selectedMode by remember(state.configuredMode) { mutableStateOf(state.configuredMode) }
    var customHostInput by remember(state.customHostname) {
        mutableStateOf(state.customHostname.ifBlank { DEFAULT_PRIVATE_DNS_HOST })
    }
    val applyFocusRequester = remember { FocusRequester() }

    val normalizedCustom = PrivateDnsValidator.normalizeHostname(customHostInput)
    val isCustomValid = selectedMode != PrivateDnsMode.CUSTOM ||
        PrivateDnsValidator.isValidHostname(normalizedCustom)
    val activeTargetHost = when (selectedMode) {
        PrivateDnsMode.OFF -> null
        PrivateDnsMode.ADGUARD_DEFAULT -> DEFAULT_PRIVATE_DNS_HOST
        PrivateDnsMode.CUSTOM -> normalizedCustom.takeIf { isCustomValid }
    }

    LaunchedEffect(Unit) {
        runCatching { applyFocusRequester.requestFocus() }
    }

    PureGTvDialog(onDismissRequest = onDismiss) {
        PureGGlassDialogSurface(
            modifier = Modifier.widthIn(min = 520.dp, max = 720.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.dns_dialog_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.dns_dialog_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PrivateDnsMode.entries.forEach { mode ->
                        val labelRes = when (mode) {
                            PrivateDnsMode.OFF -> R.string.dns_mode_off
                            PrivateDnsMode.ADGUARD_DEFAULT -> R.string.dns_mode_adguard
                            PrivateDnsMode.CUSTOM -> R.string.dns_mode_custom
                        }
                        PureGFilterChip(
                            label = stringResource(labelRes),
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                        )
                    }
                }

                if (selectedMode == PrivateDnsMode.CUSTOM) {
                    PureGTvTextField(
                        value = customHostInput,
                        onValueChange = { customHostInput = it },
                        placeholder = stringResource(R.string.dns_dialog_input_placeholder),
                        isError = !isCustomValid,
                        keyboardType = KeyboardType.Uri,
                        onImeDone = {
                            if (isCustomValid) {
                                onApplyDns(selectedMode, customHostInput)
                                onDismiss()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (!isCustomValid) {
                        Text(
                            text = stringResource(R.string.dns_dialog_invalid_host),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.error,
                        )
                    }
                }

                if (!state.hasWriteSecureSettings) {
                    PureGSectionCard(
                        title = stringResource(R.string.dns_adb_instructions_title),
                        description = stringResource(
                            R.string.dns_adb_instructions_body,
                            PrivateDnsValidator.buildAdbGrantCommand(context.packageName),
                        ),
                        iconRes = R.drawable.ic_dns,
                        accentColor = scheme.tertiary,
                        descriptionMaxLines = Int.MAX_VALUE,
                    )

                    if (state.isLocalVpnSupported && (activeTargetHost != null || state.isLocalVpnActive)) {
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

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PureGFilterChip(
                        label = stringResource(R.string.dns_dialog_save),
                        selected = true,
                        onClick = {
                            if (isCustomValid) {
                                onApplyDns(selectedMode, customHostInput)
                                onDismiss()
                            }
                        },
                        modifier = Modifier.focusRequester(applyFocusRequester),
                    )
                    PureGFilterChip(
                        label = stringResource(R.string.app_menu_close),
                        selected = false,
                        onClick = onDismiss,
                    )
                }
            }
        }
    }
}
