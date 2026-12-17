package io.pureg.launcher.ui.themes.nothing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.TvFocusDefaults

/**
 * Módulo bento de Widgets do tema **PureG Nothing** (Stitch `nothing_os_widgets`): cartão
 * `12.dp` com grelha *dot-matrix* `8.dp` (condicional a `!ultraLightActive`), etiqueta mono
 * MAIÚSCULAS + ponto indicador no topo, número principal em letra dot-matrix e detalhe
 * técnico em corpo normal. Foco D-Pad invertido monocromático + anel `2.5.dp`.
 * [customContent] substitui etiqueta/número/subtítulo por conteúdo rico (ex.: barras do
 * widget «Sistema & Rede»), mantendo o módulo, a grelha dot-matrix e o foco invertido;
 * recebe o estado de foco para inverter cores como o resto do módulo.
 */
@Composable
internal fun NothingWidgetsTile(
    tag: String,
    headline: String,
    subtitle: String,
    accentColor: Color,
    headlineLarge: Boolean,
    ultraLight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    customContent: (@Composable (Boolean) -> Unit)? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val tokens = rememberNothingDotTokens()
    var isFocused by remember { mutableStateOf(false) }
    val cardShape = nothingPanelShape(scheme)
    val focused = isFocused
    val surface = if (focused) tokens.focusSurface else scheme.cardSurface
    val content = if (focused) tokens.focusContent else scheme.onSurface
    val muted = if (focused) tokens.focusContent.copy(alpha = 0.72f) else scheme.onSurfaceVariant

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = surface,
            contentColor = content,
            focusedContainerColor = tokens.focusSurface,
            focusedContentColor = tokens.focusContent,
            pressedContainerColor = tokens.focusSurface,
            pressedContentColor = tokens.focusContent,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, scheme.sheetBorder), shape = cardShape),
            focusedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, tokens.focusRing),
                shape = cardShape,
            ),
            pressedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, tokens.focusRing),
                shape = cardShape,
            ),
        ),
        scale = TvFocusDefaults.cardScale(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    Modifier.nothingPanelDotGrid(
                        ultraLightActive = ultraLight,
                        dotColor = scheme.onSurface.copy(alpha = 0.06f),
                    ),
                )
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            if (customContent != null) {
                customContent(focused)
                return@Column
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = tag.uppercase(),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = scheme.displayFont,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                    ),
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                DotIndicator(color = accentColor, sizeDp = 8.dp)
            }

            Text(
                text = headline,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = scheme.displayFont,
                    fontFeatureSettings = "tnum",
                    fontSize = if (headlineLarge) 40.sp else 26.sp,
                    lineHeight = if (headlineLarge) 44.sp else 30.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                ),
                color = content,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = scheme.bodyFont,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                ),
                color = muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
