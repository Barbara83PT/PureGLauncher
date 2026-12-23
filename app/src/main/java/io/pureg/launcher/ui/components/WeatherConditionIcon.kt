package io.pureg.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.tv.material3.Icon
import io.pureg.launcher.R
import io.pureg.launcher.core.wallpaper.WeatherCondition

/**
 * Variante visual pura (testável em JVM) de [WeatherConditionIcon] derivada da
 * condição meteorológica e da distinção Dia/Noite.
 */
enum class WeatherGlyphKind {
    SUN,
    MOON,
    CLOUD,
    FOG,
    RAIN,
    SNOW,
    STORM,
}

/**
 * Resolve o glifo meteorológico adequado: nunca mostra sol durante a noite nem
 * em céu nublado, chuvoso, com neve, nevoeiro ou trovoada.
 */
fun resolveWeatherGlyphKind(
    condition: WeatherCondition,
    isNight: Boolean,
): WeatherGlyphKind = when (condition) {
    WeatherCondition.CLEAR -> if (isNight) WeatherGlyphKind.MOON else WeatherGlyphKind.SUN
    WeatherCondition.PARTLY_CLOUDY,
    WeatherCondition.CLOUDY,
    -> WeatherGlyphKind.CLOUD
    WeatherCondition.FOG -> WeatherGlyphKind.FOG
    WeatherCondition.RAIN -> WeatherGlyphKind.RAIN
    WeatherCondition.SNOW -> WeatherGlyphKind.SNOW
    WeatherCondition.STORM -> WeatherGlyphKind.STORM
}

/**
 * Ícone vetorial partilhado de meteorologia com distinção Dia/Noite:
 * - Céu limpo de dia → sol (`ic_weather`);
 * - Céu limpo de noite → lua crescente limpa em `Canvas`;
 * - Nublado, chuva, neve, nevoeiro e trovoada → glifos geométricos em `Canvas`.
 */
@Composable
fun WeatherConditionIcon(
    condition: WeatherCondition,
    isNight: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val kind = resolveWeatherGlyphKind(condition = condition, isNight = isNight)
    if (kind == WeatherGlyphKind.SUN) {
        Icon(
            painter = painterResource(id = R.drawable.ic_weather),
            contentDescription = null,
            tint = tint,
            modifier = modifier,
        )
        return
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = (w * 0.10f).coerceAtLeast(1.8f)

        fun drawCloud(yOffset: Float) {
            drawCircle(color = tint, radius = w * 0.19f, center = Offset(w * 0.34f, yOffset + h * 0.08f))
            drawCircle(color = tint, radius = w * 0.24f, center = Offset(w * 0.54f, yOffset))
            drawCircle(color = tint, radius = w * 0.17f, center = Offset(w * 0.72f, yOffset + h * 0.10f))
            drawLine(
                color = tint,
                start = Offset(w * 0.30f, yOffset + h * 0.22f),
                end = Offset(w * 0.74f, yOffset + h * 0.22f),
                strokeWidth = w * 0.16f,
                cap = StrokeCap.Round,
            )
        }

        when (kind) {
            WeatherGlyphKind.SUN -> Unit
            WeatherGlyphKind.MOON -> {
                val outer = Rect(w * 0.16f, h * 0.12f, w * 0.84f, h * 0.88f)
                val inner = Rect(w * 0.36f, h * 0.18f, w * 0.90f, h * 0.78f)
                val crescent = Path().apply {
                    arcTo(outer, 36f, 288f, false)
                    arcTo(inner, 304f, -248f, false)
                    close()
                }
                drawPath(path = crescent, color = tint)
                drawPath(
                    path = crescent,
                    color = tint.copy(alpha = (tint.alpha * 0.85f).coerceIn(0f, 1f)),
                    style = Stroke(width = (stroke * 0.45f).coerceAtLeast(0.8f), join = StrokeJoin.Round),
                )
            }
            WeatherGlyphKind.CLOUD -> drawCloud(h * 0.44f)
            WeatherGlyphKind.RAIN -> {
                drawCloud(h * 0.34f)
                for (xFrac in listOf(0.32f, 0.52f, 0.70f)) {
                    drawLine(
                        color = tint,
                        start = Offset(w * xFrac, h * 0.68f),
                        end = Offset(w * (xFrac - 0.06f), h * 0.88f),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
            }
            WeatherGlyphKind.STORM -> {
                drawCloud(h * 0.32f)
                drawLine(
                    color = tint,
                    start = Offset(w * 0.54f, h * 0.62f),
                    end = Offset(w * 0.44f, h * 0.78f),
                    strokeWidth = stroke * 1.15f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.44f, h * 0.78f),
                    end = Offset(w * 0.56f, h * 0.78f),
                    strokeWidth = stroke * 1.15f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.56f, h * 0.78f),
                    end = Offset(w * 0.46f, h * 0.94f),
                    strokeWidth = stroke * 1.15f,
                    cap = StrokeCap.Round,
                )
            }
            WeatherGlyphKind.SNOW -> {
                drawCloud(h * 0.34f)
                for (xFrac in listOf(0.32f, 0.52f, 0.72f)) {
                    drawCircle(color = tint, radius = stroke * 0.85f, center = Offset(w * xFrac, h * 0.78f))
                }
            }
            WeatherGlyphKind.FOG -> {
                for (yFrac in listOf(0.30f, 0.52f, 0.74f)) {
                    drawLine(
                        color = tint,
                        start = Offset(w * 0.16f, h * yFrac),
                        end = Offset(w * 0.84f, h * yFrac),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}
