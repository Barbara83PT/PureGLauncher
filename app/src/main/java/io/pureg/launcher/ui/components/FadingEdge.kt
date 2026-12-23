package io.pureg.launcher.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Aplica um desvanecimento suave no topo de contentores roláveis (`LazyColumn`)
 * para evitar cortes rígidos de cartões e cabeçalhos contra a barra superior.
 * Em modo `ultraLightActive` (`enabled = false`) não cria camada offscreen adicional.
 */
fun Modifier.topFadingEdge(
    height: Dp = 18.dp,
    enabled: Boolean = true,
): Modifier {
    if (!enabled) return this
    return this
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()
            val fadePx = height.toPx().coerceIn(1f, size.height)
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    1f to Color.Black,
                    startY = 0f,
                    endY = fadePx,
                ),
                blendMode = BlendMode.DstIn,
            )
        }
}

/**
 * Aplica desvanecimento suave no topo e/ou na base de contentores roláveis
 * (`Column + verticalScroll`, `LazyVerticalGrid`, `LazyColumn`), evitando cortes secos
 * de cartões e títulos. Em modo `ultraLightActive` (`enabled = false`) não aloca camada offscreen.
 */
fun Modifier.verticalFadingEdges(
    topHeight: Dp = 16.dp,
    bottomHeight: Dp = 20.dp,
    enabled: Boolean = true,
): Modifier {
    if (!enabled) return this
    return this
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()
            val h = size.height
            if (h <= 1f) return@drawWithContent
            val topPx = topHeight.toPx().coerceIn(0f, h * 0.45f)
            val bottomPx = bottomHeight.toPx().coerceIn(0f, h * 0.45f)
            val topStop = (topPx / h).coerceIn(0f, 0.45f)
            val bottomStop = (1f - bottomPx / h).coerceIn(0.55f, 1f)
            drawRect(
                brush = Brush.verticalGradient(
                    0f to if (topPx > 0f) Color.Transparent else Color.Black,
                    topStop to Color.Black,
                    bottomStop to Color.Black,
                    1f to if (bottomPx > 0f) Color.Transparent else Color.Black,
                ),
                blendMode = BlendMode.DstIn,
            )
        }
}

/**
 * Aplica desvanecimento horizontal discreto nas extremidades de carrosséis (`LazyRow`)
 * para evitar cortes secos de cartões nas bordas laterais.
 * Em modo `ultraLightActive` (`enabled = false`) não aloca camada offscreen adicional.
 */
fun Modifier.horizontalFadingEdges(
    startWidth: Dp = 20.dp,
    endWidth: Dp = 20.dp,
    enabled: Boolean = true,
): Modifier {
    if (!enabled) return this
    return this
        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        .drawWithContent {
            drawContent()
            val w = size.width
            if (w <= 1f) return@drawWithContent
            val startPx = startWidth.toPx().coerceIn(0f, w * 0.25f)
            val endPx = endWidth.toPx().coerceIn(0f, w * 0.25f)
            val startStop = (startPx / w).coerceIn(0f, 0.25f)
            val endStop = (1f - endPx / w).coerceIn(0.75f, 1f)
            drawRect(
                brush = Brush.horizontalGradient(
                    0f to if (startPx > 0f) Color.Transparent else Color.Black,
                    startStop to Color.Black,
                    endStop to Color.Black,
                    1f to if (endPx > 0f) Color.Transparent else Color.Black,
                ),
                blendMode = BlendMode.DstIn,
            )
        }
}
