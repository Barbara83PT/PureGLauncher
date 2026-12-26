package io.pureg.launcher.feature.wallpaper.ui

import androidx.compose.runtime.Immutable
import io.pureg.launcher.feature.wallpaper.data.OpenMeteoClient
import io.pureg.launcher.feature.wallpaper.domain.ChristmasWallpaperMode
import io.pureg.launcher.feature.wallpaper.domain.CustomPhotoWeatherIntensity
import io.pureg.launcher.feature.wallpaper.domain.ResolvedWallpaperScene
import io.pureg.launcher.feature.wallpaper.domain.WallpaperPreviewOverride
import io.pureg.launcher.feature.wallpaper.domain.WallpaperSourceMode

/**
 * Estado imutável do sistema de wallpaper dinâmico para a camada de apresentação e definições.
 */
@Immutable
data class DynamicWallpaperUiState(
    val isEnabled: Boolean = true,
    val sourceMode: WallpaperSourceMode = WallpaperSourceMode.DYNAMIC_SCENIC,
    val customPhotoUpdatedAt: Long = 0L,
    val customPhotoWeatherIntensity: CustomPhotoWeatherIntensity = CustomPhotoWeatherIntensity.SUBTLE,
    val customPhotoNightDimming: Boolean = true,
    val customPhotoTopLuma: Float = 0.5f,
    val customPhotoBottomLuma: Float = 0.5f,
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
