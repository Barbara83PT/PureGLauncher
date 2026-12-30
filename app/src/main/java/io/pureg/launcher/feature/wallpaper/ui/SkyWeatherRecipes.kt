package io.pureg.launcher.feature.wallpaper.ui

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Matrix as AndroidMatrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.pureg.launcher.feature.wallpaper.domain.WeatherCondition as DomainWeatherCondition
import java.lang.ref.WeakReference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Receita visual completa de um dos 10 climas finais (portada fielmente de
 * `tools/sky_preview/wmo_catalog.js` e `wmo_catalog.css`).
 */
internal data class WeatherClimateRecipe(
    val celestialVis: Float,
    val coronaVis: Float,
    val horizonVis: Float,
    val starVis: Float,
    val clearBreathe: Boolean,
    val tintTop: Color,
    val tintBottom: Color,
    val tintBaseAlpha: Float,
    val sunBreakAlpha: Float,
    val cumulusAlpha: Float,
    val cumulusPaneBAlpha: Float,
    val cumulusDurationSec: Float,
    val stormCloudAlpha: Float,
    val stormCloudDurationSec: Float,
    val stormCloudRightMask: Boolean,
    val mistAlpha: Float,
    val mistDurationSec: Float,
    val rainFarAlpha: Float,
    val rainNearAlpha: Float,
    val rainSkewDeg: Float,
    val rainFarSpeedYPerSec: Float,
    val rainNearSpeedYPerSec: Float,
    val rainRightMask: Boolean,
    val snowFarAlpha: Float,
    val snowNearAlpha: Float,
    val snowFarSpeedYPerSec: Float,
    val snowNearSpeedYPerSec: Float,
    val hailFarAlpha: Float,
    val hailNearAlpha: Float,
    val hailSkewDeg: Float,
    val hasLightning: Boolean,
    val staticLightningScale: Float,
    val staticLightningOffsetX: Float,
    val staticLightningOffsetY: Float,
    val staticLightningFlipX: Boolean,
    val staticLightningAlpha: Float,
    val staticLightningGlowAlpha: Float,
    val lightningTintCore: Color,
    val lightningTintHalo: Color,
)

/**
 * Calibração luminosa e cromática derivada continuamente da elevação solar
 * (espelhando as 10 fases de `wmo_catalog.css`).
 */
internal data class PhaseLightCalibration(
    val tintMultiplier: Float,
    val sunBreakMultiplier: Float,
    val precipMultiplier: Float,
    val snowMultiplier: Float,
    val hailMultiplier: Float,
    val coronaMultiplier: Float,
    val horizonGlowAlpha: Float,
    val horizonGlowColorA: Color,
    val horizonGlowColorB: Color,
    val coronaColorA: Color,
    val coronaColorB: Color,
    val coronaOuterWarmColor: Color,
    val precipColorFilter: ColorFilter,
    val snowColorFilter: ColorFilter,
    val hailColorFilter: ColorFilter,
    val cloudTint: Color,
    val mistTint: Color,
)

/**
 * Partícula pré-alocada de granizo (zero alocações por frame em `onDraw`).
 */
internal data class HailParticle(
    val xNorm: Float,
    val yNorm: Float,
    val radiusPx: Float,
    val streakPx: Float,
    val alpha: Float,
    val speedScale: Float,
    val isNear: Boolean,
)

/**
 * Estado de uma estrela cadente ativa (apenas em `Animado > 2 GB`).
 */
internal data class ShootingStarState(
    val startX: Float,
    val startY: Float,
    val dx: Float,
    val dy: Float,
    val tailFraction: Float,
    val startTimeSec: Double,
    val durationSec: Float,
    val peakAlpha: Float,
)

/**
 * Estado de descarga elétrica multi-pulso (apenas em `Animado > 2 GB`).
 */
internal data class LightningDischargeState(
    val boltAlpha: Float = 0f,
    val glowAlpha: Float = 0f,
    val reactiveFlashAlpha: Float = 0f,
    val offsetXFraction: Float = -0.02f,
    val offsetYFraction: Float = -0.02f,
    val flipX: Boolean = false,
    val scale: Float = 1.12f,
    val glowXFraction: Float = 0.50f,
    val glowYFraction: Float = 0.26f,
)

/**
 * Intervalo de estrelas cadentes em produção Android TV: 20–45 segundos.
 */
internal const val SHOOTING_STAR_MIN_GAP_SEC = 20f
internal const val SHOOTING_STAR_MAX_GAP_SEC = 45f

/**
 * Intervalo de descargas elétricas em produção Android TV: 8–18 segundos.
 */
internal const val LIGHTNING_TV_MIN_GAP_MS = 8_000L
internal const val LIGHTNING_TV_MAX_GAP_MS = 18_000L

/**
 * Duração do crossfade suave entre fases/climas (~1.4s).
 */
internal const val SKY_CROSSFADE_DURATION_MS = 1_400

internal fun resolveWeatherClimateRecipe(condition: DomainWeatherCondition): WeatherClimateRecipe =
    when (condition) {
        DomainWeatherCondition.CLEAR -> WeatherClimateRecipe(
            celestialVis = 1.00f,
            coronaVis = 0.98f,
            horizonVis = 1.00f,
            starVis = 1.00f,
            clearBreathe = true,
            tintTop = Color(0xFF0E4A9E),
            tintBottom = Color(0xFFBAE0FF),
            tintBaseAlpha = 0.08f,
            sunBreakAlpha = 0f,
            cumulusAlpha = 0f,
            cumulusPaneBAlpha = 0.68f,
            cumulusDurationSec = 132f,
            stormCloudAlpha = 0f,
            stormCloudDurationSec = 90f,
            stormCloudRightMask = false,
            mistAlpha = 0f,
            mistDurationSec = 150f,
            rainFarAlpha = 0f,
            rainNearAlpha = 0f,
            rainSkewDeg = -4f,
            rainFarSpeedYPerSec = 0f,
            rainNearSpeedYPerSec = 0f,
            rainRightMask = false,
            snowFarAlpha = 0f,
            snowNearAlpha = 0f,
            snowFarSpeedYPerSec = 0f,
            snowNearSpeedYPerSec = 0f,
            hailFarAlpha = 0f,
            hailNearAlpha = 0f,
            hailSkewDeg = -14f,
            hasLightning = false,
            staticLightningScale = 1.16f,
            staticLightningOffsetX = 0f,
            staticLightningOffsetY = 0f,
            staticLightningFlipX = false,
            staticLightningAlpha = 0f,
            staticLightningGlowAlpha = 0f,
            lightningTintCore = Color(0xFFC6E2FF),
            lightningTintHalo = Color(0xFF84B2FA),
        )

        DomainWeatherCondition.PARTLY_CLOUDY -> WeatherClimateRecipe(
            celestialVis = 0.92f,
            coronaVis = 0.88f,
            horizonVis = 0.86f,
            starVis = 0.78f,
            clearBreathe = true,
            tintTop = Color(0xFF124894),
            tintBottom = Color(0xFFC8E2FA),
            tintBaseAlpha = 0.10f,
            sunBreakAlpha = 0f,
            cumulusAlpha = 0.96f,
            cumulusPaneBAlpha = 0.68f,
            cumulusDurationSec = 122f,
            stormCloudAlpha = 0f,
            stormCloudDurationSec = 90f,
            stormCloudRightMask = false,
            mistAlpha = 0f,
            mistDurationSec = 150f,
            rainFarAlpha = 0f,
            rainNearAlpha = 0f,
            rainSkewDeg = -4f,
            rainFarSpeedYPerSec = 0f,
            rainNearSpeedYPerSec = 0f,
            rainRightMask = false,
            snowFarAlpha = 0f,
            snowNearAlpha = 0f,
            snowFarSpeedYPerSec = 0f,
            snowNearSpeedYPerSec = 0f,
            hailFarAlpha = 0f,
            hailNearAlpha = 0f,
            hailSkewDeg = -14f,
            hasLightning = false,
            staticLightningScale = 1.16f,
            staticLightningOffsetX = 0f,
            staticLightningOffsetY = 0f,
            staticLightningFlipX = false,
            staticLightningAlpha = 0f,
            staticLightningGlowAlpha = 0f,
            lightningTintCore = Color(0xFFC6E2FF),
            lightningTintHalo = Color(0xFF84B2FA),
        )

        DomainWeatherCondition.OVERCAST -> WeatherClimateRecipe(
            celestialVis = 0.62f,
            coronaVis = 0.34f,
            horizonVis = 0.36f,
            starVis = 0f,
            clearBreathe = false,
            tintTop = Color(0xFF768290),
            tintBottom = Color(0xFFB0BAC6),
            tintBaseAlpha = 0.46f,
            sunBreakAlpha = 0f,
            cumulusAlpha = 0.38f,
            cumulusPaneBAlpha = 0.85f,
            cumulusDurationSec = 126f,
            stormCloudAlpha = 0.58f,
            stormCloudDurationSec = 88f,
            stormCloudRightMask = false,
            mistAlpha = 0.14f,
            mistDurationSec = 152f,
            rainFarAlpha = 0f,
            rainNearAlpha = 0f,
            rainSkewDeg = -4f,
            rainFarSpeedYPerSec = 0f,
            rainNearSpeedYPerSec = 0f,
            rainRightMask = false,
            snowFarAlpha = 0f,
            snowNearAlpha = 0f,
            snowFarSpeedYPerSec = 0f,
            snowNearSpeedYPerSec = 0f,
            hailFarAlpha = 0f,
            hailNearAlpha = 0f,
            hailSkewDeg = -14f,
            hasLightning = false,
            staticLightningScale = 1.16f,
            staticLightningOffsetX = 0f,
            staticLightningOffsetY = 0f,
            staticLightningFlipX = false,
            staticLightningAlpha = 0f,
            staticLightningGlowAlpha = 0f,
            lightningTintCore = Color(0xFFC6E2FF),
            lightningTintHalo = Color(0xFF84B2FA),
        )

        DomainWeatherCondition.FOG -> WeatherClimateRecipe(
            celestialVis = 0.56f,
            coronaVis = 0.34f,
            horizonVis = 0.36f,
            starVis = 0f,
            clearBreathe = false,
            tintTop = Color(0xFFACB6C2),
            tintBottom = Color(0xFFDADEE6),
            tintBaseAlpha = 0.58f,
            sunBreakAlpha = 0f,
            cumulusAlpha = 0f,
            cumulusPaneBAlpha = 0.85f,
            cumulusDurationSec = 136f,
            stormCloudAlpha = 0.24f,
            stormCloudDurationSec = 90f,
            stormCloudRightMask = false,
            mistAlpha = 0.88f,
            mistDurationSec = 150f,
            rainFarAlpha = 0f,
            rainNearAlpha = 0f,
            rainSkewDeg = -4f,
            rainFarSpeedYPerSec = 0f,
            rainNearSpeedYPerSec = 0f,
            rainRightMask = false,
            snowFarAlpha = 0f,
            snowNearAlpha = 0f,
            snowFarSpeedYPerSec = 0f,
            snowNearSpeedYPerSec = 0f,
            hailFarAlpha = 0f,
            hailNearAlpha = 0f,
            hailSkewDeg = -14f,
            hasLightning = false,
            staticLightningScale = 1.16f,
            staticLightningOffsetX = 0f,
            staticLightningOffsetY = 0f,
            staticLightningFlipX = false,
            staticLightningAlpha = 0f,
            staticLightningGlowAlpha = 0f,
            lightningTintCore = Color(0xFFC6E2FF),
            lightningTintHalo = Color(0xFF84B2FA),
        )

        DomainWeatherCondition.LIGHT_RAIN -> WeatherClimateRecipe(
            celestialVis = 0.52f,
            coronaVis = 0.28f,
            horizonVis = 0.22f,
            starVis = 0f,
            clearBreathe = false,
            tintTop = Color(0xFF445468),
            tintBottom = Color(0xFF6E7E92),
            tintBaseAlpha = 0.48f,
            sunBreakAlpha = 0f,
            cumulusAlpha = 0f,
            cumulusPaneBAlpha = 0.85f,
            cumulusDurationSec = 128f,
            stormCloudAlpha = 0.58f,
            stormCloudDurationSec = 78f,
            stormCloudRightMask = false,
            mistAlpha = 0.26f,
            mistDurationSec = 144f,
            rainFarAlpha = 0.42f,
            rainNearAlpha = 0.22f,
            rainSkewDeg = -5f,
            rainFarSpeedYPerSec = 132f,
            rainNearSpeedYPerSec = 285f,
            rainRightMask = false,
            snowFarAlpha = 0f,
            snowNearAlpha = 0f,
            snowFarSpeedYPerSec = 0f,
            snowNearSpeedYPerSec = 0f,
            hailFarAlpha = 0f,
            hailNearAlpha = 0f,
            hailSkewDeg = -14f,
            hasLightning = false,
            staticLightningScale = 1.16f,
            staticLightningOffsetX = 0f,
            staticLightningOffsetY = 0f,
            staticLightningFlipX = false,
            staticLightningAlpha = 0f,
            staticLightningGlowAlpha = 0f,
            lightningTintCore = Color(0xFFC6E2FF),
            lightningTintHalo = Color(0xFF84B2FA),
        )

        DomainWeatherCondition.HEAVY_RAIN -> WeatherClimateRecipe(
            // Redução de ~35% face ao difuso (0.44 * 0.65 ≈ 0.29) para teto mais carregado
            celestialVis = 0.29f,
            coronaVis = 0.18f,
            horizonVis = 0.16f,
            starVis = 0f,
            clearBreathe = false,
            tintTop = Color(0xFF222E40),
            tintBottom = Color(0xFF404E62),
            tintBaseAlpha = 0.52f,
            sunBreakAlpha = 0f,
            cumulusAlpha = 0f,
            cumulusPaneBAlpha = 0.85f,
            cumulusDurationSec = 120f,
            stormCloudAlpha = 0.80f,
            stormCloudDurationSec = 66f,
            stormCloudRightMask = false,
            mistAlpha = 0.28f,
            mistDurationSec = 136f,
            rainFarAlpha = 0.74f,
            rainNearAlpha = 0.58f,
            rainSkewDeg = -10f,
            rainFarSpeedYPerSec = 214f,
            rainNearSpeedYPerSec = 474f,
            rainRightMask = false,
            snowFarAlpha = 0f,
            snowNearAlpha = 0f,
            snowFarSpeedYPerSec = 0f,
            snowNearSpeedYPerSec = 0f,
            hailFarAlpha = 0f,
            hailNearAlpha = 0f,
            hailSkewDeg = -14f,
            hasLightning = false,
            staticLightningScale = 1.16f,
            staticLightningOffsetX = 0f,
            staticLightningOffsetY = 0f,
            staticLightningFlipX = false,
            staticLightningAlpha = 0f,
            staticLightningGlowAlpha = 0f,
            lightningTintCore = Color(0xFFC6E2FF),
            lightningTintHalo = Color(0xFF84B2FA),
        )

        DomainWeatherCondition.SHOWERS -> WeatherClimateRecipe(
            celestialVis = 0.76f,
            coronaVis = 0.72f,
            horizonVis = 0.62f,
            starVis = 0f,
            clearBreathe = false,
            tintTop = Color(0xFF3C5676),
            tintBottom = Color(0xFF202C3E),
            tintBaseAlpha = 0.42f,
            sunBreakAlpha = 0.48f,
            cumulusAlpha = 0.38f,
            cumulusPaneBAlpha = 0.78f,
            cumulusDurationSec = 116f,
            stormCloudAlpha = 0.74f,
            stormCloudDurationSec = 70f,
            stormCloudRightMask = true,
            mistAlpha = 0f,
            mistDurationSec = 144f,
            rainFarAlpha = 0.68f,
            rainNearAlpha = 0.44f,
            rainSkewDeg = -9f,
            rainFarSpeedYPerSec = 196f,
            rainNearSpeedYPerSec = 420f,
            rainRightMask = true,
            snowFarAlpha = 0f,
            snowNearAlpha = 0f,
            snowFarSpeedYPerSec = 0f,
            snowNearSpeedYPerSec = 0f,
            hailFarAlpha = 0f,
            hailNearAlpha = 0f,
            hailSkewDeg = -14f,
            hasLightning = false,
            staticLightningScale = 1.16f,
            staticLightningOffsetX = 0f,
            staticLightningOffsetY = 0f,
            staticLightningFlipX = false,
            staticLightningAlpha = 0f,
            staticLightningGlowAlpha = 0f,
            lightningTintCore = Color(0xFFC6E2FF),
            lightningTintHalo = Color(0xFF84B2FA),
        )

        DomainWeatherCondition.SNOW -> WeatherClimateRecipe(
            celestialVis = 0.54f,
            coronaVis = 0.28f,
            horizonVis = 0.24f,
            starVis = 0f,
            clearBreathe = false,
            tintTop = Color(0xFF8E9EB0),
            tintBottom = Color(0xFFBAC6D4),
            tintBaseAlpha = 0.50f,
            sunBreakAlpha = 0f,
            cumulusAlpha = 0f,
            cumulusPaneBAlpha = 0.85f,
            cumulusDurationSec = 128f,
            stormCloudAlpha = 0.56f,
            stormCloudDurationSec = 84f,
            stormCloudRightMask = false,
            mistAlpha = 0.24f,
            mistDurationSec = 148f,
            rainFarAlpha = 0f,
            rainNearAlpha = 0f,
            rainSkewDeg = -4f,
            rainFarSpeedYPerSec = 0f,
            rainNearSpeedYPerSec = 0f,
            rainRightMask = false,
            snowFarAlpha = 0.76f,
            snowNearAlpha = 0.58f,
            snowFarSpeedYPerSec = 46f,
            snowNearSpeedYPerSec = 118f,
            hailFarAlpha = 0f,
            hailNearAlpha = 0f,
            hailSkewDeg = -14f,
            hasLightning = false,
            staticLightningScale = 1.16f,
            staticLightningOffsetX = 0f,
            staticLightningOffsetY = 0f,
            staticLightningFlipX = false,
            staticLightningAlpha = 0f,
            staticLightningGlowAlpha = 0f,
            lightningTintCore = Color(0xFFC6E2FF),
            lightningTintHalo = Color(0xFF84B2FA),
        )

        DomainWeatherCondition.THUNDERSTORM -> WeatherClimateRecipe(
            // Redução de ~35% (0.40 * 0.65 ≈ 0.26) para tempestade carregada
            celestialVis = 0.26f,
            coronaVis = 0.14f,
            horizonVis = 0.14f,
            starVis = 0f,
            clearBreathe = false,
            tintTop = Color(0xFF121A30),
            tintBottom = Color(0xFF243250),
            tintBaseAlpha = 0.54f,
            sunBreakAlpha = 0f,
            cumulusAlpha = 0f,
            cumulusPaneBAlpha = 0.85f,
            cumulusDurationSec = 116f,
            stormCloudAlpha = 0.84f,
            stormCloudDurationSec = 68f,
            stormCloudRightMask = false,
            mistAlpha = 0.16f,
            mistDurationSec = 136f,
            rainFarAlpha = 0.60f,
            rainNearAlpha = 0.42f,
            rainSkewDeg = -10f,
            rainFarSpeedYPerSec = 205f,
            rainNearSpeedYPerSec = 452f,
            rainRightMask = false,
            snowFarAlpha = 0f,
            snowNearAlpha = 0f,
            snowFarSpeedYPerSec = 0f,
            snowNearSpeedYPerSec = 0f,
            hailFarAlpha = 0f,
            hailNearAlpha = 0f,
            hailSkewDeg = -14f,
            hasLightning = true,
            staticLightningScale = 1.18f,
            staticLightningOffsetX = -0.02f,
            staticLightningOffsetY = -0.02f,
            staticLightningFlipX = false,
            staticLightningAlpha = 0.92f,
            staticLightningGlowAlpha = 0.72f,
            lightningTintCore = Color(0xFFC6E2FF),
            lightningTintHalo = Color(0xFF84B2FA),
        )

        DomainWeatherCondition.THUNDERSTORM_HAIL -> WeatherClimateRecipe(
            // Redução de ~35% (0.36 * 0.65 ≈ 0.23) para tempestade severa com granizo
            celestialVis = 0.23f,
            coronaVis = 0.12f,
            horizonVis = 0.12f,
            starVis = 0f,
            clearBreathe = false,
            tintTop = Color(0xFF0C1E26),
            tintBottom = Color(0xFF18343C),
            tintBaseAlpha = 0.58f,
            sunBreakAlpha = 0f,
            cumulusAlpha = 0f,
            cumulusPaneBAlpha = 0.85f,
            cumulusDurationSec = 112f,
            stormCloudAlpha = 0.88f,
            stormCloudDurationSec = 62f,
            stormCloudRightMask = false,
            mistAlpha = 0.18f,
            mistDurationSec = 132f,
            rainFarAlpha = 0.52f,
            rainNearAlpha = 0f,
            rainSkewDeg = -13f,
            rainFarSpeedYPerSec = 228f,
            rainNearSpeedYPerSec = 0f,
            rainRightMask = false,
            snowFarAlpha = 0f,
            snowNearAlpha = 0f,
            snowFarSpeedYPerSec = 0f,
            snowNearSpeedYPerSec = 0f,
            hailFarAlpha = 0.74f,
            hailNearAlpha = 0.60f,
            hailSkewDeg = -14f,
            hasLightning = true,
            staticLightningScale = 1.16f,
            staticLightningOffsetX = 0.07f,
            staticLightningOffsetY = -0.01f,
            staticLightningFlipX = true,
            staticLightningAlpha = 0.94f,
            staticLightningGlowAlpha = 0.76f,
            lightningTintCore = Color(0xFFCEF2FF),
            lightningTintHalo = Color(0xFF78C6F0),
        )
    }

/**
 * Resolve calibração cromática e filtros `ColorFilter.colorMatrix` para precipitação, nuvens e
 * atmosfera em função da elevação solar (noite azulada, pôr/nascer do sol dourado, dia neutro).
 */
internal fun resolvePhaseLightCalibration(
    solarElevationDeg: Float,
    isSolarAfternoon: Boolean,
): PhaseLightCalibration {
    val nightFactor = recipeSmoothstep(-2f, -12f, solarElevationDeg)
    val warmBell = recipeSmoothstep(-5f, 3f, solarElevationDeg) *
        (1f - recipeSmoothstep(8f, 22f, solarElevationDeg))

    val tintMult = recipeLerp(0.92f, 0.56f, nightFactor) * recipeLerp(1.0f, 0.68f, warmBell)
    val sunBreakMult = recipeLerp(1.0f, 0.28f, nightFactor) * recipeLerp(1.0f, 1.12f, warmBell)
    val precipMult = recipeLerp(0.96f, 0.80f, nightFactor)
    val snowMult = recipeLerp(0.96f, 0.74f, nightFactor)
    val hailMult = recipeLerp(0.98f, 0.84f, nightFactor)
    val coronaMult = recipeLerp(0.86f, 0.64f, nightFactor) * recipeLerp(1.0f, 1.16f, warmBell)

    // Color grading subtil por fase via ColorMatrix (dourado no pôr/nascer do sol, azulado à noite)
    val precipR = recipeLerp(1.00f, 0.76f, nightFactor) + warmBell * 0.14f
    val precipG = recipeLerp(1.00f, 0.84f, nightFactor) + warmBell * 0.04f
    val precipB = recipeLerp(1.00f, 1.02f, nightFactor) - warmBell * 0.16f
    val precipColorFilter = ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                precipR.coerceIn(0.6f, 1.18f), 0f, 0f, 0f, 0f,
                0f, precipG.coerceIn(0.65f, 1.12f), 0f, 0f, 0f,
                0f, 0f, precipB.coerceIn(0.70f, 1.12f), 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )

    val snowR = recipeLerp(0.98f, 0.70f, nightFactor) + warmBell * 0.14f
    val snowG = recipeLerp(0.99f, 0.78f, nightFactor) + warmBell * 0.04f
    val snowB = recipeLerp(1.00f, 0.98f, nightFactor) - warmBell * 0.14f
    val snowColorFilter = ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                snowR.coerceIn(0.60f, 1.16f), 0f, 0f, 0f, 0f,
                0f, snowG.coerceIn(0.65f, 1.10f), 0f, 0f, 0f,
                0f, 0f, snowB.coerceIn(0.72f, 1.12f), 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )

    val hailR = recipeLerp(0.98f, 0.82f, nightFactor) + warmBell * 0.08f
    val hailG = recipeLerp(0.99f, 0.88f, nightFactor) + warmBell * 0.03f
    val hailB = recipeLerp(1.02f, 1.04f, nightFactor) - warmBell * 0.08f
    val hailColorFilter = ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                hailR.coerceIn(0.72f, 1.12f), 0f, 0f, 0f, 0f,
                0f, hailG.coerceIn(0.76f, 1.10f), 0f, 0f, 0f,
                0f, 0f, hailB.coerceIn(0.84f, 1.14f), 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )

    val dayCloud = Color(0xFFFFFFFF)
    val nightCloud = Color(0xFF5D769E)
    val warmCloud = if (isSolarAfternoon) Color(0xFFFFC59A) else Color(0xFFFFD1A8)
    val cloudTint = androidx.compose.ui.graphics.lerp(
        androidx.compose.ui.graphics.lerp(dayCloud, nightCloud, nightFactor),
        warmCloud,
        warmBell * 0.56f,
    )

    val dayMist = Color(0xFFFFFFFF)
    val nightMist = Color(0xFF4F668C)
    val mistTint = androidx.compose.ui.graphics.lerp(
        androidx.compose.ui.graphics.lerp(dayMist, nightMist, nightFactor),
        warmCloud,
        warmBell * 0.45f,
    )

    // Coronas contínuas interpoladas suavemente (branco-dourado de dia / âmbar no Amanhecer, Fim de Tarde e Pôr do Sol)
    val coronaColorA = androidx.compose.ui.graphics.lerp(
        androidx.compose.ui.graphics.lerp(
            Color(0xFFFFF0CA),
            Color(0xFFDCEBFF),
            nightFactor,
        ),
        if (isSolarAfternoon) Color(0xFFFFB054) else Color(0xFFFFC06A),
        warmBell,
    )
    val coronaColorB = androidx.compose.ui.graphics.lerp(
        androidx.compose.ui.graphics.lerp(
            Color(0xFFF6E7C8),
            Color(0xFF8AB2F0),
            nightFactor,
        ),
        if (isSolarAfternoon) Color(0xFFFF884E) else Color(0xFFFFA064),
        warmBell,
    )
    val coronaOuterWarmColor = androidx.compose.ui.graphics.lerp(
        androidx.compose.ui.graphics.lerp(
            Color(0xFFFFDCA0),
            Color(0xFF9AC0F5),
            nightFactor,
        ),
        if (isSolarAfternoon) Color(0xFFFF6E3A) else Color(0xFFFF844C),
        warmBell,
    )

    val horizonGlowAlpha = when {
        warmBell > 0.12f -> (0.26f + warmBell * 0.44f).coerceIn(0f, 0.72f)
        nightFactor > 0.45f -> 0.34f
        else -> 0.10f
    }
    val horizonGlowColorA = when {
        warmBell > 0.12f -> if (isSolarAfternoon) Color(0xFFFFA860) else Color(0xFFFFBC76)
        nightFactor > 0.45f -> Color(0xFF385694)
        else -> Color(0xFFFFDEB0)
    }
    val horizonGlowColorB = when {
        warmBell > 0.12f -> Color(0xFFF4767C)
        nightFactor > 0.45f -> Color(0xFF1E3462)
        else -> Color(0x00000000)
    }

    return PhaseLightCalibration(
        tintMultiplier = tintMult,
        sunBreakMultiplier = sunBreakMult,
        precipMultiplier = precipMult,
        snowMultiplier = snowMult,
        hailMultiplier = hailMult,
        coronaMultiplier = coronaMult,
        horizonGlowAlpha = horizonGlowAlpha,
        horizonGlowColorA = horizonGlowColorA,
        horizonGlowColorB = horizonGlowColorB,
        coronaColorA = coronaColorA,
        coronaColorB = coronaColorB,
        coronaOuterWarmColor = coronaOuterWarmColor,
        precipColorFilter = precipColorFilter,
        snowColorFilter = snowColorFilter,
        hailColorFilter = hailColorFilter,
        cloudTint = cloudTint,
        mistTint = mistTint,
    )
}

/**
 * Gera ~58 partículas de granizo pré-alocadas (36 distantes + 22 próximas) com grãos pequenos
 * e finos (2–4 px de largura máxima) para renderização a 0 alocações em `onDraw`.
 */
internal fun buildPreallocatedHailParticles(seed: Int = 9699): List<HailParticle> {
    val rng = Random(seed)
    val farCount = 36
    val nearCount = 22
    val list = ArrayList<HailParticle>(farCount + nearCount)
    for (i in 0 until farCount) {
        list.add(
            HailParticle(
                xNorm = rng.nextFloat(),
                yNorm = rng.nextFloat(),
                radiusPx = 0.85f + rng.nextFloat() * 0.55f,
                streakPx = 4.0f + rng.nextFloat() * 4.5f,
                alpha = 0.36f + rng.nextFloat() * 0.28f,
                speedScale = 0.88f + rng.nextFloat() * 0.26f,
                isNear = false,
            ),
        )
    }
    for (i in 0 until nearCount) {
        list.add(
            HailParticle(
                xNorm = rng.nextFloat(),
                yNorm = rng.nextFloat(),
                radiusPx = 1.20f + rng.nextFloat() * 0.70f,
                streakPx = 6.5f + rng.nextFloat() * 6.0f,
                alpha = 0.44f + rng.nextFloat() * 0.30f,
                speedScale = 0.90f + rng.nextFloat() * 0.25f,
                isNear = true,
            ),
        )
    }
    return list
}

/**
 * Verifica se um segmento (trajetória de estrela cadente) nasce ou cruza a zona de exclusão
 * ao redor da Lua (`exclusionRadiusNorm` em coordenadas normalizadas 0..1).
 */
internal fun doesSegmentIntersectMoonZone(
    x0: Float,
    y0: Float,
    x1: Float,
    y1: Float,
    moonX: Float,
    moonY: Float,
    exclusionRadiusNorm: Float = 0.14f,
): Boolean {
    if (!moonX.isFinite() || !moonY.isFinite()) return false
    val vx = x1 - x0
    val vy = y1 - y0
    val lenSq = vx * vx + vy * vy
    val t = if (lenSq <= 0.000001f) {
        0f
    } else {
        (((moonX - x0) * vx + (moonY - y0) * vy) / lenSq).coerceIn(0f, 1f)
    }
    val closestX = x0 + vx * t
    val closestY = y0 + vy * t
    return hypot(closestX - moonX, closestY - moonY) < exclusionRadiusNorm
}

/**
 * Gera uma estrela cadente na metade superior do céu com duração 0.7–1.1s, evitando sempre
 * nascer ou cruzar diretamente sobre o disco da Lua.
 */
internal fun spawnShootingStarAvoidingMoon(
    nowSec: Double,
    moonX: Float,
    moonY: Float,
    moonVisible: Boolean,
    rng: Random = Random.Default,
): ShootingStarState {
    val exclusionRadius = if (moonVisible) 0.15f else 0f
    repeat(16) {
        val fromLeft = rng.nextFloat() > 0.45f
        val startX = if (fromLeft) 0.08f + rng.nextFloat() * 0.46f else 0.46f + rng.nextFloat() * 0.46f
        val startY = 0.04f + rng.nextFloat() * 0.26f
        val angleDeg = if (fromLeft) 18f + rng.nextFloat() * 22f else 140f + rng.nextFloat() * 22f
        val angleRad = angleDeg * (PI / 180.0)
        val dist = 0.18f + rng.nextFloat() * 0.18f
        val dx = (cos(angleRad) * dist).toFloat()
        val dy = (sin(angleRad) * dist * 1.30).toFloat()
        val endX = startX + dx
        val endY = startY + dy
        if (!moonVisible || !doesSegmentIntersectMoonZone(startX, startY, endX, endY, moonX, moonY, exclusionRadius)) {
            return ShootingStarState(
                startX = startX,
                startY = startY,
                dx = dx,
                dy = dy,
                tailFraction = 0.34f + rng.nextFloat() * 0.18f,
                startTimeSec = nowSec,
                durationSec = 0.70f + rng.nextFloat() * 0.40f,
                peakAlpha = 0.84f + rng.nextFloat() * 0.16f,
            )
        }
    }
    // Fallback garantido no quadrante oposto à Lua
    val safeStartX = if (moonX > 0.5f) 0.12f else 0.78f
    val safeDx = if (moonX > 0.5f) 0.18f else -0.18f
    return ShootingStarState(
        startX = safeStartX,
        startY = 0.08f,
        dx = safeDx,
        dy = 0.12f,
        tailFraction = 0.38f,
        startTimeSec = nowSec,
        durationSec = 0.85f,
        peakAlpha = 0.90f,
    )
}

/**
 * Desenha um gradiente vertical ou diagonal com `isDither = true` (anti-banding 4K TV),
 * reutilizando [ditherPaint] e o `LinearGradient` em cache via [scratch] (zero alocações/frame).
 */
internal fun DrawScope.drawDitheredLinearTint(
    topColor: Color,
    bottomColor: Color,
    alpha: Float,
    diagonal: Boolean,
    ditherPaint: Paint,
    scratch: WeatherDrawScratch? = null,
) {
    val clamped = alpha.coerceIn(0f, 1f)
    if (clamped <= 0.004f || size.width <= 0f || size.height <= 0f) return
    drawIntoCanvas { canvas ->
        ditherPaint.reset()
        ditherPaint.isAntiAlias = true
        ditherPaint.isDither = true
        val topArgb = topColor.copy(alpha = clamped * 0.92f).toArgb()
        val bottomArgb = bottomColor.copy(alpha = clamped).toArgb()
        ditherPaint.shader = if (scratch != null) {
            scratch.getDitheredTintShader(
                topArgb = topArgb,
                bottomArgb = bottomArgb,
                diagonal = diagonal,
                width = size.width,
                height = size.height,
            )
        } else {
            LinearGradient(
                0f,
                0f,
                if (diagonal) size.width * 0.65f else 0f,
                size.height,
                topArgb,
                bottomArgb,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, ditherPaint)
        ditherPaint.shader = null
    }
}

internal const val CONVEYOR_PANE_WIDTH_FACTOR = 1.6f
internal const val CONVEYOR_OVERLAP_FRACTION = 0.5f * (CONVEYOR_PANE_WIDTH_FACTOR - 1.0f) / CONVEYOR_PANE_WIDTH_FACTOR // 0.1875f

internal data class ConveyorPaneGeometry(
    val paneWidthPx: Float,
    val travelDistancePx: Float,
    val leftPx: Float,
    val rightPx: Float,
    val phase: Float,
)

/**
 * Calcula a fase normalizada `[0, 1)` de uma camada periódica a partir de um acumulador
 * monotónico em `Double` (sem perda de precisão nem módulo global fixo após 24h+ na TV).
 */
internal fun computePeriodicPhase(
    elapsedSeconds: Double,
    periodSeconds: Double,
    phaseOffset: Double = 0.0,
): Float {
    if (periodSeconds <= 0.0) return 0f
    val wrapped = (((elapsedSeconds / periodSeconds) + phaseOffset) % 1.0 + 1.0) % 1.0
    return wrapped.toFloat()
}

/**
 * Calcula a geometria de uma folha da esteira contínua com `P = 1.6 * W` e `D = W + P`:
 * - Em `phase = 0f`: ocupa `[-P, 0]` (100% fora do ecrã à esquerda);
 * - Em `phase = 1f`: ocupa `[W, W + P]` (100% fora do ecrã à direita).
 * Assim, o wrap `0.9999f -> 0.0000f` acontece sempre fora do ecrã.
 */
internal fun computeConveyorPaneGeometry(
    viewportWidthPx: Float,
    phase: Float,
    paneWidthFactor: Float = CONVEYOR_PANE_WIDTH_FACTOR,
): ConveyorPaneGeometry {
    val safeW = viewportWidthPx.coerceAtLeast(1f)
    val safeFactor = paneWidthFactor.coerceAtLeast(1.5f)
    val paneW = safeW * safeFactor
    val travelD = safeW + paneW
    val clampedPhase = phase.coerceIn(0f, 1f)
    val leftX = -paneW + clampedPhase * travelD
    return ConveyorPaneGeometry(
        paneWidthPx = paneW,
        travelDistancePx = travelD,
        leftPx = leftX,
        rightPx = leftX + paneW,
        phase = clampedPhase,
    )
}

/**
 * Desenha uma placa fotográfica (nuvens ou neblina) em **esteira contínua unidirecional**
 * (*dual-pass feathered conveyor*, esquerda → direita, zero vai-e-vem) com `BlendMode.SrcOver`.
 * - Duas folhas `P = 1.6 * W` desfasadas em `0.5` percorrem `D = W + P`, garantindo wrap 100%
 *   fora do ecrã e cobertura contínua sem buracos nem saltos.
 * - No modo **Estático (`isAnimated == false`)**, desenha a 100% da largura sem falhas laterais.
 * - Opcionalmente aplica [rightSideMask] (Aguaceiros: aberta à esquerda, cortina à direita).
 * - Quando [scratch] é fornecido, reutiliza `ColorFilter`, `PorterDuffXfermode` e máscaras
 *   `LinearGradient` unitárias via `setLocalMatrix` (zero alocações por frame).
 */
internal fun DrawScope.drawConveyorWeatherPlate(
    bitmap: ImageBitmap,
    alpha: Float,
    tintColor: Color,
    durationSec: Float,
    timeSec: Double,
    isAnimated: Boolean,
    paneBAlphaMultiplier: Float = 1f,
    rightSideMask: Boolean = false,
    maskPaint: Paint,
    layerPaint: Paint,
    tintSlot: TintFilterSlot = TintFilterSlot.UPPER_CLOUDS,
    scratch: WeatherDrawScratch? = null,
    preFeatheredBitmap: ImageBitmap? = null,
    skipSaveLayerRightMask: Boolean = false,
) {
    val clampedAlpha = alpha.coerceIn(0f, 1f)
    if (clampedAlpha <= 0.004f || size.width <= 0f || size.height <= 0f) return
    val colorFilter = if (tintColor != Color.White) {
        scratch?.getModulateColorFilter(tintSlot, tintColor)
            ?: ColorFilter.tint(tintColor, BlendMode.Modulate)
    } else {
        null
    }
    val nativeColorFilter = if (tintColor != Color.White) {
        scratch?.getNativeMultiplyColorFilter(tintSlot, tintColor)
            ?: PorterDuffColorFilter(tintColor.toArgb(), PorterDuff.Mode.MULTIPLY)
    } else {
        null
    }

    val drawBlock: DrawScope.() -> Unit = {
        if (!isAnimated || durationSec <= 0.5f) {
            drawFullBleedPlate(
                bitmap = bitmap,
                alpha = clampedAlpha,
                colorFilter = colorFilter,
                blendMode = BlendMode.SrcOver,
            )
        } else {
            val paneH = ceil(size.height * 1.04f).toInt().coerceAtLeast(1)
            val top = ((size.height - paneH) * 0.5f).roundToInt()

            val progressA = computePeriodicPhase(
                elapsedSeconds = timeSec,
                periodSeconds = durationSec.toDouble(),
                phaseOffset = 0.0,
            )
            val progressB = computePeriodicPhase(
                elapsedSeconds = timeSec,
                periodSeconds = durationSec.toDouble(),
                phaseOffset = 0.5,
            )
            val geomA = computeConveyorPaneGeometry(size.width, progressA)
            val geomB = computeConveyorPaneGeometry(size.width, progressB)
            val paneW = ceil(geomA.paneWidthPx).toInt().coerceAtLeast(1)

            if (preFeatheredBitmap != null) {
                drawPreFeatheredConveyorPane(
                    bitmap = preFeatheredBitmap,
                    left = geomA.leftPx.roundToInt(),
                    top = top,
                    paneW = paneW,
                    paneH = paneH,
                    alpha = clampedAlpha,
                    colorFilter = colorFilter,
                )
                val paneBAlpha = (clampedAlpha * paneBAlphaMultiplier).coerceIn(0f, 1f)
                if (paneBAlpha > 0.004f) {
                    drawPreFeatheredConveyorPane(
                        bitmap = preFeatheredBitmap,
                        left = geomB.leftPx.roundToInt(),
                        top = top,
                        paneW = paneW,
                        paneH = paneH,
                        alpha = paneBAlpha,
                        colorFilter = colorFilter,
                    )
                }
            } else {
                drawFeatheredConveyorPane(
                    bitmap = bitmap,
                    left = geomA.leftPx.roundToInt(),
                    top = top,
                    paneW = paneW,
                    paneH = paneH,
                    alpha = clampedAlpha,
                    colorFilter = colorFilter,
                    nativeColorFilter = nativeColorFilter,
                    maskPaint = maskPaint,
                    tintSlot = tintSlot,
                    scratch = scratch,
                )
                val paneBAlpha = (clampedAlpha * paneBAlphaMultiplier).coerceIn(0f, 1f)
                if (paneBAlpha > 0.004f) {
                    drawFeatheredConveyorPane(
                        bitmap = bitmap,
                        left = geomB.leftPx.roundToInt(),
                        top = top,
                        paneW = paneW,
                        paneH = paneH,
                        alpha = paneBAlpha,
                        colorFilter = colorFilter,
                        nativeColorFilter = nativeColorFilter,
                        maskPaint = maskPaint,
                        tintSlot = tintSlot,
                        scratch = scratch,
                    )
                }
            }
        }
    }

    if (!rightSideMask || skipSaveLayerRightMask) {
        drawBlock()
        return
    }

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        layerPaint.reset()
        val saveCount = native.saveLayer(0f, 0f, size.width, size.height, layerPaint)
        drawBlock()
        maskPaint.reset()
        maskPaint.isAntiAlias = true
        maskPaint.isDither = true
        maskPaint.xfermode = scratch?.dstInXfermode ?: PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        maskPaint.shader = if (scratch != null) {
            scratch.getTransformedCloudRightMaskShader(size.width)
        } else {
            LinearGradient(
                0f,
                0f,
                size.width,
                0f,
                CLOUD_RIGHT_MASK_COLORS,
                CLOUD_RIGHT_MASK_STOPS,
                Shader.TileMode.CLAMP,
            )
        }
        native.drawRect(0f, 0f, size.width, size.height, maskPaint)
        maskPaint.shader = null
        maskPaint.xfermode = null
        native.restoreToCount(saveCount)
    }
}

private fun DrawScope.drawPreFeatheredConveyorPane(
    bitmap: ImageBitmap,
    left: Int,
    top: Int,
    paneW: Int,
    paneH: Int,
    alpha: Float,
    colorFilter: ColorFilter?,
) {
    val leftF = left.toFloat()
    val rightF = (left + paneW).toFloat()
    val visLeft = max(0f, leftF)
    val visRight = minOf(size.width, rightF)
    if (visRight <= visLeft || alpha <= 0.004f || paneW <= 0 || paneH <= 0) return

    val bw = bitmap.width
    val bh = bitmap.height
    val u0 = ((visLeft - leftF) / paneW.toFloat()).coerceIn(0f, 1f)
    val u1 = ((visRight - leftF) / paneW.toFloat()).coerceIn(0f, 1f)
    val srcX = (u0 * bw).roundToInt().coerceIn(0, (bw - 1).coerceAtLeast(0))
    val srcEndX = (u1 * bw).roundToInt().coerceIn(srcX + 1, bw)

    drawImage(
        image = bitmap,
        srcOffset = IntOffset(srcX, 0),
        srcSize = IntSize((srcEndX - srcX).coerceAtLeast(1), bh),
        dstOffset = IntOffset(visLeft.roundToInt(), top),
        dstSize = IntSize((visRight - visLeft).roundToInt().coerceAtLeast(1), paneH),
        alpha = alpha.coerceIn(0f, 1f),
        colorFilter = colorFilter,
        blendMode = BlendMode.SrcOver,
        filterQuality = FilterQuality.Low,
    )
}

private fun DrawScope.drawFeatheredConveyorPane(
    bitmap: ImageBitmap,
    left: Int,
    top: Int,
    paneW: Int,
    paneH: Int,
    alpha: Float,
    colorFilter: ColorFilter?,
    nativeColorFilter: PorterDuffColorFilter?,
    maskPaint: Paint,
    tintSlot: TintFilterSlot,
    scratch: WeatherDrawScratch? = null,
) {
    val leftF = left.toFloat()
    val rightF = (left + paneW).toFloat()
    if (rightF <= 0f || leftF >= size.width || alpha <= 0.004f) return

    val androidBmp = runCatching { bitmap.asAndroidBitmap() }.getOrNull()
    val bw = androidBmp?.width?.toFloat()?.coerceAtLeast(1f) ?: bitmap.width.toFloat().coerceAtLeast(1f)
    val bh = androidBmp?.height?.toFloat()?.coerceAtLeast(1f) ?: bitmap.height.toFloat().coerceAtLeast(1f)
    val composeShader = if (androidBmp != null) {
        scratch?.getFeatheredConveyorShader(tintSlot, androidBmp, bw)
            ?: ComposeShader(
                BitmapShader(androidBmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP),
                LinearGradient(0f, 0f, bw, 0f, CONVEYOR_PANE_MASK_COLORS, CONVEYOR_PANE_MASK_STOPS, Shader.TileMode.CLAMP),
                PorterDuff.Mode.DST_IN,
            )
    } else {
        null
    }

    if (composeShader == null) {
        drawImage(
            image = bitmap,
            dstOffset = IntOffset(left, top),
            dstSize = IntSize(paneW, paneH),
            alpha = alpha,
            colorFilter = colorFilter,
            blendMode = BlendMode.SrcOver,
            filterQuality = FilterQuality.Low,
        )
        return
    }

    // Zero saveLayer: aplica a máscara lateral suave diretamente via ComposeShader(BitmapShader, LinearGradient, DST_IN)
    // no espaço nativo do bitmap (transformação por canvas.translate/scale evita realloc e setLocalMatrix).
    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        val saveCount = native.save()
        native.clipRect(max(0f, leftF), 0f, minOf(size.width, rightF), size.height)
        native.translate(leftF, top.toFloat())
        native.scale(paneW.toFloat() / bw, paneH.toFloat() / bh)
        maskPaint.reset()
        maskPaint.isAntiAlias = true
        maskPaint.isDither = true
        maskPaint.isFilterBitmap = true
        maskPaint.shader = composeShader
        maskPaint.colorFilter = nativeColorFilter
        maskPaint.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)
        native.drawRect(0f, 0f, bw, bh, maskPaint)
        maskPaint.shader = null
        maskPaint.colorFilter = null
        native.restoreToCount(saveCount)
    }
}

/**
 * Desenha um sprite circular (Sol ou Lua) com máscara radial suave (`DST_IN`, `isDither = true`)
 * via `ComposeShader` pré-alocado (zero `saveLayer`, zero alocações por frame), mantendo o corte
 * suave sem bordas quadradas ao compor com `Screen`.
 */
internal fun DrawScope.drawCircularMaskedCelestialSprite(
    bitmap: ImageBitmap,
    center: Offset,
    sidePx: Float,
    alpha: Float,
    isMoon: Boolean,
    colorFilter: ColorFilter? = null,
    nativeColorFilter: PorterDuffColorFilter? = null,
    maskPaint: Paint,
    layerPaint: Paint,
    maskSlot: CelestialMaskSlot = if (isMoon) CelestialMaskSlot.MOON else CelestialMaskSlot.SUN_DAY,
    shaderCache: SolarCoronaShaderCache? = null,
) {
    val clamped = alpha.coerceIn(0f, 1f)
    if (clamped <= 0.004f || sidePx < 4f) return
    val half = sidePx * 0.5f
    val leftF = center.x - half
    val topF = center.y - half
    val androidBmp = runCatching { bitmap.asAndroidBitmap() }.getOrNull()
    val bw = androidBmp?.width?.toFloat()?.coerceAtLeast(1f) ?: bitmap.width.toFloat().coerceAtLeast(1f)
    val bh = androidBmp?.height?.toFloat()?.coerceAtLeast(1f) ?: bitmap.height.toFloat().coerceAtLeast(1f)

    val composeShader = if (androidBmp != null) {
        shaderCache?.getMaskedSpriteComposeShader(maskSlot, androidBmp, bw, bh, isMoon)
            ?: run {
                val stops = if (isMoon) MOON_SPRITE_MASK_STOPS else SUN_SPRITE_MASK_STOPS
                val colors = if (isMoon) MOON_SPRITE_MASK_COLORS else SUN_SPRITE_MASK_COLORS
                ComposeShader(
                    BitmapShader(androidBmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP),
                    RadialGradient(bw * 0.5f, bh * 0.5f, max(bw, bh) * 0.5f, colors, stops, Shader.TileMode.CLAMP),
                    PorterDuff.Mode.DST_IN,
                )
            }
    } else {
        null
    }

    if (composeShader == null) {
        drawImage(
            image = bitmap,
            dstOffset = IntOffset(leftF.roundToInt(), topF.roundToInt()),
            dstSize = IntSize(sidePx.roundToInt().coerceAtLeast(1), sidePx.roundToInt().coerceAtLeast(1)),
            alpha = clamped,
            colorFilter = colorFilter,
            blendMode = BlendMode.Screen,
            filterQuality = FilterQuality.Low,
        )
        return
    }

    // Zero saveLayer: aplica a máscara radial DST_IN diretamente no passe Screen.
    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        val saveCount = native.save()
        native.translate(leftF, topF)
        native.scale(sidePx / bw, sidePx / bh)
        maskPaint.reset()
        maskPaint.isAntiAlias = true
        maskPaint.isDither = true
        maskPaint.isFilterBitmap = true
        maskPaint.xfermode = shaderCache?.screenXfermode ?: PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        maskPaint.shader = composeShader
        maskPaint.colorFilter = nativeColorFilter
        maskPaint.alpha = (clamped * 255f).roundToInt().coerceIn(0, 255)
        native.drawRect(0f, 0f, bw, bh, maskPaint)
        maskPaint.shader = null
        maskPaint.colorFilter = null
        maskPaint.xfermode = null
        native.restoreToCount(saveCount)
    }
}

/**
 * Desenha partículas pré-alocadas de granizo (`THUNDERSTORM_HAIL`) em 2 profundidades, com
 * pequenos grãos/traços curtos branco-prateado/azulado translúcidos (zero alocações no `onDraw`).
 * Funciona tanto em `Animado` (queda inclinada rápida e seca) como em `Estático` (distribuição limpa).
 */
internal fun DrawScope.drawPreallocatedHail(
    particles: List<HailParticle>,
    farAlpha: Float,
    nearAlpha: Float,
    phaseMultiplier: Float,
    reactiveFlashBoost: Float,
    timeSec: Double,
    isAnimated: Boolean,
) {
    val effectiveFar = (farAlpha * phaseMultiplier).coerceIn(0f, 1f)
    val effectiveNear = (nearAlpha * phaseMultiplier).coerceIn(0f, 1f)
    if (effectiveFar <= 0.005f && effectiveNear <= 0.005f) return

    val w = size.width
    val h = size.height
    val scaleH = (h / 1080f).coerceAtLeast(0.55f)
    val flashMult = 1f + reactiveFlashBoost.coerceIn(0f, 0.25f) * 1.4f
    val slopeX = -0.249f // tan(-14°)

    for (i in particles.indices) {
        val p = particles[i]
        val layerAlpha = if (p.isNear) effectiveNear else effectiveFar
        if (layerAlpha <= 0.005f) continue

        val speedY = ((if (p.isNear) 0.92f else 0.64f) * p.speedScale).toDouble()
        val rawY = if (isAnimated) {
            ((((p.yNorm.toDouble() + timeSec * speedY) % 1.0) + 1.0) % 1.0).toFloat()
        } else {
            p.yNorm
        }
        val rawX = if (isAnimated) {
            val drift = timeSec * speedY * slopeX.toDouble() * (h.toDouble() / max(1.0, w.toDouble()))
            ((((p.xNorm.toDouble() + drift) % 1.0) + 1.0) % 1.0).toFloat()
        } else {
            p.xNorm
        }

        val px = rawX * w
        val py = rawY * h
        val streak = p.streakPx * scaleH
        val rad = p.radiusPx * scaleH
        val alpha = (p.alpha * layerAlpha * flashMult).coerceIn(0f, 0.88f)
        if (alpha <= 0.02f) continue

        val tailX = px - streak * slopeX
        val tailY = py - streak

        drawLine(
            color = Color(0xFFCFE8FA).copy(alpha = alpha * 0.54f),
            start = Offset(tailX, tailY),
            end = Offset(px, py),
            strokeWidth = rad * 1.15f,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = Color(0xFFE4F2FF).copy(alpha = alpha * 0.90f),
            radius = rad,
            center = Offset(px, py),
        )
    }
}

/**
 * Desenha uma estrela cadente ativa com núcleo branco-prateado nítido e cauda linear suave.
 */
internal fun DrawScope.drawActiveShootingStar(
    meteor: ShootingStarState,
    timeSec: Double,
    starVisibility: Float,
) {
    val u = ((timeSec - meteor.startTimeSec) / meteor.durationSec.toDouble()).toFloat()
    if (u < 0f || u >= 1f) return
    val headU = u.coerceIn(0f, 1f)
    val tailU = (headU - meteor.tailFraction).coerceAtLeast(0f)
    val fade = if (u < 0.16f) u / 0.16f else (1f - u) / 0.84f
    val alpha = (fade.coerceAtLeast(0f) * meteor.peakAlpha * (starVisibility * 1.18f).coerceAtMost(1f))
        .coerceIn(0f, 1f)
    if (alpha <= 0.01f) return

    val w = size.width
    val h = size.height
    val scale = (h / 1080f).coerceAtLeast(0.6f)
    val hx = (meteor.startX + meteor.dx * headU) * w
    val hy = (meteor.startY + meteor.dy * headU) * h
    val tx = (meteor.startX + meteor.dx * tailU) * w
    val ty = (meteor.startY + meteor.dy * tailU) * h

    drawLine(
        brush = androidx.compose.ui.graphics.Brush.linearGradient(
            0.00f to Color(0xFFD6EAFF).copy(alpha = 0f),
            0.55f to Color(0xFFE2F0FF).copy(alpha = alpha * 0.42f),
            0.88f to Color(0xFFF4FAFF).copy(alpha = alpha * 0.86f),
            1.00f to Color.White.copy(alpha = alpha),
            start = Offset(tx, ty),
            end = Offset(hx, hy),
        ),
        start = Offset(tx, ty),
        end = Offset(hx, hy),
        strokeWidth = 1.9f * scale,
        cap = StrokeCap.Round,
    )
    drawCircle(
        color = Color(0xFFE0F0FF).copy(alpha = alpha * 0.35f),
        radius = 3.8f * scale,
        center = Offset(hx, hy),
    )
    drawCircle(
        color = Color.White.copy(alpha = alpha),
        radius = 1.7f * scale,
        center = Offset(hx, hy),
    )
}

/**
 * Escala unificada do Sol (a mesma usada na Home e no `PureGDreamService`):
 * disco grande e luminoso de dia (360 px), hora dourada (520 px) e núcleo incandescente (40 px).
 */
internal const val SUN_DAY_BASE_SIDE_PX = 360f
internal const val SUN_GOLDEN_BASE_SIDE_PX = 520f
internal const val SUN_CORE_BASE_RADIUS_PX = 40f
internal const val SUN_DAY_SPRITE_ALPHA = 1.0f
internal const val SUN_GOLDEN_SPRITE_ALPHA = 1.0f

/** Períodos lentos e dessincronizados da dupla corona DSLR (apenas `Animado > 2 GB`). */
internal const val SUN_INNER_CORONA_PERIOD_SEC = 10.2f
internal const val SUN_OUTER_CORONA_PERIOD_SEC = 16.2f
internal const val SUN_INNER_CORONA_BASE_RADIUS_PX = 235f
internal const val SUN_OUTER_CORONA_BASE_RADIUS_PX = 380f

/** Fatores partilhados da escala solar entre Home (`MinimalSkyWallpaperLayer`) e DreamService. */
internal fun resolveSunDiscScale(elevationNorm: Float): Float = 1.14f - elevationNorm * 0.24f

internal fun resolveSunCoreScale(elevationNorm: Float): Float = 1.18f - elevationNorm * 0.26f

internal fun resolveSunHaloRadiusPx(refScale: Float, elevationNorm: Float): Float =
    SUN_OUTER_CORONA_BASE_RADIUS_PX * refScale * (1.28f - elevationNorm * 0.34f)

/** Paragens exponenciais DSLR suaves (0..1) usadas nas duas coronas concêntricas. */
internal val SUN_CORONA_EXPONENTIAL_STOPS: List<Float> = listOf(0.00f, 0.15f, 0.35f, 0.62f, 1.00f)
internal val SUN_CORONA_EXPONENTIAL_ALPHAS: List<Float> = listOf(1.00f, 0.55f, 0.22f, 0.06f, 0.00f)

private val SUN_CORONA_STOPS_ARRAY = floatArrayOf(0.00f, 0.15f, 0.35f, 0.62f, 1.00f)
private val SUN_CORONA_ALPHA_BYTES = intArrayOf(255, 140, 56, 15, 0)
private val SUN_CORE_STOPS_ARRAY = floatArrayOf(0.00f, 0.20f, 0.42f, 0.68f, 1.00f)

// Paragens em unidades de `half` (= sidePx * 0.5f): o limbo lunar (389/512 ≈ 0.76) fica
// totalmente opaco até 0.80 e o corte suave fecha em 0.98 antes da borda do quadrado (1.0).
internal val MOON_SPRITE_MASK_STOPS = floatArrayOf(0.00f, 0.80f, 0.90f, 0.98f)
internal val MOON_SPRITE_MASK_COLORS = intArrayOf(
    0xFF000000.toInt(),
    0xFF000000.toInt(),
    0x9E000000.toInt(), // alpha 158
    0x00000000,
)

// Máscara circular suave que preserva todo o disco/glow solar (até 0.80 do raio) e dissolve
// apenas os cantos exteriores do sprite (`0.94 → 0.995`), mantendo paridade com o DreamService.
private val SUN_SPRITE_MASK_STOPS = floatArrayOf(0.00f, 0.80f, 0.94f, 0.995f)
private val SUN_SPRITE_MASK_COLORS = intArrayOf(
    0xFF000000.toInt(),
    0xFF000000.toInt(),
    0x99000000.toInt(), // alpha 153
    0x00000000,
)

internal enum class CelestialMaskSlot {
    SUN_DAY,
    SUN_GOLDEN,
    MOON,
}

/**
 * Estado da respiração atmosférica dessincronizada das duas coronas solares circulares.
 * No perfil `Estático (<= 2 GB)` permanece 100% parado (`1.0f`, calor neutro `0.5f`).
 */
internal data class SolarAtmospherePulseState(
    val innerScale: Float,
    val innerAlphaMult: Float,
    val outerScale: Float,
    val outerAlphaMult: Float,
    val outerWarmth: Float,
)

internal fun resolveSolarAtmospherePulse(
    timeSec: Double,
    isAnimated: Boolean,
): SolarAtmospherePulseState {
    if (!isAnimated) {
        return SolarAtmospherePulseState(
            innerScale = 1.00f,
            innerAlphaMult = 1.00f,
            outerScale = 1.00f,
            outerAlphaMult = 1.00f,
            outerWarmth = 0.50f,
        )
    }
    val twoPi = 2.0 * PI
    val innerPhase = ((timeSec / SUN_INNER_CORONA_PERIOD_SEC.toDouble()) % 1.0 + 1.0) % 1.0
    val outerPhase = ((timeSec / SUN_OUTER_CORONA_PERIOD_SEC.toDouble()) % 1.0 + 1.0) % 1.0
    val pulseInner = sin(twoPi * innerPhase).toFloat()
    val pulseOuter = sin(twoPi * outerPhase + 1.85).toFloat()
    val warmWave = (0.5 + 0.5 * sin(twoPi * outerPhase + 0.45)).toFloat()
    return SolarAtmospherePulseState(
        innerScale = 1.01f + 0.04f * pulseInner,
        innerAlphaMult = 1.00f + 0.10f * pulseInner,
        outerScale = 1.00f + 0.045f * pulseOuter,
        outerAlphaMult = 1.00f + 0.12f * pulseOuter,
        outerWarmth = warmWave.coerceIn(0f, 1f),
    )
}

internal fun resolveSolarAtmospherePulse(
    timeSec: Float,
    isAnimated: Boolean,
): SolarAtmospherePulseState = resolveSolarAtmospherePulse(
    timeSec = timeSec.toDouble(),
    isAnimated = isAnimated,
)

/**
 * Cache pré-alocado de `RadialGradient` unitários (corona interior, difusão exterior com variação
 * subtil de calor, núcleo incandescente e máscaras `DST_IN`) para garantir zero alocações por
 * frame em `onDraw` e `isDither = true` consistente na TV.
 */
internal class SolarCoronaShaderCache {
    val screenXfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
    val dstInXfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)

    private val localMatrix = AndroidMatrix()
    private val coronaColors = IntArray(SUN_CORONA_STOPS_ARRAY.size)
    private val coreColors = IntArray(SUN_CORE_STOPS_ARRAY.size)

    private var innerBaseArgb: Int = 0
    private var innerShader: RadialGradient? = null

    private var outerBaseArgb: Int = 0
    private var outerWarmArgb: Int = 0
    private val outerShaders = arrayOfNulls<RadialGradient>(WARMTH_STEPS + 1)

    private val coreShaders = arrayOfNulls<RadialGradient>(WARMTH_STEPS + 1)

    private var sunDayMaskShader: RadialGradient? = null
    private var sunGoldenMaskShader: RadialGradient? = null
    private var moonMaskShader: RadialGradient? = null

    private val spriteBitmapRefs = arrayOfNulls<WeakReference<Bitmap>>(CelestialMaskSlot.entries.size)
    private val spriteComposeShaders = arrayOfNulls<ComposeShader>(CelestialMaskSlot.entries.size)

    fun getMaskedSpriteComposeShader(
        slot: CelestialMaskSlot,
        bitmap: Bitmap,
        bw: Float,
        bh: Float,
        isMoon: Boolean,
    ): ComposeShader {
        val idx = slot.ordinal
        val existing = spriteComposeShaders[idx]
        if (existing != null && spriteBitmapRefs[idx]?.get() === bitmap) {
            return existing
        }
        val stops = if (isMoon) MOON_SPRITE_MASK_STOPS else SUN_SPRITE_MASK_STOPS
        val colors = if (isMoon) MOON_SPRITE_MASK_COLORS else SUN_SPRITE_MASK_COLORS
        val created = ComposeShader(
            BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP),
            RadialGradient(bw * 0.5f, bh * 0.5f, max(bw, bh) * 0.5f, colors, stops, Shader.TileMode.CLAMP),
            PorterDuff.Mode.DST_IN,
        )
        spriteBitmapRefs[idx] = WeakReference(bitmap)
        spriteComposeShaders[idx] = created
        return created
    }

    fun clearBitmapShaders() {
        spriteBitmapRefs.fill(null)
        spriteComposeShaders.fill(null)
    }

    fun getTransformedInnerCoronaShader(
        color: Color,
        centerX: Float,
        centerY: Float,
        radius: Float,
    ): RadialGradient {
        val rgb = color.toArgb() and 0x00FFFFFF
        var shader = innerShader
        if (shader == null || innerBaseArgb != rgb) {
            fillExponentialColors(rgb)
            shader = RadialGradient(0f, 0f, 1f, coronaColors, SUN_CORONA_STOPS_ARRAY, Shader.TileMode.CLAMP)
            innerBaseArgb = rgb
            innerShader = shader
        }
        applyTransform(shader, centerX, centerY, radius)
        return shader
    }

    fun getTransformedOuterCoronaShader(
        baseColor: Color,
        warmColor: Color,
        warmthFactor: Float,
        centerX: Float,
        centerY: Float,
        radius: Float,
    ): RadialGradient {
        val baseRgb = baseColor.toArgb() and 0x00FFFFFF
        val warmRgb = warmColor.toArgb() and 0x00FFFFFF
        if (outerBaseArgb != baseRgb || outerWarmArgb != warmRgb) {
            outerBaseArgb = baseRgb
            outerWarmArgb = warmRgb
            outerShaders.fill(null)
        }
        val step = (warmthFactor.coerceIn(0f, 1f) * WARMTH_STEPS).roundToInt().coerceIn(0, WARMTH_STEPS)
        var shader = outerShaders[step]
        if (shader == null) {
            val blendT = (step.toFloat() / WARMTH_STEPS) * 0.65f
            val rgb = lerpRgb(baseRgb, warmRgb, blendT)
            fillExponentialColors(rgb)
            shader = RadialGradient(0f, 0f, 1f, coronaColors, SUN_CORONA_STOPS_ARRAY, Shader.TileMode.CLAMP)
            outerShaders[step] = shader
        }
        applyTransform(shader, centerX, centerY, radius)
        return shader
    }

    fun getTransformedCoreShader(
        goldenWeight: Float,
        centerX: Float,
        centerY: Float,
        radius: Float,
    ): RadialGradient {
        val step = (goldenWeight.coerceIn(0f, 1f) * WARMTH_STEPS).roundToInt().coerceIn(0, WARMTH_STEPS)
        var shader = coreShaders[step]
        if (shader == null) {
            val gw = step.toFloat() / WARMTH_STEPS
            val midR = (248f + gw * 7f).roundToInt().coerceIn(0, 255)
            val midG = (252f - gw * 22f).roundToInt().coerceIn(0, 255)
            val midB = (255f - gw * 95f).roundToInt().coerceIn(0, 255)
            val edgeR = (225f + gw * 30f).roundToInt().coerceIn(0, 255)
            val edgeG = (244f - gw * 56f).roundToInt().coerceIn(0, 255)
            val edgeB = (255f - gw * 165f).roundToInt().coerceIn(0, 255)
            coreColors[0] = android.graphics.Color.WHITE
            coreColors[1] = android.graphics.Color.argb(194, midR, midG, midB)
            coreColors[2] = android.graphics.Color.argb(92, edgeR, edgeG, edgeB)
            coreColors[3] = android.graphics.Color.argb(26, edgeR, edgeG, edgeB)
            coreColors[4] = android.graphics.Color.argb(0, edgeR, edgeG, edgeB)
            shader = RadialGradient(0f, 0f, 1f, coreColors, SUN_CORE_STOPS_ARRAY, Shader.TileMode.CLAMP)
            coreShaders[step] = shader
        }
        applyTransform(shader, centerX, centerY, radius)
        return shader
    }

    fun getTransformedMaskShader(
        slot: CelestialMaskSlot,
        centerX: Float,
        centerY: Float,
        halfSize: Float,
    ): RadialGradient {
        val shader = when (slot) {
            CelestialMaskSlot.SUN_DAY -> sunDayMaskShader ?: RadialGradient(
                0f,
                0f,
                1f,
                SUN_SPRITE_MASK_COLORS,
                SUN_SPRITE_MASK_STOPS,
                Shader.TileMode.CLAMP,
            ).also { sunDayMaskShader = it }
            CelestialMaskSlot.SUN_GOLDEN -> sunGoldenMaskShader ?: RadialGradient(
                0f,
                0f,
                1f,
                SUN_SPRITE_MASK_COLORS,
                SUN_SPRITE_MASK_STOPS,
                Shader.TileMode.CLAMP,
            ).also { sunGoldenMaskShader = it }
            CelestialMaskSlot.MOON -> moonMaskShader ?: RadialGradient(
                0f,
                0f,
                1f,
                MOON_SPRITE_MASK_COLORS,
                MOON_SPRITE_MASK_STOPS,
                Shader.TileMode.CLAMP,
            ).also { moonMaskShader = it }
        }
        applyTransform(shader, centerX, centerY, halfSize)
        return shader
    }

    private fun fillExponentialColors(rgb: Int) {
        val r = (rgb shr 16) and 0xFF
        val g = (rgb shr 8) and 0xFF
        val b = rgb and 0xFF
        for (i in SUN_CORONA_ALPHA_BYTES.indices) {
            coronaColors[i] = android.graphics.Color.argb(SUN_CORONA_ALPHA_BYTES[i], r, g, b)
        }
    }

    private fun applyTransform(shader: RadialGradient, centerX: Float, centerY: Float, radius: Float) {
        localMatrix.setScale(radius, radius)
        localMatrix.postTranslate(centerX, centerY)
        shader.setLocalMatrix(localMatrix)
    }

    private fun lerpRgb(a: Int, b: Int, t: Float): Int {
        val ar = (a shr 16) and 0xFF
        val ag = (a shr 8) and 0xFF
        val ab = a and 0xFF
        val br = (b shr 16) and 0xFF
        val bg = (b shr 8) and 0xFF
        val bb = b and 0xFF
        val r = (ar + (br - ar) * t).roundToInt().coerceIn(0, 255)
        val g = (ag + (bg - ag) * t).roundToInt().coerceIn(0, 255)
        val bl = (ab + (bb - ab) * t).roundToInt().coerceIn(0, 255)
        return (r shl 16) or (g shl 8) or bl
    }

    private companion object {
        const val WARMTH_STEPS = 16
    }
}

/**
 * Desenha uma corona atmosférica puramente circular com decaimento exponencial DSLR,
 * `isDither = true` e `BlendMode.Screen` (zero arestas, zero alocações por frame).
 */
internal fun DrawScope.drawDitheredSolarCorona(
    center: Offset,
    radius: Float,
    alpha: Float,
    shader: RadialGradient,
    screenXfermode: PorterDuffXfermode,
    ditherPaint: Paint,
) {
    val clamped = alpha.coerceIn(0f, 1f)
    if (clamped <= 0.004f || radius <= 0.5f) return
    drawIntoCanvas { canvas ->
        ditherPaint.reset()
        ditherPaint.isAntiAlias = true
        ditherPaint.isDither = true
        ditherPaint.xfermode = screenXfermode
        ditherPaint.shader = shader
        ditherPaint.alpha = (clamped * 255f).roundToInt().coerceIn(0, 255)
        canvas.nativeCanvas.drawCircle(center.x, center.y, radius, ditherPaint)
        ditherPaint.shader = null
        ditherPaint.xfermode = null
    }
}

private val CLOUD_RIGHT_MASK_STOPS = floatArrayOf(0f, 0.46f, 1f)
private val CLOUD_RIGHT_MASK_COLORS = intArrayOf(
    0x2E000000,         // alpha 46
    0xF5000000.toInt(), // alpha 245
    0xFF000000.toInt(), // alpha 255
)
private val RAIN_RIGHT_MASK_STOPS = floatArrayOf(0f, 0.50f, 1f)
private val RAIN_RIGHT_MASK_COLORS = intArrayOf(
    0x28000000,         // alpha 40
    0xEB000000.toInt(), // alpha 235
    0xF8000000.toInt(), // alpha 248
)
// Zona de sobreposição real para P = 1.6*W e desfasamento 0.5: O/P = 0.3/1.6 = 0.1875
private val CONVEYOR_PANE_MASK_STOPS = floatArrayOf(0f, 0.09375f, 0.1875f, 0.8125f, 0.90625f, 1f)
private val CONVEYOR_PANE_MASK_COLORS = intArrayOf(
    0x00000000,
    0x80000000.toInt(), // alpha 128
    0xFF000000.toInt(),
    0xFF000000.toInt(),
    0x80000000.toInt(), // alpha 128
    0x00000000,
)

private val HORIZON_GLOW_STOPS = floatArrayOf(0.00f, 0.52f, 0.86f)
private val SUN_BREAK_STOPS = floatArrayOf(0.00f, 0.48f, 0.78f)
private val DAWN_EDGE_STOPS = floatArrayOf(0.00f, 0.30f, 0.60f, 0.85f)
private val DAWN_EDGE_COLORS = intArrayOf(
    0xFFFFE4A5.toInt(),
    0x97FFA862.toInt(), // alpha 151 (0.52/0.88)
    0x40FF766C,         // alpha 64 (0.22/0.88)
    0x00FF766C,
)
private val SUNSET_EDGE_STOPS = floatArrayOf(0.00f, 0.32f, 0.62f, 0.86f)
private val SUNSET_EDGE_COLORS = intArrayOf(
    0xFFFFD680.toInt(),
    0x9FFF8042.toInt(), // alpha 159 (0.56/0.90)
    0x44EB4C62,         // alpha 68 (0.24/0.90)
    0x00EB4C62,
)
private val MOON_HALO_STOPS = floatArrayOf(0.00f, 0.28f, 0.54f, 0.68f)
private val MOON_HALO_COLORS = intArrayOf(
    0xFFD2E4FF.toInt(),
    0x7AA5C8F8,         // alpha 122 (0.48)
    0x2478A0E1,         // alpha 36 (0.14)
    0x0078A0E1,
)
private val LIGHTNING_REACTIVE_STOPS = floatArrayOf(0.00f, 0.54f, 0.88f)
private val LIGHTNING_AMBIENT_STOPS = floatArrayOf(0.00f, 0.44f, 0.74f)

internal enum class TintFilterSlot {
    UPPER_CLOUDS,
    STORM_CANOPY,
    LOW_MIST,
    MOON,
}

/**
 * Pool pré-alocado de `Shader`s, `ColorFilter`s, `PorterDuffXfermode`s e `PhaseLightCalibration`
 * partilhado pelos `Canvas` do céu dinâmico e da foto personalizada, garantindo zero alocações
 * por frame durante a animação a 30/60 FPS na Android TV.
 */
internal class WeatherDrawScratch {
    val screenXfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
    val dstInXfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)

    private val localMatrix = AndroidMatrix()
    private val threeColorBuf = IntArray(3)

    // Calibração cromática (evita recriar 6 ColorMatrix + FloatArray(20) + ColorFilter por frame)
    private var cachedPhaseElevHalfDeg: Int = Int.MIN_VALUE
    private var cachedPhaseIsAfternoon: Boolean = false
    private var cachedPhaseCalibration: PhaseLightCalibration? = null

    // Máscaras unitárias reutilizadas via setLocalMatrix
    private var featheredPaneMaskShader: LinearGradient? = null
    private var cloudRightMaskShader: LinearGradient? = null
    private var rainRightMaskShader: LinearGradient? = null

    // Cache do gradiente linear de atmosfera (atmo-tint)
    private var lastTintTopArgb: Int = 0
    private var lastTintBottomArgb: Int = 0
    private var lastTintDiagonal: Boolean = false
    private var lastTintW: Float = -1f
    private var lastTintH: Float = -1f
    private var cachedTintShader: LinearGradient? = null

    // Cache por slot de ColorFilter.tint(..., BlendMode.Modulate) e PorterDuffColorFilter nativo
    private val filterArgbs = IntArray(TintFilterSlot.entries.size) { Int.MIN_VALUE }
    private val filterCache = arrayOfNulls<ColorFilter>(TintFilterSlot.entries.size)
    private val nativeFilterArgbs = IntArray(TintFilterSlot.entries.size) { Int.MIN_VALUE }
    private val nativeFilterCache = arrayOfNulls<PorterDuffColorFilter>(TintFilterSlot.entries.size)

    // Cache de ComposeShader (BitmapShader + máscara horizontal DST_IN) por slot (zero saveLayer/frame)
    private val conveyorBitmapRefs = arrayOfNulls<WeakReference<Bitmap>>(TintFilterSlot.entries.size)
    private val conveyorShaders = arrayOfNulls<ComposeShader>(TintFilterSlot.entries.size)

    // Shaders radiais unitários reutilizados via setLocalMatrix + paint.alpha (isDither = true)
    private var horizonColorA: Int = 0
    private var horizonColorB: Int = 0
    private var horizonShader: RadialGradient? = null

    private var sunBreakColorA: Int = 0
    private var sunBreakColorB: Int = 0
    private var sunBreakShader: RadialGradient? = null

    private var dawnEdgeShader: RadialGradient? = null
    private var sunsetEdgeShader: RadialGradient? = null
    private var moonHaloShader: RadialGradient? = null

    private var lightningReactiveCore: Int = 0
    private var lightningReactiveHalo: Int = 0
    private var lightningReactiveShader: RadialGradient? = null

    private var lightningAmbientCore: Int = 0
    private var lightningAmbientHalo: Int = 0
    private var lightningAmbientShader: RadialGradient? = null

    fun getPhaseLightCalibration(
        solarElevationDeg: Float,
        isSolarAfternoon: Boolean,
    ): PhaseLightCalibration {
        val quant = (solarElevationDeg * 2f).roundToInt()
        val cached = cachedPhaseCalibration
        if (cached != null && cachedPhaseElevHalfDeg == quant && cachedPhaseIsAfternoon == isSolarAfternoon) {
            return cached
        }
        val computed = resolvePhaseLightCalibration(
            solarElevationDeg = quant * 0.5f,
            isSolarAfternoon = isSolarAfternoon,
        )
        cachedPhaseElevHalfDeg = quant
        cachedPhaseIsAfternoon = isSolarAfternoon
        cachedPhaseCalibration = computed
        return computed
    }

    fun getModulateColorFilter(slot: TintFilterSlot, color: Color): ColorFilter {
        val idx = slot.ordinal
        val argb = color.toArgb()
        val existing = filterCache[idx]
        if (existing != null && filterArgbs[idx] == argb) {
            return existing
        }
        val created = ColorFilter.tint(color, BlendMode.Modulate)
        filterArgbs[idx] = argb
        filterCache[idx] = created
        return created
    }

    fun getNativeMultiplyColorFilter(slot: TintFilterSlot, color: Color): PorterDuffColorFilter {
        val idx = slot.ordinal
        val argb = color.toArgb()
        val existing = nativeFilterCache[idx]
        if (existing != null && nativeFilterArgbs[idx] == argb) {
            return existing
        }
        val created = PorterDuffColorFilter(argb, PorterDuff.Mode.MULTIPLY)
        nativeFilterArgbs[idx] = argb
        nativeFilterCache[idx] = created
        return created
    }

    fun getFeatheredConveyorShader(slot: TintFilterSlot, bitmap: Bitmap, bitmapWidthPx: Float): ComposeShader {
        val idx = slot.ordinal
        val existing = conveyorShaders[idx]
        if (existing != null && conveyorBitmapRefs[idx]?.get() === bitmap) {
            return existing
        }
        val created = ComposeShader(
            BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP),
            LinearGradient(
                0f,
                0f,
                bitmapWidthPx.coerceAtLeast(1f),
                0f,
                CONVEYOR_PANE_MASK_COLORS,
                CONVEYOR_PANE_MASK_STOPS,
                Shader.TileMode.CLAMP,
            ),
            PorterDuff.Mode.DST_IN,
        )
        conveyorBitmapRefs[idx] = WeakReference(bitmap)
        conveyorShaders[idx] = created
        return created
    }

    fun clearBitmapShaders() {
        conveyorBitmapRefs.fill(null)
        conveyorShaders.fill(null)
    }

    fun getTransformedFeatheredPaneMaskShader(left: Float, width: Float): LinearGradient {
        val shader = featheredPaneMaskShader ?: LinearGradient(
            0f,
            0f,
            1f,
            0f,
            CONVEYOR_PANE_MASK_COLORS,
            CONVEYOR_PANE_MASK_STOPS,
            Shader.TileMode.CLAMP,
        ).also { featheredPaneMaskShader = it }
        localMatrix.setScale(width.coerceAtLeast(1f), 1f)
        localMatrix.postTranslate(left, 0f)
        shader.setLocalMatrix(localMatrix)
        return shader
    }

    fun getTransformedCloudRightMaskShader(width: Float): LinearGradient {
        val shader = cloudRightMaskShader ?: LinearGradient(
            0f,
            0f,
            1f,
            0f,
            CLOUD_RIGHT_MASK_COLORS,
            CLOUD_RIGHT_MASK_STOPS,
            Shader.TileMode.CLAMP,
        ).also { cloudRightMaskShader = it }
        localMatrix.setScale(width.coerceAtLeast(1f), 1f)
        shader.setLocalMatrix(localMatrix)
        return shader
    }

    fun getTransformedRainRightMaskShader(width: Float): LinearGradient {
        val shader = rainRightMaskShader ?: LinearGradient(
            0f,
            0f,
            1f,
            0f,
            RAIN_RIGHT_MASK_COLORS,
            RAIN_RIGHT_MASK_STOPS,
            Shader.TileMode.CLAMP,
        ).also { rainRightMaskShader = it }
        localMatrix.setScale(width.coerceAtLeast(1f), 1f)
        shader.setLocalMatrix(localMatrix)
        return shader
    }

    fun getDitheredTintShader(
        topArgb: Int,
        bottomArgb: Int,
        diagonal: Boolean,
        width: Float,
        height: Float,
    ): LinearGradient {
        val existing = cachedTintShader
        if (existing != null &&
            lastTintTopArgb == topArgb &&
            lastTintBottomArgb == bottomArgb &&
            lastTintDiagonal == diagonal &&
            lastTintW == width &&
            lastTintH == height
        ) {
            return existing
        }
        val created = LinearGradient(
            0f,
            0f,
            if (diagonal) width * 0.65f else 0f,
            height,
            topArgb,
            bottomArgb,
            Shader.TileMode.CLAMP,
        )
        lastTintTopArgb = topArgb
        lastTintBottomArgb = bottomArgb
        lastTintDiagonal = diagonal
        lastTintW = width
        lastTintH = height
        cachedTintShader = created
        return created
    }

    fun getTransformedHorizonGlowShader(
        colorA: Color,
        colorB: Color,
        cx: Float,
        cy: Float,
        radius: Float,
    ): RadialGradient {
        val rgbA = colorA.toArgb() and 0x00FFFFFF
        val rgbB = colorB.toArgb() and 0x00FFFFFF
        var shader = horizonShader
        if (shader == null || horizonColorA != rgbA || horizonColorB != rgbB) {
            threeColorBuf[0] = (0xFF shl 24) or rgbA
            threeColorBuf[1] = (109 shl 24) or rgbB
            threeColorBuf[2] = rgbB
            shader = RadialGradient(0f, 0f, 1f, threeColorBuf, HORIZON_GLOW_STOPS, Shader.TileMode.CLAMP)
            horizonColorA = rgbA
            horizonColorB = rgbB
            horizonShader = shader
        }
        applyRadialTransform(shader, cx, cy, radius)
        return shader
    }

    fun getTransformedSunBreakShader(
        core: Color,
        mid: Color,
        cx: Float,
        cy: Float,
        radius: Float,
    ): RadialGradient {
        val rgbA = core.toArgb() and 0x00FFFFFF
        val rgbB = mid.toArgb() and 0x00FFFFFF
        var shader = sunBreakShader
        if (shader == null || sunBreakColorA != rgbA || sunBreakColorB != rgbB) {
            threeColorBuf[0] = (0xFF shl 24) or rgbA
            threeColorBuf[1] = (93 shl 24) or rgbB
            threeColorBuf[2] = rgbB
            shader = RadialGradient(0f, 0f, 1f, threeColorBuf, SUN_BREAK_STOPS, Shader.TileMode.CLAMP)
            sunBreakColorA = rgbA
            sunBreakColorB = rgbB
            sunBreakShader = shader
        }
        applyRadialTransform(shader, cx, cy, radius)
        return shader
    }

    fun getTransformedDawnEdgeShader(cx: Float, cy: Float, radius: Float): RadialGradient {
        val shader = dawnEdgeShader ?: RadialGradient(
            0f,
            0f,
            1f,
            DAWN_EDGE_COLORS,
            DAWN_EDGE_STOPS,
            Shader.TileMode.CLAMP,
        ).also { dawnEdgeShader = it }
        applyRadialTransform(shader, cx, cy, radius)
        return shader
    }

    fun getTransformedSunsetEdgeShader(cx: Float, cy: Float, radius: Float): RadialGradient {
        val shader = sunsetEdgeShader ?: RadialGradient(
            0f,
            0f,
            1f,
            SUNSET_EDGE_COLORS,
            SUNSET_EDGE_STOPS,
            Shader.TileMode.CLAMP,
        ).also { sunsetEdgeShader = it }
        applyRadialTransform(shader, cx, cy, radius)
        return shader
    }

    fun getTransformedMoonHaloShader(cx: Float, cy: Float, radius: Float): RadialGradient {
        val shader = moonHaloShader ?: RadialGradient(
            0f,
            0f,
            1f,
            MOON_HALO_COLORS,
            MOON_HALO_STOPS,
            Shader.TileMode.CLAMP,
        ).also { moonHaloShader = it }
        applyRadialTransform(shader, cx, cy, radius)
        return shader
    }

    fun getTransformedLightningReactiveShader(
        core: Color,
        halo: Color,
        cx: Float,
        cy: Float,
        radius: Float,
    ): RadialGradient {
        val rgbA = core.toArgb() and 0x00FFFFFF
        val rgbB = halo.toArgb() and 0x00FFFFFF
        var shader = lightningReactiveShader
        if (shader == null || lightningReactiveCore != rgbA || lightningReactiveHalo != rgbB) {
            threeColorBuf[0] = (0xFF shl 24) or rgbA
            threeColorBuf[1] = (117 shl 24) or rgbB
            threeColorBuf[2] = rgbB
            shader = RadialGradient(0f, 0f, 1f, threeColorBuf, LIGHTNING_REACTIVE_STOPS, Shader.TileMode.CLAMP)
            lightningReactiveCore = rgbA
            lightningReactiveHalo = rgbB
            lightningReactiveShader = shader
        }
        applyRadialTransform(shader, cx, cy, radius)
        return shader
    }

    fun getTransformedLightningAmbientShader(
        core: Color,
        halo: Color,
        cx: Float,
        cy: Float,
        radius: Float,
    ): RadialGradient {
        val rgbA = core.toArgb() and 0x00FFFFFF
        val rgbB = halo.toArgb() and 0x00FFFFFF
        var shader = lightningAmbientShader
        if (shader == null || lightningAmbientCore != rgbA || lightningAmbientHalo != rgbB) {
            threeColorBuf[0] = (0xFF shl 24) or rgbA
            threeColorBuf[1] = (109 shl 24) or rgbB
            threeColorBuf[2] = rgbB
            shader = RadialGradient(0f, 0f, 1f, threeColorBuf, LIGHTNING_AMBIENT_STOPS, Shader.TileMode.CLAMP)
            lightningAmbientCore = rgbA
            lightningAmbientHalo = rgbB
            lightningAmbientShader = shader
        }
        applyRadialTransform(shader, cx, cy, radius)
        return shader
    }

    private fun applyRadialTransform(shader: RadialGradient, cx: Float, cy: Float, radius: Float) {
        localMatrix.setScale(radius, radius)
        localMatrix.postTranslate(cx, cy)
        shader.setLocalMatrix(localMatrix)
    }
}

internal fun DrawScope.drawDitheredScreenRectGlow(
    width: Float,
    height: Float,
    alpha: Float,
    shader: RadialGradient,
    screenXfermode: PorterDuffXfermode,
    ditherPaint: Paint,
) {
    val clamped = alpha.coerceIn(0f, 1f)
    if (clamped <= 0.004f || width <= 0f || height <= 0f) return
    drawIntoCanvas { canvas ->
        ditherPaint.reset()
        ditherPaint.isAntiAlias = true
        ditherPaint.isDither = true
        ditherPaint.xfermode = screenXfermode
        ditherPaint.shader = shader
        ditherPaint.alpha = (clamped * 255f).roundToInt().coerceIn(0, 255)
        canvas.nativeCanvas.drawRect(0f, 0f, width, height, ditherPaint)
        ditherPaint.shader = null
        ditherPaint.xfermode = null
    }
}

private fun recipeSmoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val span = edge1 - edge0
    if (abs(span) < 0.0001f) return if (x >= edge1) 1f else 0f
    val t = ((x - edge0) / span).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun recipeLerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
