package io.pureg.launcher.core.system

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/**
 * Lança intents de definições do sistema e da TV de forma segura, sem exceções não tratadas.
 */
object SystemIntentHelper {

    fun openSystemSettings(context: Context): Boolean {
        return launchFirstAvailable(
            context = context,
            intents = listOf(
                Intent(Settings.ACTION_SETTINGS),
            ),
        )
    }

    fun openNetworkSettings(context: Context): Boolean {
        return launchFirstAvailable(
            context = context,
            intents = listOf(
                Intent(Settings.ACTION_WIFI_SETTINGS),
                Intent("android.settings.WIRELESS_SETTINGS"),
                Intent(Settings.ACTION_SETTINGS),
            ),
        )
    }

    fun openBluetoothSettings(context: Context): Boolean {
        return launchFirstAvailable(
            context = context,
            intents = listOf(
                Intent(Settings.ACTION_BLUETOOTH_SETTINGS),
                Intent("android.settings.ADD_ACCESSORY"),
                Intent(Settings.ACTION_SETTINGS),
            ),
        )
    }

    fun openManageAppsSettings(context: Context): Boolean {
        return launchFirstAvailable(
            context = context,
            intents = listOf(
                Intent(Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS),
                Intent(Settings.ACTION_APPLICATION_SETTINGS),
                Intent(Settings.ACTION_SETTINGS),
            ),
        )
    }

    fun openAppDetailsSettings(
        context: Context,
        packageName: String = context.packageName,
    ): Boolean {
        val packageUri = Uri.fromParts("package", packageName, null)
        return launchFirstAvailable(
            context = context,
            intents = listOf(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri),
                Intent(Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS),
                Intent(Settings.ACTION_SETTINGS),
            ),
        )
    }

    fun openNotificationListenerSettings(context: Context): Boolean {
        return launchFirstAvailable(
            context = context,
            intents = listOf(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
                Intent(Settings.ACTION_SETTINGS),
            ),
        )
    }

    fun openDreamSettings(context: Context): Boolean {
        return launchFirstAvailable(
            context = context,
            intents = listOf(
                Intent(Settings.ACTION_DREAM_SETTINGS),
                Intent(Settings.ACTION_DISPLAY_SETTINGS),
                Intent(Settings.ACTION_SETTINGS),
            ),
        )
    }

    fun startSystemScreensaver(context: Context): Boolean {
        return launchFirstAvailable(
            context = context,
            intents = listOf(
                Intent(Intent.ACTION_MAIN).apply {
                    setClassName("com.android.systemui", "com.android.systemui.Somnambulator")
                },
                Intent("android.intent.action.DREAM"),
            ),
        )
    }

    fun openHomeLauncherSettings(context: Context): Boolean {
        return launchFirstAvailable(
            context = context,
            intents = listOf(
                Intent(Settings.ACTION_HOME_SETTINGS),
                Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
                Intent(Settings.ACTION_SETTINGS),
            ),
        )
    }

    fun openAccessibilitySettings(context: Context): Boolean {
        return launchFirstAvailable(
            context = context,
            intents = listOf(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
                // Google TV / Android TV 14: algumas builds só expõem a entrada por componente.
                Intent().apply {
                    component = ComponentName(
                        "com.android.tv.settings",
                        "com.android.tv.settings.accessibility.AccessibilityActivity",
                    )
                },
                Intent().apply {
                    component = ComponentName(
                        "com.android.settings",
                        "com.android.settings.Settings\$AccessibilitySettingsActivity",
                    )
                },
                Intent(Settings.ACTION_SETTINGS),
            ),
        )
    }

    fun openTvInputsOrDisplaySettings(context: Context): Boolean {
        return launchFirstAvailable(
            context = context,
            intents = listOf(
                Intent("android.settings.TV_SETTINGS"),
                Intent("com.android.tv.action.OPEN_INPUT_PICKER"),
                Intent(Settings.ACTION_DISPLAY_SETTINGS),
                Intent(Settings.ACTION_SOUND_SETTINGS),
                Intent(Settings.ACTION_SETTINGS),
            ),
        )
    }

    fun openTvPictureAndSoundSettings(context: Context): Boolean {
        return launchFirstAvailable(
            context = context,
            intents = listOf(
                Intent("android.settings.PICTURE_SETTINGS"),
                Intent(Settings.ACTION_DISPLAY_SETTINGS),
                Intent(Settings.ACTION_SOUND_SETTINGS),
                Intent(Settings.ACTION_SETTINGS),
            ),
        )
    }

    private fun launchFirstAvailable(context: Context, intents: List<Intent>): Boolean {
        val packageManager = context.packageManager
        for (baseIntent in intents) {
            val intent = Intent(baseIntent).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(packageManager) != null) {
                try {
                    context.startActivity(intent)
                    return true
                } catch (_: ActivityNotFoundException) {
                    continue
                } catch (_: SecurityException) {
                    continue
                }
            }
        }
        return false
    }
}
