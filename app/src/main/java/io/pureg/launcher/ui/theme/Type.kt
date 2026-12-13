package io.pureg.launcher.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Typography
import io.pureg.launcher.R

/**
 * Famílias tipográficas oficiais por tema (Stitch PureG):
 * - Material: Roboto / SansSerif nativo do Android TV
 * - Glass: Wix Madefor Display (títulos) + Instrument Sans (corpo/etiquetas)
 * - Nothing: Tiny5 (matriz de pontos), Space Grotesk (títulos/corpo) e Spline Sans Mono (etiquetas)
 */
object PureGFonts {
    val MaterialDisplay: FontFamily = FontFamily.SansSerif
    val MaterialBody: FontFamily = FontFamily.SansSerif

    val GlassDisplay: FontFamily = FontFamily(
        Font(R.font.wix_madefor_display_medium, FontWeight.Medium),
        Font(R.font.wix_madefor_display_medium, FontWeight.SemiBold),
        Font(R.font.wix_madefor_display_bold, FontWeight.Bold),
    )

    val GlassBody: FontFamily = FontFamily(
        Font(R.font.instrument_sans_regular, FontWeight.Normal),
        Font(R.font.instrument_sans_semibold, FontWeight.Medium),
        Font(R.font.instrument_sans_semibold, FontWeight.SemiBold),
        Font(R.font.instrument_sans_semibold, FontWeight.Bold),
    )

    val NothingDot: FontFamily = FontFamily(
        Font(R.font.tiny5_regular, FontWeight.Normal),
        Font(R.font.tiny5_regular, FontWeight.Medium),
        Font(R.font.tiny5_regular, FontWeight.Bold),
    )

    val NothingBody: FontFamily = FontFamily(
        Font(R.font.space_grotesk_medium, FontWeight.Normal),
        Font(R.font.space_grotesk_medium, FontWeight.Medium),
        Font(R.font.space_grotesk_medium, FontWeight.SemiBold),
        Font(R.font.space_grotesk_bold, FontWeight.Bold),
    )

    val NothingMono: FontFamily = FontFamily(
        Font(R.font.spline_sans_mono_regular, FontWeight.Normal),
        Font(R.font.spline_sans_mono_semibold, FontWeight.Medium),
        Font(R.font.spline_sans_mono_semibold, FontWeight.SemiBold),
        Font(R.font.spline_sans_mono_semibold, FontWeight.Bold),
    )
}

/**
 * Tipografia limpa otimizada para leitura confortável a 2–3 metros em ecrãs de TV
 * (PureG Material: Google Sans / Roboto nativo).
 */
val PureGTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = PureGFonts.MaterialDisplay,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = (-0.8).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = PureGFonts.MaterialDisplay,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = PureGFonts.MaterialDisplay,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = PureGFonts.MaterialBody,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = PureGFonts.MaterialBody,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = PureGFonts.MaterialBody,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.15.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = PureGFonts.MaterialBody,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = PureGFonts.MaterialBody,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = PureGFonts.MaterialBody,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = PureGFonts.MaterialBody,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp,
    ),
)

/**
 * Tipografia editorial translúcida para PureG Glass (Wix Madefor Display + Instrument Sans).
 */
val GlassTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = PureGFonts.GlassDisplay,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = (-0.8).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = PureGFonts.GlassDisplay,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = PureGFonts.GlassDisplay,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = PureGFonts.GlassBody,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = PureGFonts.GlassBody,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = PureGFonts.GlassBody,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = PureGFonts.GlassBody,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = PureGFonts.GlassBody,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = PureGFonts.GlassBody,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = PureGFonts.GlassBody,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

/**
 * Tipografia técnica de alto contraste para o tema PureG Nothing (Space Grotesk + Spline Sans Mono).
 */
val NothingOsTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = PureGFonts.NothingBody,
        fontWeight = FontWeight.Bold,
        fontSize = 38.sp,
        lineHeight = 44.sp,
        letterSpacing = 0.2.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = PureGFonts.NothingBody,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.2.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = PureGFonts.NothingBody,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = 0.2.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = PureGFonts.NothingBody,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.2.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = PureGFonts.NothingBody,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = PureGFonts.NothingBody,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = PureGFonts.NothingMono,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.5.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = PureGFonts.NothingMono,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = PureGFonts.NothingBody,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = PureGFonts.NothingMono,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
    ),
)

/**
 * Variante Dot do tema PureG Nothing com títulos Display em Tiny5 dot-matrix.
 */
val NothingDotTypography = NothingOsTypography.copy(
    displaySmall = NothingOsTypography.displaySmall.copy(
        fontFamily = PureGFonts.NothingDot,
        letterSpacing = 0.8.sp,
    ),
    headlineMedium = NothingOsTypography.headlineMedium.copy(
        fontFamily = PureGFonts.NothingDot,
        letterSpacing = 0.6.sp,
    ),
)

fun typographyForTheme(mode: MenuThemeMode): Typography = when (mode) {
    MenuThemeMode.GOOGLE_TV -> PureGTypography
    MenuThemeMode.LIQUID_GLASS -> GlassTypography
    MenuThemeMode.NOTHING_OS -> NothingOsTypography
}

fun typographyForProfile(profile: PureGDesignProfile): Typography = when (profile) {
    PureGDesignProfile.MATERIAL_TONAL,
    PureGDesignProfile.MATERIAL_EXPRESSIVE,
    PureGDesignProfile.MATERIAL_OLED -> PureGTypography

    PureGDesignProfile.GLASS_MONOCHROME,
    PureGDesignProfile.GLASS_CRISTAL,
    PureGDesignProfile.GLASS_PRISMA -> GlassTypography

    PureGDesignProfile.NOTHING_DOT -> NothingDotTypography
    PureGDesignProfile.NOTHING_GLYPH,
    PureGDesignProfile.NOTHING_MONO -> NothingOsTypography
}
