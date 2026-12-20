package io.pureg.launcher.feature.watchnext

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build

enum class SimklPlaybackTarget {
    AUTO,
    STREMIO,
    JELLYFIN,
    KODI,
    ANDROID_TV_SEARCH;

    companion object {
        fun fromStored(raw: String?): SimklPlaybackTarget {
            return entries.firstOrNull { it.name == raw } ?: AUTO
        }
    }
}

/**
 * Resolve e executa a abertura de itens vindos do Simkl em apps instalados na TV
 * (Stremio -> Jellyfin -> Kodi -> Pesquisa Android TV), com proteção total contra
 * [ActivityNotFoundException] e ausência de `imdbId`.
 */
object SimklPlaybackResolver {

    val STREMIO_PACKAGES = listOf("com.stremio.one", "com.stremio.tv")
    val JELLYFIN_PACKAGES = listOf("org.jellyfin.androidtv", "org.jellyfin.mobile")
    val KODI_PACKAGES = listOf("org.xbmc.kodi")

    fun buildStremioDetailUri(imdbId: String?, mediaType: String?): String? {
        val cleanImdb = imdbId?.trim()?.takeIf { it.startsWith("tt") } ?: return null
        val stremioType = when (mediaType?.trim()?.lowercase()) {
            "show", "tv", "series", "anime" -> "series"
            else -> "movie"
        }
        return "stremio:///detail/$stremioType/$cleanImdb"
    }

    fun resolveEffectiveTarget(
        preferred: SimklPlaybackTarget,
        installedPackages: Set<String>,
    ): SimklPlaybackTarget {
        if (preferred != SimklPlaybackTarget.AUTO) return preferred
        return when {
            STREMIO_PACKAGES.any { it in installedPackages } -> SimklPlaybackTarget.STREMIO
            JELLYFIN_PACKAGES.any { it in installedPackages } -> SimklPlaybackTarget.JELLYFIN
            KODI_PACKAGES.any { it in installedPackages } -> SimklPlaybackTarget.KODI
            else -> SimklPlaybackTarget.ANDROID_TV_SEARCH
        }
    }

    fun openSimklItem(
        context: Context,
        item: ContinueWatchingItem,
        preferredTarget: SimklPlaybackTarget,
    ): Boolean {
        val pm = context.packageManager
        val installed = getInstalledCandidates(pm)
        val effective = resolveEffectiveTarget(preferredTarget, installed)

        return when (effective) {
            SimklPlaybackTarget.STREMIO -> tryOpenStremio(context, pm, item) || openAndroidTvSearch(context, item.title)
            SimklPlaybackTarget.JELLYFIN -> tryLaunchAnyPackage(context, pm, JELLYFIN_PACKAGES) || openAndroidTvSearch(context, item.title)
            SimklPlaybackTarget.KODI -> tryLaunchAnyPackage(context, pm, KODI_PACKAGES) || openAndroidTvSearch(context, item.title)
            SimklPlaybackTarget.ANDROID_TV_SEARCH,
            SimklPlaybackTarget.AUTO -> openAndroidTvSearch(context, item.title)
        }
    }

    private fun tryOpenStremio(
        context: Context,
        pm: PackageManager,
        item: ContinueWatchingItem,
    ): Boolean {
        val deepLink = buildStremioDetailUri(item.imdbId, item.mediaType)
        if (deepLink != null) {
            val openedDeepLink = try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(deepLink)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true
            } catch (_: ActivityNotFoundException) {
                false
            } catch (_: Throwable) {
                false
            }
            if (openedDeepLink) return true
        }
        return tryLaunchAnyPackage(context, pm, STREMIO_PACKAGES)
    }

    private fun tryLaunchAnyPackage(
        context: Context,
        pm: PackageManager,
        packages: List<String>,
    ): Boolean {
        for (pkg in packages) {
            val intent = pm.getLeanbackLaunchIntentForPackage(pkg)
                ?: pm.getLaunchIntentForPackage(pkg)
                ?: continue
            val launched = try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            } catch (_: ActivityNotFoundException) {
                false
            } catch (_: Throwable) {
                false
            }
            if (launched) return true
        }
        return false
    }

    private fun openAndroidTvSearch(context: Context, title: String): Boolean {
        val cleanTitle = title.trim()
        val intents = listOf(
            Intent(Intent.ACTION_SEARCH).apply {
                putExtra(SearchManager.QUERY, cleanTitle)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent("android.intent.action.GLOBAL_SEARCH").apply {
                putExtra(SearchManager.QUERY, cleanTitle)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
        for (intent in intents) {
            val launched = try {
                context.startActivity(intent)
                true
            } catch (_: ActivityNotFoundException) {
                false
            } catch (_: Throwable) {
                false
            }
            if (launched) return true
        }
        return false
    }

    private fun getInstalledCandidates(pm: PackageManager): Set<String> {
        val all = STREMIO_PACKAGES + JELLYFIN_PACKAGES + KODI_PACKAGES
        return all.filter { pkg -> isPackageInstalled(pm, pkg) }.toSet()
    }

    private fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: Throwable) {
            false
        }
    }
}
