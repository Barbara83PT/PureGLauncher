package io.pureg.launcher.feature.wallpaper.ui

import androidx.compose.runtime.Immutable
import io.pureg.launcher.feature.wallpaper.data.OpenMeteoClient
import io.pureg.launcher.feature.wallpaper.domain.ChristmasWallpaperMode
import io.pureg.launcher.feature.wallpaper.domain.ResolvedWallpaperScene
import io.pureg.launcher.feature.wallpaper.domain.WallpaperPreviewOverride

/**
 * Estado imutável do sistema de wallpaper dinâmico para a camada de apresentação e definições.
 */
@Immutable
data class DynamicWallpaperUiState(
    val isEnabled: Boolean = true,
    val skyOnlyHomeEnabled: Boolean = false,
    val christmasMode: ChristmasWallpaperMode = ChristmasWallpaperMode.AUTO,
    val scene: ResolvedWallpaperScene? = null,
    val cityName: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val lastSyncMillis: Long = 0L,
    val isSyncing: Boolean = false,
    val lastSyncError: String? = null,
    val citySearchResults: List<OpenMeteoClient.GeocodingCity> = emptyList(),
    val isSearchingCities: Boolean = false,
    val citySearchError: String? = null,
    val previewOverride: WallpaperPreviewOverride = WallpaperPreviewOverride(),
    val isFullScreenPreview: Boolean = false,
)
