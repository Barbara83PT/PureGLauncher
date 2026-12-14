package io.pureg.launcher.ui.glass

import android.graphics.Paint
import android.graphics.RuntimeShader
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.pureg.launcher.ui.theme.LiquidGlassVariant
import io.pureg.launcher.ui.theme.LocalExpressiveVisualConfig
import io.pureg.launcher.ui.theme.LocalGlassPalette
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGDesignProfile
import kotlin.math.min

/**
 * Métricas do contentor principal em píxeis de ecrã para mapear coordenadas globais exatas
 * (evitando saltos de Frame 0 ou desvios em janelas flutuantes / `Dialog`).
 */
data class GlassScreenGeometry(
    val rootSizePx: IntSize = IntSize(1920, 1080),
    val rootScreenOffsetPx: Offset = Offset.Zero,
)

val LocalGlassScreenGeometry = staticCompositionLocalOf { GlassScreenGeometry() }

internal const val LIQUID_GLASS_PANEL_AGSL = """
uniform shader uSharp;
uniform shader uBlur;
uniform float2 uSharpSize;
uniform float2 uBlurSize;
uniform float2 uPanelSize;
uniform float2 uScreenOrigin;
uniform float2 uScreenSize;
uniform float uRadius;
uniform float uBezel;
uniform float uRefract;
uniform float uChromatic;
uniform float uInteriorMix;
uniform float uInteriorAlpha;
uniform float3 uBaseColor;
uniform float3 uRimTint;

half3 sampleBlur5(float2 coord) {
    half3 c = uBlur.eval(coord).rgb * half(0.36);
    c += uBlur.eval(coord + float2( 2.4,  1.1)).rgb * half(0.16);
    c += uBlur.eval(coord + float2(-2.4, -1.1)).rgb * half(0.16);
    c += uBlur.eval(coord + float2(-1.1,  2.4)).rgb * half(0.16);
    c += uBlur.eval(coord + float2( 1.1, -2.4)).rgb * half(0.16);
    return c;
}

half3 applyVibrancyAndAdapt(half3 col, half vibBoost, half dither) {
    half luma = dot(col, half3(0.2126, 0.7152, 0.0722));
    half satNow = max(col.r, max(col.g, col.b)) - min(col.r, min(col.g, col.b));
    half satRoom = half(1.0) - smoothstep(half(0.18), half(0.82), satNow);
    half hlProtect = half(1.0) - smoothstep(half(0.70), half(0.96), luma);
    half vibAmt = half(1.0) + vibBoost * mix(half(0.28), half(1.0), satRoom * hlProtect);
    half3 v = clamp(mix(half3(luma), col, vibAmt), half3(0.0), half3(1.0));
    half hlTone = smoothstep(half(0.68), half(0.98), luma);
    v = mix(v, v * half(0.84), hlTone * half(0.35));
    return clamp(v + half3(dither), half3(0.0), half3(1.0));
}

half4 main(float2 fragCoord) {
    float2 halfSize = uPanelSize * 0.5;
    float2 p = fragCoord - halfSize;
    float r = clamp(uRadius, 1.0, min(halfSize.x, halfSize.y));
    float2 q = abs(p) - halfSize + float2(r);
    float2 qPos = max(q, float2(0.0));
    float d = length(qPos) + min(max(q.x, q.y), 0.0) - r;
    float mask = 1.0 - smoothstep(-0.85, 0.85, d);
    if (mask <= 0.001) return half4(0.0);

    float ign = fract(52.9829189 * fract(dot(fragCoord, float2(0.06711056, 0.00583715)))) - 0.5;
    half dither = half(ign * (1.5 / 255.0));

    float2 invScreen = 1.0 / max(uScreenSize, float2(1.0));
    float2 screenUv = clamp((uScreenOrigin + fragCoord) * invScreen, float2(0.002), float2(0.998));

    float distIn = max(0.0, -d);
    if (distIn >= uBezel) {
        half3 interiorBlur = applyVibrancyAndAdapt(sampleBlur5(screenUv * uBlurSize), half(0.28), dither);
        half3 interiorCol = mix(half3(uBaseColor), interiorBlur * half(0.88), half(uInteriorMix));
        float outA = clamp(uInteriorAlpha * mask, 0.0, 0.96);
        half3 premul = clamp(interiorCol * half(outA), half3(0.0), half3(outA));
        return half4(premul, half(outA));
    }

    float2 grad = (q.x > 0.0 || q.y > 0.0)
            ? normalize(qPos + float2(1e-5))
            : (q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0));
    float2 n = grad * float2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);

    float t = clamp(distIn / max(1.0, uBezel), 0.0, 1.0);
    float u = 1.0 - t;
    float grav = (pow(1.0 + 4.0 * t, -2.0) - 0.04) / 0.96;
    float circleProf = 1.0 - sqrt(max(0.0, 1.0 - u * u));
    float lensCurve = mix(grav, circleProf, 0.35);

    float cornerPrism = 0.28 + 0.72 * clamp(abs((p.x * p.y) / max(1.0, halfSize.x * halfSize.y)) * 1.65, 0.0, 1.0);
    float2 dispUv = n * (lensCurve * uRefract) * invScreen;
    float2 caUv = n * (lensCurve * uChromatic * cornerPrism) * invScreen;

    float2 baseUv = clamp(screenUv - dispUv, float2(0.002), float2(0.998));
    float2 uvR = clamp(baseUv + caUv, float2(0.002), float2(0.998));
    float2 uvG = baseUv;
    float2 uvB = clamp(baseUv - caUv, float2(0.002), float2(0.998));

    half3 sharpLens = half3(
        uSharp.eval(uvR * uSharpSize).r,
        uSharp.eval(uvG * uSharpSize).g,
        uSharp.eval(uvB * uSharpSize).b
    );
    half3 deepBlur = half3(
        sampleBlur5(uvR * uBlurSize).r,
        sampleBlur5(uvG * uBlurSize).g,
        sampleBlur5(uvB * uBlurSize).b
    );
    float edgeClarity = clamp(pow(lensCurve, 0.72) * 0.76, 0.0, 0.88);
    half3 refracted = mix(deepBlur, sharpLens, half(edgeClarity));
    refracted = applyVibrancyAndAdapt(refracted * half(0.92), half(0.44), dither);
    refracted = mix(half3(uBaseColor), refracted, half(max(uInteriorMix, 0.65)));

    float lightDot = dot(n, float2(-0.4472, -0.8944));
    float lobeF = pow(max(lightDot, 0.0), 3.4);
    float lobeB = pow(max(-lightDot, 0.0), 3.8);
    half3 specCol = mix(half3(1.0), half3(uRimTint), half(0.28));

    float hair = clamp(1.0 - abs(distIn - 1.0) / 2.0, 0.0, 1.0);
    float glowIn = clamp((distIn - 0.8) / 2.2, 0.0, 1.0) * pow(clamp(1.0 - distIn / max(4.0, uBezel * 0.44), 0.0, 1.0), 1.6);
    float caustic = smoothstep(uBezel * 0.38, 0.0, abs(distIn - uBezel * 0.28)) * (0.14 * lobeF + 0.06 * lobeB);

    float rimWeight = smoothstep(1.0, 0.0, t);
    float refractAlpha = max(uInteriorAlpha, pow(rimWeight, 1.08) * 0.88);
    float specAlpha = clamp(hair * (0.10 + 0.56 * lobeF + 0.28 * lobeB) + glowIn * (0.18 * lobeF + 0.06 * lobeB) + caustic, 0.0, 0.92);

    float outA = clamp((specAlpha + refractAlpha * (1.0 - specAlpha)) * mask, 0.0, 0.96);
    half3 premul = clamp(
        (specCol * half(specAlpha) + refracted * half(refractAlpha * (1.0 - specAlpha))) * half(mask),
        half3(0.0),
        half3(outA)
    );
    return half4(premul, half(outA));
}
"""

/**
 * Fundo de vidro ótico Liquid Glass 2.0:
 * - Em Android 13+ com [ExpressiveVisualConfig.enableLiquidGlassShader] ativo, aplica o shader AGSL
 *   sobre o snapshot `320×180`/`160×90` do wallpaper com menisco curvo, dispersão RGB e Fresnel.
 * - Caso contrário (API 26–32, toggle desligado ou Modo Ultra-Leve Manual), aplica superfície tonal limpa
 *   sem custo adicional de GPU.
 */
fun Modifier.liquidGlassBackground(
    shape: Shape,
    cornerRadius: Dp = 22.dp,
    isCircle: Boolean = false,
    fallbackColor: Color = Color.Unspecified,
    baseTintColor: Color = Color.Unspecified,
    interiorAlpha: Float = 0.80f,
    interiorMix: Float = 0.58f,
    bezelDp: Dp = 14.dp,
    refractDp: Dp = 14.dp,
    chromaticDp: Dp = 2.6.dp,
    isDialogWindow: Boolean = false,
): Modifier = composed {
    val visualConfig = LocalExpressiveVisualConfig.current
    val backdrop = LocalGlassBackdropSnapshot.current
    val screenGeometry = LocalGlassScreenGeometry.current
    val glassPalette = LocalGlassPalette.current
    val scheme = LocalPureGVisualScheme.current
    val resolvedFallbackColor = if (fallbackColor != Color.Unspecified) fallbackColor else scheme.topBarFloatingBackground
    val resolvedBaseTintColor = if (baseTintColor != Color.Unspecified) baseTintColor else scheme.surfaceContainerLow
    val isClearGlass = scheme.profile == PureGDesignProfile.GLASS_CRISTAL
    val isMonochromeAdaptive = scheme.profile == PureGDesignProfile.GLASS_MONOCHROME
    val isPrismaGlass = scheme.profile == PureGDesignProfile.GLASS_PRISMA

    // 1. Monocromo: vidro fosco limpo e uniforme — SEM efeito espelhado/metálico nem gradiente.
    if (isMonochromeAdaptive) {
        return@composed this
            .clip(shape)
            .background(resolvedFallbackColor, shape)
            .border(
                border = BorderStroke(1.dp, glassPalette.borderStrong),
                shape = shape,
            )
    }

    // 2. Cristal, Day Mode claro, Modo Ultra-Leve (<= 2 GB RAM) ou API 26-32:
    // substitui o shader espelhado/refracao pesada por superficies translucidas leves e borda fina limpa,
    // preservando contraste AAA (especialmente #181818 em Cristal Dia e #090C12 em Prisma Dia).
    if (!visualConfig.enableLiquidGlassShader ||
        !glassPalette.allowMirrorShader ||
        glassPalette.isLightCapsuleSurface ||
        backdrop == null ||
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
    ) {
        if (isClearGlass) {
            val baseSurface = if (backdrop != null && !visualConfig.ultraLightActive) {
                val blurImage = remember(backdrop) { backdrop.blurBitmap.asImageBitmap() }
                this
                    .clip(shape)
                    .drawBehind {
                        drawImage(
                            image = blurImage,
                            srcSize = IntSize(
                                backdrop.blurBitmap.width,
                                backdrop.blurBitmap.height,
                            ),
                            dstSize = IntSize(
                                size.width.toInt().coerceAtLeast(1),
                                size.height.toInt().coerceAtLeast(1),
                            ),
                            filterQuality = FilterQuality.Medium,
                        )
                    }
                    .background(resolvedFallbackColor, shape)
            } else {
                this
                    .clip(shape)
                    .background(resolvedFallbackColor, shape)
            }
            return@composed baseSurface
                .then(
                    if (glassPalette.allowTopBarSheen && glassPalette.topbarSheenColors.size >= 2) {
                        Modifier.background(
                            brush = Brush.verticalGradient(glassPalette.topbarSheenColors),
                            shape = shape,
                        )
                    } else {
                        Modifier
                    },
                )
                .border(
                    border = BorderStroke(1.dp, glassPalette.borderStrong),
                    shape = shape,
                )
        }

        if (isPrismaGlass) {
            val edgeBrush = if (glassPalette.prismaEdgeColors.size >= 2) {
                Brush.linearGradient(glassPalette.prismaEdgeColors)
            } else {
                Brush.linearGradient(listOf(glassPalette.borderStrong, glassPalette.borderSoft))
            }
            return@composed this
                .clip(shape)
                .background(resolvedFallbackColor, shape)
                .border(
                    border = BorderStroke(1.dp, edgeBrush),
                    shape = shape,
                )
        }

        val clipped = this
            .clip(shape)
            .background(resolvedFallbackColor, shape)
        return@composed if (!visualConfig.ultraLightActive && visualConfig.liquidGlassPreferenceEnabled) {
            clipped.border(
                border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.14f)),
                shape = shape,
            )
        } else {
            clipped
        }
    }

    val view = LocalView.current
    var originInDisplay by remember { mutableStateOf<Offset?>(null) }

    val shaderHolder = remember { LiquidPanelShaderHolder() }

    this
        .clip(shape)
        .onGloballyPositioned { coords ->
            val inWin = coords.positionInWindow()
            val computed = if (isDialogWindow) {
                val loc = IntArray(2)
                view.getLocationOnScreen(loc)
                Offset(
                    x = inWin.x + loc[0] - screenGeometry.rootScreenOffsetPx.x,
                    y = inWin.y + loc[1] - screenGeometry.rootScreenOffsetPx.y,
                )
            } else {
                inWin
            }
            if (originInDisplay == null ||
                kotlin.math.abs((originInDisplay?.x ?: 0f) - computed.x) > 0.5f ||
                kotlin.math.abs((originInDisplay?.y ?: 0f) - computed.y) > 0.5f
            ) {
                originInDisplay = computed
            }
        }
        .drawBehind {
            val w = size.width
            val h = size.height
            if (w <= 2f || h <= 2f) return@drawBehind

            val rootW = screenGeometry.rootSizePx.width.toFloat().coerceAtLeast(1f)
            val rootH = screenGeometry.rootSizePx.height.toFloat().coerceAtLeast(1f)
            val resolvedOrigin = originInDisplay ?: Offset(
                x = (rootW - w) * 0.5f,
                y = (rootH - h) * 0.5f,
            )

            val radiusPx = if (isCircle) {
                min(w, h) * 0.5f
            } else {
                cornerRadius.toPx().coerceIn(1f, min(w, h) * 0.5f)
            }
            val bezelPx = bezelDp.toPx().coerceIn(4f, min(w, h) * 0.48f)

            val paint = shaderHolder.preparePaint(
                backdrop = backdrop,
                panelW = w,
                panelH = h,
                originX = resolvedOrigin.x,
                originY = resolvedOrigin.y,
                screenW = rootW,
                screenH = rootH,
                radiusPx = radiusPx,
                bezelPx = bezelPx,
                refractPx = refractDp.toPx(),
                chromaticPx = chromaticDp.toPx(),
                interiorMix = interiorMix,
                // CLEAR_GLASS: interior mais translúcido para o wallpaper ficar visível através do painel.
                interiorAlpha = if (isClearGlass) interiorAlpha * 0.55f else interiorAlpha,
                baseColor = resolvedBaseTintColor,
            )

            if (paint != null) {
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.drawRect(0f, 0f, w, h, paint)
                }
            } else {
                drawRoundRect(
                    color = resolvedFallbackColor,
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                )
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.04f)),
                        start = Offset.Zero,
                        end = Offset(w, h),
                    ),
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
        }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class LiquidPanelShaderHolder {
    private val runtimeShader: RuntimeShader? = runCatching {
        RuntimeShader(LIQUID_GLASS_PANEL_AGSL)
    }.getOrNull()

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var lastBackdropVersion = -1

    fun preparePaint(
        backdrop: GlassBackdropSnapshot,
        panelW: Float,
        panelH: Float,
        originX: Float,
        originY: Float,
        screenW: Float,
        screenH: Float,
        radiusPx: Float,
        bezelPx: Float,
        refractPx: Float,
        chromaticPx: Float,
        interiorMix: Float,
        interiorAlpha: Float,
        baseColor: Color,
    ): Paint? {
        val shader = runtimeShader ?: return null
        if (lastBackdropVersion != backdrop.version) {
            shader.setInputShader("uSharp", backdrop.sharpShader)
            shader.setInputShader("uBlur", backdrop.blurShader)
            shader.setFloatUniform(
                "uSharpSize",
                backdrop.sharpBitmap.width.toFloat(),
                backdrop.sharpBitmap.height.toFloat(),
            )
            shader.setFloatUniform(
                "uBlurSize",
                backdrop.blurBitmap.width.toFloat(),
                backdrop.blurBitmap.height.toFloat(),
            )
            val rimR = ((backdrop.seedRgb ushr 16) and 0xFF) / 255f
            val rimG = ((backdrop.seedRgb ushr 8) and 0xFF) / 255f
            val rimB = (backdrop.seedRgb and 0xFF) / 255f
            shader.setFloatUniform("uRimTint", rimR, rimG, rimB)
            lastBackdropVersion = backdrop.version
        }

        shader.setFloatUniform("uPanelSize", panelW, panelH)
        shader.setFloatUniform("uScreenOrigin", originX, originY)
        shader.setFloatUniform("uScreenSize", screenW, screenH)
        shader.setFloatUniform("uRadius", radiusPx)
        shader.setFloatUniform("uBezel", bezelPx)
        shader.setFloatUniform("uRefract", refractPx)
        shader.setFloatUniform("uChromatic", chromaticPx)
        shader.setFloatUniform("uInteriorMix", interiorMix)
        shader.setFloatUniform("uInteriorAlpha", interiorAlpha)
        shader.setFloatUniform("uBaseColor", baseColor.red, baseColor.green, baseColor.blue)
        paint.shader = shader
        return paint
    }
}

/**
 * Lê o deslocamento atual da janela no ecrã quando a raiz do Compose é posicionada.
 */
fun readViewScreenOrigin(view: View): Offset {
    val loc = IntArray(2)
    view.getLocationOnScreen(loc)
    return Offset(loc[0].toFloat(), loc[1].toFloat())
}
