package io.pureg.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.ui.glass.PureGSideSheet
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.glass.PureGTvDialog
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.themes.glass.GlassOverlayCardShell
import io.pureg.launcher.ui.themes.nothing.NothingOverlayCardShell
import kotlinx.coroutines.launch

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
        onClosedFocusRequester.requestFocusAfterDismiss()
    }
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val acceptFocusRequester = remember { FocusRequester() }
    val bodyFocusRequester = remember { FocusRequester() }
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val scrollStepPx = with(LocalDensity.current) { 72.dp.roundToPx() }
    var isBodyFocused by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        runCatching { bodyFocusRequester.requestFocus() }
    }

    val disclosureBody: @Composable ColumnScope.() -> Unit = {
        val bodyShape = RoundedCornerShape(scheme.cardRadius.coerceAtMost(14.dp))
        Column(
            modifier = Modifier
                .weight(1f, fill = true)
                .fillMaxWidth()
                .clip(bodyShape)
                .border(
                    width = if (isBodyFocused) scheme.focusBorderWidth else 0.dp,
                    color = if (isBodyFocused) scheme.itemFocusedBorder else scheme.sheetBorder.copy(alpha = 0f),
                    shape = bodyShape,
                )
                .focusRequester(bodyFocusRequester)
                .onFocusChanged { isBodyFocused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown && scrollState.maxValue > 0) {
                        when (event.key) {
                            Key.DirectionDown -> {
                                if (scrollState.value < scrollState.maxValue) {
                                    scope.launch {
                                        val next = (scrollState.value + scrollStepPx).coerceAtMost(scrollState.maxValue)
                                        if (ultraLight) scrollState.scrollTo(next) else scrollState.animateScrollTo(next)
                                    }
                                    true
                                } else {
                                    false
                                }
                            }
                            Key.DirectionUp -> {
                                if (scrollState.value > 0) {
                                    scope.launch {
                                        val prev = (scrollState.value - scrollStepPx).coerceAtLeast(0)
                                        if (ultraLight) scrollState.scrollTo(prev) else scrollState.animateScrollTo(prev)
                                    }
                                    true
                                } else {
                                    false
                                }
                            }
                            else -> false
                        }
                    } else {
                        false
                    }
                }
                .focusable()
                .verticalFadingEdges(
                    topHeight = if (scrollState.canScrollBackward) 12.dp else 0.dp,
                    bottomHeight = if (scrollState.canScrollForward) 16.dp else 0.dp,
                    enabled = !ultraLight,
                )
                .verticalScroll(scrollState)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.accessibility_disclosure_body),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                ),
                color = scheme.onSurface,
            )
            // Cartão de privacidade compacto para manter todo o texto legível sem corte em 720p/1080p.
            val privacyCardShape = RoundedCornerShape(scheme.cardRadius.coerceAtMost(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(scheme.surfaceContainerLow, privacyCardShape)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_shield_clean),
                    contentDescription = null,
                    tint = scheme.success,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(20.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = stringResource(R.string.accessibility_disclosure_privacy_title),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 13.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = scheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.accessibility_disclosure_privacy_body),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        ),
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = stringResource(R.string.accessibility_disclosure_optional_note),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                ),
                color = scheme.onSurfaceVariant,
            )
        }
    }

    val disclosureFooter: @Composable ColumnScope.() -> Unit = {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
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
                onClick = { declineWithRestore() },
            )
        }
    }

    when {
        scheme.profile.isMaterial -> PureGSideSheet(
            title = stringResource(R.string.accessibility_disclosure_title),
            onDismiss = { declineWithRestore() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
            footerContent = disclosureFooter,
        ) {
            disclosureBody()
        }
        scheme.profile.isGlass -> GlassOverlayCardShell(
            title = stringResource(R.string.accessibility_disclosure_title),
            onDismiss = { declineWithRestore() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
            footerContent = disclosureFooter,
        ) {
            disclosureBody()
        }
        else -> NothingOverlayCardShell(
            title = stringResource(R.string.accessibility_disclosure_title),
            onDismiss = { declineWithRestore() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
            footerContent = disclosureFooter,
        ) {
            disclosureBody()
        }
    }
}
