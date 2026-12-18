package io.pureg.launcher.core.wallpaper

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.pureg.launcher.R

/**
 * Estilo de fundo estático leve usado quando o Wallpaper Dinâmico está desligado.
 * Cada estilo tem o seu fundo temático em variante Dia e Noite ([backgroundRes]).
 */
enum class StaticWallpaperStyle(
    val storedValue: String,
    @StringRes val labelRes: Int,
    @DrawableRes val dayBackgroundRes: Int,
    @DrawableRes val nightBackgroundRes: Int,
) {
    SYSTEM_THEME(
        "SYSTEM_THEME",
        R.string.settings_static_wp_theme,
        R.drawable.img_static_bg_theme_day,
        R.drawable.img_static_bg_theme_night,
    ),
    PUREG_BRAND(
        "PUREG_BRAND",
        R.string.settings_static_wp_brand,
        R.drawable.img_static_bg_brand_day,
        R.drawable.img_static_bg_brand_night,
    ),
    SLATE_GRADIENT(
        "SLATE_GRADIENT",
        R.string.settings_static_wp_slate,
        R.drawable.img_static_bg_slate_day,
        R.drawable.img_static_bg_slate_night,
    ),
    SOLID_MINIMAL(
        "SOLID_MINIMAL",
        R.string.settings_static_wp_minimal,
        R.drawable.img_static_bg_minimal_day,
        R.drawable.img_static_bg_minimal_night,
    ),
    NOTHING_DOT_GRID(
        "NOTHING_DOT_GRID",
        R.string.settings_static_wp_nothing_dots,
        R.drawable.img_static_bg_dots_day,
        R.drawable.img_static_bg_dots_night,
    ),
    NOTHING_TECH_GRID(
        "NOTHING_TECH_GRID",
        R.string.settings_static_wp_nothing_grid,
        R.drawable.img_static_bg_grid_day,
        R.drawable.img_static_bg_grid_night,
    ),
    GLASS_ALPINE_LAKE(
        "GLASS_ALPINE_LAKE",
        R.string.settings_static_wp_glass_alpine,
        R.drawable.img_static_bg_alpine_day,
        R.drawable.img_static_bg_alpine_night,
    ),
    GLASS_ATMOSPHERIC(
        "GLASS_ATMOSPHERIC",
        R.string.settings_static_wp_glass_atmospheric,
        R.drawable.img_static_bg_atmospheric_day,
        R.drawable.img_static_bg_atmospheric_night,
    ),
    ;

    fun backgroundRes(isDay: Boolean): Int = if (isDay) dayBackgroundRes else nightBackgroundRes

    companion object {
        fun fromStored(raw: String?): StaticWallpaperStyle =
            entries.firstOrNull { it.storedValue.equals(raw, ignoreCase = true) } ?: SYSTEM_THEME
    }
}
