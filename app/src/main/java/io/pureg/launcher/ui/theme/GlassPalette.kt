package io.pureg.launcher.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod

/**
 * Paleta oficial do tema **PureG Glass** portada fielmente de `glass-lab.html`,
 * cobrindo as 3 variantes (`Monocromo`, `Cristal`, `Prisma`) nos modos **Dia**, **Noite** e **Automático**:
 * - **Monocromo**: vidro fosco limpo e uniforme sem qualquer efeito espelhado/metálico nem gradiente na barra superior.
 * - **Cristal**: translucidez leve estilo tvOS com borda luminosa 1.dp e texto antracite (`#181818`) garantido nas cápsulas claras em Modo Dia.
 * - **Prisma**: vidro translúcido com reflexo cromático subtil PureG apenas nas arestas e contraste WCAG AAA em Dia e Noite.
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
    val focusScaleCard: Float,
    val focusScaleChip: Float,
    val focusScaleTile: Float,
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
    resolveGlassPalette(LiquidGlassVariant.MONOCHROME_ADAPTIVE, DayPeriod.NIGHT)
}

/* ========================================================================
   MONOCROMO — Vidro fosco limpo e uniforme (sem efeito espelhado/metálico
   e SEM gradiente escuro->claro na barra superior)
   ======================================================================== */
private val GlassMonochromeDay = GlassPalette(
    variant = LiquidGlassVariant.MONOCHROME_ADAPTIVE,
    dayPeriod = DayPeriod.DAY,
    scrimOverlay = Color(0x140C121C),                 // rgba(12, 18, 28, 0.08)
    hudTopGradientColors = emptyList(),               // --hud-top-gradient: none
    topbarBg = Color(0xC2F4F6FA),                     // rgba(244, 246, 250, 0.76)
    topbarBorder = Color(0x29181818),                 // rgba(24, 24, 24, 0.16)
    topbarSheenColors = emptyList(),                  // --glass-topbar-sheen: none
    panelGlass = Color(0xCCF6F8FC),                   // rgba(246, 248, 252, 0.80)
    cardGlass = Color(0xD1FAFBFD),                    // rgba(250, 251, 253, 0.82)
    elevatedGlass = Color(0xDBECF0F6),                // rgba(236, 240, 246, 0.86)
    chipBg = Color(0x12181818),                       // rgba(24, 24, 24, 0.07)
    chipSelectedBg = Color(0x29181818),               // rgba(24, 24, 24, 0.16)
    tabSelectedBg = Color(0x24181818),                // rgba(24, 24, 24, 0.14)
    capsuleLight = Color(0xE6F8FAFC),                 // rgba(248, 250, 252, 0.90)
    textPrimary = Color(0xFF181818),                  // #181818
    textSecondary = Color(0xFF374151),                // #374151
    textMuted = Color(0xFF525B6B),                    // #525B6B
    textOnWallpaper = Color(0xFFFFFFFF),              // #FFFFFF
    textOnLightCapsule = Color(0xFF181818),           // #181818
    borderSoft = Color(0x24181818),                   // rgba(24, 24, 24, 0.14)
    borderStrong = Color(0x47181818),                 // rgba(24, 24, 24, 0.28)
    accentPrimary = Color(0xFF181818),                // #181818
    accentOnPrimary = Color(0xFFFFFFFF),              // #FFFFFF
    accentContainer = Color(0x24181818),              // rgba(24, 24, 24, 0.14)
    focusBg = Color(0xF0FFFFFF),                      // rgba(255, 255, 255, 0.94)
    focusGradientColors = emptyList(),
    focusText = Color(0xFF181818),                    // #181818
    focusSubtext = Color(0xFF374151),                 // #374151
    focusRingColor = Color(0xFF181818),               // #181818
    focusRingWidth = 2.5.dp,
    focusScaleCard = 1.01f,
    focusScaleChip = 1.035f,
    focusScaleTile = 1.045f,
    radiusCard = 24.dp,
    radiusSection = 18.dp,
    radiusTile = 20.dp,
    prismaEdgeColors = emptyList(),
    allowTopBarSheen = false,
    allowMirrorShader = false,
    usePrismaGradientFocus = false,
    isLightCapsuleSurface = true,
)

private val GlassMonochromeNight = GlassPalette(
    variant = LiquidGlassVariant.MONOCHROME_ADAPTIVE,
    dayPeriod = DayPeriod.NIGHT,
    scrimOverlay = Color(0x6B06080C),                 // rgba(6, 8, 12, 0.42)
    hudTopGradientColors = emptyList(),               // none
    topbarBg = Color(0xAD1A1C21),                     // rgba(26, 28, 33, 0.68)
    topbarBorder = Color(0x2EFFFFFF),                 // rgba(255, 255, 255, 0.18)
    topbarSheenColors = emptyList(),
    panelGlass = Color(0xB3181A1E),                   // rgba(24, 26, 30, 0.70)
    cardGlass = Color(0xB8121418),                    // rgba(18, 20, 24, 0.72)
    elevatedGlass = Color(0xC222252B),                // rgba(34, 37, 43, 0.76)
    chipBg = Color(0x14FFFFFF),                       // rgba(255, 255, 255, 0.08)
    chipSelectedBg = Color(0x33FFFFFF),               // rgba(255, 255, 255, 0.20)
    tabSelectedBg = Color(0x2EFFFFFF),                // rgba(255, 255, 255, 0.18)
    capsuleLight = Color(0xE6F8FAFC),
    textPrimary = Color(0xFFFFFFFF),                  // #FFFFFF
    textSecondary = Color(0xFFD1D5DB),                // #D1D5DB
    textMuted = Color(0xFF9CA3AF),                    // #9CA3AF
    textOnWallpaper = Color(0xFFFFFFFF),
    textOnLightCapsule = Color(0xFF181818),
    borderSoft = Color(0x29FFFFFF),                   // rgba(255, 255, 255, 0.16)
    borderStrong = Color(0x4DFFFFFF),                 // rgba(255, 255, 255, 0.30)
    accentPrimary = Color(0xFFFFFFFF),                // #FFFFFF
    accentOnPrimary = Color(0xFF111317),              // #111317
    accentContainer = Color(0x33FFFFFF),              // rgba(255, 255, 255, 0.20)
    focusBg = Color(0x3DFFFFFF),                      // rgba(255, 255, 255, 0.24)
    focusGradientColors = emptyList(),
    focusText = Color(0xFFFFFFFF),
    focusSubtext = Color(0xFFE5E7EB),                 // #E5E7EB
    focusRingColor = Color(0xFFFFFFFF),
    focusRingWidth = 2.5.dp,
    focusScaleCard = 1.01f,
    focusScaleChip = 1.035f,
    focusScaleTile = 1.045f,
    radiusCard = 24.dp,
    radiusSection = 18.dp,
    radiusTile = 20.dp,
    prismaEdgeColors = emptyList(),
    allowTopBarSheen = false,
    allowMirrorShader = false,
    usePrismaGradientFocus = false,
    isLightCapsuleSurface = false,
)

/* ========================================================================
   CRISTAL — Translucidez leve estilo tvOS com borda luminosa 1.dp,
   texto antracite #181818 nas cápsulas claras de Dia
   ======================================================================== */
private val GlassCristalDay = GlassPalette(
    variant = LiquidGlassVariant.CLEAR_GLASS,
    dayPeriod = DayPeriod.DAY,
    scrimOverlay = Color(0x0F0A101A),                 // rgba(10, 16, 26, 0.06)
    hudTopGradientColors = emptyList(),
    topbarBg = Color(0xADFFFFFF),                     // rgba(255, 255, 255, 0.68)
    topbarBorder = Color(0xE0FFFFFF),                 // rgba(255, 255, 255, 0.88)
    topbarSheenColors = listOf(Color(0x5CFFFFFF), Color(0x0DFFFFFF)), // linear gradient
    panelGlass = Color(0xADFFFFFF),                   // rgba(255, 255, 255, 0.68)
    cardGlass = Color(0xB8FFFFFF),                    // rgba(255, 255, 255, 0.72)
    elevatedGlass = Color(0xD1FFFFFF),                // rgba(255, 255, 255, 0.82)
    chipBg = Color(0x13181818),                       // rgba(24, 24, 24, 0.075)
    chipSelectedBg = Color(0x29181818),               // rgba(24, 24, 24, 0.16)
    tabSelectedBg = Color(0x21181818),                // rgba(24, 24, 24, 0.13)
    capsuleLight = Color(0xE6F8FAFC),
    textPrimary = Color(0xFF181818),                  // #181818 (garantido!)
    textSecondary = Color(0xFF2D333D),                // #2D333D
    textMuted = Color(0xFF4B5563),                    // #4B5563
    textOnWallpaper = Color(0xFFFFFFFF),
    textOnLightCapsule = Color(0xFF181818),
    borderSoft = Color(0x24181818),                   // rgba(24, 24, 24, 0.14)
    borderStrong = Color(0xE6FFFFFF),                 // rgba(255, 255, 255, 0.90)
    accentPrimary = Color(0xFF181818),                // #181818
    accentOnPrimary = Color(0xFFFFFFFF),
    accentContainer = Color(0x24181818),
    focusBg = Color(0xF2FFFFFF),                      // rgba(255, 255, 255, 0.95)
    focusGradientColors = emptyList(),
    focusText = Color(0xFF181818),
    focusSubtext = Color(0xFF2D333D),
    focusRingColor = Color(0xFF181818),
    focusRingWidth = 2.5.dp,
    focusScaleCard = 1.01f,
    focusScaleChip = 1.035f,
    focusScaleTile = 1.045f,
    radiusCard = 24.dp,
    radiusSection = 18.dp,
    radiusTile = 20.dp,
    prismaEdgeColors = emptyList(),
    allowTopBarSheen = true,
    allowMirrorShader = false,
    usePrismaGradientFocus = false,
    isLightCapsuleSurface = true,
)

private val GlassCristalNight = GlassPalette(
    variant = LiquidGlassVariant.CLEAR_GLASS,
    dayPeriod = DayPeriod.NIGHT,
    scrimOverlay = Color(0x57060A10),                 // rgba(6, 10, 16, 0.34)
    hudTopGradientColors = listOf(Color(0x6B060A10), Color.Transparent),
    topbarBg = Color(0x7510141C),                     // rgba(16, 20, 28, 0.46)
    topbarBorder = Color(0x52FFFFFF),                 // rgba(255, 255, 255, 0.32)
    topbarSheenColors = listOf(Color(0x1AFFFFFF), Color.Transparent),
    panelGlass = Color(0x7510141C),                   // rgba(16, 20, 28, 0.46)
    cardGlass = Color(0x7A0E121A),                    // rgba(14, 18, 26, 0.48)
    elevatedGlass = Color(0x8F181E2A),                // rgba(24, 30, 42, 0.56)
    chipBg = Color(0x17FFFFFF),
    chipSelectedBg = Color(0x38FFFFFF),
    tabSelectedBg = Color(0x2EFFFFFF),
    capsuleLight = Color(0xE6F8FAFC),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFDCE2EC),
    textMuted = Color(0xFFA7B0C0),
    textOnWallpaper = Color(0xFFFFFFFF),
    textOnLightCapsule = Color(0xFF181818),
    borderSoft = Color(0x38FFFFFF),                   // rgba(255, 255, 255, 0.22)
    borderStrong = Color(0x75FFFFFF),                 // rgba(255, 255, 255, 0.46)
    accentPrimary = Color(0xFFFFFFFF),
    accentOnPrimary = Color(0xFF141619),
    accentContainer = Color(0x33FFFFFF),
    focusBg = Color(0x3DFFFFFF),                      // rgba(255, 255, 255, 0.24)
    focusGradientColors = emptyList(),
    focusText = Color(0xFFFFFFFF),
    focusSubtext = Color(0xFFEDF2FF),
    focusRingColor = Color(0xFFFFFFFF),
    focusRingWidth = 2.5.dp,
    focusScaleCard = 1.01f,
    focusScaleChip = 1.035f,
    focusScaleTile = 1.045f,
    radiusCard = 24.dp,
    radiusSection = 18.dp,
    radiusTile = 20.dp,
    prismaEdgeColors = emptyList(),
    allowTopBarSheen = true,
    allowMirrorShader = false,
    usePrismaGradientFocus = false,
    isLightCapsuleSurface = false,
)

/* ========================================================================
   PRISMA — Reflexo cromático subtil PureG nas arestas + Contraste AAA
   ======================================================================== */
private val GlassPrismaDay = GlassPalette(
    variant = LiquidGlassVariant.OBSIDIAN_ORIGINAL,
    dayPeriod = DayPeriod.DAY,
    scrimOverlay = Color(0x120C121C),                 // rgba(12, 18, 28, 0.07)
    hudTopGradientColors = emptyList(),
    topbarBg = Color(0xDBFAFCFF),                     // rgba(250, 252, 255, 0.86)
    topbarBorder = Color(0x573359D4),                 // rgba(51, 89, 212, 0.34)
    topbarSheenColors = listOf(Color(0x173359D4), Color(0x12F420A6), Color(0x1A3BB8CC)),
    panelGlass = Color(0xE0FAFCFF),                   // rgba(250, 252, 255, 0.88)
    cardGlass = Color(0xE6FFFFFF),                    // rgba(255, 255, 255, 0.90)
    elevatedGlass = Color(0xEBF2F6FD),                // rgba(242, 246, 253, 0.92)
    chipBg = Color(0x130A0D14),                       // rgba(10, 13, 20, 0.075)
    chipSelectedBg = Color(0x293359D4),
    tabSelectedBg = Color(0x243359D4),
    capsuleLight = Color(0xE6F8FAFC),
    textPrimary = Color(0xFF090C12),                  // #090C12 (AAA dark ink)
    textSecondary = Color(0xFF1F2937),                // #1F2937
    textMuted = Color(0xFF374151),                    // #374151
    textOnWallpaper = Color(0xFFFFFFFF),
    textOnLightCapsule = Color(0xFF181818),
    borderSoft = Color(0x383359D4),                   // rgba(51, 89, 212, 0.22)
    borderStrong = Color(0x614F118C),                 // rgba(79, 17, 140, 0.38)
    accentPrimary = Color(0xFF2648B8),                // #2648B8
    accentOnPrimary = Color(0xFFFFFFFF),
    accentContainer = Color(0x293359D4),
    focusBg = Color(0xFF4F118C),                      // linear gradient handled via focusGradientColors
    focusGradientColors = listOf(Color(0xFF2B4EC2), Color(0xFF4F118C), Color(0xFFC81686)),
    focusText = Color(0xFFFFFFFF),
    focusSubtext = Color(0xFFF8FAFC),
    focusRingColor = Color(0xFF090C12),
    focusRingWidth = 2.5.dp,
    focusScaleCard = 1.01f,
    focusScaleChip = 1.035f,
    focusScaleTile = 1.045f,
    radiusCard = 24.dp,
    radiusSection = 18.dp,
    radiusTile = 20.dp,
    prismaEdgeColors = listOf(Color(0x473359D4), Color(0x38F420A6), Color(0x4D3BB8CC)), // inset + 1px chromatic
    allowTopBarSheen = true,
    allowMirrorShader = true,
    usePrismaGradientFocus = true,
    isLightCapsuleSurface = true,
)

private val GlassPrismaNight = GlassPalette(
    variant = LiquidGlassVariant.OBSIDIAN_ORIGINAL,
    dayPeriod = DayPeriod.NIGHT,
    scrimOverlay = Color(0x5C080A12),                 // rgba(8, 10, 18, 0.36)
    hudTopGradientColors = listOf(Color(0x70080A12), Color.Transparent),
    topbarBg = Color(0xC70C0F18),                     // rgba(12, 15, 24, 0.78)
    topbarBorder = Color(0x6B8CA8FF),                 // rgba(140, 168, 255, 0.42)
    topbarSheenColors = listOf(Color(0x243359D4), Color(0x14F420A6), Color(0x243BB8CC)),
    panelGlass = Color(0xCC0C0F18),                   // rgba(12, 15, 24, 0.80)
    cardGlass = Color(0xD60A0D16),                    // rgba(10, 13, 22, 0.84)
    elevatedGlass = Color(0xE0121624),                // rgba(18, 22, 36, 0.88)
    chipBg = Color(0x14FFFFFF),
    chipSelectedBg = Color(0x573359D4),
    tabSelectedBg = Color(0x383BB8CC),
    capsuleLight = Color(0xE6F8FAFC),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFE5EAF5),
    textMuted = Color(0xFFB6C0D4),
    textOnWallpaper = Color(0xFFFFFFFF),
    textOnLightCapsule = Color(0xFF181818),
    borderSoft = Color(0x428CA8FF),                   // rgba(140, 168, 255, 0.26)
    borderStrong = Color(0x8F3BB8CC),                 // rgba(59, 184, 204, 0.56)
    accentPrimary = Color(0xFF7CB4FF),                // #7CB4FF
    accentOnPrimary = Color(0xFF090C11),
    accentContainer = Color(0x523359D4),
    focusBg = Color(0xE04F118C),
    focusGradientColors = listOf(Color(0xE03359D4), Color(0xE04F118C), Color(0xD9F420A6)),
    focusText = Color(0xFFFFFFFF),
    focusSubtext = Color(0xFFF1F5F9),
    focusRingColor = Color(0xFFFFFFFF),
    focusRingWidth = 2.5.dp,
    focusScaleCard = 1.01f,
    focusScaleChip = 1.035f,
    focusScaleTile = 1.045f,
    radiusCard = 24.dp,
    radiusSection = 18.dp,
    radiusTile = 20.dp,
    prismaEdgeColors = listOf(Color(0x663359D4), Color(0x4DF420A6), Color(0x663BB8CC)),
    allowTopBarSheen = true,
    allowMirrorShader = true,
    usePrismaGradientFocus = true,
    isLightCapsuleSurface = false,
)

fun resolveGlassPalette(
    variant: LiquidGlassVariant,
    period: DayPeriod,
): GlassPalette {
    val isDay = period == DayPeriod.DAY
    return when (variant) {
        LiquidGlassVariant.MONOCHROME_ADAPTIVE -> if (isDay) GlassMonochromeDay else GlassMonochromeNight
        LiquidGlassVariant.CLEAR_GLASS -> if (isDay) GlassCristalDay else GlassCristalNight
        LiquidGlassVariant.OBSIDIAN_ORIGINAL -> if (isDay) GlassPrismaDay else GlassPrismaNight
    }
}
