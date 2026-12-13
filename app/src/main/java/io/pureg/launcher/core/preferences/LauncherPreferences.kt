package io.pureg.launcher.core.preferences

import androidx.compose.runtime.Immutable
import io.pureg.launcher.core.performance.MemoryProfileMode
import io.pureg.launcher.core.wallpaper.StaticWallpaperStyle
import io.pureg.launcher.feature.apps.AppFolder
import io.pureg.launcher.feature.apps.AppIconShape
import io.pureg.launcher.feature.apps.AppIconSize
import io.pureg.launcher.feature.apps.AppsSortOrder
import io.pureg.launcher.feature.apps.AppsViewMode
import io.pureg.launcher.feature.watchnext.WatchNextCardFormat
import io.pureg.launcher.feature.widgets.WidgetLayoutEntry
import io.pureg.launcher.feature.profiles.LauncherProfile
import io.pureg.launcher.feature.profiles.ProfilePinPolicy
import io.pureg.launcher.feature.widgets.WidgetLayoutPolicy
import io.pureg.launcher.ui.theme.ExpressiveAccentPalette
import io.pureg.launcher.ui.theme.GlassDayNightMode
import io.pureg.launcher.ui.theme.GlyphAccentPalette
import io.pureg.launcher.ui.theme.LiquidGlassVariant
import io.pureg.launcher.ui.theme.PrismaAccentPalette
import io.pureg.launcher.ui.theme.MaterialVariant
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.NothingDotDensity
import io.pureg.launcher.ui.theme.NothingVariant

/**
 * Preferências persistentes da PureG Launcher.
 */
@Immutable
data class LauncherPreferences(
    val memoryProfileMode: MemoryProfileMode = MemoryProfileMode.AUTO,
    val liquidGlassEnabled: Boolean = true,
    val liquidClockEnabled: Boolean = true,
    val preferredLanguageTag: String = SYSTEM_LANGUAGE_TAG,
    val menuThemeMode: MenuThemeMode = MenuThemeMode.GOOGLE_TV,
    val materialVariant: MaterialVariant = MaterialVariant.TONAL,
    val nothingVariant: NothingVariant = NothingVariant.DOT,
    val nothingDotDensity: NothingDotDensity = NothingDotDensity.FINE,
    val nothingDotMatrixClockEnabled: Boolean = true,
    val nothingMonoDirectInversion: Boolean = true,
    val liquidGlassVariant: LiquidGlassVariant = LiquidGlassVariant.MONOCHROME_ADAPTIVE,
    val glassDayNightMode: GlassDayNightMode = GlassDayNightMode.AUTO,
    val expressiveAccentPalette: ExpressiveAccentPalette = ExpressiveAccentPalette.PUREG,
    val prismaAccentPalette: PrismaAccentPalette = PrismaAccentPalette.AURORA_PG,
    val glyphAccentPalette: GlyphAccentPalette = GlyphAccentPalette.CLASSICO,
    val appIconShape: AppIconShape = AppIconShape.BANNER,
    val appIconSize: AppIconSize = AppIconSize.MEDIUM,
    val dominantIconAccentEnabled: Boolean = true,
    val showWidgetsTab: Boolean = true,
    val widgetLayout: List<WidgetLayoutEntry> = WidgetLayoutPolicy.defaultLayout,
    val profiles: List<LauncherProfile> = ProfilePinPolicy.decodeProfiles(null),
    val activeProfileId: String = "admin",
    val pinHashEncoded: String? = null,
    val pinFailedAttempts: Int = 0,
    val pinLockedUntilMillis: Long = 0L,
    val mediaIslandEnabled: Boolean = true,
    val topBarVpnBadgeEnabled: Boolean = true,
    val expressiveFocusScaleEnabled: Boolean = true,
    val staticWallpaperStyle: StaticWallpaperStyle = StaticWallpaperStyle.SYSTEM_THEME,
    val favoritePackages: List<String> = emptyList(),
    val hiddenPackages: Set<String> = emptySet(),
    val customAppOrder: List<String> = emptyList(),
    val appsViewMode: AppsViewMode = AppsViewMode.CATEGORY,
    val appsSortOrder: AppsSortOrder = AppsSortOrder.MOST_USED,
    val appLaunchCounts: Map<String, Int> = emptyMap(),
    val appFolders: List<AppFolder> = emptyList(),
    val weatherCity: String = "",
    val weatherLatitude: Double? = null,
    val weatherLongitude: Double? = null,
    val cachedTemperatureCelsius: Double? = null,
    val cachedWeatherCode: Int? = null,
    val cachedWeatherIsNight: Boolean = false,
    val cachedWeatherUpdatedAtMillis: Long = 0L,
    val cachedCloudCoverPercent: Int = 0,
    val cachedPrecipitationMm: Double = 0.0,
    val cachedSunriseEpochMillis: Long = 0L,
    val cachedSunsetEpochMillis: Long = 0L,
    val cachedWeatherTimezone: String = "",
    val dynamicWallpaperEnabled: Boolean = true,
    val dynamicWallpaperSkyOnlyHome: Boolean = false,
    val dynamicWallpaperChristmasMode: String = "AUTO",
    val privateDnsMode: String = DEFAULT_PRIVATE_DNS_MODE,
    val privateDnsCustomHost: String = "",
    val dreamShowClock: Boolean = true,
    val dreamShowWeather: Boolean = true,
    val dreamShowWeekday: Boolean = true,
    val dreamShowNowPlaying: Boolean = true,
    val homeButtonInterceptEnabled: Boolean = true,
    val watchNextIncludeAppChannels: Boolean = true,
    val showWatchNextDiagnostics: Boolean = false,
    val disabledWatchNextPackages: Set<String> = emptySet(),
    val continueWatchingHeroEnabled: Boolean = true,
    val watchNextBackdropEdgeToEdge: Boolean = true,
    val watchNextCardFormat: WatchNextCardFormat = WatchNextCardFormat.LANDSCAPE,
    val tmdbReadAccessToken: String = "",
    val tmdbEnrichmentEnabled: Boolean = true,
    val simklAccessToken: String = "",
    val simklPlaybackTarget: String = "AUTO",
    val autoCheckUpdatesOnStartup: Boolean = true,
    val personalMessageEnabled: Boolean = false,
    val personalMessageFeedUrl: String = "",
    val personalMessageCachedContent: String = "",
    val personalMessageLastSyncMillis: Long = 0L,
    val personalMessageOpenedSignature: String = "",
    val onboardingCompleted: Boolean = false,
    val accessibilityDisclosureDeclined: Boolean = false,
) {
    companion object {
        const val SYSTEM_LANGUAGE_TAG = ""
        const val DEFAULT_PRIVATE_DNS_MODE = "ADGUARD_DEFAULT"
    }
}
