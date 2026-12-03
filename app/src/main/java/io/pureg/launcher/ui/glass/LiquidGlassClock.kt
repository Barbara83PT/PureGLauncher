package io.pureg.launcher.ui.glass

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.ui.theme.LiquidGlassVariant
import io.pureg.launcher.ui.theme.LocalExpressiveVisualConfig
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.PureGTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Gerador puro (testável na JVM) do mapa de inclinação/bisel (`slopeArgb`) e sombra suave (`shadowArgb`)
 * para os dígitos do relógio Liquid Glass (executado apenas 1 vez por minuto).
 */
object LiquidClockBevelBuilder {

    data class BevelMaps(
        val slopeArgb: IntArray,
        val shadowArgb: IntArray,
    )

    fun computeSlopeAndShadow(
        coverArgb: IntArray,
        width: Int,
        height: Int,
        bevelRadius: Int,
        shadowRadius: Int,
    ): BevelMaps {
        val count = width * height
        if (count <= 0 || coverArgb.size < count) {
            return BevelMaps(IntArray(0), IntArray(0))
        }
        val scaledAlpha = IntArray(count) { i ->
            ((coverArgb[i] ushr 24) and 0xFF) * 16
        }

        val heightMap = blurAlpha(scaledAlpha, width, height, max(1, bevelRadius), passes = 3)
        val softShadow = blurAlpha(scaledAlpha, width, height, max(1, shadowRadius), passes = 3)

        var maxGrad = 1f
        for (y in 1 until height - 1) {
            val row = y * width
            for (x in 1 until width - 1) {
                val i = row + x
                val gx = (heightMap[i + 1] - heightMap[i - 1]).toFloat()
                val gy = (heightMap[i + width] - heightMap[i - width]).toFloat()
                val mag = sqrt(gx * gx + gy * gy)
                if (mag > maxGrad) maxGrad = mag
            }
        }

        val invMax = 127f / maxGrad
        val slopeOut = IntArray(count)
        val shadowOut = IntArray(count)
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                val i = row + x
                val gx = if (x in 1 until width - 1) (heightMap[i + 1] - heightMap[i - 1]).toFloat() else 0f
                val gy = if (y in 1 until height - 1) (heightMap[i + width] - heightMap[i - width]).toFloat() else 0f
                val r = (128 + (gx * invMax).roundToInt()).coerceIn(0, 255)
                val g = (128 + (gy * invMax).roundToInt()).coerceIn(0, 255)
                val b = (heightMap[i] / 16).coerceIn(0, 255)
                slopeOut[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                shadowOut[i] = ((softShadow[i] / 16).coerceIn(0, 255) shl 24)
            }
        }
        return BevelMaps(slopeArgb = slopeOut, shadowArgb = shadowOut)
    }

    private fun blurAlpha(src: IntArray, width: Int, height: Int, radius: Int, passes: Int): IntArray {
        val a = src.clone()
        val b = IntArray(src.size)
        repeat(passes) {
            boxAlpha(a, b, width, height, radius, horizontal = true)
            boxAlpha(b, a, width, height, radius, horizontal = false)
        }
        return a
    }

    private fun boxAlpha(src: IntArray, dst: IntArray, width: Int, height: Int, radius: Int, horizontal: Boolean) {
        val win = radius * 2 + 1
        if (horizontal) {
            for (y in 0 until height) {
                val row = y * width
                var sum = 0
                for (k in -radius..radius) {
                    sum += src[row + k.coerceIn(0, width - 1)]
                }
                for (x in 0 until width) {
                    dst[row + x] = sum / win
                    sum += src[row + (x + radius + 1).coerceIn(0, width - 1)] -
                        src[row + (x - radius).coerceIn(0, width - 1)]
                }
            }
        } else {
            for (x in 0 until width) {
                var sum = 0
                for (k in -radius..radius) {
                    sum += src[k.coerceIn(0, height - 1) * width + x]
                }
                for (y in 0 until height) {
                    dst[y * width + x] = sum / win
                    sum += src[(y + radius + 1).coerceIn(0, height - 1) * width + x] -
                        src[(y - radius).coerceIn(0, height - 1) * width + x]
                }
            }
        }
    }
}

private const val LIQUID_GLASS_TEXT_AGSL = """
uniform shader uBg;
uniform shader uSlope;
uniform shader uCover;
uniform float2 uBgSize;
uniform float2 uScreenOrigin;
uniform float2 uScreenSize;
uniform float2 uInk;
uniform float uRefract;
uniform float uSpecular;
uniform float3 uRimTint;

half4 main(float2 local) {
    half a = uCover.eval(local).a;
    if (a <= 0.002) return half4(0.0);
    half3 s = uSlope.eval(local).rgb;
    float2 n = (float2(s.r, s.g) - 0.5) * 2.0;
    float bend = length(n);
    float height = float(s.b);

    float2 invScreen = 1.0 / max(uScreenSize, float2(1.0));
    float2 uv = clamp((uScreenOrigin + local) * invScreen, float2(0.002), float2(0.998));
    float2 p = clamp(uv + n * uRefract * invScreen, float2(0.002), float2(0.998));

    half3 bg;
    if (bend > 0.02) {
        float2 ca = n * (uRefract * 0.24) * invScreen;
        bg = half3(
            uBg.eval(clamp(p + ca, float2(0.002), float2(0.998)) * uBgSize).r,
            uBg.eval(p * uBgSize).g,
            uBg.eval(clamp(p - ca, float2(0.002), float2(0.998)) * uBgSize).b
        );
    } else {
        bg = uBg.eval(p * uBgSize).rgb;
    }

    half l = dot(bg, half3(0.2126, 0.7152, 0.0722));
    bg = mix(half3(l), bg, half(1.24));
    float ty = clamp((local.y - uInk.x) / max(1.0, uInk.y), 0.0, 1.0);
    half3 pearlTint = mix(half3(1.0), half3(uRimTint), half(0.22));
    half3 col = mix(
        pearlTint * half(0.86 + 0.14 * (1.0 - ty)),
        bg * half(0.54) + pearlTint * half(0.54),
        half(0.38)
    );

    float2 dir = n / max(bend, 0.001);
    float2 L = float2(-0.447, -0.894);
    float facing = clamp(-dot(dir, L), 0.0, 1.0);
    float back = clamp(dot(dir, L), 0.0, 1.0);
    float edge = smoothstep(0.12, 0.55, bend);
    float rim = (1.0 - smoothstep(0.45, 0.68, height)) * edge;
    half3 specCol = mix(half3(1.0), half3(uRimTint), half(0.18));
    col += specCol * half(rim * (0.16 + 0.36 * facing + 0.16 * back) * uSpecular);

    float ign = fract(52.9829189 * fract(dot(local, float2(0.06711056, 0.00583715)))) - 0.5;
    col = clamp(col + half3(ign * (1.4 / 255.0)), half3(0.0), half3(1.0));
    return half4(col * a, a);
}
"""

@Immutable
private class ClockBevelGlyphMaps(
    val text: String,
    val widthPx: Int,
    val heightPx: Int,
    val inkTop: Float,
    val inkHeight: Float,
    val coverBitmap: Bitmap,
    val slopeBitmap: Bitmap,
    val shadowBitmap: Bitmap,
    val coverShader: BitmapShader,
    val slopeShader: BitmapShader,
)

/**
 * Relógio principal do ecrã Início com modo opcional **Liquid Glass** (API 33+):
 * calcula o mapa de bisel uma vez por minuto em background e refrata o wallpaper real atrás dos dígitos;
 * caso contrário ou durante a construção assíncrona inicial, apresenta tipografia luminosa nítida.
 */
@Composable
fun LiquidGlassClock(
    timeText: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 46.sp,
) {
    val visualConfig = LocalExpressiveVisualConfig.current
    val backdrop = LocalGlassBackdropSnapshot.current
    val density = LocalDensity.current
    // No MONOCHROME_ADAPTIVE de Dia o relógio de vidro refrata um céu claro e perde contraste:
    // usa a tipografia antracite do Modo Dia (mesma cor do restante texto sobre o wallpaper).
    val monochromeDay = PureGTokens.activeTheme == MenuThemeMode.LIQUID_GLASS &&
        PureGTokens.activeGlassVariant == LiquidGlassVariant.MONOCHROME_ADAPTIVE &&
        PureGTokens.activeGlassDayPeriod == DayPeriod.DAY
    val useLiquidClock = visualConfig.enableLiquidClock &&
        !monochromeDay &&
        backdrop != null &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    val textSizePx = with(density) { fontSize.toPx() }
    val densityVal = density.density
    var clockOriginPx by remember { mutableStateOf(Offset.Zero) }
    val screenGeometry = LocalGlassScreenGeometry.current

    var builtMaps by remember { mutableStateOf<ClockBevelGlyphMaps?>(null) }

    LaunchedEffect(useLiquidClock, timeText, textSizePx, densityVal) {
        if (!useLiquidClock || timeText.isBlank()) {
            builtMaps = null
            return@LaunchedEffect
        }
        val maps = withContext(Dispatchers.Default) {
            buildClockGlyphMaps(timeText, textSizePx, densityVal)
        }
        if (maps != null) {
            builtMaps = maps
        }
    }

    val activeMaps = builtMaps?.takeIf { useLiquidClock && it.text == timeText }
    if (activeMaps != null && backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shaderHolder = remember { LiquidClockShaderHolder() }
        val widthDp = with(density) { activeMaps.widthPx.toDp() }
        val heightDp = with(density) { activeMaps.heightPx.toDp() }

        ComposeCanvas(
            modifier = modifier
                .size(width = widthDp, height = heightDp)
                .onGloballyPositioned { coords ->
                    clockOriginPx = coords.positionInWindow()
                },
        ) {
            val shadowPaint = shaderHolder.shadowPaint
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawBitmap(activeMaps.shadowBitmap, 0f, 3.dp.toPx(), shadowPaint)
            }

            val rootW = screenGeometry.rootSizePx.width.toFloat().coerceAtLeast(1f)
            val rootH = screenGeometry.rootSizePx.height.toFloat().coerceAtLeast(1f)
            val paint = shaderHolder.preparePaint(
                maps = activeMaps,
                backdrop = backdrop,
                originX = clockOriginPx.x,
                originY = clockOriginPx.y,
                screenW = rootW,
                screenH = rootH,
                refractPx = (4.5f * densityVal).coerceIn(3f, 12f),
            )
            if (paint != null) {
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawRect(
                        0f,
                        0f,
                        activeMaps.widthPx.toFloat(),
                        activeMaps.heightPx.toFloat(),
                        paint,
                    )
                }
            }
        }
    } else {
        Text(
            text = timeText,
            style = TextStyle(
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Medium,
                fontSize = fontSize,
                lineHeight = 50.sp,
                // PureGTokens.TextShadow já devolve um halo branco em Modo Dia do
                // MONOCHROME_ADAPTIVE: é o que garante o contraste do relógio antracite
                // mesmo sobre zonas escuras da paisagem.
                shadow = PureGTokens.TextShadow,
            ),
            color = PureGTokens.WallpaperText,
            modifier = modifier.padding(vertical = 2.dp),
        )
    }
}

private fun buildClockGlyphMaps(
    text: String,
    textSizePx: Float,
    density: Float,
): ClockBevelGlyphMaps? = runCatching {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = textSizePx
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    val bounds = Rect()
    paint.getTextBounds(text, 0, text.length, bounds)
    if (bounds.width() <= 0 || bounds.height() <= 0) return null

    val pad = max(8, (10f * density).roundToInt())
    val w = (bounds.width() + pad * 2).coerceAtMost(1024)
    val h = (bounds.height() + pad * 2).coerceAtMost(512)

    val cover = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    Canvas(cover).drawText(text, (pad - bounds.left).toFloat(), (pad - bounds.top).toFloat(), paint)

    val px = IntArray(w * h)
    cover.getPixels(px, 0, w, 0, 0, w, h)
    val bevelRadius = max(2, (1.8f * density).roundToInt())
    val shadowRadius = max(3, (5.5f * density).roundToInt())
    val bevel = LiquidClockBevelBuilder.computeSlopeAndShadow(
        coverArgb = px,
        width = w,
        height = h,
        bevelRadius = bevelRadius,
        shadowRadius = shadowRadius,
    )

    val slope = Bitmap.createBitmap(bevel.slopeArgb, w, h, Bitmap.Config.ARGB_8888)
    val shadow = Bitmap.createBitmap(bevel.shadowArgb, w, h, Bitmap.Config.ARGB_8888)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        cover.prepareToDraw()
        slope.prepareToDraw()
        shadow.prepareToDraw()
    }

    val coverShader = BitmapShader(cover, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    val slopeShader = BitmapShader(slope, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        coverShader.setFilterMode(BitmapShader.FILTER_MODE_NEAREST)
        slopeShader.setFilterMode(BitmapShader.FILTER_MODE_LINEAR)
    }

    ClockBevelGlyphMaps(
        text = text,
        widthPx = w,
        heightPx = h,
        inkTop = pad.toFloat(),
        inkHeight = max(1, bounds.height()).toFloat(),
        coverBitmap = cover,
        slopeBitmap = slope,
        shadowBitmap = shadow,
        coverShader = coverShader,
        slopeShader = slopeShader,
    )
}.getOrNull()

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class LiquidClockShaderHolder {
    private val shader: RuntimeShader? = runCatching {
        RuntimeShader(LIQUID_GLASS_TEXT_AGSL)
    }.getOrNull()

    private val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        alpha = 0x52
    }

    private var boundBackdropVersion = -1
    private var boundCoverIdentity = -1

    fun preparePaint(
        maps: ClockBevelGlyphMaps,
        backdrop: GlassBackdropSnapshot,
        originX: Float,
        originY: Float,
        screenW: Float,
        screenH: Float,
        refractPx: Float,
    ): Paint? {
        val active = shader ?: return null
        val coverId = System.identityHashCode(maps)
        if (boundCoverIdentity != coverId) {
            active.setInputShader("uCover", maps.coverShader)
            active.setInputShader("uSlope", maps.slopeShader)
            active.setFloatUniform("uInk", maps.inkTop, maps.inkHeight)
            boundCoverIdentity = coverId
        }
        if (boundBackdropVersion != backdrop.version) {
            active.setInputShader("uBg", backdrop.sharpShader)
            active.setFloatUniform(
                "uBgSize",
                backdrop.sharpBitmap.width.toFloat(),
                backdrop.sharpBitmap.height.toFloat(),
            )
            val rimR = ((backdrop.seedRgb ushr 16) and 0xFF) / 255f
            val rimG = ((backdrop.seedRgb ushr 8) and 0xFF) / 255f
            val rimB = (backdrop.seedRgb and 0xFF) / 255f
            active.setFloatUniform("uRimTint", rimR, rimG, rimB)
            boundBackdropVersion = backdrop.version
        }

        active.setFloatUniform("uScreenOrigin", originX, originY)
        active.setFloatUniform("uScreenSize", screenW, screenH)
        active.setFloatUniform("uRefract", refractPx)
        active.setFloatUniform("uSpecular", 1.15f)
        glassPaint.shader = active
        return glassPaint
    }
}
