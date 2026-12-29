package io.pureg.launcher.feature.debloat

import android.os.Bundle
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import io.pureg.launcher.R
import io.pureg.launcher.core.system.PackageTrustHelper
import io.pureg.launcher.feature.watchnext.WatchNextAdbResult
import io.pureg.launcher.feature.watchnext.WatchNextMapper
import io.pureg.launcher.feature.watchnext.WatchNextOrigin
import io.pureg.launcher.feature.watchnext.WatchNextProgramItem
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Contrato partilhado entre a **PureG Launcher** e a aplicação companheira **PureG Clean Debloat**.
 * Mantido em alinhamento exato com `CleanYourTvBridgeContract` em `io.pureg.cleandebloat`.
 */
object CleanYourTvBridgeContract {
    const val PACKAGE_RELEASE = "io.pureg.cleandebloat"
    const val PACKAGE_DEBUG = "io.pureg.cleandebloat.debug"
    val COMPANION_PACKAGES = listOf(PACKAGE_RELEASE, PACKAGE_DEBUG)

    const val ACTION_BRIDGE_SERVICE = "io.pureg.cleandebloat.action.BRIDGE_SERVICE"
    const val ACTION_OPEN_PANEL = "io.pureg.cleandebloat.action.OPEN_PANEL"
    const val PERMISSION_BRIDGE_SERVICE = "io.pureg.cleandebloat.permission.BRIDGE_SERVICE"

    const val EXTRA_HOST_PACKAGE = "extra_host_package"
    const val EXTRA_THEME_PROFILE = "extra_theme_profile"
    const val EXTRA_THEME_MODE = "extra_theme_mode"
    const val EXTRA_LANGUAGE_TAG = "extra_language_tag"
    const val EXTRA_ULTRA_LIGHT = "extra_ultra_light"
    const val EXTRA_INITIAL_TAB = "extra_initial_tab"

    const val TAB_OVERVIEW = "overview"
    const val TAB_PACKAGES = "packages"
    const val TAB_HOME = "home"
    const val TAB_ADB = "adb"

    fun normalizeProfileName(raw: String?): String? = when (raw?.trim()?.uppercase(Locale.ROOT)) {
        "MATERIAL", "GOOGLE_TV", "MATERIAL_TONAL" -> "GOOGLE_TV"
        "GLASS", "LIQUID_GLASS", "GLASS_CRISTAL" -> "LIQUID_GLASS"
        "NOTHING", "NOTHING_OS", "NOTHING_DOT" -> "NOTHING_OS"
        else -> null
    }

    fun normalizeDayNightMode(raw: String?): String? = when (raw?.trim()?.uppercase(Locale.ROOT)) {
        "AUTO", "SYSTEM" -> "AUTO"
        "DAY", "LIGHT" -> "DAY"
        "NIGHT", "DARK" -> "NIGHT"
        else -> null
    }

    const val KEY_ADB_STATUS = "adb_status"
    const val KEY_ACTIVE_ENDPOINT = "active_endpoint"
    const val KEY_HAS_WRITE_SECURE_SETTINGS = "has_write_secure_settings"
    const val KEY_HAS_READ_TV_LISTINGS = "has_read_tv_listings"
    const val KEY_IS_PUREG_DEFAULT_HOME = "is_pureg_default_home"
    const val KEY_COMPANION_VERSION_NAME = "companion_version_name"
    const val KEY_COMPANION_VERSION_CODE = "companion_version_code"

    const val KEY_WATCH_NEXT_JSON = "watch_next_json"
    const val KEY_ADB_DIAGNOSTIC_SUMMARY = "diagnostic_summary"
    const val KEY_ADB_ERROR_DETAILS = "error_details"
    const val KEY_WATCH_NEXT_RAW_COUNT = "watch_next_raw_count"
    const val KEY_PREVIEW_RAW_COUNT = "preview_raw_count"
    const val KEY_CHANNEL_RAW_COUNT = "channel_raw_count"
}

@Immutable
data class CleanYourTvBridgeStatus(
    val isInstalled: Boolean = false,
    val isTrusted: Boolean = false,
    val isConnected: Boolean = false,
    val companionPackage: String? = null,
    val companionVersionName: String = "",
    val companionVersionCode: Long = 0L,
    val adbStatus: String = "DISCONNECTED",
    val activeEndpoint: String = "",
    val hasWriteSecureSettings: Boolean = false,
    val hasReadTvListings: Boolean = false,
    val isPureGDefaultHome: Boolean = false,
    val trustError: PackageTrustHelper.SignatureTrustResult? = null,
    val matchedFingerprint: String? = null,
) {
    val isReady: Boolean
        get() = isInstalled && isTrusted
}

/**
 * Converte o código de estado ADB devolvido pela ponte AIDL (ex.: `CONNECTED`,
 * `CONNECTING`, `DISCONNECTED`, `ERROR`) num recurso de string traduzido,
 * evitando expor enums crus em inglês na interface.
 */
internal object CompanionAdbStatusFormatter {
    @StringRes
    fun resolveStatusLabelRes(rawStatus: String?): Int =
        when (rawStatus.orEmpty().trim().uppercase(Locale.ROOT)) {
            "CONNECTED", "READY", "ONLINE", "ACTIVE" -> R.string.companion_adb_status_connected
            "CONNECTING", "AUTHORIZING", "PAIRING", "STARTING" -> R.string.companion_adb_status_connecting
            "ERROR", "FAILED", "UNAVAILABLE", "UNAUTHORIZED" -> R.string.companion_adb_status_error
            else -> R.string.companion_adb_status_disconnected
        }
}

internal object CleanYourTvBridgeParser {

    fun mergeStatusBundle(
        base: CleanYourTvBridgeStatus,
        bundle: Bundle?,
    ): CleanYourTvBridgeStatus {
        if (bundle == null) return base
        return base.copy(
            isConnected = true,
            adbStatus = bundle.getString(CleanYourTvBridgeContract.KEY_ADB_STATUS).orEmpty()
                .ifBlank { base.adbStatus },
            activeEndpoint = bundle.getString(CleanYourTvBridgeContract.KEY_ACTIVE_ENDPOINT).orEmpty(),
            hasWriteSecureSettings = bundle.getBoolean(
                CleanYourTvBridgeContract.KEY_HAS_WRITE_SECURE_SETTINGS,
                false,
            ),
            hasReadTvListings = bundle.getBoolean(
                CleanYourTvBridgeContract.KEY_HAS_READ_TV_LISTINGS,
                false,
            ),
            isPureGDefaultHome = bundle.getBoolean(
                CleanYourTvBridgeContract.KEY_IS_PUREG_DEFAULT_HOME,
                false,
            ),
            companionVersionName = bundle.getString(CleanYourTvBridgeContract.KEY_COMPANION_VERSION_NAME)
                .orEmpty()
                .ifBlank { base.companionVersionName },
            companionVersionCode = readCompatibleVersionCode(
                bundle = bundle,
                key = CleanYourTvBridgeContract.KEY_COMPANION_VERSION_CODE,
                fallback = base.companionVersionCode,
            ),
        )
    }

    /**
     * Lê `companion_version_code` de forma compatível com `Long` (contrato atual) e fallback
     * para `Int` (versões antigas do companion que gravavam `putInt` no `Bundle`).
     */
    internal fun readCompatibleVersionCode(
        bundle: Bundle,
        key: String = CleanYourTvBridgeContract.KEY_COMPANION_VERSION_CODE,
        fallback: Long = 0L,
    ): Long = readCompatibleVersionCode(
        rawReader = { bundleKey ->
            @Suppress("DEPRECATION")
            val raw = runCatching { bundle.get(bundleKey) }.getOrNull()
            raw
        },
        longReader = { bundleKey ->
            runCatching { bundle.getLong(bundleKey, Long.MIN_VALUE) }
                .getOrDefault(Long.MIN_VALUE)
        },
        intReader = { bundleKey ->
            runCatching { bundle.getInt(bundleKey, -1) }
                .getOrDefault(-1)
        },
        key = key,
        fallback = fallback,
    )

    internal fun readCompatibleVersionCode(
        rawReader: (String) -> Any?,
        longReader: (String) -> Long,
        intReader: (String) -> Int,
        key: String = CleanYourTvBridgeContract.KEY_COMPANION_VERSION_CODE,
        fallback: Long = 0L,
    ): Long {
        when (val rawValue = rawReader(key)) {
            is Long -> return rawValue
            is Int -> return rawValue.toLong()
            is Number -> return rawValue.toLong()
            else -> Unit
        }
        val asLong = longReader(key)
        if (asLong >= 0L) return asLong
        if (asLong != Long.MIN_VALUE) return fallback
        val asInt = intReader(key)
        if (asInt >= 0) return asInt.toLong()
        return fallback
    }

    internal fun resolveCompatibleVersionCode(
        rawValue: Any?,
        longFallback: Long = Long.MIN_VALUE,
        intFallback: Int = Int.MIN_VALUE,
        defaultValue: Long = 0L,
    ): Long {
        when (rawValue) {
            is Long -> return rawValue
            is Int -> return rawValue.toLong()
            is Number -> return rawValue.toLong()
        }
        if (longFallback != Long.MIN_VALUE) return longFallback
        if (intFallback != Int.MIN_VALUE) return intFallback.toLong()
        return defaultValue
    }

    fun parseWatchNextBundle(bundle: Bundle?): WatchNextAdbResult? {
        if (bundle == null) return null
        return parseWatchNextPayload(
            rawJson = bundle.getString(CleanYourTvBridgeContract.KEY_WATCH_NEXT_JSON).orEmpty(),
            adbStatus = bundle.getString(CleanYourTvBridgeContract.KEY_ADB_STATUS).orEmpty(),
            diagnosticSummary = bundle.getString(CleanYourTvBridgeContract.KEY_ADB_DIAGNOSTIC_SUMMARY)
                .orEmpty(),
            errorDetails = bundle.getString(CleanYourTvBridgeContract.KEY_ADB_ERROR_DETAILS)
                ?.takeIf { it.isNotBlank() },
            watchNextRawCount = bundle.getInt(CleanYourTvBridgeContract.KEY_WATCH_NEXT_RAW_COUNT, 0),
            previewRawCount = bundle.getInt(CleanYourTvBridgeContract.KEY_PREVIEW_RAW_COUNT, 0),
            channelRawCount = bundle.getInt(CleanYourTvBridgeContract.KEY_CHANNEL_RAW_COUNT, 0),
        )
    }

    fun parseWatchNextPayload(
        rawJson: String,
        adbStatus: String,
        diagnosticSummary: String,
        errorDetails: String? = null,
        watchNextRawCount: Int = 0,
        previewRawCount: Int = 0,
        channelRawCount: Int = 0,
    ): WatchNextAdbResult {
        val parsedItems = parseWatchNextJsonArray(rawJson)
        val watchNextItems = mutableListOf<WatchNextProgramItem>()
        val previewItems = mutableListOf<WatchNextProgramItem>()
        val watchNextCounts = linkedMapOf<String, Int>()
        val previewCounts = linkedMapOf<String, Int>()

        parsedItems.forEach { item ->
            if (item.origin == WatchNextOrigin.WATCH_NEXT_PROVIDER) {
                watchNextItems.add(item)
                watchNextCounts[item.packageName] = (watchNextCounts[item.packageName] ?: 0) + 1
            } else {
                previewItems.add(item)
                previewCounts[item.packageName] = (previewCounts[item.packageName] ?: 0) + 1
            }
        }

        val merged = WatchNextMapper.mergeAndDeduplicate(
            watchNextItems = watchNextItems,
            previewChannelItems = previewItems,
        )

        return WatchNextAdbResult(
            watchNextItems = watchNextItems,
            previewItems = previewItems,
            items = merged,
            rawWatchNextPackages = watchNextCounts.keys.toList(),
            rawPreviewPackages = previewCounts.keys.toList(),
            rawChannelPackages = previewCounts.keys.toList(),
            watchNextCountsByPackage = watchNextCounts,
            previewCountsByPackage = previewCounts,
            channelCountsByPackage = previewCounts,
            watchNextRawCount = maxOf(watchNextRawCount, watchNextItems.size),
            previewRawCount = maxOf(previewRawCount, previewItems.size),
            channelRawCount = maxOf(channelRawCount, previewCounts.size),
            adbStatus = adbStatus,
            diagnosticSummary = diagnosticSummary,
            errorDetails = errorDetails,
        )
    }

    fun parseWatchNextJsonArray(rawJson: String): List<WatchNextProgramItem> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(rawJson)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    parseWatchNextObject(obj)?.let(::add)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun parseWatchNextObject(obj: JSONObject): WatchNextProgramItem? {
        val pkg = obj.optNullableString("packageName") ?: return null
        val title = obj.optNullableString("title") ?: return null

        val originName = obj.optNullableString("origin").orEmpty()
        val origin = WatchNextOrigin.entries.firstOrNull { it.name == originName }
            ?: WatchNextOrigin.WATCH_NEXT_PROVIDER

        val progress = if (obj.isNull("progressFraction")) {
            null
        } else {
            obj.optDouble("progressFraction", Double.NaN)
                .takeIf { !it.isNaN() && !it.isInfinite() }
                ?.toFloat()
                ?.coerceIn(0f, 1f)
        }

        val itemId = obj.optNullableString("id") ?: "$pkg:$title"

        return WatchNextProgramItem(
            id = itemId,
            packageName = pkg,
            appLabel = obj.optNullableString("appLabel") ?: pkg,
            title = title,
            episodeTitle = obj.optNullableString("episodeTitle"),
            seasonNumber = obj.optNullableString("seasonNumber"),
            episodeNumber = obj.optNullableString("episodeNumber"),
            posterUri = obj.optNullableString("posterUri"),
            intentUri = obj.optNullableString("intentUri"),
            progressFraction = progress,
            lastEngagementMillis = obj.optLong("lastEngagementMillis", 0L),
            origin = origin,
            isPriorityWatchNext = obj.optBoolean(
                "isPriorityWatchNext",
                origin == WatchNextOrigin.WATCH_NEXT_PROVIDER,
            ),
            isFromContinueChannel = obj.optBoolean("isFromContinueChannel", false),
        )
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (isNull(key)) return null
        return optString(key).trim().takeIf { it.isNotEmpty() }
    }
}
