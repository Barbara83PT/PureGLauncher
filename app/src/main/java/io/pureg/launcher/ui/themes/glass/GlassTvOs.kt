package io.pureg.launcher.ui.themes.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Tokens do sistema de design **Apple tvOS** do tema `PureG Glass`, alinhados aos
 * tokens v2 do pacote Stitch (`Noite`: painéis `#121826@46%`, cartões `#182030@30-32%`,
 * texto `#F8FAFC`; `Dia`: pílula `#FFFFFF@70%`, painéis `@62%`, cartões `@70%`,
 * texto `#191C20`), em espelho de `GlassPalette` (Cristal). Só é usado quando o
 * tema ativo é `PureG Glass` (`scheme.profile.isGlass`); Material e Nothing nunca o leem.
 *
 * Regras guardadas neste ficheiro:
 * - **Foco Luminoso Branco**: o elemento focado torna-se pílula/cartão branco
 *   (`focusBg`) com texto escuro de alto contraste (`focusText`/`focusSubtext`),
 *   substituindo contornos coloridos;
 * - Efeitos acima de `1.dp` (brilho especular, sombras de foco, escala) respeitam
 *   `LocalPerformanceProfile.ultraLightActive` (Modo Ultra-Leve ≤ 2 GB usa o
 *   fallback translúcido leve sem blur nem sombras pesadas em `drawWithCache`).
 */
@Immutable
data class GlassTvOsTokens(
    val isDay: Boolean,
    val glassBg: Color,
    val glassStrong: Color,
    val pillBg: Color,
    val cardRest: Color,
    val cardHover: Color,
    val focusBg: Color,
    val focusText: Color,
    val focusSubtext: Color,
    val text: Color,
    val textMuted: Color,
    val border: Color,
    val specular: Color,
)

/** Escalas de foco D-Pad oficiais do guia (§5.2) com fallback Ultra-Leve. */
object GlassTvOsDimensions {
    val panelRadius: Dp = 28.dp
    val cardRadius: Dp = 22.dp
    val menuRowRadius: Dp = 16.dp
    val bubbleSize: Dp = 44.dp
    val dockCardHeight: Dp = 112.dp
    val dockMaxWidth: Dp = 1040.dp
    val overlayPanelMaxWidth: Dp = 470.dp
    val contextPanelWidth: Dp = 460.dp
    val infoPanelWidth: Dp = 440.dp
    const val FOCUS_SCALE_CARD: Float = 1.04f
    const val FOCUS_SCALE_TAB: Float = 1.02f
    const val FOCUS_SCALE_BUBBLE: Float = 1.08f
}

fun resolveGlassTvOsTokens(isDay: Boolean): GlassTvOsTokens = if (isDay) {
    GlassTvOsTokens(
        isDay = true,
        glassBg = Color(0x9EFFFFFF),
        glassStrong = Color(0xE0F8F8FC),
        pillBg = Color(0xB3FFFFFF),
        // Dia: cartão em repouso mais opaco (~70%) para texto legível sobre
        // wallpapers de neve/céu claro sem perder o aspeto de vidro.
        cardRest = Color(0xB3FFFFFF),
        cardHover = Color(0xB8FFFFFF),
        focusBg = Color(0xFFFFFFFF),
        focusText = Color(0xFF191C20),
        focusSubtext = Color(0xFF404750),
        text = Color(0xFF191C20),
        // Dia: texto secundário sólido escuro (contraste confortável no modo Dia).
        textMuted = Color(0xFF2E3540),
        border = Color(0x14000000),
        specular = Color(0xD9FFFFFF),
    )
} else {
    GlassTvOsTokens(
        isDay = false,
        glassBg = Color(0x75121826),
        glassStrong = Color(0xC718181C),
        pillBg = Color(0x75121826),
        cardRest = Color(0x52182030),
        cardHover = Color(0x29FFFFFF),
        focusBg = Color(0xF5FFFFFF),
        focusText = Color(0xFF111111),
        focusSubtext = Color(0x9E111111),
        text = Color(0xFFF8FAFC),
        textMuted = Color(0xA8EBEBF5),
        border = Color(0x24FFFFFF),
        specular = Color(0x3DFFFFFF),
    )
}

/** Resolve os tokens tvOS a partir do modo solar ativo do tema PureG Glass. */
@Composable
fun rememberGlassTvOsTokens(): GlassTvOsTokens {
    val isDay = LocalPureGVisualScheme.current.isDay
    return remember(isDay) { resolveGlassTvOsTokens(isDay) }
}

/**
 * Superfície de vidro fosco tvOS: fundo translúcido + linha especular de `1.dp`
 * no topo (omitida no Modo Ultra-Leve) + borda fina. Sem blur pesado em
 * `drawWithCache` — a translucidez sobre o wallpaper é o material base,
 * mantendo o custo de RAM dentro do teto de `2 GB`.
 */
fun Modifier.glassTvOsSurface(
    tokens: GlassTvOsTokens,
    cornerRadius: Dp,
    ultraLight: Boolean,
    baseColor: Color = tokens.glassBg,
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    return this
        .background(baseColor, shape)
        .then(
            if (!ultraLight && tokens.specular.alpha > 0f) {
                Modifier.drawWithCache {
                    val strokePx = 1.dp.toPx()
                    val insetX = cornerRadius.toPx().coerceAtMost(size.width * 0.25f)
                    onDrawBehind {
                        drawLine(
                            color = tokens.specular,
                            start = Offset(insetX, strokePx * 0.5f),
                            end = Offset(size.width - insetX, strokePx * 0.5f),
                            strokeWidth = strokePx,
                        )
                    }
                }
            } else {
                Modifier
            },
        )
        .border(1.dp, tokens.border, shape)
}

/**
 * Painel flutuante tvOS (rodapé/dock, folhas e overlays) com margem visível
 * face ao ecrã, raio `28.dp` por omissão e material `glassTvOsSurface`.
 */
@Composable
fun GlassTvOsPanel(
    modifier: Modifier = Modifier,
    tokens: GlassTvOsTokens,
    cornerRadius: Dp = GlassTvOsDimensions.panelRadius,
    ultraLight: Boolean,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.glassTvOsSurface(
            tokens = tokens,
            cornerRadius = cornerRadius,
            ultraLight = ultraLight,
        ),
        contentAlignment = contentAlignment,
        content = content,
    )
}
