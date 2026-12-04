package io.pureg.launcher.ui.theme

import androidx.compose.ui.graphics.Color
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod

/**
 * Variante **Cristal** (`CLEAR_GLASS`): translucidez leve estilo tvOS com borda fina luminosa
 * e texto antracite (`#181818`) garantido nas cápsulas claras em Modo Dia.
 */
internal fun buildClearGlassPalette(period: DayPeriod, day: Boolean): LiquidGlassPalette {
    val g = resolveGlassPalette(LiquidGlassVariant.CLEAR_GLASS, period)
    return LiquidGlassPalette(
        dayPeriod = period,
        background = if (day) Color(0xFFE6EEF6) else Color(0xFF07080B),
        panelGlass = g.panelGlass,
        panelScrim = if (day) Color(0xB8FFFFFF) else Color(0x9910141C),
        cardGlass = g.cardGlass,
        cardFocusedGlass = g.focusBg,
        elevatedGlass = g.elevatedGlass,
        surfaceSelected = g.tabSelectedBg,
        surfaceContainerLowest = if (day) Color(0x99FFFFFF) else Color(0x5210141C),
        topBarFloatingBackground = g.topbarBg,
        radialGlow = if (day) Color(0xFFEEF4FA) else Color(0xFF0F1420),
        shelfContainer = g.panelGlass,
        shelfSpecularBorder = g.borderStrong,
        onGlass = g.textPrimary,
        onGlassSecondary = g.textSecondary,
        onGlassMuted = g.textMuted,
        onWallpaper = g.textOnWallpaper,
        onWallpaperMuted = Color(0xFFE2E8F0),
        wallpaperTextShadow = Color(0xB8000000),
        focusPill = g.focusBg,
        onFocusPill = g.focusText,
        borderSoft = g.borderSoft,
        borderStrong = g.borderStrong,
        borderSubtle = g.borderSoft,
        borderSelected = g.borderStrong,
        borderFocused = g.focusRingColor,
        hudSurface = if (day) g.capsuleLight else g.panelGlass,
        hudSurfaceFocused = g.focusBg,
        hudBorder = g.borderStrong,
        hudScrimTop = g.hudTopGradientColors.firstOrNull() ?: Color.Transparent,
        scrim = g.scrimOverlay,
        iconBadgeContainer = g.accentContainer,
        iconBadgeBorder = g.borderSoft,
        iconBadgeTint = g.textPrimary,
        primary = g.accentPrimary,
        primaryContainer = g.accentContainer,
        tertiary = g.textSecondary,
        tertiaryContainer = g.chipBg,
        switchOnTrack = g.accentPrimary,
        switchOnThumb = g.accentOnPrimary,
        switchOffTrack = if (day) Color(0x3D181818) else Color(0x2EFFFFFF),
        accentSequence = if (day) {
            listOf(
                Color(0xFF181818),
                Color(0xFF2D333D),
                Color(0xFF4B5563),
                Color(0xFF6B7280),
            )
        } else {
            listOf(
                Color(0xFFFFFFFF),
                Color(0xFFDCE2EC),
                Color(0xFFA7B0C0),
                Color(0xFF7D8798),
            )
        },
    )
}

/**
 * Variante **Prisma** (`OBSIDIAN_ORIGINAL`): vidro translúcido com reflexo cromático subtil
 * PureG apenas nas arestas e contraste WCAG AAA em Dia e Noite.
 */
internal fun buildObsidianPalette(period: DayPeriod): LiquidGlassPalette {
    val g = resolveGlassPalette(LiquidGlassVariant.OBSIDIAN_ORIGINAL, period)
    val day = period == DayPeriod.DAY
    return LiquidGlassPalette(
        dayPeriod = period,
        background = if (day) Color(0xFFEAF0FA) else Color(0xFF07080C),
        panelGlass = g.panelGlass,
        panelScrim = if (day) Color(0xE8FAFCFF) else Color(0xDB0A0D16),
        cardGlass = g.cardGlass,
        cardFocusedGlass = g.focusBg,
        elevatedGlass = g.elevatedGlass,
        surfaceSelected = g.tabSelectedBg,
        surfaceContainerLowest = if (day) Color(0xCCFFFFFF) else Color(0xCC0A0D16),
        topBarFloatingBackground = g.topbarBg,
        radialGlow = if (day) Color(0xFFEEF3FC) else Color(0xFF120E1C),
        shelfContainer = g.panelGlass,
        shelfSpecularBorder = g.borderStrong,
        onGlass = g.textPrimary,
        onGlassSecondary = g.textSecondary,
        onGlassMuted = g.textMuted,
        onWallpaper = g.textOnWallpaper,
        onWallpaperMuted = Color(0xFFE5EAF5),
        wallpaperTextShadow = Color(0xC2000000),
        focusPill = g.focusBg,
        onFocusPill = g.focusText,
        borderSoft = g.borderSoft,
        borderStrong = g.borderStrong,
        borderSubtle = g.borderSoft,
        borderSelected = g.borderStrong,
        borderFocused = g.focusRingColor,
        hudSurface = g.panelGlass,
        hudSurfaceFocused = g.focusBg,
        hudBorder = g.borderStrong,
        hudScrimTop = g.hudTopGradientColors.firstOrNull() ?: Color.Transparent,
        scrim = g.scrimOverlay,
        iconBadgeContainer = g.accentContainer,
        iconBadgeBorder = g.borderSoft,
        iconBadgeTint = if (day) g.accentPrimary else Color(0xFF9EC5FF),
        primary = g.accentPrimary,
        primaryContainer = g.accentContainer,
        tertiary = Color(0xFFF420A6),
        tertiaryContainer = Color(0x2EF420A6),
        switchOnTrack = g.accentPrimary,
        switchOnThumb = g.accentOnPrimary,
        switchOffTrack = if (day) Color(0x380A0D14) else Color(0x2E8CA8FF),
        accentSequence = listOf(
            Color(0xFF3359D4),
            Color(0xFF4F118C),
            Color(0xFFF420A6),
            Color(0xFFFA6E5F),
            Color(0xFF3BB8CC),
        ),
    )
}
