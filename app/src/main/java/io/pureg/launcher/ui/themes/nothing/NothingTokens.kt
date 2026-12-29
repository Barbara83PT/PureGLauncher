package io.pureg.launcher.ui.themes.nothing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.ui.theme.LocalNothingPalette
import io.pureg.launcher.ui.theme.LocalPureGThemeMode
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.NothingDotDensity
import io.pureg.launcher.ui.theme.PureGVisualScheme
import io.pureg.launcher.ui.theme.nothingDotMatrixBackground
import io.pureg.launcher.ui.theme.resolveNothingDotGridSpec

/**
 * Tokens do tema **PureG Nothing** (Dot-Matrix Modular) derivados EXCLUSIVAMENTE dos tokens
 * reais do projeto ([io.pureg.launcher.ui.theme.NothingPalette] e
 * [io.pureg.launcher.ui.theme.PureGVisualScheme]):
 * - Foco D-Pad "Quiet Until Focused" = bloco monocromático invertido (Noite `#F4F4F6` / Dia `#111114`)
 *   com conteúdo no fundo da grelha + anel `2.5.dp` no mesmo monocromático + ponto cirúrgico `#D71921`.
 * - Cantos geométricos secos: `8.dp` (chips/linhas/botões utilitários) e `12.dp` (cartões/painéis).
 * - Vermelho `#D71921` apenas em pontos indicadores (nunca em texto corrido nem painéis inteiros).
 *
 * Só é usado quando o tema ativo é PureG Nothing (`scheme.profile.isNothing`);
 * PureG Material e PureG Glass nunca leem estes composables.
 */
@Immutable
internal data class NothingDotVisualTokens(
    val focusSurface: Color,
    val focusContent: Color,
    val focusRing: Color,
    val focusDot: Color,
)

@Composable
internal fun rememberNothingDotTokens(): NothingDotVisualTokens {
    val nothingPalette = LocalNothingPalette.current
    return NothingDotVisualTokens(
        focusSurface = nothingPalette.textPrimary,
        focusContent = nothingPalette.bgCanvas,
        focusRing = nothingPalette.textPrimary,
        focusDot = nothingPalette.accentPrimary,
    )
}

/** Raios geométricos secos Nothing: `8.dp` para chips/linhas, `12.dp` para cartões/painéis. */
internal fun nothingChipShape(scheme: PureGVisualScheme): RoundedCornerShape =
    RoundedCornerShape(scheme.chipRadius)

internal fun nothingPanelShape(scheme: PureGVisualScheme): RoundedCornerShape =
    RoundedCornerShape(scheme.cardRadius)

/**
 * Grelha *dot-matrix* sobre painéis/cartões Nothing ligada à densidade real configurada em
 * [LocalPureGThemeMode] (`KEY_NOTHING_DOT_DENSITY`) — estritamente condicional a
 * `!ultraLightActive` (Proteção RAM ≤ 2 GB). Zero alocações por frame (usa `drawWithCache`).
 */
@Composable
internal fun Modifier.nothingPanelDotGrid(
    ultraLightActive: Boolean,
    dotColor: Color,
    density: NothingDotDensity = LocalPureGThemeMode.current.nothingDotDensity,
): Modifier {
    val gridSpec = resolveNothingDotGridSpec(density)
    return nothingDotMatrixBackground(
        enabled = !ultraLightActive,
        dotColor = dotColor.copy(alpha = (dotColor.alpha * gridSpec.alphaMultiplier).coerceIn(0.02f, 0.30f)),
        spacingDp = gridSpec.spacingDp,
        dotRadiusDp = gridSpec.dotRadiusDp,
    )
}

/** Ponto indicador Nothing (6–10dp) usado no foco, separador ativo e estado ON/crítico. */
@Composable
internal fun DotIndicator(
    color: Color,
    sizeDp: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(sizeDp)
            .background(color, CircleShape),
    )
}

/** Cabeçalho técnico de secção Nothing: ponto cirúrgico + título em letra dot-matrix MAIÚSCULAS. */
@Composable
internal fun NothingSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    titleColor: Color? = null,
    dotColor: Color? = null,
    titleSp: Int = 18,
    endContent: @Composable RowScope.() -> Unit = {},
) {
    val scheme = LocalPureGVisualScheme.current
    val tokens = rememberNothingDotTokens()
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        DotIndicator(
            color = dotColor ?: tokens.focusDot,
            sizeDp = 10.dp,
        )
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = scheme.headlineFont,
                fontSize = titleSp.sp,
                lineHeight = (titleSp + 4).sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.0.sp,
            ),
            color = titleColor ?: scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .padding(top = 1.dp)
                .weight(1f, fill = false),
        )
        endContent()
    }
}

/** Etiqueta técnica mono (Spline Sans Mono) em MAIÚSCULAS com números tabulares.
 * Renderiza setas direcionais (↑↓←→) como ícones vetoriais, pois Spline Sans Mono não possui esses glifos. */
@Composable
internal fun NothingMonoLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color? = null,
    fontSizeSp: Int = 12,
) {
    val scheme = LocalPureGVisualScheme.current
    val resolvedColor = color ?: scheme.onSurfaceVariant
    val hasArrows = text.any { it == '↑' || it == '↓' || it == '←' || it == '→' }
    val textStyle = MaterialTheme.typography.labelMedium.copy(
        fontFamily = scheme.labelFont,
        fontSize = fontSizeSp.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.6.sp,
        fontFeatureSettings = "tnum",
    )
    if (!hasArrows) {
        Text(
            text = text.uppercase(),
            style = textStyle,
            color = resolvedColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier,
        )
        return
    }
    val upper = text.uppercase()
    val parts = buildList<Any> {
        val buf = StringBuilder()
        for (ch in upper) {
            val arrowIcon = when (ch) {
                '↑' -> Icons.Rounded.KeyboardArrowUp
                '↓' -> Icons.Rounded.KeyboardArrowDown
                '←' -> Icons.AutoMirrored.Rounded.KeyboardArrowLeft
                '→' -> Icons.AutoMirrored.Rounded.KeyboardArrowRight
                else -> null
            }
            if (arrowIcon != null) {
                if (buf.isNotEmpty()) {
                    add(buf.toString())
                    buf.clear()
                }
                add(arrowIcon)
            } else {
                buf.append(ch)
            }
        }
        if (buf.isNotEmpty()) add(buf.toString())
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        val iconSize = (fontSizeSp + 2).dp
        for (part in parts) {
            if (part is String) {
                Text(
                    text = part,
                    style = textStyle,
                    color = resolvedColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else if (part is androidx.compose.ui.graphics.vector.ImageVector) {
                Icon(
                    imageVector = part,
                    contentDescription = null,
                    tint = resolvedColor,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}

/** Chip técnico `8.dp` (estados, contadores, etiquetas técnicas) sem pílulas `999.dp`. */
@Composable
internal fun NothingTechChip(
    text: String,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
) {
    val scheme = LocalPureGVisualScheme.current
    val tokens = rememberNothingDotTokens()
    val shape = nothingChipShape(scheme)
    Box(
        modifier = modifier
            .background(if (emphasized) tokens.focusSurface else scheme.surfaceContainer, shape)
            .then(
                if (emphasized) {
                    Modifier
                } else {
                    Modifier.border(1.dp, scheme.sheetBorder, shape)
                },
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = scheme.headlineFont,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
            ),
            color = if (emphasized) tokens.focusContent else scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
