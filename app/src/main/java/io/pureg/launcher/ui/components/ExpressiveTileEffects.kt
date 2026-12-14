package io.pureg.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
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
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Efeitos visuais Expressive inspirados no `TileSheenDrawable` e no `GlassView` do `ryslavy/matcher`:
 * 1. Anel Fresnel luminoso adaptado às cores dominantes da app (gradiente diagonal top-left → bottom-right
 *    + micro cáustica interna), evitando bordas opacas pesadas e respeitando 0% redesenho em repouso.
 * 2. Varredura especular diagonal rápida (420 ms) ao receber foco, assentando num reflexo ótico subtil
 *    no canto superior esquerdo e dissipando ao perder foco.
 *
 * Auditoria [CRIT-05]: todos os `Brush`, `Stroke`, `Path` e geometrias auxiliares são pré-calculados
 * em `drawWithCache` (apenas quando o tamanho ou as cores mudam) e as animações de opacidade são
 * lidas na fase de desenho via parâmetro `alpha`, garantindo 0 alocações por frame durante o scroll.
 * Desliga-se integralmente em Modo Ultra-Leve Manual.
 */
fun Modifier.expressiveFocusChrome(
    isFocused: Boolean,
    cornerRadius: Dp = 16.dp,
    isCircle: Boolean = false,
    accentPrimary: Color = Color.Unspecified,
    accentSecondary: Color = Color.Unspecified,
    drawUnfocusedHairline: Boolean = true,
): Modifier = composed {
    val visualConfig = LocalExpressiveVisualConfig.current
    val scheme = LocalPureGVisualScheme.current
    val resolvedPrimary = if (accentPrimary != Color.Unspecified) accentPrimary else scheme.primary
    val resolvedSecondary = if (accentSecondary != Color.Unspecified) accentSecondary else scheme.tertiary
    val useAccentRing = visualConfig.enableAdaptiveFocusGlow
    val useSheen = visualConfig.enableSheen

    if (!useAccentRing && !useSheen) {
        return@composed this
    }

    val sweepProgress = remember { Animatable(0f) }
    val sweepVisibility = remember { Animatable(0f) }
    val restingGlintAlphaState = animateFloatAsState(
        targetValue = if (isFocused && useSheen) 0.16f else 0f,
        animationSpec = tween(durationMillis = if (isFocused) 260 else 140, easing = FastOutSlowInEasing),
        label = "expressiveFocusGlint",
    )
    val rimAlphaState = animateFloatAsState(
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

    this.drawWithCache {
        val w = size.width
        val h = size.height
        if (w <= 2f || h <= 2f) {
            return@drawWithCache onDrawWithContent { drawContent() }
        }

        val resolvedRadiusPx = if (isCircle) {
            min(w, h) * 0.5f
        } else {
            cornerRadius.toPx().coerceIn(0f, min(w, h) * 0.5f)
        }
        val mainCornerRadius = CornerRadius(resolvedRadiusPx, resolvedRadiusPx)

        // Geometrias e Brushes cacheados uma única vez para o par (size, cores)
        val sheenClipPath = if (useSheen) {
            Path().apply {
                addRoundRect(
                    RoundRect(
                        rect = Rect(0f, 0f, w, h),
                        cornerRadius = mainCornerRadius,
                    ),
                )
            }
        } else {
            null
        }

        val glintTint = lerp(Color.White, resolvedPrimary, 0.24f)
        val restingGlintBrush = if (useSheen) {
            Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color.White,
                    0.36f to glintTint.copy(alpha = 0.42f),
                    0.68f to Color.Transparent,
                    1.00f to Color.Transparent,
                ),
                start = Offset.Zero,
                end = Offset(w * 0.56f, h * 0.56f),
            )
        } else {
            null
        }

        val bandWidth = maxOf(w, h) * 0.44f
        val sweepBandBrush = if (useSheen) {
            Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.00f to Color.Transparent,
                    0.44f to Color.White,
                    0.64f to Color.White.copy(alpha = 0.35f),
                    1.00f to Color.Transparent,
                ),
                startX = -bandWidth * 0.5f,
                endX = bandWidth * 0.5f,
            )
        } else {
            null
        }
        val sweepBandTopLeft = Offset(-bandWidth * 0.5f, -h * 0.35f)
        val sweepBandSize = Size(bandWidth, h * 1.7f)
        val sweepPivot = Offset(0f, h * 0.5f)

        val diagEnd = Offset(w, h)
        val unfocusedHairlineBrush = if (useAccentRing && drawUnfocusedHairline) {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.14f),
                    Color.White.copy(alpha = 0.04f),
                ),
                start = Offset.Zero,
                end = diagEnd,
            )
        } else {
            null
        }
        val hairlineStroke = Stroke(width = 0.9.dp.toPx())

        val auraExpand = 1.5.dp.toPx()
        val auraTopLeft = Offset(-auraExpand, -auraExpand)
        val auraSize = Size(w + auraExpand * 2f, h + auraExpand * 2f)
        val auraCornerRadius = CornerRadius(resolvedRadiusPx + auraExpand, resolvedRadiusPx + auraExpand)
        val auraStroke = Stroke(width = 3.2.dp.toPx())
        val auraBrush = if (useAccentRing) {
            Brush.linearGradient(
                colors = listOf(
                    resolvedPrimary.copy(alpha = 0.34f),
                    resolvedSecondary.copy(alpha = 0.26f),
                ),
                start = Offset.Zero,
                end = diagEnd,
            )
        } else {
            null
        }

        val topLeftColor = lerp(resolvedPrimary, Color.White, 0.52f).copy(alpha = 0.96f)
        val middleHighlight = Color.White.copy(alpha = 0.92f)
        val bottomRightColor = lerp(resolvedSecondary, Color.White, 0.30f).copy(alpha = 0.88f)
        val fresnelRimBrush = if (useAccentRing) {
            Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to middleHighlight,
                    0.28f to topLeftColor,
                    0.72f to bottomRightColor,
                    1.00f to Color.White.copy(alpha = 0.72f),
                ),
                start = Offset.Zero,
                end = diagEnd,
            )
        } else {
            null
        }
        val fresnelRimStroke = Stroke(width = 2.dp.toPx())

        val inset = 1.6.dp.toPx()
        val innerTopLeft = Offset(inset, inset)
        val innerSize = Size((w - inset * 2f).coerceAtLeast(1f), (h - inset * 2f).coerceAtLeast(1f))
        val innerRadius = (resolvedRadiusPx - inset).coerceAtLeast(0f)
        val innerCornerRadius = CornerRadius(innerRadius, innerRadius)
        val innerDarkStroke = Stroke(width = 1.5.dp.toPx())
        val innerCausticStroke = Stroke(width = 0.85.dp.toPx())
        val innerCausticBrush = if (useAccentRing) {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.28f),
                    Color.Transparent,
                    accentSecondary.copy(alpha = 0.14f),
                ),
                start = Offset.Zero,
                end = diagEnd,
            )
        } else {
            null
        }

        onDrawWithContent {
            drawContent()

            // 1. Varredura especular diagonal + brilho ótico de repouso (0 alocações por frame)
            val curSweepVis = sweepVisibility.value
            val curGlint = restingGlintAlphaState.value
            if (sheenClipPath != null && (curSweepVis > 0.01f || curGlint > 0.005f)) {
                clipPath(sheenClipPath) {
                    if (curGlint > 0.005f && restingGlintBrush != null) {
                        drawRect(
                            brush = restingGlintBrush,
                            alpha = curGlint.coerceIn(0f, 1f),
                        )
                    }

                    if (curSweepVis > 0.01f && sweepBandBrush != null) {
                        val t = sweepProgress.value.coerceIn(0f, 1f)
                        val bellAlpha = (sin(t * PI).toFloat() * 0.30f * curSweepVis).coerceIn(0f, 0.34f)
                        if (bellAlpha > 0.004f) {
                            val travelX = (-0.45f + 1.90f * t) * w
                            withTransform({
                                translate(left = travelX, top = 0f)
                                rotate(degrees = 20f, pivot = sweepPivot)
                            }) {
                                drawRect(
                                    brush = sweepBandBrush,
                                    topLeft = sweepBandTopLeft,
                                    size = sweepBandSize,
                                    alpha = bellAlpha,
                                )
                            }
                        }
                    }
                }
            }

            // 2. Borda fina de separação quando não focado + contorno Fresnel adaptado à cor da app no foco
            if (useAccentRing) {
                val rimAlpha = rimAlphaState.value
                if (unfocusedHairlineBrush != null && rimAlpha < 0.99f) {
                    val idleAlpha = (1f - rimAlpha).coerceIn(0f, 1f)
                    drawRoundRect(
                        brush = unfocusedHairlineBrush,
                        cornerRadius = mainCornerRadius,
                        alpha = idleAlpha,
                        style = hairlineStroke,
                    )
                }

                if (rimAlpha > 0.01f) {
                    val clampedRim = rimAlpha.coerceIn(0f, 1f)
                    if (auraBrush != null) {
                        drawRoundRect(
                            brush = auraBrush,
                            topLeft = auraTopLeft,
                            size = auraSize,
                            cornerRadius = auraCornerRadius,
                            alpha = clampedRim,
                            style = auraStroke,
                        )
                    }

                    if (fresnelRimBrush != null) {
                        drawRoundRect(
                            brush = fresnelRimBrush,
                            cornerRadius = mainCornerRadius,
                            alpha = clampedRim,
                            style = fresnelRimStroke,
                        )
                    }

                    // Sub-anel escuro interior de contraste (duplo anel) para ícones com fundo branco puro
                    drawRoundRect(
                        color = Color.Black,
                        topLeft = innerTopLeft,
                        size = innerSize,
                        cornerRadius = innerCornerRadius,
                        alpha = 0.55f * clampedRim,
                        style = innerDarkStroke,
                    )

                    // Cáustica ótica interior
                    if (innerCausticBrush != null) {
                        drawRoundRect(
                            brush = innerCausticBrush,
                            topLeft = innerTopLeft,
                            size = innerSize,
                            cornerRadius = innerCornerRadius,
                            alpha = clampedRim,
                            style = innerCausticStroke,
                        )
                    }
                }
            }
        }
    }
}
