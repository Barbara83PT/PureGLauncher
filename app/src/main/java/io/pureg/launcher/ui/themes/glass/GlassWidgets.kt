package io.pureg.launcher.ui.themes.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.foundation.BorderStroke
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Lote 1 — Cartão de widget exclusivo do tema `PureG Glass` (Stitch
 * `pureg_glass_widgets`): bloco de vidro `min-h 144.dp` com ponto de acento +
 * etiqueta, número/relógio em tabular e subtítulo, foco = fundo tvOS do esquema
 * (Noite `#1E2C44@68%` / Dia `#FFFFFF@88%`) com anel `2.5dp` `#7DD3FC`/`#0284C7`.
 * Todos os dados continuam reais (relógio, meteorologia, fila, DNS, RAM/disco).
 * [customContent] substitui o bloco etiqueta/número/subtítulo por conteúdo rico
 * (ex.: barras de progresso do widget «Sistema & Rede»), mantendo o chrome de vidro;
 * recebe o estado de foco para inverter cores como o resto do cartão.
 */
@Composable
fun GlassWidgetsTile(
    tag: String,
    headline: String,
    subtitle: String,
    accentColor: Color,
    headlineLarge: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    customContent: (@Composable (Boolean) -> Unit)? = null,
) {
    val tokens = rememberGlassTvOsTokens()
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    var isFocused by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(GlassTvOsDimensions.cardRadius)

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = cardShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = tokens.cardRest,
            contentColor = tokens.text,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, tokens.border), shape = cardShape),
            focusedBorder = Border(
                border = BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder),
                shape = cardShape,
            ),
        ),
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow.None,
            focusedGlow = if (ultraLight || !LocalPerformanceProfile.current.enableHeavyShadowsAndGlow) {
                Glow.None
            } else {
                Glow(elevationColor = Color.Black.copy(alpha = 0.50f), elevation = 20.dp)
            },
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (ultraLight) 1.0f else GlassTvOsDimensions.FOCUS_SCALE_CARD,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 26.dp, vertical = 22.dp),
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
                        .background(
                            if (isFocused) scheme.focusSubtext else accentColor,
                            CircleShape,
                        ),
                )
                Text(
                    text = tag,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = scheme.labelFont,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = if (isFocused) scheme.focusSubtext else tokens.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Text(
                text = headline,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = scheme.displayFont,
                    fontSize = when {
                        headlineLarge -> 48.sp
                        headline.length <= 6 -> 28.sp
                        else -> 24.sp
                    },
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = if (headlineLarge) 52.sp else 30.sp,
                    fontFeatureSettings = "tnum",
                ),
                color = if (isFocused) scheme.itemFocusedText else tokens.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = scheme.bodyFont,
                    fontSize = 14.sp,
                ),
                color = if (isFocused) tokens.focusSubtext else tokens.textMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
