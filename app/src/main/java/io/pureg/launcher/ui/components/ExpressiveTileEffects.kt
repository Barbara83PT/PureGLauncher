package io.pureg.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.ObserverModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.observeReads
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.pureg.launcher.ui.theme.LocalExpressiveVisualConfig
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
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
 * Auditoria [CRIT-05] & [PERF-12]: implementado diretamente sobre a **Modifier Node API**
 * ([ModifierNodeElement] + [DrawModifierNode] + [CompositionLocalConsumerModifierNode]),
 * eliminando subcomposição de `Modifier.composed` por cada tile em grelhas de 150+ apps e mantendo
 * todos os `Brush`, `Stroke` e `Path` pré-alocados apenas quando tamanho, densidade ou cores mudam.
 */
fun Modifier.expressiveFocusChrome(
    isFocused: Boolean,
    cornerRadius: Dp = 16.dp,
    isCircle: Boolean = false,
    accentPrimary: Color = Color.Unspecified,
    accentSecondary: Color = Color.Unspecified,
    drawUnfocusedHairline: Boolean = true,
): Modifier = this then ExpressiveFocusChromeElement(
    isFocused = isFocused,
    cornerRadius = cornerRadius,
    isCircle = isCircle,
    accentPrimary = accentPrimary,
    accentSecondary = accentSecondary,
    drawUnfocusedHairline = drawUnfocusedHairline,
)

private data class ExpressiveFocusChromeElement(
    val isFocused: Boolean,
    val cornerRadius: Dp,
    val isCircle: Boolean,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val drawUnfocusedHairline: Boolean,
) : ModifierNodeElement<ExpressiveFocusChromeNode>() {

    override fun create(): ExpressiveFocusChromeNode = ExpressiveFocusChromeNode(
        isFocused = isFocused,
        cornerRadius = cornerRadius,
        isCircle = isCircle,
        accentPrimary = accentPrimary,
        accentSecondary = accentSecondary,
        drawUnfocusedHairline = drawUnfocusedHairline,
    )

    override fun update(node: ExpressiveFocusChromeNode) {
        node.updateParams(
            isFocused = isFocused,
            cornerRadius = cornerRadius,
            isCircle = isCircle,
            accentPrimary = accentPrimary,
            accentSecondary = accentSecondary,
            drawUnfocusedHairline = drawUnfocusedHairline,
        )
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "expressiveFocusChrome"
        properties["isFocused"] = isFocused
        properties["cornerRadius"] = cornerRadius
        properties["isCircle"] = isCircle
        properties["drawUnfocusedHairline"] = drawUnfocusedHairline
    }
}

private class ExpressiveFocusChromeNode(
    private var isFocused: Boolean,
    private var cornerRadius: Dp,
    private var isCircle: Boolean,
    private var accentPrimary: Color,
    private var accentSecondary: Color,
    private var drawUnfocusedHairline: Boolean,
) : Modifier.Node(),
    DrawModifierNode,
    CompositionLocalConsumerModifierNode,
    ObserverModifierNode {

    private var useAccentRing: Boolean = false
    private var useSheen: Boolean = false
    private var resolvedPrimary: Color = Color.Unspecified
    private var resolvedSecondary: Color = Color.Unspecified

    private val sweepProgress = Animatable(0f)
    private val sweepVisibility = Animatable(0f)
    private val restingGlintAlpha = Animatable(0f)
    private val rimAlpha = Animatable(0f)

    private var sweepJob: Job? = null
    private var glintJob: Job? = null
    private var rimJob: Job? = null

    private var cachedGeometry: CachedExpressiveChromeGeometry? = null
    private var lastCacheKey: ChromeCacheKey? = null

    override fun onAttach() {
        refreshLocals(animateChanges = false)
        snapToCurrentTarget()
    }

    override fun onDetach() {
        sweepJob?.cancel()
        glintJob?.cancel()
        rimJob?.cancel()
        sweepJob = null
        glintJob = null
        rimJob = null
    }

    override fun onObservedReadsChanged() {
        refreshLocals(animateChanges = true)
    }

    fun updateParams(
        isFocused: Boolean,
        cornerRadius: Dp,
        isCircle: Boolean,
        accentPrimary: Color,
        accentSecondary: Color,
        drawUnfocusedHairline: Boolean,
    ) {
        val focusChanged = this.isFocused != isFocused
        val geometryChanged = this.cornerRadius != cornerRadius ||
            this.isCircle != isCircle ||
            this.drawUnfocusedHairline != drawUnfocusedHairline
        val colorChanged = this.accentPrimary != accentPrimary ||
            this.accentSecondary != accentSecondary

        this.isFocused = isFocused
        this.cornerRadius = cornerRadius
        this.isCircle = isCircle
        this.accentPrimary = accentPrimary
        this.accentSecondary = accentSecondary
        this.drawUnfocusedHairline = drawUnfocusedHairline

        if (colorChanged || geometryChanged) {
            if (isAttached) {
                refreshLocals(animateChanges = false)
            }
            lastCacheKey = null
            invalidateDraw()
        }
        if (focusChanged && isAttached) {
            triggerFocusAnimations()
        }
    }

    private fun refreshLocals(animateChanges: Boolean) {
        var nextUseAccentRing = false
        var nextUseSheen = false
        var schemePrimary = Color.White
        var schemeTertiary = Color.White
        observeReads {
            val visualConfig = currentValueOf(LocalExpressiveVisualConfig)
            nextUseAccentRing = visualConfig.enableAdaptiveFocusGlow
            nextUseSheen = visualConfig.enableSheen
            val scheme = currentValueOf(LocalPureGVisualScheme)
            schemePrimary = scheme.primary
            schemeTertiary = scheme.tertiary
        }
        val nextPrimary = if (accentPrimary != Color.Unspecified) accentPrimary else schemePrimary
        val nextSecondary = if (accentSecondary != Color.Unspecified) accentSecondary else schemeTertiary

        val configChanged = useAccentRing != nextUseAccentRing ||
            useSheen != nextUseSheen ||
            resolvedPrimary != nextPrimary ||
            resolvedSecondary != nextSecondary

        useAccentRing = nextUseAccentRing
        useSheen = nextUseSheen
        resolvedPrimary = nextPrimary
        resolvedSecondary = nextSecondary

        if (configChanged) {
            lastCacheKey = null
            invalidateDraw()
            if (animateChanges && isAttached) {
                triggerFocusAnimations()
            }
        }
    }

    private fun snapToCurrentTarget() {
        if (!useAccentRing && !useSheen) return
        coroutineScope.launch {
            sweepProgress.snapTo(0f)
            sweepVisibility.snapTo(0f)
            restingGlintAlpha.snapTo(if (isFocused && useSheen) 0.16f else 0f)
            rimAlpha.snapTo(if (isFocused) 1f else 0f)
        }
    }

    private fun triggerFocusAnimations() {
        if (!useAccentRing && !useSheen) {
            sweepJob?.cancel()
            glintJob?.cancel()
            rimJob?.cancel()
            return
        }

        sweepJob?.cancel()
        sweepJob = coroutineScope.launch {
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

        glintJob?.cancel()
        glintJob = coroutineScope.launch {
            val target = if (isFocused && useSheen) 0.16f else 0f
            restingGlintAlpha.animateTo(
                targetValue = target,
                animationSpec = tween(durationMillis = if (isFocused) 260 else 140, easing = FastOutSlowInEasing),
            )
        }

        rimJob?.cancel()
        rimJob = coroutineScope.launch {
            val target = if (isFocused) 1f else 0f
            rimAlpha.animateTo(
                targetValue = target,
                animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
            )
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (!useAccentRing && !useSheen) return

        val w = size.width
        val h = size.height
        if (w <= 2f || h <= 2f) return

        val cacheKey = ChromeCacheKey(
            width = w,
            height = h,
            density = density,
            cornerRadiusDp = cornerRadius.value,
            isCircle = isCircle,
            useAccentRing = useAccentRing,
            useSheen = useSheen,
            drawUnfocusedHairline = drawUnfocusedHairline,
            primaryArgb = resolvedPrimary.value,
            secondaryArgb = resolvedSecondary.value,
            rawSecondaryArgb = accentSecondary.value,
        )
        val geometry = if (lastCacheKey == cacheKey && cachedGeometry != null) {
            cachedGeometry!!
        } else {
            buildCachedGeometry(w, h).also {
                cachedGeometry = it
                lastCacheKey = cacheKey
            }
        }

        val curSweepVis = sweepVisibility.value
        val curGlint = restingGlintAlpha.value
        if (geometry.sheenClipPath != null && (curSweepVis > 0.01f || curGlint > 0.005f)) {
            clipPath(geometry.sheenClipPath) {
                if (curGlint > 0.005f && geometry.restingGlintBrush != null) {
                    drawRect(
                        brush = geometry.restingGlintBrush,
                        alpha = curGlint.coerceIn(0f, 1f),
                    )
                }

                if (curSweepVis > 0.01f && geometry.sweepBandBrush != null) {
                    val t = sweepProgress.value.coerceIn(0f, 1f)
                    val bellAlpha = (sin(t * PI).toFloat() * 0.30f * curSweepVis).coerceIn(0f, 0.34f)
                    if (bellAlpha > 0.004f) {
                        val travelX = (-0.45f + 1.90f * t) * w
                        withTransform({
                            translate(left = travelX, top = 0f)
                            rotate(degrees = 20f, pivot = geometry.sweepPivot)
                        }) {
                            drawRect(
                                brush = geometry.sweepBandBrush,
                                topLeft = geometry.sweepBandTopLeft,
                                size = geometry.sweepBandSize,
                                alpha = bellAlpha,
                            )
                        }
                    }
                }
            }
        }

        if (useAccentRing) {
            val curRim = rimAlpha.value
            if (geometry.unfocusedHairlineBrush != null && curRim < 0.99f) {
                val idleAlpha = (1f - curRim).coerceIn(0f, 1f)
                drawRoundRect(
                    brush = geometry.unfocusedHairlineBrush,
                    cornerRadius = geometry.mainCornerRadius,
                    alpha = idleAlpha,
                    style = geometry.hairlineStroke,
                )
            }

            if (curRim > 0.01f) {
                val clampedRim = curRim.coerceIn(0f, 1f)
                if (geometry.auraBrush != null) {
                    drawRoundRect(
                        brush = geometry.auraBrush,
                        topLeft = geometry.auraTopLeft,
                        size = geometry.auraSize,
                        cornerRadius = geometry.auraCornerRadius,
                        alpha = clampedRim,
                        style = geometry.auraStroke,
                    )
                }

                if (geometry.fresnelRimBrush != null) {
                    drawRoundRect(
                        brush = geometry.fresnelRimBrush,
                        cornerRadius = geometry.mainCornerRadius,
                        alpha = clampedRim,
                        style = geometry.fresnelRimStroke,
                    )
                }

                drawRoundRect(
                    color = Color.Black,
                    topLeft = geometry.innerTopLeft,
                    size = geometry.innerSize,
                    cornerRadius = geometry.innerCornerRadius,
                    alpha = 0.55f * clampedRim,
                    style = geometry.innerDarkStroke,
                )

                if (geometry.innerCausticBrush != null) {
                    drawRoundRect(
                        brush = geometry.innerCausticBrush,
                        topLeft = geometry.innerTopLeft,
                        size = geometry.innerSize,
                        cornerRadius = geometry.innerCornerRadius,
                        alpha = clampedRim,
                        style = geometry.innerCausticStroke,
                    )
                }
            }
        }
    }

    private fun ContentDrawScope.buildCachedGeometry(w: Float, h: Float): CachedExpressiveChromeGeometry {
        val resolvedRadiusPx = if (isCircle) {
            min(w, h) * 0.5f
        } else {
            cornerRadius.toPx().coerceIn(0f, min(w, h) * 0.5f)
        }
        val mainCornerRadius = CornerRadius(resolvedRadiusPx, resolvedRadiusPx)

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

        return CachedExpressiveChromeGeometry(
            mainCornerRadius = mainCornerRadius,
            sheenClipPath = sheenClipPath,
            restingGlintBrush = restingGlintBrush,
            sweepBandBrush = sweepBandBrush,
            sweepBandTopLeft = sweepBandTopLeft,
            sweepBandSize = sweepBandSize,
            sweepPivot = sweepPivot,
            unfocusedHairlineBrush = unfocusedHairlineBrush,
            hairlineStroke = hairlineStroke,
            auraTopLeft = auraTopLeft,
            auraSize = auraSize,
            auraCornerRadius = auraCornerRadius,
            auraStroke = auraStroke,
            auraBrush = auraBrush,
            fresnelRimBrush = fresnelRimBrush,
            fresnelRimStroke = fresnelRimStroke,
            innerTopLeft = innerTopLeft,
            innerSize = innerSize,
            innerCornerRadius = innerCornerRadius,
            innerDarkStroke = innerDarkStroke,
            innerCausticStroke = innerCausticStroke,
            innerCausticBrush = innerCausticBrush,
        )
    }
}

private data class ChromeCacheKey(
    val width: Float,
    val height: Float,
    val density: Float,
    val cornerRadiusDp: Float,
    val isCircle: Boolean,
    val useAccentRing: Boolean,
    val useSheen: Boolean,
    val drawUnfocusedHairline: Boolean,
    val primaryArgb: ULong,
    val secondaryArgb: ULong,
    val rawSecondaryArgb: ULong,
)

private class CachedExpressiveChromeGeometry(
    val mainCornerRadius: CornerRadius,
    val sheenClipPath: Path?,
    val restingGlintBrush: Brush?,
    val sweepBandBrush: Brush?,
    val sweepBandTopLeft: Offset,
    val sweepBandSize: Size,
    val sweepPivot: Offset,
    val unfocusedHairlineBrush: Brush?,
    val hairlineStroke: Stroke,
    val auraTopLeft: Offset,
    val auraSize: Size,
    val auraCornerRadius: CornerRadius,
    val auraStroke: Stroke,
    val auraBrush: Brush?,
    val fresnelRimBrush: Brush?,
    val fresnelRimStroke: Stroke,
    val innerTopLeft: Offset,
    val innerSize: Size,
    val innerCornerRadius: CornerRadius,
    val innerDarkStroke: Stroke,
    val innerCausticStroke: Stroke,
    val innerCausticBrush: Brush?,
)
