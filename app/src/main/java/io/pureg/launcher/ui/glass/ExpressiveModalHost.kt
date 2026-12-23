package io.pureg.launcher.ui.glass

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.tv.material3.Border
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import io.pureg.launcher.ui.theme.LocalExpressiveVisualConfig
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.nothingDotMatrixBackground

/**
 * Coordena o véu desfocado em camada única cacheada (`RenderEffect` API 31+ / AGSL API 33+)
 * sobre a janela principal da launcher sempre que algum diálogo está aberto,
 * mantendo os controlos do modal nítidos e sem recomputar desfoque por elemento.
 */
@Stable
class ModalBlurController {
    var activeModalCount by mutableIntStateOf(0)
        private set

    fun acquire() {
        activeModalCount += 1
    }

    fun release() {
        activeModalCount = (activeModalCount - 1).coerceAtLeast(0)
    }

    val isModalActive: Boolean
        get() = activeModalCount > 0
}

val LocalModalBlurController = staticCompositionLocalOf<ModalBlurController?> { null }

private const val MODAL_BACKDROP_VEIL_AGSL = """
uniform shader content;
uniform float3 uTint;
uniform float uGrain;
half4 main(float2 coord) {
    half4 c = content.eval(coord);
    if (c.a <= 0.001) return half4(0.0);
    float3 rgb = float3(c.rgb) / max(float(c.a), 0.001);
    float lum = dot(rgb, float3(0.2126, 0.7152, 0.0722));
    rgb = mix(float3(lum), rgb, 1.18);
    rgb = rgb * 0.72 + float3(0.025);
    rgb = mix(rgb, uTint, 0.16);
    float n = fract(52.9829189 * fract(dot(coord, float2(0.06711056, 0.00583715)))) - 0.5;
    rgb = clamp(rgb + float3(n * uGrain), float3(0.0), float3(1.0));
    return half4(half3(rgb) * c.a, c.a);
}
"""

/**
 * Contentor de fundo que aplica o desfoque de camada única GPU cacheada (`RenderEffect`) atrás
 * de qualquer diálogo ativo em API 31+, sem animar o raio do desfoque quadro a quadro.
 */
@Composable
fun ExpressiveModalBackdropHost(
    controller: ModalBlurController,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val visualConfig = LocalExpressiveVisualConfig.current
    val backdrop = LocalGlassBackdropSnapshot.current
    val density = LocalDensity.current
    val shouldBlur = visualConfig.enableDialogBackdropBlur &&
        controller.isModalActive &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val sigmaPx = with(density) { (18.dp.toPx() * 0.57735f).coerceIn(4f, 36f) }
    val seedRgb = backdrop?.seedRgb ?: BackdropPixelProcessor.DEFAULT_SEED_RGB

    val composeBlurEffect = remember(shouldBlur, sigmaPx, seedRgb, visualConfig.enableLiquidGlassShader) {
        if (!shouldBlur || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            null
        } else {
            buildModalBackdropComposeRenderEffect(
                sigmaPx = sigmaPx,
                useAgslVeil = visualConfig.enableLiquidGlassShader,
                seedRgb = seedRgb,
            )
        }
    }

    val scheme = LocalPureGVisualScheme.current
    val veilAlpha by animateFloatAsState(
        targetValue = if (controller.isModalActive) 1f else 0f,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "modalBlurVeilAlpha",
    )

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (composeBlurEffect != null) {
                        Modifier.graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                            renderEffect = composeBlurEffect
                        }
                    } else {
                        Modifier
                    },
                ),
        ) {
            content()
        }

        if (veilAlpha > 0.01f) {
            val veilColor = when {
                shouldBlur && scheme.isDay -> Color(
                    red = (((seedRgb ushr 16) and 0xFF) / 255f) * 0.16f + 0.06f,
                    green = (((seedRgb ushr 8) and 0xFF) / 255f) * 0.16f + 0.08f,
                    blue = ((seedRgb and 0xFF) / 255f) * 0.18f + 0.10f,
                    alpha = 0.34f * veilAlpha,
                )
                shouldBlur -> Color(
                    red = (((seedRgb ushr 16) and 0xFF) / 255f) * 0.14f + 0.02f,
                    green = (((seedRgb ushr 8) and 0xFF) / 255f) * 0.14f + 0.03f,
                    blue = ((seedRgb and 0xFF) / 255f) * 0.16f + 0.05f,
                    alpha = 0.68f * veilAlpha,
                )
                scheme.isDay -> Color(0xFF0F172A).copy(alpha = 0.42f * veilAlpha)
                else -> scheme.scrim.copy(alpha = 0.78f * veilAlpha)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind { drawRect(color = veilColor) },
            )
        }
    }
}

/**
 * Contentor de diálogo alinhado às margens seguras de overscan da TV (48.dp horizontal, 28.dp vertical)
 * e com largura livre de plataforma para evitar recortes em caixas modais.
 */
@Composable
fun PureGTvDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Box(
            modifier = modifier.padding(horizontal = 48.dp, vertical = 27.dp),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

@RequiresApi(Build.VERSION_CODES.S)
private fun buildModalBackdropComposeRenderEffect(
    sigmaPx: Float,
    useAgslVeil: Boolean,
    seedRgb: Int,
): androidx.compose.ui.graphics.RenderEffect? = runCatching {
    val blur = RenderEffect.createBlurEffect(sigmaPx, sigmaPx, Shader.TileMode.CLAMP)
    if (useAgslVeil && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = RuntimeShader(MODAL_BACKDROP_VEIL_AGSL)
        val r = ((seedRgb ushr 16) and 0xFF) / 255f * 0.45f
        val g = ((seedRgb ushr 8) and 0xFF) / 255f * 0.45f
        val b = (seedRgb and 0xFF) / 255f * 0.45f
        shader.setFloatUniform("uTint", r, g, b)
        shader.setFloatUniform("uGrain", 1.8f / 255f)
        val shaderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content")
        RenderEffect.createChainEffect(shaderEffect, blur).asComposeRenderEffect()
    } else {
        blur.asComposeRenderEffect()
    }
}.getOrNull()

/**
 * Liga um diálogo personalizado (`GlassFloatingSidePanel`, `GlassOverlayCardShell`,
 * `NothingOverlayCardShell`) ao véu desfocado da janela principal ([ModalBlurController])
 * e ajusta o `dimAmount` da janela do diálogo de forma consistente com [PureGGlassDialogSurface].
 */
@Composable
fun AttachModalBackdropBlur(
    acquireBackdropBlur: Boolean = true,
) {
    val scheme = LocalPureGVisualScheme.current
    val visualConfig = LocalExpressiveVisualConfig.current
    val blurController = LocalModalBlurController.current
    val view = LocalView.current

    if (acquireBackdropBlur && blurController != null) {
        DisposableEffect(blurController) {
            blurController.acquire()
            onDispose { blurController.release() }
        }
    }

    val blurActive = acquireBackdropBlur && visualConfig.enableDialogBackdropBlur
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window
        val targetDim = if (scheme.isDay) {
            if (blurActive) 0.24f else 0.42f
        } else {
            if (blurActive) 0.42f else 0.72f
        }
        window?.setDimAmount(targetDim)
    }
}

/**
 * Contentor reutilizável de diálogo com vidro ótico Liquid Glass 2.0 (API 33+),
 * registo automático no véu desfocado da janela principal (API 31+) e ajuste fino do `dimAmount`.
 */
@Composable
fun PureGGlassDialogSurface(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    cornerRadius: Dp = LocalPureGVisualScheme.current.cardRadius,
    acquireBackdropBlur: Boolean = true,
    fallbackContainerColor: Color = LocalPureGVisualScheme.current.sheetSurface,
    content: @Composable () -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val visualConfig = LocalExpressiveVisualConfig.current
    AttachModalBackdropBlur(acquireBackdropBlur = acquireBackdropBlur)

    val useGlassSurface = visualConfig.enableLiquidGlassShader && scheme.profile == PureGDesignProfile.GLASS_CRISTAL
    val resolvedContainerColor = when {
        useGlassSurface -> Color.Transparent
        scheme.profile == PureGDesignProfile.GLASS_CRISTAL && visualConfig.ultraLightActive ->
            scheme.sheetSurface
        else -> fallbackContainerColor
    }
    val showTopSpecular = !useGlassSurface &&
        scheme.profile == PureGDesignProfile.GLASS_CRISTAL &&
        !visualConfig.ultraLightActive &&
        scheme.glassTopSpecular.alpha > 0f
    val topSpecularModifier = if (showTopSpecular) {
        Modifier.drawWithCache {
            val strokePx = 1.dp.toPx()
            val insetX = cornerRadius.toPx().coerceAtMost(size.width * 0.25f)
            onDrawWithContent {
                drawContent()
                drawLine(
                    color = scheme.glassTopSpecular,
                    start = Offset(insetX, strokePx * 0.5f),
                    end = Offset(size.width - insetX, strokePx * 0.5f),
                    strokeWidth = strokePx,
                )
            }
        }
    } else {
        Modifier
    }
    val dotMatrixModifier = if (scheme.profile == PureGDesignProfile.NOTHING_DOT && !visualConfig.ultraLightActive) {
        Modifier.nothingDotMatrixBackground(scheme)
    } else {
        Modifier
    }

    Surface(
        modifier = modifier
            .then(
                if (useGlassSurface) {
                    Modifier.liquidGlassBackground(
                        shape = shape,
                        cornerRadius = cornerRadius,
                        fallbackColor = fallbackContainerColor,
                        baseTintColor = scheme.cardSurface,
                        interiorAlpha = 0.88f,
                        interiorMix = 0.44f,
                        bezelDp = 18.dp,
                        refractDp = 15.dp,
                        chromaticDp = 2.8.dp,
                        isDialogWindow = true,
                    )
                } else {
                    Modifier
                },
            )
            .then(dotMatrixModifier)
            .then(topSpecularModifier),
        shape = shape,
        colors = SurfaceDefaults.colors(
            containerColor = resolvedContainerColor,
            contentColor = scheme.onSurface,
        ),
        border = when {
            useGlassSurface -> Border.None
            scheme.profile == PureGDesignProfile.MATERIAL_TONAL -> Border(
                border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.24f)),
                shape = shape,
            )
            else -> Border(
                border = BorderStroke(1.dp, scheme.sheetBorder),
                shape = shape,
            )
        },
    ) {
        content()
    }
}

/**
 * Textura de ruído IGN (Interleaved Gradient Noise) estática (`64×64`, ~16 KB)
 * para eliminar gradient banding em TVs de 8-bit quando o Modo Ultra-Leve Manual está desligado.
 */
private val cachedAntiBandingNoiseBrush: ShaderBrush by lazy {
    val size = 64
    val pixels = IntArray(size * size)
    for (y in 0 until size) {
        for (x in 0 until size) {
            val inner = (0.06711056 * x + 0.00583715 * y).let { it - kotlin.math.floor(it) }
            val ign = (52.9829189 * inner).let { it - kotlin.math.floor(it) }
            val lum = if (ign >= 0.5) 255 else 0
            val alpha = 4 // ~1.5% opacidade máxima para suavizar degraus sem ruído visível
            pixels[y * size + x] = (alpha shl 24) or (lum shl 16) or (lum shl 8) or lum
        }
    }
    val bmp = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    val imageBitmap: ImageBitmap = bmp.asImageBitmap()
    ShaderBrush(ImageShader(imageBitmap, TileMode.Repeated, TileMode.Repeated))
}

@Composable
fun rememberAntiBandingNoiseBrush(): ShaderBrush? {
    val visualConfig = LocalExpressiveVisualConfig.current
    if (!visualConfig.enableAntiBandingGrain) return null
    return cachedAntiBandingNoiseBrush
}
