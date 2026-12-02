package io.pureg.launcher.ui.navigation

import androidx.annotation.StringRes
import io.pureg.launcher.R

enum class LauncherDestination(
    @StringRes val labelRes: Int,
) {
    HOME(R.string.nav_home),
    WATCH_NEXT(R.string.nav_watch_next),
    WIDGETS(R.string.nav_widgets),
    APPS(R.string.nav_apps),
    SETTINGS(R.string.nav_settings);

    companion object {
        val primaryTabs: List<LauncherDestination> = listOf(HOME, WATCH_NEXT, APPS, WIDGETS)
    }
}

enum class SettingsSection {
    APPEARANCE,
    DYNAMIC_WALLPAPER,
    SCREENSAVER,
    WATCH_NEXT,
    CLEANYOURTV,
    SYSTEM,
    ABOUT,
    DEV_LAB,
}
