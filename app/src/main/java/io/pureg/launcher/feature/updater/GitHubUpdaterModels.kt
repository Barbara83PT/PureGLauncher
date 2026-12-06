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
)

enum class UpdatePhase {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    UPDATE_AVAILABLE,
    DOWNLOADING,
    READY_TO_INSTALL,
    ERROR,
}

enum class UpdaterErrorKind {
    MISSING_TOKEN_OR_UNAUTHORIZED,
    RATE_LIMITED,
    REPO_NOT_FOUND,
    REPO_ACCESS_DENIED,
    INVALID_REPO,
    NO_COMPATIBLE_ASSET,
    SHA256_MISMATCH,
    SHA256_MISSING,
    TOKEN_SAVE_FAILED,
    NETWORK_OR_IO,
    INSTALLER_ERROR,
    UNKNOWN_SOURCES_SETTINGS_UNAVAILABLE,
}

@Immutable
data class LocalTokenBridgeState(
    val isRunning: Boolean = false,
    val accessUrls: List<String> = emptyList(),
    val pinCode: String = "",
    val receivedFromPhone: Boolean = false,
)

@Immutable
data class GitHubUpdaterUiState(
    val currentVersionName: String,
    val repositorySlug: String,
    val hasSavedToken: Boolean = false,
    val maskedToken: String = "",
    val tokenVerified: Boolean = false,
    val phase: UpdatePhase = UpdatePhase.IDLE,
    val latestRelease: GitHubReleaseInfo? = null,
    val downloadProgressPercent: Int = 0,
    val downloadedApkPath: String? = null,
    val canRequestPackageInstalls: Boolean = false,
    val errorKind: UpdaterErrorKind? = null,
    val errorDetail: String? = null,
    val bridgeState: LocalTokenBridgeState = LocalTokenBridgeState(),
)
