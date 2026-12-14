package io.pureg.launcher.feature.profiles

import io.pureg.launcher.BuildConfig

/** Notificação real derivada de estado existente (nunca fictícia). */
enum class NotificationKind {
    NOW_PLAYING,
    CONTINUE_WATCHING_PERMISSION,
    SIMKL_NOT_CONNECTED,
    ACCESSIBILITY,
    UPDATE_AVAILABLE,
    DEBLOAT_BRIDGE,
}

object NotificationPolicy {
    fun buildKinds(
        hasNowPlaying: Boolean,
        hasContinueWatchingPermission: Boolean,
        isSimklConnected: Boolean,
        isAccessibilityActive: Boolean,
        hasUpdateAvailable: Boolean,
        isDebloatIncluded: Boolean,
        isDebloatReady: Boolean,
    ): List<NotificationKind> {
        val out = mutableListOf<NotificationKind>()
        if (hasNowPlaying) out += NotificationKind.NOW_PLAYING
        if (!hasContinueWatchingPermission) out += NotificationKind.CONTINUE_WATCHING_PERMISSION
        if (!isSimklConnected) out += NotificationKind.SIMKL_NOT_CONNECTED
        if (!isAccessibilityActive) out += NotificationKind.ACCESSIBILITY
        // Flavor: updater/debloat só existem no GitHub (BuildConfig).
        if (BuildConfig.ENABLE_GITHUB_UPDATER && hasUpdateAvailable) out += NotificationKind.UPDATE_AVAILABLE
        if (BuildConfig.ENABLE_COMPANION_BRIDGE && isDebloatIncluded && !isDebloatReady) {
            out += NotificationKind.DEBLOAT_BRIDGE
        }
        return out
    }
}
