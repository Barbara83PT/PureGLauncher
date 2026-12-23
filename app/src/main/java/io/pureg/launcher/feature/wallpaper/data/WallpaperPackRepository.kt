package io.pureg.launcher.feature.wallpaper.data

import android.content.Context
import android.net.Uri
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.Season
import io.pureg.launcher.feature.wallpaper.domain.WallpaperAssetLookup
import io.pureg.launcher.feature.wallpaper.domain.WallpaperFallbackPlanner
import io.pureg.launcher.feature.wallpaper.domain.WeatherCondition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * Gere os assets locais empacotados em `assets/wallpapers/` e packs sazonais descarregados
 * em cache local (`filesDir/wallpaper_packs/{season}/`), garantindo fallback em cascata seguro.
 */
class WallpaperPackRepository(context: Context) : WallpaperAssetLookup {

    data class RemotePackEntry(
        val fileName: String,
        val url: String,
        val sha256: String? = null,
    )

    data class RemotePackManifest(
        val version: Int,
        val seasons: Map<Season, List<RemotePackEntry>>,
    )

    private val appContext = context.applicationContext
    private val packsCacheRoot = File(appContext.filesDir, "wallpaper_packs")

    @Volatile
    private var defaultPackFilesCache: Set<String>? = null

    @Volatile
    private var defaultMaskFilesCache: Set<String>? = null

    @Volatile
    private var cachedFilesBySubdir: Map<String, Set<String>> = emptyMap()

    @Volatile
    private var isIndexWarmed = false

    private val _indexVersion = MutableStateFlow(0L)
    val indexVersion: StateFlow<Long> = _indexVersion.asStateFlow()

    suspend fun warmUpIndex() {
        if (isIndexWarmed) return
        withContext(Dispatchers.IO) {
            if (isIndexWarmed) return@withContext
            reloadIndexLocked()
        }
    }

    @Synchronized
    private fun reloadIndexLocked() {
        defaultPackFilesCache = runCatching {
            appContext.assets.list(DEFAULT_PACK_ASSET_DIR)?.toSet().orEmpty()
        }.getOrDefault(emptySet())
        defaultMaskFilesCache = runCatching {
            appContext.assets.list(MASKS_ASSET_DIR)?.toSet().orEmpty()
        }.getOrDefault(emptySet())
        refreshCachedDirsLocked()
        isIndexWarmed = true
        _indexVersion.update { it + 1L }
    }

    @Synchronized
    private fun refreshCachedDirsLocked() {
        if (!packsCacheRoot.isDirectory) {
            cachedFilesBySubdir = emptyMap()
            return
        }
        val subdirs = Season.entries.map { it.assetKey } + listOf(MASKS_SUBDIR)
        val next = HashMap<String, Set<String>>(subdirs.size)
        for (subdir in subdirs) {
            val dir = File(packsCacheRoot, subdir)
            val files = if (dir.isDirectory) {
                dir.listFiles()
                    ?.asSequence()
                    ?.filter { it.isFile && it.length() > 0L }
                    ?.map { it.name }
                    ?.toSet()
                    .orEmpty()
            } else {
                emptySet()
            }
            if (files.isNotEmpty()) {
                next[subdir] = files
            }
        }
        cachedFilesBySubdir = next
    }

    override fun resolvePrimaryUri(
        season: Season,
        period: DayPeriod,
        condition: WeatherCondition,
    ): String {
        val candidates = WallpaperFallbackPlanner.buildPrimaryCandidates(season, period, condition)
        for ((candidateSeason, fileName) in candidates) {
            resolveCandidateUri(candidateSeason, fileName)?.let { return it }
        }
        return "$ANDROID_ASSET_PREFIX$DEFAULT_PACK_ASSET_DIR/${WallpaperFallbackPlanner.FALLBACK_BASE_ASSET}"
    }

    override fun resolveFlashUri(
        season: Season,
        period: DayPeriod,
        condition: WeatherCondition,
    ): String? {
        val candidates = WallpaperFallbackPlanner.buildFlashCandidates(season, period, condition)
        for ((candidateSeason, fileName) in candidates) {
            resolveCandidateUri(candidateSeason, fileName)?.let { return it }
        }
        return null
    }

    override fun resolveForegroundMaskUri(season: Season): String? {
        val seasonMask = "${season.assetKey}$FOREGROUND_MASK_SUFFIX"
        resolveCandidateUri(season, seasonMask)?.let { return it }
        if (season != Season.SUMMER) {
            val summerMask = "${Season.SUMMER.assetKey}$FOREGROUND_MASK_SUFFIX"
            resolveCandidateUri(Season.SUMMER, summerMask)?.let { return it }
        }
        return null
    }

    override fun resolveSkyMaskUri(): String? = resolveSharedMaskUri(SKY_MASK_FILE)

    override fun resolveWaterMaskUri(): String? = resolveSharedMaskUri(WATER_MASK_FILE)

    private fun resolveSharedMaskUri(fileName: String): String? {
        val cachedMaskFiles = cachedFilesBySubdir[MASKS_SUBDIR].orEmpty()
        if (fileName in cachedMaskFiles) {
            return Uri.fromFile(File(File(packsCacheRoot, MASKS_SUBDIR), fileName)).toString()
        }
        if (fileName in defaultMaskFilesCache.orEmpty()) {
            return "$ANDROID_ASSET_PREFIX$MASKS_ASSET_DIR/$fileName"
        }
        return null
    }

    fun pruneUnusedSeasonPacks(keepSeason: Season) {
        if (!packsCacheRoot.isDirectory) return
        val keepDirName = keepSeason.assetKey
        val seasonDirNames = Season.entries.map { it.assetKey }.toSet()
        var removedAny = false
        packsCacheRoot.listFiles()?.forEach { child ->
            if (child.isDirectory && child.name in seasonDirNames && child.name != keepDirName) {
                if (child.deleteRecursively()) {
                    removedAny = true
                }
            }
        }
        if (removedAny) {
            refreshCachedDirsLocked()
            _indexVersion.update { it + 1L }
        }
    }

    private fun resolveCandidateUri(season: Season, fileName: String): String? {
        val cachedSeasonFiles = cachedFilesBySubdir[season.assetKey].orEmpty()
        if (fileName in cachedSeasonFiles) {
            return Uri.fromFile(File(File(packsCacheRoot, season.assetKey), fileName)).toString()
        }
        if (fileName in defaultPackFilesCache.orEmpty()) {
            return "$ANDROID_ASSET_PREFIX$DEFAULT_PACK_ASSET_DIR/$fileName"
        }
        return null
    }

    companion object {
        private const val DEFAULT_PACK_ASSET_DIR = "wallpapers/packs/default"
        private const val MASKS_ASSET_DIR = "wallpapers/masks"
        private const val MASKS_SUBDIR = "masks"
        private const val SKY_MASK_FILE = "sky_mask.webp"
        private const val WATER_MASK_FILE = "water_mask.webp"
        private const val ANDROID_ASSET_PREFIX = "file:///android_asset/"
        private const val FOREGROUND_MASK_SUFFIX = "_foreground_mask.webp"

        private fun isSafeFileName(fileName: String): Boolean {
            return fileName.isNotBlank() &&
                !fileName.contains('/') &&
                !fileName.contains('\\') &&
                !fileName.contains("..") &&
                fileName.endsWith(".webp", ignoreCase = true)
        }

        fun parseRemoteManifest(json: String): RemotePackManifest? {
            return runCatching {
                val root = JSONObject(json)
                val version = root.optInt("version", 1)
                val seasonsObj = root.optJSONObject("seasons") ?: return null
                val map = linkedMapOf<Season, List<RemotePackEntry>>()
                for (season in Season.entries) {
                    val arr = seasonsObj.optJSONArray(season.assetKey) ?: continue
                    val list = buildList {
                        for (i in 0 until arr.length()) {
                            val item = arr.optJSONObject(i) ?: continue
                            val file = item.optString("file").trim()
                            val url = item.optString("url").trim()
                            val sha = item.optString("sha256").trim().takeIf { it.isNotEmpty() }
                            if (isSafeFileName(file) && url.startsWith("https://", ignoreCase = true)) {
                                add(RemotePackEntry(fileName = file, url = url, sha256 = sha))
                            }
                        }
                    }
                    if (list.isNotEmpty()) {
                        map[season] = list
                    }
                }
                RemotePackManifest(version = version, seasons = map)
            }.getOrNull()
        }
    }
}
