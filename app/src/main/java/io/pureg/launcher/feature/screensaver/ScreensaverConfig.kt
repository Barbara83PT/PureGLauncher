package io.pureg.launcher.feature.screensaver

import androidx.compose.runtime.Immutable

/**
 * Configuração individual dos elementos apresentados no protetor de ecrã / ecrã de bloqueio.
 */
@Immutable
data class ScreensaverConfig(
    val showClock: Boolean = true,
    val showWeather: Boolean = true,
    val showWeekday: Boolean = true,
    val showNowPlaying: Boolean = true,
    val isSelectedInSystem: Boolean = false,
) {
    val enabledElementCount: Int
        get() = listOf(showClock, showWeekday, showWeather, showNowPlaying).count { it }
}
