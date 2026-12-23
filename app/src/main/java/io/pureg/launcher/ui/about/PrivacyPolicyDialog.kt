package io.pureg.launcher.ui.about

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import com.google.zxing.common.BitMatrix
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.core.qr.SimklQrWriter
import io.pureg.launcher.ui.components.PureGFilterChip
import io.pureg.launcher.ui.components.verticalFadingEdges
import io.pureg.launcher.ui.glass.PureGSideSheet
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.glass.PureGTvDialog
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.themes.glass.GlassOverlayCardShell
import io.pureg.launcher.ui.themes.nothing.NothingOverlayCardShell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Modal de Política de Privacidade 100% legível offline em TV com scroll por D-Pad,
 * resumo claro das permissões/dados, ligação pública oficial e Código QR real.
 */
@Composable
fun PrivacyPolicyDialog(
    onDismiss: () -> Unit,
    policyUrl: String = CreditsConfig.PRIVACY_POLICY_URL,
    onClosedFocusRequester: FocusRequester? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val closeFocusRequester = remember { FocusRequester() }
    var qrMatrix by remember(policyUrl) { mutableStateOf<BitMatrix?>(null) }

    fun dismissWithRestore() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }

    LaunchedEffect(policyUrl) {
        qrMatrix = withContext(Dispatchers.Default) {
            SimklQrWriter.encode(policyUrl, sizePx = 180)
        }
    }

    if (scheme.profile.isMaterial) {
        val bodyFocusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            runCatching { bodyFocusRequester.requestFocus() }
        }
        PureGSideSheet(
            title = stringResource(R.string.privacy_policy_title),
            subtitle = stringResource(R.string.privacy_policy_subtitle),
            onDismiss = { dismissWithRestore() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
        ) {
            PrivacyPolicyScrollableBody(
                bodyFocusRequester = bodyFocusRequester,
                scrollState = scrollState,
                scope = scope,
                qrMatrix = qrMatrix,
                policyUrl = policyUrl,
            )
        }
        return
    }

    if (scheme.profile.isGlass) {
        // Lote 2B — Glass (Apple tvOS): cartão flutuante à direita (não colado à margem).
        val bodyFocusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            runCatching { bodyFocusRequester.requestFocus() }
        }
        GlassOverlayCardShell(
            title = stringResource(R.string.privacy_policy_title),
            subtitle = stringResource(R.string.privacy_policy_subtitle),
            onDismiss = { dismissWithRestore() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
        ) {
            PrivacyPolicyScrollableBody(
                bodyFocusRequester = bodyFocusRequester,
                scrollState = scrollState,
                scope = scope,
                qrMatrix = qrMatrix,
                policyUrl = policyUrl,
            )
        }
        return
    }

    if (scheme.profile.isNothing) {
        // Lote 2B — Nothing (Dot-Matrix Modular): side-sheet técnico à direita.
        val bodyFocusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            runCatching { bodyFocusRequester.requestFocus() }
        }
        NothingOverlayCardShell(
            title = stringResource(R.string.privacy_policy_title),
            subtitle = stringResource(R.string.privacy_policy_subtitle),
            onDismiss = { dismissWithRestore() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
        ) {
            PrivacyPolicyScrollableBody(
                bodyFocusRequester = bodyFocusRequester,
                scrollState = scrollState,
                scope = scope,
                qrMatrix = qrMatrix,
                policyUrl = policyUrl,
            )
        }
        return
    }

    LaunchedEffect(Unit) {
        runCatching { closeFocusRequester.requestFocus() }
    }

    PureGTvDialog(onDismissRequest = { dismissWithRestore() }) {
        var isFallbackBodyFocused by remember { mutableStateOf(false) }
        PureGGlassDialogSurface(
            modifier = Modifier
                .widthIn(min = 560.dp, max = 820.dp)
                .heightIn(max = 470.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.privacy_policy_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.privacy_policy_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }

                // Corpo com scroll por D-Pad (CIMA/BAIXO) totalmente legível offline
                val fallbackStepPx = with(LocalDensity.current) { 110.dp.roundToPx() }
                Surface(
                    shape = RoundedCornerShape(scheme.cardRadius),
                    colors = SurfaceDefaults.colors(
                        containerColor = scheme.cardSurface,
                        contentColor = scheme.onSurface,
                    ),
                    border = if (isFallbackBodyFocused) {
                        Border(
                            border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                            shape = RoundedCornerShape(scheme.cardRadius),
                        )
                    } else {
                        Border.None
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 180.dp, max = 300.dp)
                        .onFocusChanged { isFallbackBodyFocused = it.isFocused }
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown) {
                                when (event.key) {
                                    Key.DirectionDown -> {
                                        if (scrollState.value < scrollState.maxValue) {
                                            scope.launch {
                                                scrollState.animateScrollTo(
                                                    (scrollState.value + fallbackStepPx).coerceAtMost(scrollState.maxValue),
                                                )
                                            }
                                            true
                                        } else {
                                            false
                                        }
                                    }
                                    Key.DirectionUp -> {
                                        if (scrollState.value > 0) {
                                            scope.launch {
                                                scrollState.animateScrollTo(
                                                    (scrollState.value - fallbackStepPx).coerceAtLeast(0),
                                                )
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
                        .focusable(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalFadingEdges(enabled = !ultraLight)
                            .verticalScroll(scrollState)
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            PrivacyPolicySection(
                                title = stringResource(R.string.privacy_policy_section_local_title),
                                body = stringResource(R.string.privacy_policy_section_local_body),
                            )
                            PrivacyPolicySection(
                                title = stringResource(R.string.privacy_policy_section_network_title),
                                body = stringResource(R.string.privacy_policy_section_network_body),
                            )
                            PrivacyPolicySection(
                                title = stringResource(R.string.privacy_policy_section_permissions_title),
                                body = stringResource(R.string.privacy_policy_section_permissions_body),
                            )
                            PrivacyPolicySection(
                                title = stringResource(R.string.privacy_policy_section_control_title),
                                body = stringResource(R.string.privacy_policy_section_control_body),
                            )
                        }

                        // Coluna direita: QR Code oficial + URL público
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.widthIn(max = 172.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(136.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White)
                                    .padding(8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                val matrix = qrMatrix
                                if (matrix != null) {
                                    BitMatrixQrGraphic(
                                        matrix = matrix,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.privacy_policy_qr_hint),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                                color = scheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Rodapé: URL público + botão Fechar focado por defeito (também faz scroll com CIMA/BAIXO)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f).padding(end = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.privacy_policy_url_label),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                            ),
                            color = scheme.accent,
                        )
                        Text(
                            text = policyUrl,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    PureGFilterChip(
                        label = stringResource(R.string.app_menu_close),
                        selected = true,
                        onClick = { dismissWithRestore() },
                        modifier = Modifier
                            .focusRequester(closeFocusRequester)
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown) {
                                    when (event.key) {
                                        Key.DirectionUp -> {
                                            if (scrollState.value > 0) {
                                                scope.launch {
                                                    scrollState.animateScrollTo(
                                                        (scrollState.value - fallbackStepPx).coerceAtLeast(0),
                                                    )
                                                }
                                                true
                                            } else {
                                                false
                                            }
                                        }
                                        Key.DirectionDown -> {
                                            if (scrollState.value < scrollState.maxValue) {
                                                scope.launch {
                                                    scrollState.animateScrollTo(
                                                        (scrollState.value + fallbackStepPx).coerceAtMost(scrollState.maxValue),
                                                    )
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
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.PrivacyPolicyScrollableBody(
    bodyFocusRequester: FocusRequester,
    scrollState: ScrollState,
    scope: kotlinx.coroutines.CoroutineScope,
    qrMatrix: BitMatrix?,
    policyUrl: String,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val scrollStepPx = with(LocalDensity.current) { 110.dp.roundToPx() }
    var isBodyFocused by remember { mutableStateOf(false) }
    val bodyShape = RoundedCornerShape(scheme.cardRadius.coerceAtMost(14.dp))
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .then(
                if (isBodyFocused) {
                    Modifier.border(
                        width = scheme.focusBorderWidth,
                        color = scheme.itemFocusedBorder,
                        shape = bodyShape,
                    )
                } else {
                    Modifier
                },
            )
            .clip(bodyShape)
            .verticalFadingEdges(
                topHeight = if (scrollState.canScrollBackward) 14.dp else 0.dp,
                bottomHeight = if (scrollState.canScrollForward) 18.dp else 0.dp,
                enabled = !ultraLight,
            )
            .verticalScroll(scrollState)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .focusRequester(bodyFocusRequester)
            .onFocusChanged { isBodyFocused = it.isFocused }
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.DirectionDown -> {
                            if (scrollState.value < scrollState.maxValue) {
                                scope.launch {
                                    scrollState.animateScrollTo(
                                        (scrollState.value + scrollStepPx).coerceAtMost(scrollState.maxValue),
                                    )
                                }
                                true
                            } else {
                                false
                            }
                        }
                        Key.DirectionUp -> {
                            if (scrollState.value > 0) {
                                scope.launch {
                                    scrollState.animateScrollTo(
                                        (scrollState.value - scrollStepPx).coerceAtLeast(0),
                                    )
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
            },
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PrivacyPolicyBody(
            qrMatrix = qrMatrix,
            policyUrl = policyUrl,
        )
    }
}

@Composable
private fun PrivacyPolicySection(
    title: String,
    body: String,
) {
    val scheme = LocalPureGVisualScheme.current
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
            ),
            color = scheme.onSurface,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                lineHeight = 19.sp,
            ),
            color = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PrivacyPolicyBody(
    qrMatrix: BitMatrix?,
    policyUrl: String,
) {
    val scheme = LocalPureGVisualScheme.current
    PrivacyPolicySection(
        title = stringResource(R.string.privacy_policy_section_local_title),
        body = stringResource(R.string.privacy_policy_section_local_body),
    )
    PrivacyPolicySection(
        title = stringResource(R.string.privacy_policy_section_network_title),
        body = stringResource(R.string.privacy_policy_section_network_body),
    )
    PrivacyPolicySection(
        title = stringResource(R.string.privacy_policy_section_permissions_title),
        body = stringResource(R.string.privacy_policy_section_permissions_body),
    )
    PrivacyPolicySection(
        title = stringResource(R.string.privacy_policy_section_control_title),
        body = stringResource(R.string.privacy_policy_section_control_body),
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(104.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
                .padding(6.dp),
            contentAlignment = Alignment.Center,
        ) {
            val matrix = qrMatrix
            if (matrix != null) {
                BitMatrixQrGraphic(
                    matrix = matrix,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.privacy_policy_url_label),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                ),
                color = scheme.accent,
            )
            Text(
                text = policyUrl,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = scheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BitMatrixQrGraphic(
    matrix: BitMatrix,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val width = matrix.width
        val height = matrix.height
        if (width <= 0 || height <= 0) return@Canvas
        val cellW = size.width / width.toFloat()
        val cellH = size.height / height.toFloat()
        val dark = PureGTokens.QrDarkColor
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (matrix.get(x, y)) {
                    drawRect(
                        color = dark,
                        topLeft = Offset(x * cellW, y * cellH),
                        size = Size(cellW + 0.5f, cellH + 0.5f),
                    )
                }
            }
        }
    }
}
