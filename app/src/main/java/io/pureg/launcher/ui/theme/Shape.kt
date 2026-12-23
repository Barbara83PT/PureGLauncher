package io.pureg.launcher.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Shapes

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

fun chipShapeForTheme(mode: MenuThemeMode): Shape = when (mode) {
    MenuThemeMode.GOOGLE_TV -> RoundedCornerShape(12.dp)
    MenuThemeMode.LIQUID_GLASS -> PureGPillShape
    MenuThemeMode.NOTHING_OS -> RoundedCornerShape(8.dp)
}

fun topBarCapsuleShapeForTheme(mode: MenuThemeMode): Shape = when (mode) {
    MenuThemeMode.GOOGLE_TV, MenuThemeMode.LIQUID_GLASS -> PureGPillShape
    MenuThemeMode.NOTHING_OS -> RoundedCornerShape(12.dp)
}

fun iconBadgeShapeForTheme(mode: MenuThemeMode): Shape = when (mode) {
    MenuThemeMode.GOOGLE_TV -> RoundedCornerShape(12.dp)
    MenuThemeMode.LIQUID_GLASS -> RoundedCornerShape(14.dp)
    MenuThemeMode.NOTHING_OS -> RoundedCornerShape(8.dp)
}

/**
 * Pílula plena (cantos a 50%): chips, badges e pills.
 */
val PureGPillShape = RoundedCornerShape(percent = 50)
