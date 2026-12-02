package io.pureg.launcher.feature.apps

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Helpers para abrir e pedir a desinstalação de aplicações de TV e smartphone.
 */
object AppLaunchHelper {

    fun launchApp(context: Context, app: InstalledApp): Boolean {
        val packageManager = context.packageManager
        val candidates = ArrayList<Intent>(3)

        if (app.hasLeanbackLauncher) {
            packageManager.getLeanbackLaunchIntentForPackage(app.packageName)?.let {
                candidates.add(it)
            }
        }

        if (app.activityName.isNotBlank()) {
            val category = if (app.hasLeanbackLauncher) {
                Intent.CATEGORY_LEANBACK_LAUNCHER
            } else {
                Intent.CATEGORY_LAUNCHER
            }
            candidates.add(
                Intent(Intent.ACTION_MAIN).apply {
                    addCategory(category)
                    component = ComponentName(app.packageName, app.activityName)
                },
            )
        }

        packageManager.getLaunchIntentForPackage(app.packageName)?.let {
            candidates.add(it)
        }

        for (candidate in candidates) {
            val intent = Intent(candidate).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            }
            try {
                context.startActivity(intent)
                return true
            } catch (_: ActivityNotFoundException) {
                continue
            } catch (_: SecurityException) {
                continue
            }
        }
        return false
    }

    /**
     * Abre uma aplicação pelo [packageName], tentando primeiro o intent Leanback TV
     * e depois o intent padrão de launcher.
     */
    fun launchPackage(context: Context, packageName: String): Boolean {
        val packageManager = context.packageManager
        val candidates = listOfNotNull(
            packageManager.getLeanbackLaunchIntentForPackage(packageName),
            packageManager.getLaunchIntentForPackage(packageName),
        )
        for (candidate in candidates) {
            val intent = Intent(candidate).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            }
            try {
                context.startActivity(intent)
                return true
            } catch (_: ActivityNotFoundException) {
                continue
            } catch (_: SecurityException) {
                continue
            }
        }
        return false
    }

    fun requestUninstall(context: Context, packageName: String): Boolean {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (intent.resolveActivity(context.packageManager) == null) {
            return false
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
