package io.pureg.launcher.feature.media

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService

/**
 * Serviço de escuta de notificações exigido pelo [android.media.session.MediaSessionManager]
 * para observar sessões ativas de apps como Spotify, YouTube, YouTube Music, rádio e podcasts.
 */
class PureGMediaNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        onConnectionStateChanged?.invoke(true)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        onConnectionStateChanged?.invoke(false)
    }

    companion object {
        @Volatile
        private var onConnectionStateChanged: ((Boolean) -> Unit)? = null

        fun setConnectionListener(listener: ((Boolean) -> Unit)?) {
            onConnectionStateChanged = listener
        }

        fun componentName(context: Context): ComponentName {
            return ComponentName(context, PureGMediaNotificationListener::class.java)
        }

        fun isEnabled(context: Context): Boolean {
            val enabledListeners = runCatching {
                Settings.Secure.getString(
                    context.contentResolver,
                    "enabled_notification_listeners",
                )
            }.getOrNull().orEmpty()

            if (enabledListeners.isBlank()) return false
            val component = componentName(context)
            val fullName = component.flattenToString()
            val shortName = component.flattenToShortString()
            return enabledListeners.split(':').any { entry ->
                entry.equals(fullName, ignoreCase = true) ||
                    entry.equals(shortName, ignoreCase = true)
            }
        }
    }
}
