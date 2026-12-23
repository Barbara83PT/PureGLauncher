package io.pureg.launcher.ui.glass

import android.os.Handler
import android.os.Looper
import android.view.Choreographer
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Agenda o restauro de foco para o frame seguinte na thread principal, sobrevivendo à
 * desmontagem do [Dialog] (ao contrário de um `rememberCoroutineScope()` interno).
 * Em testes JVM sem Looper principal, faz fallback silencioso para `requestFocus()` direto.
 */
fun FocusRequester?.requestFocusAfterDismiss() {
    val requester = this ?: return
    val scheduled = runCatching {
        val looper = Looper.getMainLooper() ?: return@runCatching false
        Handler(looper).post {
            runCatching {
                Choreographer.getInstance().postFrameCallback {
                    runCatching { requester.requestFocus() }
                }
            }.onFailure {
                runCatching { requester.requestFocus() }
            }
        }
        true
    }.getOrDefault(false)
    if (!scheduled) {
        runCatching { requester.requestFocus() }
    }
}

/**
 * Painel lateral estilo TV (`Side-Sheet`) ancorado à direita dentro da zona segura de overscan
 * (`48.dp` horizontal / `27.dp` vertical), com largura controlada (`380–440.dp`) e altura máxima
 * de `470.dp` para compatibilidade total em Android TV 720p/1080p/4K.
 *
 * Restaura automaticamente o foco para [onClosedFocusRequester] quando dispensado por `BACK`
 * ou pelo caller através da ação de fecho.
 */
@Composable
fun PureGSideSheet(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    width: Dp = 428.dp,
    fillMaxSafeHeight: Boolean = false,
    onClosedFocusRequester: FocusRequester? = null,
    headerEndContent: (@Composable RowScope.() -> Unit)? = null,
    footerContent: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val resolvedWidth = width.coerceIn(380.dp, 440.dp)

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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp, vertical = 27.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            val heightModifier = if (fillMaxSafeHeight) {
                Modifier.fillMaxHeight()
            } else {
                Modifier
            }
            PureGGlassDialogSurface(
                shape = RoundedCornerShape(scheme.cardRadius),
                cornerRadius = scheme.cardRadius,
                fallbackContainerColor = scheme.sheetSurface,
                modifier = modifier
                    .widthIn(min = 380.dp, max = 440.dp)
                    .width(resolvedWidth)
                    .heightIn(max = 470.dp)
                    .then(heightModifier),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (fillMaxSafeHeight) Modifier.fillMaxHeight() else Modifier)
                        .padding(horizontal = 20.dp, vertical = 16.dp),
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
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = scheme.headlineFont,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 20.sp,
                                    lineHeight = 25.sp,
                                ),
                                color = scheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFamily = scheme.bodyFont,
                                        fontSize = 14.sp,
                                        lineHeight = 19.sp,
                                    ),
                                    color = scheme.onSurfaceVariant,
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
}
