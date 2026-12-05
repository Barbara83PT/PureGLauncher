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
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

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
    private var christmasPackFilesCache: Set<String>? = null

    @Volatile
    private var defaultMoonFilesCache: Set<String>? = null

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
        christmasPackFilesCache = runCatching {
            appContext.assets.list(CHRISTMAS_PACK_ASSET_DIR)?.toSet().orEmpty()
        }.getOrDefault(emptySet())
        defaultMoonFilesCache = runCatching {
            appContext.assets.list(MOON_ASSET_DIR)?.toSet().orEmpty()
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
        val subdirs = Season.entries.map { it.assetKey } + listOf(MOON_SUBDIR, MASKS_SUBDIR)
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

    override fun resolveMoonSpriteUri(phaseIndex: Int): String? {
        val fileName = "moon_${phaseIndex.coerceIn(0, 7)}.webp"
        val cachedMoonFiles = cachedFilesBySubdir[MOON_SUBDIR].orEmpty()
        if (fileName in cachedMoonFiles) {
            return Uri.fromFile(File(File(packsCacheRoot, MOON_SUBDIR), fileName)).toString()
        }
        if (fileName in defaultMoonFilesCache.orEmpty()) {
            return "$ANDROID_ASSET_PREFIX$MOON_ASSET_DIR/$fileName"
        }
        return null
    }

    override fun resolveSkyMaskUri(): String? = resolveSharedMaskUri(SKY_MASK_FILE)

    override fun resolveWaterMaskUri(): String? = resolveSharedMaskUri(WATER_MASK_FILE)

    override fun resolveChristmasUri(
        period: DayPeriod,
        condition: WeatherCondition,
    ): String? {
        val available = christmasPackFilesCache.orEmpty()
        if (available.isEmpty()) return null

        val periodChain = when (period) {
            DayPeriod.DAY -> listOf(DayPeriod.DAY, DayPeriod.TWILIGHT, DayPeriod.NIGHT)
            DayPeriod.TWILIGHT -> listOf(DayPeriod.TWILIGHT, DayPeriod.DAY, DayPeriod.NIGHT)
            DayPeriod.NIGHT -> listOf(DayPeriod.NIGHT, DayPeriod.TWILIGHT, DayPeriod.DAY)
        }
        val condChain = listOf(condition, WeatherCondition.SNOW, WeatherCondition.CLEAR).distinct()

        for (p in periodChain) {
            for (c in condChain) {
                val candidate = "christmas_${p.assetKey}_${c.assetKey}.webp"
                if (candidate in available) {
                    return "$ANDROID_ASSET_PREFIX$CHRISTMAS_PACK_ASSET_DIR/$candidate"
                }
            }
        }
        val first = available.sorted().firstOrNull() ?: return null
        return "$ANDROID_ASSET_PREFIX$CHRISTMAS_PACK_ASSET_DIR/$first"
    }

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

    fun countDefaultPackAssets(): Int = defaultPackFilesCache?.size ?: 0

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

    suspend fun syncRemoteSeasonPack(
        manifestUrl: String,
        activeSeason: Season,
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanedUrl = manifestUrl.trim()
        if (!cleanedUrl.startsWith("https://", ignoreCase = true)) {
            return@withContext false
        }
        val manifest = runCatching {
            val json = downloadText(cleanedUrl)
            parseRemoteManifest(json)
        }.getOrNull() ?: return@withContext false

        val entries = manifest.seasons[activeSeason].orEmpty()
        if (entries.isEmpty()) return@withContext false

        val seasonDir = File(packsCacheRoot, activeSeason.assetKey).apply { mkdirs() }
        var downloadedAny = false
        for (entry in entries) {
            if (!isSafeFileName(entry.fileName) || !entry.url.startsWith("https://", ignoreCase = true)) {
                continue
            }
            val destFile = File(seasonDir, entry.fileName)
            if (destFile.isFile && destFile.length() > 0L && entry.sha256 != null &&
                sha256Hex(destFile).equals(entry.sha256, ignoreCase = true)
            ) {
                downloadedAny = true
                continue
            }
            val ok = downloadFileAtomically(entry.url, destFile, entry.sha256)
            if (ok) downloadedAny = true
        }

        if (downloadedAny) {
            pruneUnusedSeasonPacks(activeSeason)
            refreshCachedDirsLocked()
            _indexVersion.update { it + 1L }
        }
        downloadedAny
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

    private fun downloadText(urlString: String): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            connectTimeout = HTTP_TIMEOUT_MS
            readTimeout = HTTP_TIMEOUT_MS
            requestMethod = "GET"
            setRequestProperty("User-Agent", "PureGLauncher/1.2")
        }
        return try {
            val code = connection.responseCode
            if (code !in 200..299) error("HTTP $code")
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun downloadFileAtomically(urlString: String, destFile: File, expectedSha256: String?): Boolean {
        val tmpFile = File(destFile.parentFile, "${destFile.name}.tmp")
        return runCatching {
            val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = HTTP_TIMEOUT_MS
                readTimeout = DOWNLOAD_READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", "PureGLauncher/1.2")
            }
            try {
                if (connection.responseCode !in 200..299) return@runCatching false
                connection.inputStream.use { input ->
                    FileOutputStream(tmpFile).use { output ->
                        input.copyTo(output, bufferSize = 16 * 1024)
                    }
                }
            } finally {
                connection.disconnect()
            }
            if (tmpFile.length() <= 0L) {
                tmpFile.delete()
                return@runCatching false
            }
            if (!expectedSha256.isNullOrBlank() &&
                !sha256Hex(tmpFile).equals(expectedSha256, ignoreCase = true)
            ) {
                tmpFile.delete()
                return@runCatching false
            }
            if (destFile.exists()) {
                destFile.delete()
            }
            if (!tmpFile.renameTo(destFile)) {
                tmpFile.copyTo(destFile, overwrite = true)
                tmpFile.delete()
            }
            true
        }.getOrElse {
            tmpFile.delete()
            false
        }
    }

    private fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(Locale.US, it) }
    }

    companion object {
        private const val DEFAULT_PACK_ASSET_DIR = "wallpapers/packs/default"
        private const val CHRISTMAS_PACK_ASSET_DIR = "wallpapers/packs/christmas"
        private const val MOON_ASSET_DIR = "wallpapers/moon"
        private const val MOON_SUBDIR = "moon"
        private const val MASKS_ASSET_DIR = "wallpapers/masks"
        private const val MASKS_SUBDIR = "masks"
        private const val SKY_MASK_FILE = "sky_mask.webp"
        private const val WATER_MASK_FILE = "water_mask.webp"
        private const val ANDROID_ASSET_PREFIX = "file:///android_asset/"
        private const val FOREGROUND_MASK_SUFFIX = "_foreground_mask.webp"
        private const val HTTP_TIMEOUT_MS = 10_000
        private const val DOWNLOAD_READ_TIMEOUT_MS = 30_000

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
