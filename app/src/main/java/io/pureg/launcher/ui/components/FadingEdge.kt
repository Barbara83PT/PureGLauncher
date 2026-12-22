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
