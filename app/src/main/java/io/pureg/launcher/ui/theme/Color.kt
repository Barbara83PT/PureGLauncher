package io.pureg.launcher.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Constantes imutáveis da identidade oficial **PureG Dev** (`pureg-brand`)
 * usadas apenas por elementos de marca/arte (logótipo, gradientes da marca,
 * barra de destaque e QR code). Todos os tokens reativos de tema e superfície
 * residem exclusivamente em [PureGVisualScheme] via [LocalPureGVisualScheme].
 */
object PureGTokens {
    val BrandBlue = Color(0xFF3359D4)
    val BrandPurple = Color(0xFF4F118C)
    val BrandPink = Color(0xFFF420A6)
    val BrandCoral = Color(0xFFFA6E5F)
    val BrandCyan = Color(0xFF3BB8CC)

    val QrDarkColor = Color(0xFF090C11)

    val BrandGradient = Brush.linearGradient(
        colors = listOf(BrandBlue, BrandPurple, BrandPink, BrandCoral, BrandCyan),
    )
    val ActionGradient = Brush.horizontalGradient(
        colors = listOf(BrandBlue, BrandPurple, BrandPink),
    )
    val WarmGradient = Brush.horizontalGradient(
        colors = listOf(BrandPurple, BrandPink, BrandCoral),
    )
    val FocusCyanPgGradient = Brush.linearGradient(
        colors = listOf(BrandCyan, BrandBlue, BrandPink),
    )
}
