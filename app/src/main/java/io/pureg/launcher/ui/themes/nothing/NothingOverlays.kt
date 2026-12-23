package io.pureg.launcher.ui.themes.nothing

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.ui.glass.AttachModalBackdropBlur
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/** Altura segura máxima de overlays Nothing (compatibilidade Android TV 720p/1080p/4K). */
private val NothingOverlayMaxHeight: Dp = 470.dp

/**
 * Lote 2B — Shell comum dos overlays/side-sheets modulares do tema `PureG Nothing`
 * (Dot-Matrix Modular, Stitch `nothing_os_side_sheet_modular` / `nothing_os_dia_side_sheet_modular`):
 * painel técnico geométrico ancorado à DIREITA (`460.dp`, raio `12.dp`), textura *dot-matrix*
 * `8.dp` condicional a `!ultraLightActive`, cabeçalho em MAIÚSCULAS ESPAÇADAS com ponto cirúrgico
 * `#D71921` + subtítulo mono + divisor técnico `1.dp`, altura segura `<= 470.dp`,
 * zero pílulas `999.dp` e zero botões «Fechar» proeminentes (saída limpa por `BACK`,
 * com restauro do foco de origem via [onClosedFocusRequester]).
 * O foco inicial é responsabilidade do chamador (fica no 1.º item acionável).
 * Só é usado quando `scheme.profile.isNothing`; PureG Material e PureG Glass nunca o leem.
 */
@Composable
fun NothingOverlayCardShell(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    panelWidth: Dp = 460.dp,
    fillMaxSafeHeight: Boolean = false,
    headerEndContent: (@Composable RowScope.() -> Unit)? = null,
    footerContent: (@Composable ColumnScope.() -> Unit)? = null,
    onClosedFocusRequester: FocusRequester? = null,
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val panelShape = nothingPanelShape(scheme)

    fun dismissAndRestoreFocus() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }

    fun handleBack() {
        if (onBack != null) {
            onBack()
        } else {
            dismissAndRestoreFocus()
        }
    }

    BackHandler { handleBack() }

    Dialog(
        onDismissRequest = { handleBack() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
        ),
    ) {
        AttachModalBackdropBlur()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp, vertical = 27.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            val resolvedMaxWidth = maxOf(460.dp, panelWidth)
            var panelModifier = modifier
                .widthIn(min = 380.dp, max = resolvedMaxWidth)
                .width(panelWidth.coerceIn(380.dp, resolvedMaxWidth))
                .heightIn(max = NothingOverlayMaxHeight)
            panelModifier = if (fillMaxSafeHeight) {
                panelModifier.fillMaxHeight()
            } else {
                panelModifier
            }
            val hasHeader = title.isNotBlank() || headerEndContent != null || !subtitle.isNullOrBlank()
            Column(
                modifier = panelModifier
                    .clip(panelShape)
                    .background(scheme.sheetSurface, panelShape)
                    .then(
                        Modifier.border(BorderStroke(1.dp, scheme.sheetBorder), panelShape),
                    )
                    .nothingPanelDotGrid(
                        ultraLightActive = ultraLight,
                        dotColor = scheme.onSurface.copy(alpha = 0.06f),
                    )
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (hasHeader) {
                    if (title.isNotBlank() || headerEndContent != null) {
                        NothingSectionHeader(
                            title = title,
                            titleSp = 20,
                            endContent = {
                                if (headerEndContent != null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        content = headerEndContent,
                                    )
                                }
                            },
                        )
                    }
                    if (!subtitle.isNullOrBlank()) {
                        NothingMonoLabel(text = subtitle, fontSizeSp = 11)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(scheme.dividerSubtle),
                    )
                }

                content()

                if (footerContent != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(scheme.dividerSubtle),
                    )
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        content = footerContent,
                    )
                }
            }
        }
    }
}

/**
 * Rodapé técnico mono dos overlays Nothing: `D-PAD ↑↓ SELECIONAR` à esquerda e
 * `BACK FECHAR` à direita — nunca um botão «Fechar» proeminente.
 */
@Composable
internal fun NothingOverlayMonoFooter(
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NothingMonoLabel(
            text = stringResource(R.string.nothing_overlay_footer_nav),
            color = scheme.onSurfaceVariant,
            fontSizeSp = 10,
        )
        Box(modifier = Modifier.weight(1f))
        NothingMonoLabel(
            text = stringResource(R.string.nothing_overlay_footer_close),
            color = scheme.onSurfaceVariant,
            fontSizeSp = 10,
        )
    }
}

/**
 * Botão de ação técnico Nothing (`8.dp`, letra dot-matrix MAIÚSCULAS ESPAÇADAS):
 * primário = vermelho cirúrgico `#D71921`; secundário = superfície com hairline.
 * Foco D-Pad = bloco invertido + anel `2.5.dp` + ponto `#D71921` (Quiet Until Focused).
 */
@Composable
internal fun NothingOverlayActionButton(
    label: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val tokens = rememberNothingDotTokens()
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    var isFocused by remember { mutableStateOf(false) }
    val shape = nothingChipShape(scheme)
    Surface(
        onClick = onClick,
        modifier = modifier.onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (primary) scheme.primary else scheme.surfaceContainer,
            contentColor = if (primary) scheme.onPrimary else scheme.onSurface,
            focusedContainerColor = tokens.focusSurface,
            focusedContentColor = tokens.focusContent,
            pressedContainerColor = tokens.focusSurface,
            pressedContentColor = tokens.focusContent,
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (primary) {
                Border.None
            } else {
                Border(BorderStroke(1.dp, scheme.sheetBorder), shape = shape)
            },
            focusedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, tokens.focusRing),
                shape = shape,
            ),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = if (ultraLight) 1.0f else scheme.focusScale),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isFocused) {
                DotIndicator(color = tokens.focusDot, sizeDp = 6.dp)
            }
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = scheme.headlineFont,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                ),
                color = when {
                    isFocused -> tokens.focusContent
                    primary -> scheme.onPrimary
                    else -> scheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
