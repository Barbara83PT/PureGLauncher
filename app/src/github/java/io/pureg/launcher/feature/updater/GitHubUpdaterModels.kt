package io.pureg.launcher.feature.updater

import androidx.compose.runtime.Immutable

@Immutable
data class GitHubReleaseAsset(
    val name: String,
    val apiUrl: String,
    val sizeBytes: Long,
    val contentType: String,
    val expectedSha256: String? = null,
    val checksumUrl: String? = null,
)

@Immutable
data class GitHubReleaseInfo(
    val tagName: String,
    val releaseName: String,
    val publishedAt: String,
    val notes: String,
    val apkAsset: GitHubReleaseAsset,
    val isNewerThanCurrent: Boolean = false,
    val targetVersionCode: Int? = null,
)

enum class UpdatePhase {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    UPDATE_AVAILABLE,
    DOWNLOADING,
    VERIFYING_SHA256,
    READY_TO_INSTALL,
    WAITING_INSTALLER,
    ERROR,
}

enum class UpdaterErrorKind {
    MISSING_TOKEN_OR_UNAUTHORIZED,
    RATE_LIMITED,
    NO_COMPATIBLE_ASSET,
    SHA256_MISMATCH,
    SHA256_MISSING,
    VERSION_NOT_NEWER,
    NETWORK_OR_IO,
    INSTALLER_ERROR,
    UNKNOWN_SOURCES_SETTINGS_UNAVAILABLE,
}

@Immutable
data class GitHubUpdaterUiState(
    val currentVersionName: String,
    val currentVersionCode: Int = 0,
    val repositorySlug: String,
    val phase: UpdatePhase = UpdatePhase.IDLE,
    val latestRelease: GitHubReleaseInfo? = null,
    val targetVersionName: String? = null,
    val targetVersionCode: Int? = null,
    val pendingTargetVersion: String? = null,
    val readyToInstallVersion: String? = null,
    val downloadProgressPercent: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val downloadSpeedBytesPerSec: Long = 0L,
    val downloadedApkPath: String? = null,
    val canRequestPackageInstalls: Boolean = false,
    val autoDownloadEnabled: Boolean = false,
    val isBackgroundMinimized: Boolean = false,
    val lastUpdatedFromVersion: String? = null,
    val lastUpdatedToVersion: String? = null,
    val lastUpdatedAtEpochMs: Long = 0L,
    val showPostUpdateConfirmation: Boolean = false,
    val errorKind: UpdaterErrorKind? = null,
    val errorDetail: String? = null,
)
