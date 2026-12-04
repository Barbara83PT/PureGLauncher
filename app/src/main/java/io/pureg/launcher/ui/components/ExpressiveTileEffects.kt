package io.pureg.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.pureg.launcher.ui.theme.LocalExpressiveVisualConfig
import io.pureg.launcher.ui.theme.PureGColors
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Efeitos visuais Expressive inspirados no `TileSheenDrawable` e no `GlassView` do `ryslavy/matcher`:
 * 1. Anel Fresnel luminoso adaptado às cores dominantes da app (gradiente diagonal top-left → bottom-right
 *    + micro cáustica interna), evitando bordas opacas pesadas e respeitando 0% redesenho em repouso.
 * 2. Varredura especular diagonal rápida (420 ms) ao receber foco, assentando num reflexo ótico subtil
 *    no canto superior esquerdo e dissipando ao perder foco.
 * Desliga-se integralmente em Modo Ultra-Leve Manual.
 */
fun Modifier.expressiveFocusChrome(
    isFocused: Boolean,
    cornerRadius: Dp = 18.dp,
    isCircle: Boolean = false,
    accentPrimary: Color = PureGColors.Primary,
    accentSecondary: Color = PureGColors.Tertiary,
    drawUnfocusedHairline: Boolean = true,
): Modifier = composed {
    val visualConfig = LocalExpressiveVisualConfig.current
    val useAccentRing = visualConfig.enableAdaptiveFocusGlow
    val useSheen = visualConfig.enableSheen

    if (!useAccentRing && !useSheen) {
        return@composed this
    }

    val sweepProgress = remember { Animatable(0f) }
    val sweepVisibility = remember { Animatable(0f) }
    val sheenClipPath = remember { Path() }
    val clipBoundsCache = remember { FloatArray(3) { -1f } }
    val restingGlintAlpha by animateFloatAsState(
        targetValue = if (isFocused && useSheen) 0.16f else 0f,
        animationSpec = tween(durationMillis = if (isFocused) 260 else 140, easing = FastOutSlowInEasing),
        label = "expressiveFocusGlint",
    )
    val rimAlpha by animateFloatAsState(
        targetValue = if (isFocused) 1f else 0f,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "expressiveFocusRim",
    )

    LaunchedEffect(isFocused, useSheen) {
        if (isFocused && useSheen) {
            sweepProgress.snapTo(0f)
            sweepVisibility.snapTo(1f)
            sweepProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
            )
            sweepVisibility.snapTo(0f)
        } else {
            sweepVisibility.snapTo(0f)
        }
    }

    this.drawWithContent {
        drawContent()

        val w = size.width
        val h = size.height
        if (w <= 2f || h <= 2f) return@drawWithContent

        val resolvedRadiusPx = if (isCircle) {
            min(w, h) * 0.5f
        } else {
            cornerRadius.toPx().coerceIn(0f, min(w, h) * 0.5f)
        }

        // 1. Varredura especular diagonal + brilho ótico de repouso (sem véu leitoso sobre o ícone)
        val curSweepVis = sweepVisibility.value
        val curGlint = restingGlintAlpha
        if (useSheen && (curSweepVis > 0.01f || curGlint > 0.005f)) {
            if (clipBoundsCache[0] != w || clipBoundsCache[1] != h || clipBoundsCache[2] != resolvedRadiusPx) {
                sheenClipPath.reset()
                sheenClipPath.addRoundRect(
                    RoundRect(
                        rect = Rect(0f, 0f, w, h),
                        cornerRadius = CornerRadius(resolvedRadiusPx, resolvedRadiusPx),
                    ),
                )
                clipBoundsCache[0] = w
                clipBoundsCache[1] = h
                clipBoundsCache[2] = resolvedRadiusPx
            }
            clipPath(sheenClipPath) {
                if (curGlint > 0.005f) {
                    drawRect(
                        brush = Brush.linearGradient(
                            colorStops = arrayOf(
                                0.00f to Color.White.copy(alpha = curGlint),
                                0.36f to lerp(Color.White, accentPrimary, 0.24f).copy(alpha = curGlint * 0.42f),
                                0.68f to Color.Transparent,
                                1.00f to Color.Transparent,
                            ),
                            start = Offset.Zero,
                            end = Offset(w * 0.56f, h * 0.56f),
                        ),
                    )
                }

                if (curSweepVis > 0.01f) {
                    val t = sweepProgress.value.coerceIn(0f, 1f)
                    val bellAlpha = (sin(t * PI).toFloat() * 0.30f * curSweepVis).coerceIn(0f, 0.34f)
                    if (bellAlpha > 0.004f) {
                        val bandWidth = maxOf(w, h) * 0.44f
                        val travelX = (-0.45f + 1.90f * t) * w
                        withTransform({
                            translate(left = travelX, top = 0f)
                            rotate(degrees = 20f, pivot = Offset(0f, h * 0.5f))
                        }) {
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colorStops = arrayOf(
                                        0.00f to Color.Transparent,
                                        0.44f to Color.White.copy(alpha = bellAlpha),
                                        0.64f to Color.White.copy(alpha = bellAlpha * 0.35f),
                                        1.00f to Color.Transparent,
                                    ),
                                    startX = -bandWidth * 0.5f,
                                    endX = bandWidth * 0.5f,
                                ),
                                topLeft = Offset(-bandWidth * 0.5f, -h * 0.35f),
                                size = androidx.compose.ui.geometry.Size(bandWidth, h * 1.7f),
                            )
                        }
                    }
                }
            }
        }

        // 2. Borda fina de separação quando não focado + contorno Fresnel adaptado à cor da app no foco
        if (useAccentRing) {
            if (drawUnfocusedHairline && rimAlpha < 0.99f) {
                val idleAlpha = (1f - rimAlpha).coerceIn(0f, 1f)
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.14f * idleAlpha),
                            Color.White.copy(alpha = 0.04f * idleAlpha),
                        ),
                        start = Offset.Zero,
                        end = Offset(w, h),
                    ),
                    cornerRadius = CornerRadius(resolvedRadiusPx, resolvedRadiusPx),
                    style = Stroke(width = 0.9.dp.toPx()),
                )
            }

            if (rimAlpha > 0.01f) {
                val topLeftColor = lerp(accentPrimary, Color.White, 0.52f).copy(alpha = 0.96f * rimAlpha)
                val middleHighlight = Color.White.copy(alpha = 0.92f * rimAlpha)
                val bottomRightColor = lerp(accentSecondary, Color.White, 0.30f).copy(alpha = 0.88f * rimAlpha)

                // Aura exterior subtil sem BlurMaskFilter por frame
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            accentPrimary.copy(alpha = 0.34f * rimAlpha),
                            accentSecondary.copy(alpha = 0.26f * rimAlpha),
                        ),
                        start = Offset.Zero,
                        end = Offset(w, h),
                    ),
                    topLeft = Offset(-1.5.dp.toPx(), -1.5.dp.toPx()),
                    size = androidx.compose.ui.geometry.Size(w + 3.dp.toPx(), h + 3.dp.toPx()),
                    cornerRadius = CornerRadius(resolvedRadiusPx + 1.5.dp.toPx(), resolvedRadiusPx + 1.5.dp.toPx()),
                    style = Stroke(width = 3.2.dp.toPx()),
                )

                // Contorno Fresnel principal
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.00f to middleHighlight,
                            0.28f to topLeftColor,
                            0.72f to bottomRightColor,
                            1.00f to middleHighlight.copy(alpha = 0.72f * rimAlpha),
                        ),
                        start = Offset.Zero,
                        end = Offset(w, h),
                    ),
                    cornerRadius = CornerRadius(resolvedRadiusPx, resolvedRadiusPx),
                    style = Stroke(width = 2.dp.toPx()),
                )

                // Sub-anel escuro interior de contraste (duplo anel) para manter o foco
                // perfeitamente visível mesmo em ícones com fundo branco puro (ex.: PureVPN).
                val inset = 1.6.dp.toPx()
                val innerW = (w - inset * 2f).coerceAtLeast(1f)
                val innerH = (h - inset * 2f).coerceAtLeast(1f)
                val innerR = (resolvedRadiusPx - inset).coerceAtLeast(0f)
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.55f * rimAlpha),
                    topLeft = Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(innerW, innerH),
                    cornerRadius = CornerRadius(innerR, innerR),
                    style = Stroke(width = 1.5.dp.toPx()),
                )

                // Cáustica ótica interior
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.28f * rimAlpha),
                            Color.Transparent,
                            accentSecondary.copy(alpha = 0.14f * rimAlpha),
                        ),
                        start = Offset.Zero,
                        end = Offset(w, h),
                    ),
                    topLeft = Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(innerW, innerH),
                    cornerRadius = CornerRadius(innerR, innerR),
                    style = Stroke(width = 0.85.dp.toPx()),
                )
            }
        }
    }
}
