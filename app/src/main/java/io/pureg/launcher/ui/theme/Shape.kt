package io.pureg.launcher.ui.theme

import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Shapes
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private const val COOKIE_9_LOBES = 9
private const val COOKIE_9_SAMPLES = 90

/**
 * Formas arredondadas unificadas para PureG Glass (pills `999.dp` / cartões e folhas `22.dp`).
 */
val PureGShapes = Shapes(
    extraSmall = RoundedCornerShape(14.dp),
    small = RoundedCornerShape(22.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

/**
 * Formas limpas e unificadas para PureG Material (`12.dp` chips e controlos / `16.dp` cartões e folhas).
 */
val GoogleTvShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(16.dp),
)

/** Formas da variante PureG Material Tonal (`12.dp` / `16.dp`). */
val MaterialTonalShapes = GoogleTvShapes

/** Formas da variante PureG Material Expressive (`12.dp` / `16.dp`). */
val MaterialExpressiveShapes = GoogleTvShapes

/** Formas da variante PureG Material OLED / Slate (`12.dp` / `16.dp`). */
val MaterialOledShapes = GoogleTvShapes

/**
 * Formas geométricas e técnicas para PureG Nothing (`8.dp` chips / `12.dp` cartões e folhas).
 */
val NothingOsShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(12.dp),
)

fun shapesForTheme(mode: MenuThemeMode): Shapes = when (mode) {
    MenuThemeMode.GOOGLE_TV -> GoogleTvShapes
    MenuThemeMode.LIQUID_GLASS -> PureGShapes
    MenuThemeMode.NOTHING_OS -> NothingOsShapes
}

fun shapesForTheme(
    mode: MenuThemeMode,
    materialVariant: MaterialVariant,
): Shapes = when (mode) {
    MenuThemeMode.GOOGLE_TV -> when (materialVariant) {
        MaterialVariant.TONAL -> MaterialTonalShapes
        MaterialVariant.EXPRESSIVE -> MaterialExpressiveShapes
        MaterialVariant.OLED -> MaterialOledShapes
    }
    MenuThemeMode.LIQUID_GLASS -> PureGShapes
    MenuThemeMode.NOTHING_OS -> NothingOsShapes
}

fun chipShapeForTheme(mode: MenuThemeMode): Shape = when (mode) {
    MenuThemeMode.GOOGLE_TV -> RoundedCornerShape(12.dp)
    MenuThemeMode.LIQUID_GLASS -> PureGPillShape
    MenuThemeMode.NOTHING_OS -> RoundedCornerShape(8.dp)
}

fun topBarCapsuleShapeForTheme(mode: MenuThemeMode): Shape = when (mode) {
    MenuThemeMode.GOOGLE_TV, MenuThemeMode.LIQUID_GLASS -> PureGPillShape
    MenuThemeMode.NOTHING_OS -> RoundedCornerShape(12.dp)
}

fun iconBadgeShapeForTheme(
    mode: MenuThemeMode,
    materialVariant: MaterialVariant = MaterialVariant.TONAL,
): Shape = when (mode) {
    MenuThemeMode.GOOGLE_TV -> when (materialVariant) {
        MaterialVariant.TONAL,
        MaterialVariant.EXPRESSIVE,
        MaterialVariant.OLED -> RoundedCornerShape(12.dp)
    }
    MenuThemeMode.LIQUID_GLASS -> RoundedCornerShape(14.dp)
    MenuThemeMode.NOTHING_OS -> RoundedCornerShape(8.dp)
}

/**
 * Recorte festonado de 9 lóbulos (cookie) para emblemas de ícones, sem dependências alpha externas.
 */
val PureGCookie9SidedShape: Shape = GenericShape { size, _ ->
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val halfMin = min(size.width, size.height) * 0.5f
    val baseRadius = halfMin * 0.89f
    val lobeAmplitude = halfMin * 0.11f
    for (i in 0 until COOKIE_9_SAMPLES) {
        val theta = (2.0 * PI * i) / COOKIE_9_SAMPLES - PI / 2.0
        val radius = baseRadius + lobeAmplitude * cos(COOKIE_9_LOBES * theta)
        val x = cx + (radius * cos(theta)).toFloat()
        val y = cy + (radius * sin(theta)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/**
 * Pílula plena (cantos a 50%): chips, badges e pills.
 */
val PureGPillShape = RoundedCornerShape(percent = 50)
