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
 * Formas arredondadas generosas para o tema Liquid Glass / tvOS.
 */
val PureGShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(18.dp),
    medium = RoundedCornerShape(26.dp),
    large = RoundedCornerShape(32.dp),
    extraLarge = RoundedCornerShape(44.dp),
)

/**
 * Formas limpas e equilibradas para o tema TV Material (Google TV).
 */
val GoogleTvShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/**
 * Formas geométricas e técnicas para o tema Nothing OS.
 */
val NothingOsShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

fun shapesForTheme(mode: MenuThemeMode): Shapes = when (mode) {
    MenuThemeMode.GOOGLE_TV -> GoogleTvShapes
    MenuThemeMode.LIQUID_GLASS -> PureGShapes
    MenuThemeMode.NOTHING_OS -> NothingOsShapes
}

fun chipShapeForTheme(mode: MenuThemeMode): Shape = when (mode) {
    MenuThemeMode.GOOGLE_TV, MenuThemeMode.LIQUID_GLASS -> PureGPillShape
    MenuThemeMode.NOTHING_OS -> RoundedCornerShape(8.dp)
}

fun topBarCapsuleShapeForTheme(mode: MenuThemeMode): Shape = when (mode) {
    MenuThemeMode.GOOGLE_TV, MenuThemeMode.LIQUID_GLASS -> PureGPillShape
    MenuThemeMode.NOTHING_OS -> RoundedCornerShape(12.dp)
}

fun iconBadgeShapeForTheme(mode: MenuThemeMode): Shape = when (mode) {
    MenuThemeMode.GOOGLE_TV -> RoundedCornerShape(14.dp)
    MenuThemeMode.LIQUID_GLASS -> RoundedCornerShape(16.dp)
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
