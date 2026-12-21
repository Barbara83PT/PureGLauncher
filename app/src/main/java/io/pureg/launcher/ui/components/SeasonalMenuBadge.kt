package io.pureg.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.feature.seasonal.SeasonalBadge
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.themes.nothing.rememberNothingDotTokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Detalhe sazonal vetorial subtil e meramente decorativo pousado sobre o canto superior
 * do separador «Início» na barra superior (`TopNavigationBar`).
 *
 * - Suporta todos os 15 momentos de [SeasonalBadge] em Compose `Canvas` puro (zero emojis);
 * - Adapta-se aos 3 temas oficiais (PureG Material, PureG Glass e PureG Nothing — Dia e Noite)
 *   usando exclusivamente tokens do tema (zero cores literais);
 * - Suporta RTL (43 locales), respeita `ultraLightActive` e não interfere com o foco D-Pad.
 */
@Composable
fun SeasonalMenuBadge(
    badge: SeasonalBadge,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val nothingTokens = rememberNothingDotTokens()
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val isNothing = scheme.profile.isNothing
    val isGlass = scheme.profile.isGlass

    val accentRed = if (isNothing) nothingTokens.focusDot else scheme.notificationBadgeBg
    val accentPrimary = if (isNothing) nothingTokens.focusDot else scheme.primary
    val accentSecondary = if (isNothing) scheme.onSurface else scheme.tertiary
    val accentSuccess = if (isNothing) scheme.onSurface else scheme.success
    val accentWarm = if (isNothing) nothingTokens.focusDot else scheme.warning
    val trimColor = when {
        isNothing && scheme.isDay -> scheme.surface
        isNothing -> scheme.onSurface
        else -> scheme.notificationBadgeFg
    }
    val outlineColor = when {
        isNothing -> scheme.onSurface.copy(alpha = if (scheme.isDay) 0.88f else 0.36f)
        isGlass && scheme.isDay -> scheme.onSurface.copy(alpha = 0.30f)
        isGlass -> scheme.outline.copy(alpha = 0.44f)
        scheme.isDay -> scheme.onSurface.copy(alpha = 0.24f)
        else -> scheme.onSurface.copy(alpha = 0.30f)
    }
    val drawOutline = !ultraLight || isNothing || scheme.isDay

    Canvas(modifier = modifier.size(width = 18.dp, height = 16.dp)) {
        val w = size.width
        val h = size.height
        val strokeW = (if (isNothing) 1.15f else 0.9f) * density

        withTransform({
            if (isRtl) {
                scale(scaleX = -1f, scaleY = 1f, pivot = Offset(w / 2f, h / 2f))
            }
        }) {
            when (badge) {
                SeasonalBadge.CHRISTMAS -> drawChristmasHat(
                    w = w,
                    h = h,
                    strokeW = strokeW,
                    hatRed = accentRed,
                    trimColor = trimColor,
                    outlineColor = outlineColor,
                    isNothing = isNothing,
                    drawOutline = drawOutline,
                )
                SeasonalBadge.NEW_YEAR -> drawNewYearSparkles(
                    w = w,
                    h = h,
                    strokeW = strokeW,
                    primary = accentWarm,
                    secondary = trimColor,
                    outlineColor = outlineColor,
                    drawOutline = drawOutline,
                )
                SeasonalBadge.LUNAR_NEW_YEAR -> drawLunarLantern(
                    w = w,
                    h = h,
                    strokeW = strokeW,
                    bodyColor = accentRed,
                    trimColor = if (isNothing) trimColor else accentWarm,
                    outlineColor = outlineColor,
                    drawOutline = drawOutline,
                )
                SeasonalBadge.EASTER -> drawEasterEgg(
                    w = w,
                    h = h,
                    strokeW = strokeW,
                    bodyColor = accentSecondary,
                    stripeColor = trimColor,
                    outlineColor = outlineColor,
                    drawOutline = drawOutline,
                )
                SeasonalBadge.HALLOWEEN -> drawHalloweenPumpkin(
                    w = w,
                    h = h,
                    strokeW = strokeW,
                    bodyColor = accentWarm,
                    stemColor = accentSuccess,
                    cutoutColor = if (isNothing) trimColor else scheme.surface,
                    outlineColor = outlineColor,
                    drawOutline = drawOutline,
                )
                SeasonalBadge.VALENTINES -> drawHeart(
                    w = w,
                    h = h,
                    strokeW = strokeW,
                    fillColor = accentRed,
                    outlineColor = outlineColor,
                    drawOutline = drawOutline,
                )
                SeasonalBadge.CARNIVAL -> drawCarnivalMask(
                    w = w,
                    h = h,
                    strokeW = strokeW,
                    maskColor = accentSecondary,
                    eyeColor = trimColor,
                    outlineColor = outlineColor,
                    drawOutline = drawOutline,
                )
                SeasonalBadge.WOMENS_DAY -> drawBlossom(
                    w = w,
                    h = h,
                    strokeW = strokeW,
                    petalColor = accentSecondary,
                    centerColor = if (isNothing) trimColor else accentWarm,
                    outlineColor = outlineColor,
                    drawOutline = drawOutline,
                )
                SeasonalBadge.EARTH_DAY -> drawLeaf(
                    w = w,
                    h = h,
                    strokeW = strokeW,
                    leafColor = accentSuccess,
                    veinColor = trimColor,
                    outlineColor = outlineColor,
                    drawOutline = drawOutline,
                )
                SeasonalBadge.MOON_DAY -> drawCrescentMoon(
                    w = w,
                    h = h,
                    strokeW = strokeW,
                    moonColor = if (isNothing) trimColor else accentPrimary,
                    starColor = accentRed,
                    outlineColor = outlineColor,
                    drawOutline = drawOutline,
                )
                SeasonalBadge.PERSEIDS -> drawShootingStar(
                    w = w,
                    h = h,
                    strokeW = strokeW,
                    starColor = accentWarm,
                    trailColor = trimColor,
                    outlineColor = outlineColor,
                    drawOutline = drawOutline,
                )
                SeasonalBadge.SPRING -> drawBlossom(
                    w = w,
                    h = h,
                    strokeW = strokeW,
                    petalColor = if (isNothing) trimColor else accentSuccess,
                    centerColor = accentWarm,
                    outlineColor = outlineColor,
                    drawOutline = drawOutline,
                )
                SeasonalBadge.SUMMER -> drawSun(
                    w = w,
                    h = h,
                    strokeW = strokeW,
                    sunColor = accentWarm,
                    outlineColor = outlineColor,
                    drawOutline = drawOutline,
                )
                SeasonalBadge.AUTUMN -> drawLeaf(
                    w = w,
                    h = h,
                    strokeW = strokeW,
                    leafColor = accentWarm,
                    veinColor = trimColor,
                    outlineColor = outlineColor,
                    drawOutline = drawOutline,
                )
                SeasonalBadge.WINTER -> drawSnowflake(
                    w = w,
                    h = h,
                    strokeW = strokeW,
                    flakeColor = if (isNothing) trimColor else accentPrimary,
                    centerDotColor = accentRed,
                )
            }
        }
    }
}

private fun DrawScope.drawChristmasHat(
    w: Float,
    h: Float,
    strokeW: Float,
    hatRed: Color,
    trimColor: Color,
    outlineColor: Color,
    isNothing: Boolean,
    drawOutline: Boolean,
) {
    withTransform({
        rotate(degrees = -14f, pivot = Offset(w * 0.48f, h * 0.72f))
    }) {
        val bodyPath = Path().apply {
            moveTo(w * 0.14f, h * 0.72f)
            if (isNothing) {
                lineTo(w * 0.50f, h * 0.12f)
                lineTo(w * 0.84f, h * 0.42f)
                lineTo(w * 0.74f, h * 0.72f)
            } else {
                cubicTo(w * 0.24f, h * 0.24f, w * 0.56f, h * 0.04f, w * 0.84f, h * 0.36f)
                quadraticTo(w * 0.76f, h * 0.54f, w * 0.76f, h * 0.72f)
            }
            close()
        }
        drawPath(path = bodyPath, color = hatRed)
        if (drawOutline) {
            drawPath(path = bodyPath, color = outlineColor, style = Stroke(width = strokeW * 0.75f, join = StrokeJoin.Round))
        }
        val brimTop = h * 0.64f
        val brimHeight = h * 0.24f
        val brimCorner = if (isNothing) brimHeight * 0.22f else brimHeight * 0.5f
        drawRoundRect(
            color = trimColor,
            topLeft = Offset(w * 0.08f, brimTop),
            size = Size(w * 0.74f, brimHeight),
            cornerRadius = CornerRadius(brimCorner, brimCorner),
        )
        if (drawOutline) {
            drawRoundRect(
                color = outlineColor,
                topLeft = Offset(w * 0.08f, brimTop),
                size = Size(w * 0.74f, brimHeight),
                cornerRadius = CornerRadius(brimCorner, brimCorner),
                style = Stroke(width = strokeW * 0.75f),
            )
        }
        val pomCenter = Offset(w * 0.86f, h * 0.42f)
        val pomRadius = w * 0.13f
        drawCircle(color = trimColor, radius = pomRadius, center = pomCenter)
        if (drawOutline) {
            drawCircle(color = outlineColor, radius = pomRadius, center = pomCenter, style = Stroke(width = strokeW * 0.75f))
        }
    }
}

private fun DrawScope.drawFourPointStar(
    cx: Float,
    cy: Float,
    r: Float,
    color: Color,
    outlineColor: Color,
    strokeW: Float,
    drawOutline: Boolean,
) {
    val path = Path().apply {
        moveTo(cx, cy - r)
        quadraticTo(cx, cy, cx + r, cy)
        quadraticTo(cx, cy, cx, cy + r)
        quadraticTo(cx, cy, cx - r, cy)
        quadraticTo(cx, cy, cx, cy - r)
        close()
    }
    drawPath(path = path, color = color)
    if (drawOutline) {
        drawPath(path = path, color = outlineColor, style = Stroke(width = strokeW * 0.6f, join = StrokeJoin.Round))
    }
}

private fun DrawScope.drawNewYearSparkles(
    w: Float,
    h: Float,
    strokeW: Float,
    primary: Color,
    secondary: Color,
    outlineColor: Color,
    drawOutline: Boolean,
) {
    drawFourPointStar(w * 0.44f, h * 0.52f, w * 0.34f, primary, outlineColor, strokeW, drawOutline)
    drawFourPointStar(w * 0.80f, h * 0.24f, w * 0.18f, secondary, outlineColor, strokeW, drawOutline)
    drawCircle(color = secondary, radius = w * 0.07f, center = Offset(w * 0.78f, h * 0.74f))
}

private fun DrawScope.drawLunarLantern(
    w: Float,
    h: Float,
    strokeW: Float,
    bodyColor: Color,
    trimColor: Color,
    outlineColor: Color,
    drawOutline: Boolean,
) {
    // Cordão superior e borla inferior
    drawLine(
        color = trimColor,
        start = Offset(w * 0.50f, h * 0.06f),
        end = Offset(w * 0.50f, h * 0.22f),
        strokeWidth = strokeW,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = trimColor,
        start = Offset(w * 0.50f, h * 0.78f),
        end = Offset(w * 0.50f, h * 0.96f),
        strokeWidth = strokeW * 1.1f,
        cap = StrokeCap.Round,
    )
    // Corpo oval da lanterna
    val rect = Rect(w * 0.20f, h * 0.22f, w * 0.80f, h * 0.78f)
    drawOval(color = bodyColor, topLeft = rect.topLeft, size = rect.size)
    if (drawOutline) {
        drawOval(color = outlineColor, topLeft = rect.topLeft, size = rect.size, style = Stroke(width = strokeW * 0.75f))
    }
    // Remates superior/inferior
    drawRoundRect(
        color = trimColor,
        topLeft = Offset(w * 0.34f, h * 0.18f),
        size = Size(w * 0.32f, h * 0.10f),
        cornerRadius = CornerRadius(2f, 2f),
    )
    drawRoundRect(
        color = trimColor,
        topLeft = Offset(w * 0.34f, h * 0.74f),
        size = Size(w * 0.32f, h * 0.10f),
        cornerRadius = CornerRadius(2f, 2f),
    )
}

private fun DrawScope.drawEasterEgg(
    w: Float,
    h: Float,
    strokeW: Float,
    bodyColor: Color,
    stripeColor: Color,
    outlineColor: Color,
    drawOutline: Boolean,
) {
    val eggPath = Path().apply {
        moveTo(w * 0.50f, h * 0.10f)
        cubicTo(w * 0.78f, h * 0.12f, w * 0.84f, h * 0.58f, w * 0.74f, h * 0.82f)
        cubicTo(w * 0.64f, h * 0.94f, w * 0.36f, h * 0.94f, w * 0.26f, h * 0.82f)
        cubicTo(w * 0.16f, h * 0.58f, w * 0.22f, h * 0.12f, w * 0.50f, h * 0.10f)
        close()
    }
    drawPath(path = eggPath, color = bodyColor)
    // Ziguezague decorativo geométrico
    val zig = Path().apply {
        moveTo(w * 0.28f, h * 0.56f)
        lineTo(w * 0.39f, h * 0.44f)
        lineTo(w * 0.50f, h * 0.56f)
        lineTo(w * 0.61f, h * 0.44f)
        lineTo(w * 0.72f, h * 0.56f)
    }
    drawPath(path = zig, color = stripeColor, style = Stroke(width = strokeW * 0.95f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    if (drawOutline) {
        drawPath(path = eggPath, color = outlineColor, style = Stroke(width = strokeW * 0.75f))
    }
}

private fun DrawScope.drawHalloweenPumpkin(
    w: Float,
    h: Float,
    strokeW: Float,
    bodyColor: Color,
    stemColor: Color,
    cutoutColor: Color,
    outlineColor: Color,
    drawOutline: Boolean,
) {
    // Pé da abóbora
    drawLine(
        color = stemColor,
        start = Offset(w * 0.50f, h * 0.12f),
        end = Offset(w * 0.54f, h * 0.30f),
        strokeWidth = strokeW * 1.4f,
        cap = StrokeCap.Round,
    )
    // Corpo oval largo
    val bodyRect = Rect(w * 0.14f, h * 0.28f, w * 0.86f, h * 0.88f)
    drawOval(color = bodyColor, topLeft = bodyRect.topLeft, size = bodyRect.size)
    if (drawOutline) {
        drawOval(color = outlineColor, topLeft = bodyRect.topLeft, size = bodyRect.size, style = Stroke(width = strokeW * 0.75f))
    }
    // Olhos triangulares minimalistas
    drawCircle(color = cutoutColor, radius = w * 0.07f, center = Offset(w * 0.38f, h * 0.54f))
    drawCircle(color = cutoutColor, radius = w * 0.07f, center = Offset(w * 0.62f, h * 0.54f))
    drawLine(
        color = cutoutColor,
        start = Offset(w * 0.36f, h * 0.72f),
        end = Offset(w * 0.64f, h * 0.72f),
        strokeWidth = strokeW * 0.95f,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawHeart(
    w: Float,
    h: Float,
    strokeW: Float,
    fillColor: Color,
    outlineColor: Color,
    drawOutline: Boolean,
) {
    val heart = Path().apply {
        moveTo(w * 0.50f, h * 0.88f)
        cubicTo(w * 0.14f, h * 0.62f, w * 0.12f, h * 0.24f, w * 0.34f, h * 0.20f)
        cubicTo(w * 0.44f, h * 0.18f, w * 0.50f, h * 0.28f, w * 0.50f, h * 0.34f)
        cubicTo(w * 0.50f, h * 0.28f, w * 0.56f, h * 0.18f, w * 0.66f, h * 0.20f)
        cubicTo(w * 0.88f, h * 0.24f, w * 0.86f, h * 0.62f, w * 0.50f, h * 0.88f)
        close()
    }
    drawPath(path = heart, color = fillColor)
    if (drawOutline) {
        drawPath(path = heart, color = outlineColor, style = Stroke(width = strokeW * 0.75f, join = StrokeJoin.Round))
    }
}

private fun DrawScope.drawCarnivalMask(
    w: Float,
    h: Float,
    strokeW: Float,
    maskColor: Color,
    eyeColor: Color,
    outlineColor: Color,
    drawOutline: Boolean,
) {
    val mask = Path().apply {
        moveTo(w * 0.10f, h * 0.38f)
        quadraticTo(w * 0.30f, h * 0.22f, w * 0.50f, h * 0.38f)
        quadraticTo(w * 0.70f, h * 0.22f, w * 0.90f, h * 0.38f)
        quadraticTo(w * 0.86f, h * 0.76f, w * 0.64f, h * 0.74f)
        quadraticTo(w * 0.50f, h * 0.64f, w * 0.36f, h * 0.74f)
        quadraticTo(w * 0.14f, h * 0.76f, w * 0.10f, h * 0.38f)
        close()
    }
    drawPath(path = mask, color = maskColor)
    if (drawOutline) {
        drawPath(path = mask, color = outlineColor, style = Stroke(width = strokeW * 0.75f, join = StrokeJoin.Round))
    }
    drawOval(color = eyeColor, topLeft = Offset(w * 0.24f, h * 0.44f), size = Size(w * 0.18f, h * 0.16f))
    drawOval(color = eyeColor, topLeft = Offset(w * 0.58f, h * 0.44f), size = Size(w * 0.18f, h * 0.16f))
}

private fun DrawScope.drawBlossom(
    w: Float,
    h: Float,
    strokeW: Float,
    petalColor: Color,
    centerColor: Color,
    outlineColor: Color,
    drawOutline: Boolean,
) {
    val cx = w * 0.50f
    val cy = h * 0.52f
    val orbit = w * 0.21f
    val petalR = w * 0.16f
    for (i in 0 until 5) {
        val angle = (i * 72.0 - 90.0) * PI / 180.0
        val px = cx + (cos(angle) * orbit).toFloat()
        val py = cy + (sin(angle) * orbit).toFloat()
        drawCircle(color = petalColor, radius = petalR, center = Offset(px, py))
        if (drawOutline) {
            drawCircle(color = outlineColor, radius = petalR, center = Offset(px, py), style = Stroke(width = strokeW * 0.55f))
        }
    }
    drawCircle(color = centerColor, radius = w * 0.13f, center = Offset(cx, cy))
}

private fun DrawScope.drawLeaf(
    w: Float,
    h: Float,
    strokeW: Float,
    leafColor: Color,
    veinColor: Color,
    outlineColor: Color,
    drawOutline: Boolean,
) {
    val leaf = Path().apply {
        moveTo(w * 0.18f, h * 0.82f)
        cubicTo(w * 0.16f, h * 0.34f, w * 0.48f, h * 0.14f, w * 0.84f, h * 0.18f)
        cubicTo(w * 0.86f, h * 0.58f, w * 0.58f, h * 0.84f, w * 0.18f, h * 0.82f)
        close()
    }
    drawPath(path = leaf, color = leafColor)
    if (drawOutline) {
        drawPath(path = leaf, color = outlineColor, style = Stroke(width = strokeW * 0.75f, join = StrokeJoin.Round))
    }
    drawLine(
        color = veinColor,
        start = Offset(w * 0.22f, h * 0.78f),
        end = Offset(w * 0.72f, h * 0.30f),
        strokeWidth = strokeW * 0.85f,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawCrescentMoon(
    w: Float,
    h: Float,
    strokeW: Float,
    moonColor: Color,
    starColor: Color,
    outlineColor: Color,
    drawOutline: Boolean,
) {
    val outer = Rect(w * 0.16f, h * 0.14f, w * 0.80f, h * 0.86f)
    val crescent = Path().apply {
        arcTo(outer, 40f, 280f, false)
        val inner = Rect(w * 0.34f, h * 0.22f, w * 0.86f, h * 0.78f)
        arcTo(inner, 300f, -240f, false)
        close()
    }
    drawPath(path = crescent, color = moonColor)
    if (drawOutline) {
        drawPath(path = crescent, color = outlineColor, style = Stroke(width = strokeW * 0.65f, join = StrokeJoin.Round))
    }
    drawCircle(color = starColor, radius = w * 0.08f, center = Offset(w * 0.78f, h * 0.30f))
}

private fun DrawScope.drawShootingStar(
    w: Float,
    h: Float,
    strokeW: Float,
    starColor: Color,
    trailColor: Color,
    outlineColor: Color,
    drawOutline: Boolean,
) {
    drawLine(
        color = trailColor.copy(alpha = 0.85f),
        start = Offset(w * 0.12f, h * 0.82f),
        end = Offset(w * 0.56f, h * 0.42f),
        strokeWidth = strokeW * 1.15f,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = trailColor.copy(alpha = 0.55f),
        start = Offset(w * 0.24f, h * 0.86f),
        end = Offset(w * 0.52f, h * 0.60f),
        strokeWidth = strokeW * 0.8f,
        cap = StrokeCap.Round,
    )
    drawFourPointStar(w * 0.68f, h * 0.32f, w * 0.24f, starColor, outlineColor, strokeW, drawOutline)
}

private fun DrawScope.drawSun(
    w: Float,
    h: Float,
    strokeW: Float,
    sunColor: Color,
    outlineColor: Color,
    drawOutline: Boolean,
) {
    val cx = w * 0.50f
    val cy = h * 0.50f
    val coreR = w * 0.20f
    val rayStart = w * 0.28f
    val rayEnd = w * 0.42f
    for (i in 0 until 8) {
        val angle = (i * 45.0) * PI / 180.0
        val dx = cos(angle).toFloat()
        val dy = sin(angle).toFloat()
        drawLine(
            color = sunColor,
            start = Offset(cx + dx * rayStart, cy + dy * rayStart),
            end = Offset(cx + dx * rayEnd, cy + dy * rayEnd),
            strokeWidth = strokeW * 1.05f,
            cap = StrokeCap.Round,
        )
    }
    drawCircle(color = sunColor, radius = coreR, center = Offset(cx, cy))
    if (drawOutline) {
        drawCircle(color = outlineColor, radius = coreR, center = Offset(cx, cy), style = Stroke(width = strokeW * 0.6f))
    }
}

private fun DrawScope.drawSnowflake(
    w: Float,
    h: Float,
    strokeW: Float,
    flakeColor: Color,
    centerDotColor: Color,
) {
    val cx = w * 0.50f
    val cy = h * 0.50f
    val r = w * 0.38f
    for (i in 0 until 3) {
        val angle = (i * 60.0) * PI / 180.0
        val dx = (cos(angle) * r).toFloat()
        val dy = (sin(angle) * r).toFloat()
        drawLine(
            color = flakeColor,
            start = Offset(cx - dx, cy - dy),
            end = Offset(cx + dx, cy + dy),
            strokeWidth = strokeW * 1.05f,
            cap = StrokeCap.Round,
        )
    }
    drawCircle(color = centerDotColor, radius = w * 0.09f, center = Offset(cx, cy))
}
