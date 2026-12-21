package io.pureg.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import io.pureg.launcher.feature.weather.MoonPhase

/**
 * Ícone vetorial/geométrico limpo em Compose para representar as 8 fases da Lua
 * sem recorrer a emojis de sistema nem cores literais.
 *
 * Quando [isObscuredByClouds] é verdadeiro, desenha um traço de nuvem discreto na
 * base do disco mantendo o contorno e a fase legíveis em tamanhos de 14–22 dp na TV.
 */
@Composable
fun MoonPhaseIcon(
    phase: MoonPhase,
    tint: Color,
    modifier: Modifier = Modifier,
    isObscuredByClouds: Boolean = false,
) {
    Canvas(modifier = modifier) {
        val diameter = size.minDimension * 0.84f
        val radius = diameter / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        val strokeWidth = (size.minDimension * 0.09f).coerceAtLeast(1.1f)
        val circleRect = Rect(
            left = center.x - radius,
            top = center.y - radius,
            right = center.x + radius,
            bottom = center.y + radius,
        )
        val circlePath = Path().apply { addOval(circleRect) }
        val moonAlpha = if (isObscuredByClouds) 0.72f else 1f
        val litColor = tint.copy(alpha = tint.alpha * moonAlpha)
        val ringColor = tint.copy(alpha = tint.alpha * (if (isObscuredByClouds) 0.55f else 0.85f))

        clipPath(circlePath) {
            when (phase) {
                MoonPhase.NEW_MOON -> {
                    // Disco vazio apenas com aro fino (desenhado abaixo)
                }
                MoonPhase.FULL_MOON -> {
                    drawCircle(color = litColor, radius = radius, center = center)
                }
                MoonPhase.FIRST_QUARTER -> {
                    drawRect(
                        color = litColor,
                        topLeft = Offset(center.x, center.y - radius),
                        size = Size(radius, diameter),
                    )
                }
                MoonPhase.LAST_QUARTER -> {
                    drawRect(
                        color = litColor,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius, diameter),
                    )
                }
                MoonPhase.WAXING_CRESCENT -> {
                    // Lado direito iluminado em crescente fino
                    val crescentPath = Path().apply {
                        arcTo(circleRect, -90f, 180f, false)
                        val innerRect = Rect(
                            left = center.x - radius * 0.48f,
                            top = center.y - radius,
                            right = center.x + radius * 0.48f,
                            bottom = center.y + radius,
                        )
                        arcTo(innerRect, 90f, -180f, false)
                        close()
                    }
                    drawPath(path = crescentPath, color = litColor)
                }
                MoonPhase.WANING_CRESCENT -> {
                    // Lado esquerdo iluminado em crescente fino
                    val crescentPath = Path().apply {
                        arcTo(circleRect, 90f, 180f, false)
                        val innerRect = Rect(
                            left = center.x - radius * 0.48f,
                            top = center.y - radius,
                            right = center.x + radius * 0.48f,
                            bottom = center.y + radius,
                        )
                        arcTo(innerRect, -90f, -180f, false)
                        close()
                    }
                    drawPath(path = crescentPath, color = litColor)
                }
                MoonPhase.WAXING_GIBBOUS -> {
                    // Metade direita + elipse interior à esquerda
                    drawRect(
                        color = litColor,
                        topLeft = Offset(center.x, center.y - radius),
                        size = Size(radius, diameter),
                    )
                    drawOval(
                        color = litColor,
                        topLeft = Offset(center.x - radius * 0.46f, center.y - radius),
                        size = Size(radius * 0.92f, diameter),
                    )
                }
                MoonPhase.WANING_GIBBOUS -> {
                    // Metade esquerda + elipse interior à direita
                    drawRect(
                        color = litColor,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = Size(radius, diameter),
                    )
                    drawOval(
                        color = litColor,
                        topLeft = Offset(center.x - radius * 0.46f, center.y - radius),
                        size = Size(radius * 0.92f, diameter),
                    )
                }
            }
        }

        // Contorno circular nítido para manter legibilidade em Lua Nova e modos Dia/Noite
        drawCircle(
            color = ringColor,
            radius = radius,
            center = center,
            style = Stroke(width = strokeWidth),
        )

        if (isObscuredByClouds) {
            // Barra de nuvem discreta no canto inferior direito do ícone
            val cloudY = center.y + radius * 0.72f
            drawLine(
                color = tint.copy(alpha = tint.alpha * 0.95f),
                start = Offset(center.x - radius * 0.15f, cloudY),
                end = Offset(center.x + radius * 0.98f, cloudY),
                strokeWidth = strokeWidth * 1.45f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = tint.copy(alpha = tint.alpha * 0.72f),
                start = Offset(center.x + radius * 0.08f, cloudY - strokeWidth * 1.35f),
                end = Offset(center.x + radius * 0.72f, cloudY - strokeWidth * 1.35f),
                strokeWidth = strokeWidth * 1.1f,
                cap = StrokeCap.Round,
            )
        }
    }
}
