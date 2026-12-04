package io.pureg.launcher.feature.watchnext

import androidx.compose.runtime.Immutable

enum class WatchNextOrigin {
    WATCH_NEXT_PROVIDER,
    PREVIEW_CHANNEL,
}

enum class WatchNextPermissionSource {
    NONE,
    SYSTEM,
    ADB,
}

/**
 * Formato dos cartões na grelha/prateleiras de "Continuar a Ver".
 */
enum class WatchNextCardFormat(val storedValue: String) {
    LANDSCAPE("landscape"),
    POSTER("poster");

    companion object {
        fun fromStored(raw: String?): WatchNextCardFormat =
            if (raw?.trim()?.equals("poster", ignoreCase = true) == true) POSTER else LANDSCAPE
    }
}

@Immutable
data class WatchNextProgramItem(
    val id: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val episodeTitle: String?,
    val seasonNumber: String?,
    val episodeNumber: String?,
    val posterUri: String?,
    val intentUri: String?,
    val progressFraction: Float?,
    val lastEngagementMillis: Long,
    val origin: WatchNextOrigin,
    val isPriorityWatchNext: Boolean = false,
    val isFromContinueChannel: Boolean = false,
)

@Immutable
data class WatchNextPackageStats(
    val packageName: String,
    val appLabel: String = packageName,
    val activityName: String = "",
    val hasTvBanner: Boolean = false,
    val watchNextCount: Int = 0,
    val previewCount: Int = 0,
    val channelCount: Int = 0,
) {
    val availableDisplayCount: Int
        get() = if (watchNextCount > 0) watchNextCount else previewCount
}

@Immutable
data class WatchNextServiceShelf(
    val packageName: String,
    val appLabel: String,
    val activityName: String = "",
    val hasTvBanner: Boolean = false,
    val items: List<WatchNextProgramItem>,
    val latestEngagementMillis: Long = 0L,
    val hasWatchNextItems: Boolean = false,
    val watchNextRawCount: Int = 0,
    val previewRawCount: Int = 0,
)

@Immutable
data class WatchNextServiceSettingItem(
    val packageName: String,
    val appLabel: String,
    val activityName: String = "",
    val hasTvBanner: Boolean = false,
    val isEnabled: Boolean,
    val availableItemsCount: Int,
)

@Immutable
data class WatchNextServiceCandidate(
    val packageName: String,
    val appLabel: String,
    val activityName: String = "",
    val hasTvBanner: Boolean = false,
    val requestsWriteEpgData: Boolean = false,
    val isVideoCategory: Boolean = false,
)

@Immutable
data class WatchNextAdbResult(
    val watchNextItems: List<WatchNextProgramItem> = emptyList(),
    val previewItems: List<WatchNextProgramItem> = emptyList(),
    val items: List<WatchNextProgramItem> = emptyList(),
    val rawWatchNextPackages: List<String> = emptyList(),
    val rawPreviewPackages: List<String> = emptyList(),
    val rawChannelPackages: List<String> = emptyList(),
    val watchNextCountsByPackage: Map<String, Int> = emptyMap(),
    val previewCountsByPackage: Map<String, Int> = emptyMap(),
    val channelCountsByPackage: Map<String, Int> = emptyMap(),
    val watchNextRawCount: Int = 0,
    val previewRawCount: Int = 0,
    val channelRawCount: Int = 0,
    val adbStatus: String = "",
    val diagnosticSummary: String = "",
    val errorDetails: String? = null,
)

@Immutable
data class WatchNextUiData(
    val items: List<WatchNextProgramItem> = emptyList(),
    val watchNextItems: List<WatchNextProgramItem> = emptyList(),
    val previewItems: List<WatchNextProgramItem> = emptyList(),
    val rawWatchNextCounts: Map<String, Int> = emptyMap(),
    val rawPreviewCounts: Map<String, Int> = emptyMap(),
    val rawChannelCounts: Map<String, Int> = emptyMap(),
    val providerServiceMeta: Map<String, WatchNextPackageStats> = emptyMap(),
    val isLoading: Boolean = false,
    val accessRestricted: Boolean = false,
    val hasListingPermission: Boolean = false,
    val needsPermissionPrompt: Boolean = false,
    val canRequestRuntimePermission: Boolean = false,
    val isOemPermissionRestricted: Boolean = false,
    val permissionSource: WatchNextPermissionSource = WatchNextPermissionSource.NONE,
    val diagnosticSummary: String? = null,
    val lastUpdatedAtMillis: Long = 0L,
)
