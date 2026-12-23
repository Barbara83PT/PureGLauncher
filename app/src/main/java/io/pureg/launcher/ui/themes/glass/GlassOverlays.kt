package io.pureg.launcher.ui.themes.glass

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.ui.glass.AttachModalBackdropBlur
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Shell comum dos cartões flutuantes tvOS do tema `PureG Glass` (Lote 2B): painel
 * de vidro ancorado à DIREITA com margem exterior visível (nunca colado à margem
 * como no Material), dentro da zona segura de overscan (`48.dp` H / `27.dp` V),
 * cantos `22.dp`, brilho especular superior `1.dp` (omitido no Modo Ultra-Leve) e
 * altura segura `<= 470.dp`. Saída limpa por `BACK` com restauro de foco no opener.
 */
@Composable
fun GlassFloatingSidePanel(
    onDismiss: () -> Unit,
    onClosedFocusRequester: FocusRequester?,
    panelWidth: Dp,
    panelMaxWidth: Dp,
    maxHeight: Dp?,
    fillPanelHeight: Boolean,
    modifier: Modifier = Modifier,
    keyGuardModifier: Modifier = Modifier,
    cornerRadius: Dp = GlassTvOsDimensions.cardRadius,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = rememberGlassTvOsTokens()
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive

    fun dismissAndRestoreFocus() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }

    BackHandler { dismissAndRestoreFocus() }

    Dialog(
        onDismissRequest = { dismissAndRestoreFocus() },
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
            var panelModifier = modifier
                .widthIn(max = panelMaxWidth)
                .width(panelWidth)
            panelModifier = if (maxHeight != null) {
                panelModifier.heightIn(max = maxHeight)
            } else {
                panelModifier
            }
            panelModifier = if (fillPanelHeight) {
                panelModifier.fillMaxHeight()
            } else {
                panelModifier
            }
            GlassTvOsPanel(
                tokens = tokens,
                ultraLight = ultraLight,
                cornerRadius = cornerRadius,
                modifier = panelModifier.then(keyGuardModifier),
            ) {
                Column(
                    modifier = Modifier
                        .then(if (fillPanelHeight) Modifier.fillMaxHeight() else Modifier)
                        .padding(horizontal = 24.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    content = content,
                )
            }
        }
    }
}

/**
 * Cartão flutuante tvOS completo (Lote 2B) para os overlays de Definições/Home:
 * cabeçalho fixo (título `24.sp` + subtítulo + divisor `1.dp`), corpo em slot
 * `ColumnScope` (compatível com `LazyColumn.weight(1f)`) e rodapé fixo opcional.
 * O foco inicial é responsabilidade do chamador (fica no 1.º item acionável) e
 * `BACK` restaura o foco de origem via [onClosedFocusRequester].
 */
@Composable
fun GlassOverlayCardShell(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    panelWidth: Dp = 460.dp,
    panelMaxWidth: Dp = GlassTvOsDimensions.overlayPanelMaxWidth,
    fillMaxSafeHeight: Boolean = false,
    headerEndContent: (@Composable RowScope.() -> Unit)? = null,
    footerContent: (@Composable ColumnScope.() -> Unit)? = null,
    onClosedFocusRequester: FocusRequester? = null,
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = rememberGlassTvOsTokens()
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val scheme = LocalPureGVisualScheme.current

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
            var panelModifier = modifier
                .widthIn(max = panelMaxWidth)
                .width(panelWidth)
                .heightIn(max = 470.dp)
            panelModifier = if (fillMaxSafeHeight) {
                panelModifier.fillMaxHeight()
            } else {
                panelModifier
            }
            GlassTvOsPanel(
                tokens = tokens,
                ultraLight = ultraLight,
                cornerRadius = GlassTvOsDimensions.cardRadius,
                modifier = panelModifier,
            ) {
                Column(
                    modifier = Modifier
                        .then(if (fillMaxSafeHeight) Modifier.fillMaxHeight() else Modifier)
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (title.isNotBlank() || !subtitle.isNullOrBlank() || headerEndContent != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                if (title.isNotBlank()) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontFamily = scheme.headlineFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 24.sp,
                                            lineHeight = 28.sp,
                                        ),
                                        color = tokens.text,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (!subtitle.isNullOrBlank()) {
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = scheme.bodyFont,
                                            fontSize = 14.sp,
                                            lineHeight = 19.sp,
                                        ),
                                        color = tokens.textMuted,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (headerEndContent != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    content = headerEndContent,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(tokens.border),
                        )
                    }

                    content()

                    if (footerContent != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(tokens.border),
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
}
