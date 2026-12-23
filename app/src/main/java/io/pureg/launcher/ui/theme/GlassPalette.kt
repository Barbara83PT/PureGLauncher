package io.pureg.launcher.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod

/**
 * Paleta oficial do tema **PureG Glass** (Cristal) nos modos **Dia**, **Noite** e **Automático**:
 * translucidez leve estilo tvOS com borda luminosa 1.dp e texto antracite (`#181818`) nas cápsulas claras de Dia.
 */
@Immutable
data class GlassPalette(
    val variant: LiquidGlassVariant,
    val dayPeriod: DayPeriod,
    val scrimOverlay: Color,
    val hudTopGradientColors: List<Color>,
    val topbarBg: Color,
    val topbarBorder: Color,
    val topbarSheenColors: List<Color>,
    val panelGlass: Color,
    val cardGlass: Color,
    val elevatedGlass: Color,
    val chipBg: Color,
    val chipSelectedBg: Color,
    val tabSelectedBg: Color,
    val capsuleLight: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textOnWallpaper: Color,
    val textOnLightCapsule: Color,
    val borderSoft: Color,
    val borderStrong: Color,
    val accentPrimary: Color,
    val accentOnPrimary: Color,
    val accentContainer: Color,
    val focusBg: Color,
    val focusGradientColors: List<Color>,
    val focusText: Color,
    val focusSubtext: Color,
    val focusRingColor: Color,
    val focusRingWidth: Dp,
    val radiusCard: Dp,
    val radiusSection: Dp,
    val radiusTile: Dp,
    val prismaEdgeColors: List<Color>,
    val allowTopBarSheen: Boolean,
    val allowMirrorShader: Boolean,
    val usePrismaGradientFocus: Boolean,
    val isLightCapsuleSurface: Boolean,
) {
    val isNight: Boolean get() = dayPeriod != DayPeriod.DAY

    // Propriedades auxiliares para compatibilidade com o código existente
    val background: Color get() = panelGlass
    val surfaceContainerLowest: Color get() = cardGlass.copy(alpha = cardGlass.alpha.coerceIn(0f, 0.95f))
    val surfaceContainer: Color get() = panelGlass
    val surfaceSelected: Color get() = tabSelectedBg
    val onSurface: Color get() = textPrimary
    val onSurfaceSecondary: Color get() = textSecondary
    val accentSecondary: Color get() = accentOnPrimary
    val hudScrimTop: Color get() = hudTopGradientColors.firstOrNull() ?: Color.Transparent
    val radialGlow: Color get() = accentPrimary.copy(alpha = 0.3f)
    val wallpaperTextShadow: Color get() = Color(0xB8000000)
    val bgCanvas: Color get() = panelGlass

    // Switch tokens
    val switchOnTrack: Color get() = accentPrimary
    val switchOnThumb: Color get() = accentOnPrimary
    val switchOffTrack: Color get() = if (isNight) Color(0x2EFFFFFF) else Color(0x3D181818)
    val switchOffThumb: Color get() = textPrimary

    // Alias properties for compatibility with code using LiquidGlassPalette naming
    val onGlass: Color get() = textPrimary
    val onGlassSecondary: Color get() = textSecondary
    val onGlassMuted: Color get() = textMuted
    val onWallpaper: Color get() = textOnWallpaper
    val onWallpaperMuted: Color get() = textMuted
    val focusPill: Color get() = focusBg
    val onFocusPill: Color get() = focusText
    val hudBorder: Color get() = borderStrong
    val hudSurfaceFocused: Color get() = focusBg
    val accentSequence: List<Color> get() = listOf(accentPrimary, accentSecondary)

    // Additional alias properties for Color.kt compatibility
    val scrim: Color get() = scrimOverlay
    val panelScrim: Color get() = scrimOverlay.copy(alpha = scrimOverlay.alpha.coerceIn(0f, 0.95f))
    val cardFocusedGlass: Color get() = focusBg
    val topBarFloatingBackground: Color get() = topbarBg
    val shelfContainer: Color get() = panelGlass.copy(alpha = panelGlass.alpha.coerceIn(0f, 0.9f))
    val shelfSpecularBorder: Color get() = borderStrong.copy(alpha = borderStrong.alpha.coerceIn(0f, 0.8f))

    // Missing properties referenced by Color.kt
    val borderSelected: Color get() = borderStrong
    val borderFocused: Color get() = focusRingColor
    val borderSubtle: Color get() = borderSoft.copy(alpha = borderSoft.alpha.coerceIn(0f, 0.6f))
    val primary: Color get() = accentPrimary
    val primaryContainer: Color get() = accentContainer
    val tertiary: Color get() = textSecondary
    val tertiaryContainer: Color get() = chipBg
    val hudSurface: Color get() = panelGlass

    // Additional properties for Compose Material3 compatibility
    val iconBadgeContainer: Color get() = accentContainer.copy(alpha = accentContainer.alpha.coerceIn(0f, 0.3f))
    val iconBadgeBorder: Color get() = borderSoft.copy(alpha = borderSoft.alpha.coerceIn(0f, 0.5f))
    val iconBadgeTint: Color get() = textPrimary
}

val LocalGlassPalette = staticCompositionLocalOf {
    resolveGlassPalette(LiquidGlassVariant.CLEAR_GLASS, DayPeriod.NIGHT)
}

/* ========================================================================
   CRISTAL — Translucidez leve estilo Apple tvOS com brilho especular 1.dp no topo,
   texto antracite #191C20 em Dia e branco cristalino #F8FAFC em Noite (tokens Stitch)
   ======================================================================== */
private val GlassCristalDay = GlassPalette(
    variant = LiquidGlassVariant.CLEAR_GLASS,
    dayPeriod = DayPeriod.DAY,
    scrimOverlay = Color(0x0F0F172A),                 // rgba(15, 23, 42, 0.06)
    hudTopGradientColors = emptyList(),
    topbarBg = Color(0xB3FFFFFF),                     // glass-bar Dia: #FFFFFF @ 0.70
    topbarBorder = Color(0xC7FFFFFF),                 // 1px solid #FFFFFF @ 0.78
    topbarSheenColors = listOf(Color(0xF2FFFFFF), Color(0x00FFFFFF)), // specular top 0.95
    panelGlass = Color(0x9EFFFFFF),                   // glass-panel Dia: #FFFFFF @ 0.62
    cardGlass = Color(0xB3FFFFFF),                    // card-rest Dia: #FFFFFF @ 0.70
    elevatedGlass = Color(0xD9FFFFFF),                // #FFFFFF @ 0.85
    chipBg = Color(0xB3FFFFFF),                       // #FFFFFF @ 0.70
    chipSelectedBg = Color(0xFF0E6BA8),               // primary-container Dia (pílula ativa)
    tabSelectedBg = Color(0xFF0E6BA8),                // primary-container Dia
    capsuleLight = Color(0xE6F7F9FF),
    textPrimary = Color(0xFF191C20),                  // on-surface Dia (#191C20)
    textSecondary = Color(0xFF404750),                // on-surface-variant Dia (#404750)
    textMuted = Color(0xFF525962),                    // outline Dia ajustado para WCAG AA >= 4.5:1 sobre painéis claros (#717881 -> #525962)
    textOnWallpaper = Color(0xFF191C20),              // texto com halo luminoso em Dia
    textOnLightCapsule = Color(0xFF191C20),
    borderSoft = Color(0x85FFFFFF),                   // card-rest border #FFFFFF @ 0.52
    borderStrong = Color(0xB8FFFFFF),                 // glass-panel border #FFFFFF @ 0.72
    accentPrimary = Color(0xFF005284),                // primary Dia (#005284)
    accentOnPrimary = Color(0xFFFFFFFF),
    accentContainer = Color(0xFF0E6BA8),              // primary-container Dia (#0E6BA8)
    focusBg = Color(0xE0FFFFFF),                      // card-focused Dia: #FFFFFF @ 0.88
    focusGradientColors = emptyList(),
    focusText = Color(0xFF191C20),
    focusSubtext = Color(0xFF404750),
    focusRingColor = Color(0xFF0284C7),               // focus-ring-dia (#0284C7)
    focusRingWidth = 2.5.dp,
    radiusCard = 22.dp,
    radiusSection = 22.dp,
    radiusTile = 22.dp,
    prismaEdgeColors = emptyList(),
    allowTopBarSheen = true,
    allowMirrorShader = false,
    usePrismaGradientFocus = false,
    isLightCapsuleSurface = true,
)

private val GlassCristalNight = GlassPalette(
    variant = LiquidGlassVariant.CLEAR_GLASS,
    dayPeriod = DayPeriod.NIGHT,
    scrimOverlay = Color(0x5C000000),                 // rgba(0, 0, 0, 0.36)
    hudTopGradientColors = listOf(Color(0x66000000), Color.Transparent),
    topbarBg = Color(0xC2121826),                     // glass-bar Noite: #121826 @ 0.76 (WCAG AA sobre neve/céu claro)
    topbarBorder = Color(0x29FFFFFF),                 // 1px solid #FFFFFF @ 0.16
    topbarSheenColors = listOf(Color(0x42FFFFFF), Color(0x00FFFFFF)), // specular top 0.26
    panelGlass = Color(0xC2121826),                   // glass-panel Noite: #121826 @ 0.76
    cardGlass = Color(0xA6182030),                    // card-rest Noite: #182030 @ 0.65
    elevatedGlass = Color(0xB81E2C44),                // #1E2C44 @ 0.72
    chipBg = Color(0xA6182030),                       // #182030 @ 0.65
    chipSelectedBg = Color(0xFF99CBFF),               // primary Noite (pílula ativa)
    tabSelectedBg = Color(0xFF99CBFF),                // primary Noite
    capsuleLight = Color(0xE6F7F9FF),
    textPrimary = Color(0xFFF8FAFC),                  // on-surface Noite (#F8FAFC)
    textSecondary = Color(0xFFC0C7D1),                // on-surface-variant Noite (#C0C7D1)
    textMuted = Color(0xFF8A919B),                    // outline Noite (#8A919B)
    textOnWallpaper = Color(0xFFF8FAFC),
    textOnLightCapsule = Color(0xFF191C20),
    borderSoft = Color(0x17FFFFFF),                   // card-rest border #FFFFFF @ 0.09
    borderStrong = Color(0x24FFFFFF),                 // glass-panel border #FFFFFF @ 0.14
    accentPrimary = Color(0xFF99CBFF),                // primary Noite (#99CBFF)
    accentOnPrimary = Color(0xFF003354),              // on-primary Noite (#003354)
    accentContainer = Color(0xFF0E6BA8),              // primary-container Noite (#0E6BA8)
    focusBg = Color(0xAD1E2C44),                      // card-focused Noite: #1E2C44 @ 0.68
    focusGradientColors = emptyList(),
    focusText = Color(0xFFF8FAFC),
    focusSubtext = Color(0xFFC0C7D1),
    focusRingColor = Color(0xFF7DD3FC),               // focus-ring-noite (#7DD3FC)
    focusRingWidth = 2.5.dp,
    radiusCard = 22.dp,
    radiusSection = 22.dp,
    radiusTile = 22.dp,
    prismaEdgeColors = emptyList(),
    allowTopBarSheen = true,
    allowMirrorShader = false,
    usePrismaGradientFocus = false,
    isLightCapsuleSurface = false,
)

fun resolveGlassPalette(
    variant: LiquidGlassVariant = LiquidGlassVariant.CLEAR_GLASS,
    period: DayPeriod,
): GlassPalette = if (period == DayPeriod.DAY) GlassCristalDay else GlassCristalNight
