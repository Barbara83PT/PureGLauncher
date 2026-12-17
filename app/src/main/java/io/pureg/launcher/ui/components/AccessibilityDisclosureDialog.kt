package io.pureg.launcher.ui.components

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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.ui.glass.PureGSideSheet
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.glass.PureGTvDialog
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.themes.glass.GlassOverlayCardShell
import io.pureg.launcher.ui.themes.nothing.NothingOverlayCardShell

/**
 * Divulgação Proeminente (*Prominent Disclosure*) obrigatória antes de abrir as definições de
 * Acessibilidade do Android TV (`AccessibilityService`).
 *
 * Explica de forma transparente que o serviço apenas deteta o botão Home (e teclas remapeadas)
 * para abrir a PureG Launcher, sem ler conteúdo do ecrã (`canRetrieveWindowContent="false"`)
 * nem recolher dados, apresentando duas opções explícitas e igualmente focáveis por D-Pad:
 * **Aceitar e abrir definições** e **Recusar / Agora não**.
 */
@Composable
fun AccessibilityDisclosureDialog(
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    fun declineWithRestore() {
        onDecline()
        runCatching { onClosedFocusRequester?.requestFocus() }
    }
    val scheme = LocalPureGVisualScheme.current
    val acceptFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { acceptFocusRequester.requestFocus() }
    }

    if (scheme.profile.isMaterial) {
        PureGSideSheet(
            title = stringResource(R.string.accessibility_disclosure_title),
            onDismiss = { declineWithRestore() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                DisclosureBody(
                    acceptFocusRequester = acceptFocusRequester,
                    onAccept = onAccept,
                    onDecline = { declineWithRestore() },
                )
            }
        }
        return
    }

    if (scheme.profile.isGlass) {
        // Lote 2B — Glass (Apple tvOS): cartão flutuante à direita (não colado à margem).
        GlassOverlayCardShell(
            title = stringResource(R.string.accessibility_disclosure_title),
            onDismiss = { declineWithRestore() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                DisclosureBody(
                    acceptFocusRequester = acceptFocusRequester,
                    onAccept = onAccept,
                    onDecline = { declineWithRestore() },
                )
            }
        }
        return
    }

    if (scheme.profile.isNothing) {
        // Lote 2B — Nothing (Dot-Matrix Modular): side-sheet técnico à direita (Divulgação Proeminente).
        NothingOverlayCardShell(
            title = stringResource(R.string.accessibility_disclosure_title),
            onDismiss = { declineWithRestore() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                DisclosureBody(
                    acceptFocusRequester = acceptFocusRequester,
                    onAccept = onAccept,
                    onDecline = { declineWithRestore() },
                )
            }
        }
        return
    }

    PureGTvDialog(onDismissRequest = { declineWithRestore() }) {
        PureGGlassDialogSurface(
            modifier = Modifier.widthIn(min = 520.dp, max = 760.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.accessibility_disclosure_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.accessibility_disclosure_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurface,
                    )
                }

                DisclosureBody(
                    acceptFocusRequester = acceptFocusRequester,
                    onAccept = onAccept,
                    onDecline = { declineWithRestore() },
                )
            }
        }
    }
}

@Composable
private fun DisclosureBody(
    acceptFocusRequester: FocusRequester,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    Text(
        text = stringResource(R.string.accessibility_disclosure_body),
        style = MaterialTheme.typography.bodyMedium,
        color = scheme.onSurface,
    )
    PureGSectionCard(
        title = stringResource(R.string.accessibility_disclosure_privacy_title),
        description = stringResource(R.string.accessibility_disclosure_privacy_body),
        iconRes = R.drawable.ic_shield_clean,
        accentColor = scheme.success,
        descriptionMaxLines = Int.MAX_VALUE,
    )
    Text(
        text = stringResource(R.string.accessibility_disclosure_optional_note),
        style = MaterialTheme.typography.bodyMedium,
        color = scheme.onSurfaceVariant,
    )
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PureGFilterChip(
            label = stringResource(R.string.accessibility_disclosure_accept),
            selected = true,
            onClick = onAccept,
            modifier = Modifier.focusRequester(acceptFocusRequester),
        )
        PureGFilterChip(
            label = stringResource(R.string.accessibility_disclosure_decline),
            selected = false,
            onClick = onDecline,
        )
    }
}
