package io.pureg.launcher.feature.wallpaper.ui

import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.pureg.launcher.feature.wallpaper.domain.WeatherCondition as DomainWeatherCondition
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
    val raysVis: Float,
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
    val raysMultiplier: Float,
    val horizonGlowAlpha: Float,
    val horizonGlowColorA: Color,
    val horizonGlowColorB: Color,
    val coronaColorA: Color,
    val coronaColorB: Color,
    val raysColor: Color,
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
    val startTimeSec: Float,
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
            raysVis = 0.88f,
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
            raysVis = 0.92f,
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
            raysVis = 0f,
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
            raysVis = 0f,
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
            raysVis = 0f,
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
            raysVis = 0f,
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
            raysVis = 0.82f,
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
            raysVis = 0f,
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
            raysVis = 0f,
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
            raysVis = 0f,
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
    val isNight = solarElevationDeg <= -6f
    val nightFactor = recipeSmoothstep(-2f, -12f, solarElevationDeg)
    val warmBell = recipeSmoothstep(-5f, 3f, solarElevationDeg) *
        (1f - recipeSmoothstep(8f, 22f, solarElevationDeg))

    val tintMult = recipeLerp(0.92f, 0.56f, nightFactor) * recipeLerp(1.0f, 0.68f, warmBell)
    val sunBreakMult = recipeLerp(1.0f, 0.28f, nightFactor) * recipeLerp(1.0f, 1.12f, warmBell)
    val precipMult = recipeLerp(0.96f, 0.80f, nightFactor)
    val snowMult = recipeLerp(0.96f, 0.74f, nightFactor)
    val hailMult = recipeLerp(0.98f, 0.84f, nightFactor)
    val coronaMult = recipeLerp(0.86f, 0.64f, nightFactor) * recipeLerp(1.0f, 1.16f, warmBell)
    val raysMult = if (isNight) 0f else recipeLerp(0.78f, 1.04f, warmBell) * (1f - nightFactor)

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

    val coronaColorA = when {
        nightFactor > 0.55f -> Color(0xFFDCEBFF)
        warmBell > 0.25f -> Color(0xFFFFC87E)
        else -> Color(0xFFFFFBE8)
    }
    val coronaColorB = when {
        nightFactor > 0.55f -> Color(0xFF8AB2F0)
        warmBell > 0.25f -> Color(0xFFFF8852)
        else -> Color(0xFFD6EEFF)
    }
    val raysColor = if (warmBell > 0.25f) Color(0xFFFFC478) else Color(0xFFFFF6D8)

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
        raysMultiplier = raysMult,
        horizonGlowAlpha = horizonGlowAlpha,
        horizonGlowColorA = horizonGlowColorA,
        horizonGlowColorB = horizonGlowColorB,
        coronaColorA = coronaColorA,
        coronaColorB = coronaColorB,
        raysColor = raysColor,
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
    nowSec: Float,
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
 * reutilizando [ditherPaint] pré-alocado.
 */
internal fun DrawScope.drawDitheredLinearTint(
    topColor: Color,
    bottomColor: Color,
    alpha: Float,
    diagonal: Boolean,
    ditherPaint: Paint,
) {
    val clamped = alpha.coerceIn(0f, 1f)
    if (clamped <= 0.004f || size.width <= 0f || size.height <= 0f) return
    drawIntoCanvas { canvas ->
        ditherPaint.reset()
        ditherPaint.isAntiAlias = true
        ditherPaint.isDither = true
        ditherPaint.shader = LinearGradient(
            0f,
            0f,
            if (diagonal) size.width * 0.65f else 0f,
            size.height,
            topColor.copy(alpha = clamped * 0.92f).toArgb(),
            bottomColor.copy(alpha = clamped).toArgb(),
            Shader.TileMode.CLAMP,
        )
        canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, ditherPaint)
        ditherPaint.shader = null
    }
}

/**
 * Desenha uma placa fotográfica (nuvens ou neblina) em **esteira contínua unidirecional**
 * (*dual-pass feathered conveyor*, esquerda → direita, zero vai-e-vem) com `BlendMode.SrcOver`.
 * - No modo **Estático (`isAnimated == false`)**, desenha a 100% da largura sem falhas laterais.
 * - Opcionalmente aplica [rightSideMask] (Aguaceiros: aberta à esquerda, cortina à direita).
 */
internal fun DrawScope.drawConveyorWeatherPlate(
    bitmap: ImageBitmap,
    alpha: Float,
    tintColor: Color,
    durationSec: Float,
    timeSec: Float,
    isAnimated: Boolean,
    paneBAlphaMultiplier: Float = 1f,
    rightSideMask: Boolean = false,
    maskPaint: Paint,
    layerPaint: Paint,
) {
    val clampedAlpha = alpha.coerceIn(0f, 1f)
    if (clampedAlpha <= 0.004f || size.width <= 0f || size.height <= 0f) return
    val colorFilter = if (tintColor != Color.White) {
        ColorFilter.tint(tintColor, BlendMode.Modulate)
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
            val paneW = ceil(size.width * 1.52f).toInt().coerceAtLeast(1)
            val paneH = ceil(size.height * 1.04f).toInt().coerceAtLeast(1)
            val top = ((size.height - paneH) * 0.5f).roundToInt()

            val progressA = ((timeSec / durationSec) % 1f + 1f) % 1f
            val progressB = (progressA + 0.5f) % 1f
            val travelSpan = size.width * 1.32f

            drawFeatheredConveyorPane(
                bitmap = bitmap,
                left = (-size.width * 0.66f + progressA * travelSpan).roundToInt(),
                top = top,
                paneW = paneW,
                paneH = paneH,
                alpha = clampedAlpha,
                colorFilter = colorFilter,
                maskPaint = maskPaint,
                layerPaint = layerPaint,
            )
            val paneBAlpha = (clampedAlpha * paneBAlphaMultiplier).coerceIn(0f, 1f)
            if (paneBAlpha > 0.004f) {
                drawFeatheredConveyorPane(
                    bitmap = bitmap,
                    left = (-size.width * 0.66f + progressB * travelSpan).roundToInt(),
                    top = top,
                    paneW = paneW,
                    paneH = paneH,
                    alpha = paneBAlpha,
                    colorFilter = colorFilter,
                    maskPaint = maskPaint,
                    layerPaint = layerPaint,
                )
            }
        }
    }

    if (!rightSideMask) {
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
        maskPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        maskPaint.shader = LinearGradient(
            0f,
            0f,
            size.width,
            0f,
            intArrayOf(
                android.graphics.Color.argb(46, 0, 0, 0),
                android.graphics.Color.argb(245, 0, 0, 0),
                android.graphics.Color.argb(255, 0, 0, 0),
            ),
            floatArrayOf(0f, 0.46f, 1f),
            Shader.TileMode.CLAMP,
        )
        native.drawRect(0f, 0f, size.width, size.height, maskPaint)
        maskPaint.shader = null
        maskPaint.xfermode = null
        native.restoreToCount(saveCount)
    }
}

private fun DrawScope.drawFeatheredConveyorPane(
    bitmap: ImageBitmap,
    left: Int,
    top: Int,
    paneW: Int,
    paneH: Int,
    alpha: Float,
    colorFilter: ColorFilter?,
    maskPaint: Paint,
    layerPaint: Paint,
) {
    val leftF = left.toFloat()
    val rightF = (left + paneW).toFloat()
    if (rightF <= 0f || leftF >= size.width) return

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        layerPaint.reset()
        val saveCount = native.saveLayer(
            max(0f, leftF),
            0f,
            minOf(size.width, rightF),
            size.height,
            layerPaint,
        )
        drawImage(
            image = bitmap,
            dstOffset = IntOffset(left, top),
            dstSize = IntSize(paneW, paneH),
            alpha = alpha,
            colorFilter = colorFilter,
            blendMode = BlendMode.SrcOver,
            filterQuality = FilterQuality.Medium,
        )
        maskPaint.reset()
        maskPaint.isAntiAlias = true
        maskPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        maskPaint.shader = LinearGradient(
            leftF,
            0f,
            rightF,
            0f,
            intArrayOf(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.argb(115, 0, 0, 0),
                android.graphics.Color.BLACK,
                android.graphics.Color.BLACK,
                android.graphics.Color.argb(115, 0, 0, 0),
                android.graphics.Color.TRANSPARENT,
            ),
            floatArrayOf(0f, 0.16f, 0.34f, 0.66f, 0.84f, 1f),
            Shader.TileMode.CLAMP,
        )
        native.drawRect(leftF, 0f, rightF, size.height, maskPaint)
        maskPaint.shader = null
        maskPaint.xfermode = null
        native.restoreToCount(saveCount)
    }
}

/**
 * Desenha um sprite circular (Sol ou Lua) com máscara radial suave (`DST_IN`) para eliminar
 * completamente qualquer borda quadrada antes de o compor com `BlendMode.Screen`.
 */
internal fun DrawScope.drawCircularMaskedCelestialSprite(
    bitmap: ImageBitmap,
    center: Offset,
    sidePx: Float,
    alpha: Float,
    isMoon: Boolean,
    colorFilter: ColorFilter? = null,
    maskPaint: Paint,
    layerPaint: Paint,
) {
    val clamped = alpha.coerceIn(0f, 1f)
    if (clamped <= 0.004f || sidePx < 4f) return
    val half = sidePx * 0.5f
    val leftF = center.x - half
    val topF = center.y - half
    val rightF = center.x + half
    val bottomF = center.y + half

    drawIntoCanvas { canvas ->
        val native = canvas.nativeCanvas
        layerPaint.reset()
        layerPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
        val saveCount = native.saveLayer(leftF, topF, rightF, bottomF, layerPaint)
        layerPaint.xfermode = null

        drawImage(
            image = bitmap,
            dstOffset = IntOffset(leftF.roundToInt(), topF.roundToInt()),
            dstSize = IntSize(sidePx.roundToInt().coerceAtLeast(1), sidePx.roundToInt().coerceAtLeast(1)),
            alpha = clamped,
            colorFilter = colorFilter,
            blendMode = BlendMode.SrcOver,
            filterQuality = FilterQuality.Medium,
        )

        maskPaint.reset()
        maskPaint.isAntiAlias = true
        maskPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        val stops = if (isMoon) floatArrayOf(0f, 0.38f, 0.47f, 0.62f) else floatArrayOf(0f, 0.26f, 0.46f, 0.68f)
        val colors = if (isMoon) {
            intArrayOf(
                android.graphics.Color.BLACK,
                android.graphics.Color.BLACK,
                android.graphics.Color.argb(158, 0, 0, 0),
                android.graphics.Color.TRANSPARENT,
            )
        } else {
            intArrayOf(
                android.graphics.Color.BLACK,
                android.graphics.Color.BLACK,
                android.graphics.Color.argb(140, 0, 0, 0),
                android.graphics.Color.TRANSPARENT,
            )
        }
        maskPaint.shader = RadialGradient(
            center.x,
            center.y,
            half,
            colors,
            stops,
            Shader.TileMode.CLAMP,
        )
        native.drawRect(leftF, topF, rightF, bottomF, maskPaint)
        maskPaint.shader = null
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
    timeSec: Float,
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

        val speedY = (if (p.isNear) 0.92f else 0.64f) * p.speedScale
        val rawY = if (isAnimated) (p.yNorm + timeSec * speedY) % 1f else p.yNorm
        val rawX = if (isAnimated) {
            (((p.xNorm + timeSec * speedY * slopeX * (h / max(1f, w))) % 1f) + 1f) % 1f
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
    timeSec: Float,
    starVisibility: Float,
) {
    val u = (timeSec - meteor.startTimeSec) / meteor.durationSec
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
 * Desenha raios atmosféricos muito largos e difusos a oscilar devagar (apenas em `Animado`).
 */
internal fun DrawScope.drawAnimatedSunRays(
    center: Offset,
    color: Color,
    alpha: Float,
    timeSec: Float,
) {
    val clamped = alpha.coerceIn(0f, 0.34f)
    if (clamped <= 0.006f) return
    val radius = max(size.width, size.height) * 0.62f
    val baseAngle = sin(timeSec * (2f * PI.toFloat() / 24f)) * 10f
    val beamCount = 6
    val beamSpread = 0.22f

    for (i in 0 until beamCount) {
        val angleDeg = baseAngle + i * (360f / beamCount) + 12f
        val rad = angleDeg * (PI / 180.0)
        val end = Offset(
            x = center.x + (cos(rad) * radius).toFloat(),
            y = center.y + (sin(rad) * radius).toFloat(),
        )
        drawLine(
            brush = androidx.compose.ui.graphics.Brush.linearGradient(
                0.00f to color.copy(alpha = clamped * 0.80f),
                0.42f to color.copy(alpha = clamped * 0.32f),
                0.76f to Color.Transparent,
                start = center,
                end = end,
            ),
            start = center,
            end = end,
            strokeWidth = radius * beamSpread,
            cap = StrokeCap.Round,
            blendMode = BlendMode.Screen,
        )
    }
}

private fun recipeSmoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val span = edge1 - edge0
    if (abs(span) < 0.0001f) return if (x >= edge1) 1f else 0f
    val t = ((x - edge0) / span).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun recipeLerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
