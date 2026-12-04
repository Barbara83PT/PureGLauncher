package io.pureg.launcher.core.wallpaper

import androidx.annotation.StringRes
import io.pureg.launcher.R

/**
 * Estilo de fundo estático leve em Compose usado quando o Wallpaper Dinâmico está desligado.
 */
enum class StaticWallpaperStyle(
    val storedValue: String,
    @StringRes val labelRes: Int,
) {
    SYSTEM_THEME("SYSTEM_THEME", R.string.settings_static_wp_theme),
    PUREG_BRAND("PUREG_BRAND", R.string.settings_static_wp_brand),
    SLATE_GRADIENT("SLATE_GRADIENT", R.string.settings_static_wp_slate),
    SOLID_MINIMAL("SOLID_MINIMAL", R.string.settings_static_wp_minimal),
    NOTHING_DOT_GRID("NOTHING_DOT_GRID", R.string.settings_static_wp_nothing_dots),
    NOTHING_TECH_GRID("NOTHING_TECH_GRID", R.string.settings_static_wp_nothing_grid),
    GLASS_ALPINE_LAKE("GLASS_ALPINE_LAKE", R.string.settings_static_wp_glass_alpine),
    GLASS_ATMOSPHERIC("GLASS_ATMOSPHERIC", R.string.settings_static_wp_glass_atmospheric),
    ;

    companion object {
        fun fromStored(raw: String?): StaticWallpaperStyle =
            entries.firstOrNull { it.storedValue.equals(raw, ignoreCase = true) } ?: SYSTEM_THEME
    }
}
