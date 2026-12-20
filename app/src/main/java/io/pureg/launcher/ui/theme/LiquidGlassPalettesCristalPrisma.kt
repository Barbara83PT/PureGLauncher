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
        background = if (day) Color(0xFFF7F9FF) else Color(0xFF101418),
        panelGlass = g.panelGlass,
        panelScrim = if (day) Color(0xB8FFFFFF) else Color(0x99121826),
        cardGlass = g.cardGlass,
        cardFocusedGlass = g.focusBg,
        elevatedGlass = g.elevatedGlass,
        surfaceSelected = g.tabSelectedBg,
        surfaceContainerLowest = if (day) Color(0x99FFFFFF) else Color(0x52121826),
        topBarFloatingBackground = g.topbarBg,
        radialGlow = if (day) Color(0xFFF2F3F9) else Color(0xFF191C20),
        shelfContainer = g.panelGlass,
        shelfSpecularBorder = g.borderStrong,
        onGlass = g.textPrimary,
        onGlassSecondary = g.textSecondary,
        onGlassMuted = g.textMuted,
        onWallpaper = g.textOnWallpaper,
        onWallpaperMuted = if (day) Color(0xFF404750) else Color(0xFFC0C7D1),
        wallpaperTextShadow = if (day) Color(0xD9FFFFFF) else Color(0x7A000000),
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
        switchOffTrack = if (day) Color(0x3D191C20) else Color(0x2EFFFFFF),
        accentSequence = if (day) {
            listOf(
                Color(0xFF005284),
                Color(0xFF0E6BA8),
                Color(0xFF0284C7),
                Color(0xFF48617A),
            )
        } else {
            listOf(
                Color(0xFF99CBFF),
                Color(0xFF7DD3FC),
                Color(0xFF0E6BA8),
                Color(0xFFB0C9E6),
            )
        },
    )
}
