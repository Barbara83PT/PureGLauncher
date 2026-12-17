package io.pureg.launcher.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.core.coroutines.PureGCoroutineHandlers
import io.pureg.launcher.core.performance.MemoryProfileMode
import io.pureg.launcher.core.security.SecureTokenCipher
import io.pureg.launcher.core.wallpaper.StaticWallpaperStyle
import io.pureg.launcher.feature.apps.AppIconShape
import io.pureg.launcher.feature.apps.AppIconSize
import io.pureg.launcher.feature.apps.AppOrganizer
import io.pureg.launcher.feature.apps.AppsSortOrder
import io.pureg.launcher.feature.apps.AppsViewMode
import io.pureg.launcher.feature.watchnext.WatchNextCardFormat
import io.pureg.launcher.feature.widgets.WidgetLayoutPolicy
import io.pureg.launcher.ui.theme.GlassDayNightMode
import io.pureg.launcher.ui.theme.LiquidGlassVariant
import io.pureg.launcher.ui.theme.MaterialVariant
import io.pureg.launcher.ui.theme.MenuThemeMode
import io.pureg.launcher.ui.theme.NothingDotDensity
import io.pureg.launcher.ui.theme.NothingVariant
import io.pureg.launcher.feature.wallpaper.domain.WeatherSnapshot
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

private val Context.launcherPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "pureg_launcher_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/**
 * Cache em memória protegida por [Mutex] para evitar IPC ao Keystore em cada emissão do DataStore.
 */
internal class DecryptedTokenCache(
    private val decryptFn: (String) -> String,
    private val shouldMigrateFn: (String) -> Boolean,
    private val onNeedsMigration: () -> Unit,
) {
    private val mutex = Mutex()
    private val slots = HashMap<String, Pair<String, String>>(4)

    suspend fun getOrDecrypt(slotKey: String, rawStored: String?): String {
        val raw = rawStored?.trim().orEmpty()
        if (raw.isEmpty()) {
            mutex.withLock { slots.remove(slotKey) }
            return ""
        }
        return mutex.withLock {
            slots[slotKey]?.let { (cachedRaw, cachedPlain) ->
                if (cachedRaw == raw) return@withLock cachedPlain
            }
            if (shouldMigrateFn(raw)) {
                onNeedsMigration()
            }
            val decrypted = decryptFn(raw)
            slots[slotKey] = raw to decrypted
            decrypted
        }
    }

    suspend fun putEncrypted(slotKey: String, encrypted: String, plaintext: String) {
        mutex.withLock {
            if (encrypted.isBlank() || plaintext.isBlank()) {
                slots.remove(slotKey)
            } else {
                slots[slotKey] = encrypted.trim() to plaintext
            }
        }
    }
}

/**
 * Repositório DataStore para guardar preferências da PureG Launcher com baixo consumo de memória.
 */
class LauncherPreferencesRepository(
    context: Context,
    exceptionHandler: CoroutineExceptionHandler = PureGCoroutineHandlers.defaultHandler("Preferences"),
) {
    private val appContext = context.applicationContext
    private val dataStore = appContext.launcherPreferencesDataStore
    private val tokenCipher by lazy { SecureTokenCipher.forContext(appContext) }
    private val migrationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val tokenMigrationStarted = AtomicBoolean(false)
    private val decryptedTokenCache = DecryptedTokenCache(
        decryptFn = { raw -> tokenCipher.decrypt(raw) },
        shouldMigrateFn = { raw -> tokenCipher.needsEncryptionMigration(raw) },
        onNeedsMigration = { triggerLegacyTokensMigration() },
    )

    val preferences: Flow<LauncherPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            // Leitura legada tolerante: chaves antigas (device_mode_override,
            // tv_shortcuts_enabled, force_ultra_light_mode, wallpaper_remote_manifest_url)
            // podem existir em disco e sao simplesmente ignoradas, sem crash.
            val legacyForceUltraLight = prefs[KEY_FORCE_ULTRA_LIGHT_MODE] ?: false
            val memoryProfileMode = MemoryProfileMode.fromStored(
                raw = prefs[KEY_MEMORY_PROFILE_MODE],
                legacyForceUltraLight = legacyForceUltraLight,
            )

            LauncherPreferences(
                memoryProfileMode = memoryProfileMode,
                liquidGlassEnabled = prefs[KEY_LIQUID_GLASS_ENABLED] ?: true,
                liquidClockEnabled = prefs[KEY_LIQUID_CLOCK_ENABLED] ?: true,
                preferredLanguageTag = prefs[KEY_PREFERRED_LANGUAGE_TAG]
                    ?: LauncherPreferences.SYSTEM_LANGUAGE_TAG,
                menuThemeMode = MenuThemeMode.fromStored(prefs[KEY_MENU_THEME_MODE]),
                materialVariant = MaterialVariant.fromStored(prefs[KEY_MATERIAL_VARIANT]),
                nothingVariant = NothingVariant.fromStored(prefs[KEY_NOTHING_VARIANT]),
                nothingDotDensity = NothingDotDensity.fromStored(prefs[KEY_NOTHING_DOT_DENSITY]),
                nothingDotMatrixClockEnabled = prefs[KEY_NOTHING_DOT_MATRIX_CLOCK_ENABLED] ?: true,
                liquidGlassVariant = LiquidGlassVariant.fromStored(prefs[KEY_LIQUID_GLASS_VARIANT]),
                glassDayNightMode = GlassDayNightMode.fromStored(prefs[KEY_GLASS_DAY_NIGHT_MODE]),
                appIconShape = AppIconShape.fromStored(prefs[KEY_APP_ICON_SHAPE]),
                appIconSize = AppIconSize.fromStored(prefs[KEY_APP_ICON_SIZE]),
                dominantIconAccentEnabled = prefs[KEY_DOMINANT_ICON_ACCENT_ENABLED] ?: true,
                showWidgetsTab = prefs[KEY_SHOW_WIDGETS_TAB] ?: true,
                widgetLayout = WidgetLayoutPolicy.normalize(
                    storedOrder = decodePackageList(prefs[KEY_WIDGET_ORDER]),
                    storedDisabled = prefs[KEY_WIDGET_DISABLED]?.toSet().orEmpty(),
                    storedSizes = prefs[KEY_WIDGET_SIZES]
                        ?.split(",")
                        ?.mapNotNull { part ->
                            val kv = part.split("=", limit = 2)
                            if (kv.size == 2) kv[0].trim() to kv[1].trim() else null
                        }
                        ?.toMap()
                        .orEmpty(),
                ),
                mediaIslandEnabled = prefs[KEY_MEDIA_ISLAND_ENABLED] ?: true,
                topBarVpnBadgeEnabled = BuildConfig.ENABLE_GITHUB_UPDATER && (prefs[KEY_TOPBAR_VPN_BADGE_ENABLED] ?: true),
                expressiveFocusScaleEnabled = prefs[KEY_EXPRESSIVE_FOCUS_SCALE_ENABLED] ?: true,
                staticWallpaperStyle = StaticWallpaperStyle.fromStored(prefs[KEY_STATIC_WALLPAPER_STYLE]),
                favoritePackages = decodePackageList(prefs[KEY_FAVORITE_PACKAGES]),
                hiddenPackages = decodePackageList(prefs[KEY_HIDDEN_PACKAGES]).toSet(),
                customAppOrder = decodePackageList(prefs[KEY_CUSTOM_APP_ORDER]),
                appsViewMode = AppsViewMode.fromStored(prefs[KEY_APPS_VIEW_MODE]),
                appsSortOrder = AppsSortOrder.fromStored(prefs[KEY_APPS_SORT_ORDER]),
                appLaunchCounts = AppOrganizer.decodeLaunchCounts(prefs[KEY_APP_LAUNCH_COUNTS]),
                appFolders = AppOrganizer.decodeFoldersJson(prefs[KEY_APP_FOLDERS]),
                weatherCity = prefs[KEY_WEATHER_CITY].orEmpty(),
                weatherLatitude = prefs[KEY_WEATHER_LATITUDE],
                weatherLongitude = prefs[KEY_WEATHER_LONGITUDE],
                cachedTemperatureCelsius = prefs[KEY_WEATHER_TEMP_C],
                cachedWeatherCode = prefs[KEY_WEATHER_CODE],
                cachedWeatherIsNight = prefs[KEY_WEATHER_IS_NIGHT] ?: false,
                cachedWeatherUpdatedAtMillis = prefs[KEY_WEATHER_UPDATED_AT] ?: 0L,
                cachedCloudCoverPercent = prefs[KEY_WEATHER_CLOUD_COVER] ?: 0,
                cachedPrecipitationMm = prefs[KEY_WEATHER_PRECIPITATION] ?: 0.0,
                cachedSunriseEpochMillis = prefs[KEY_WEATHER_SUNRISE_MS] ?: 0L,
                cachedSunsetEpochMillis = prefs[KEY_WEATHER_SUNSET_MS] ?: 0L,
                cachedWeatherTimezone = prefs[KEY_WEATHER_TIMEZONE].orEmpty(),
                dynamicWallpaperEnabled = prefs[KEY_DYNAMIC_WALLPAPER_ENABLED] ?: true,
                dynamicWallpaperSkyOnlyHome = prefs[KEY_DYNAMIC_WALLPAPER_SKY_ONLY_HOME] ?: false,
                dynamicWallpaperChristmasMode = prefs[KEY_DYNAMIC_WALLPAPER_CHRISTMAS_MODE] ?: "AUTO",
                privateDnsMode = prefs[KEY_PRIVATE_DNS_MODE]
                    ?: LauncherPreferences.DEFAULT_PRIVATE_DNS_MODE,
                privateDnsCustomHost = prefs[KEY_PRIVATE_DNS_CUSTOM_HOST].orEmpty(),
                dreamShowClock = prefs[KEY_DREAM_SHOW_CLOCK] ?: true,
                dreamShowWeather = prefs[KEY_DREAM_SHOW_WEATHER] ?: true,
                dreamShowWeekday = prefs[KEY_DREAM_SHOW_WEEKDAY] ?: true,
                dreamShowNowPlaying = prefs[KEY_DREAM_SHOW_NOW_PLAYING] ?: true,
                homeButtonInterceptEnabled = prefs[KEY_HOME_BUTTON_INTERCEPT_ENABLED] ?: true,
                watchNextIncludeAppChannels = prefs[KEY_WATCH_NEXT_INCLUDE_APP_CHANNELS] ?: true,
                showWatchNextDiagnostics = prefs[KEY_SHOW_WATCH_NEXT_DIAGNOSTICS] ?: false,
                disabledWatchNextPackages = prefs[KEY_DISABLED_WATCH_NEXT_PACKAGES]?.toSet().orEmpty(),
                continueWatchingHeroEnabled = prefs[KEY_CONTINUE_WATCHING_HERO_ENABLED] ?: true,
                watchNextBackdropEdgeToEdge = prefs[KEY_WATCH_NEXT_BACKDROP_EDGE_TO_EDGE] ?: true,
                watchNextCardFormat = WatchNextCardFormat.fromStored(prefs[KEY_WATCH_NEXT_CARD_FORMAT]),
                tmdbReadAccessToken = decryptedTokenCache.getOrDecrypt(
                    slotKey = SLOT_TMDB_TOKEN,
                    rawStored = prefs[KEY_TMDB_READ_ACCESS_TOKEN],
                ),
                tmdbEnrichmentEnabled = prefs[KEY_TMDB_ENRICHMENT_ENABLED] ?: true,
                simklAccessToken = decryptedTokenCache.getOrDecrypt(
                    slotKey = SLOT_SIMKL_TOKEN,
                    rawStored = prefs[KEY_SIMKL_ACCESS_TOKEN],
                ),
                simklPlaybackTarget = prefs[KEY_SIMKL_PLAYBACK_TARGET] ?: "AUTO",
                autoCheckUpdatesOnStartup = prefs[KEY_AUTO_CHECK_UPDATES_ON_STARTUP] ?: true,
                lastAutoUpdateCheckMillis = prefs[KEY_LAST_AUTO_UPDATE_CHECK_MILLIS] ?: 0L,
                personalMessageEnabled = prefs[KEY_PERSONAL_MESSAGE_ENABLED] ?: false,
                personalMessageFeedUrl = prefs[KEY_PERSONAL_MESSAGE_FEED_URL].orEmpty(),
                personalMessageCachedContent = prefs[KEY_PERSONAL_MESSAGE_CACHED_CONTENT].orEmpty(),
                personalMessageLastSyncMillis = prefs[KEY_PERSONAL_MESSAGE_LAST_SYNC_MILLIS] ?: 0L,
                personalMessageOpenedSignature = prefs[KEY_PERSONAL_MESSAGE_OPENED_SIGNATURE].orEmpty(),
                onboardingCompleted = prefs[KEY_ONBOARDING_COMPLETED] ?: false,
                accessibilityDisclosureDeclined = prefs[KEY_ACCESSIBILITY_DISCLOSURE_DECLINED] ?: false,
            )
        }


    suspend fun setGlassDayNightMode(mode: GlassDayNightMode) {
        dataStore.edit { prefs ->
            prefs[KEY_GLASS_DAY_NIGHT_MODE] = mode.storedValue
        }
    }

    suspend fun setWatchNextCardFormat(format: WatchNextCardFormat) {
        dataStore.edit { prefs ->
            prefs[KEY_WATCH_NEXT_CARD_FORMAT] = format.storedValue
        }
    }


    suspend fun setMemoryProfileMode(mode: MemoryProfileMode) {
        val ultraLight = mode == MemoryProfileMode.ULTRA_LIGHT
        cacheForceUltraLightModeSync(appContext, ultraLight)
        dataStore.edit { prefs ->
            prefs[KEY_MEMORY_PROFILE_MODE] = mode.storedValue
            prefs[KEY_FORCE_ULTRA_LIGHT_MODE] = ultraLight
        }
    }


    suspend fun setNothingDotDensity(density: NothingDotDensity) {
        dataStore.edit { prefs ->
            prefs[KEY_NOTHING_DOT_DENSITY] = density.storedValue
        }
    }

    suspend fun setNothingDotMatrixClockEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_NOTHING_DOT_MATRIX_CLOCK_ENABLED] = enabled
        }
    }

    suspend fun setDominantIconAccentEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_DOMINANT_ICON_ACCENT_ENABLED] = enabled
        }
    }

    suspend fun setShowWidgetsTab(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_SHOW_WIDGETS_TAB] = enabled
        }
    }

    suspend fun setWidgetLayout(layout: List<io.pureg.launcher.feature.widgets.WidgetLayoutEntry>) {
        val normalized = WidgetLayoutPolicy.normalize(
            storedOrder = WidgetLayoutPolicy.encodeOrder(layout),
            storedDisabled = WidgetLayoutPolicy.encodeDisabled(layout),
            storedSizes = WidgetLayoutPolicy.encodeSizes(layout),
        )
        dataStore.edit { prefs ->
            prefs[KEY_WIDGET_ORDER] = encodePackageList(WidgetLayoutPolicy.encodeOrder(normalized))
            prefs[KEY_WIDGET_DISABLED] = WidgetLayoutPolicy.encodeDisabled(normalized)
            prefs[KEY_WIDGET_SIZES] = WidgetLayoutPolicy.encodeSizes(normalized).entries.joinToString(",") { "${it.key}=${it.value}" }
        }
    }

    suspend fun setMediaIslandEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_MEDIA_ISLAND_ENABLED] = enabled
        }
    }

    suspend fun setTopBarVpnBadgeEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_TOPBAR_VPN_BADGE_ENABLED] = enabled
        }
    }

    suspend fun setExpressiveFocusScaleEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_EXPRESSIVE_FOCUS_SCALE_ENABLED] = enabled
        }
    }

    suspend fun setStaticWallpaperStyle(style: StaticWallpaperStyle) {
        dataStore.edit { prefs ->
            prefs[KEY_STATIC_WALLPAPER_STYLE] = style.storedValue
        }
    }

    suspend fun setLiquidGlassEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_LIQUID_GLASS_ENABLED] = enabled
        }
    }

    suspend fun setLiquidClockEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_LIQUID_CLOCK_ENABLED] = enabled
        }
    }

    fun cacheLanguageTagSync(languageTag: String) {
        saveLanguageCache(appContext, languageTag)
    }

    suspend fun setPreferredLanguageTag(languageTag: String) {
        saveLanguageCache(appContext, languageTag)
        dataStore.edit { prefs ->
            prefs[KEY_PREFERRED_LANGUAGE_TAG] = languageTag
        }
    }

    suspend fun setMenuThemeMode(mode: MenuThemeMode) {
        dataStore.edit { prefs ->
            prefs[KEY_MENU_THEME_MODE] = mode.storedValue
        }
    }

    suspend fun setAppIconShape(shape: AppIconShape) {
        dataStore.edit { prefs ->
            prefs[KEY_APP_ICON_SHAPE] = shape.name
        }
    }

    suspend fun setAppIconSize(size: AppIconSize) {
        dataStore.edit { prefs ->
            prefs[KEY_APP_ICON_SIZE] = size.name
        }
    }

    suspend fun toggleFavorite(packageName: String) {
        dataStore.edit { prefs ->
            val favorites = decodePackageList(prefs[KEY_FAVORITE_PACKAGES]).toMutableList()
            if (favorites.contains(packageName)) {
                favorites.removeAll { it == packageName }
            } else {
                favorites.add(packageName)
                val hidden = decodePackageList(prefs[KEY_HIDDEN_PACKAGES]).filterNot { it == packageName }
                prefs[KEY_HIDDEN_PACKAGES] = encodePackageList(hidden)
            }
            prefs[KEY_FAVORITE_PACKAGES] = encodePackageList(favorites)
        }
    }

    suspend fun setFavorites(packageNames: List<String>) {
        dataStore.edit { prefs ->
            val currentHidden = decodePackageList(prefs[KEY_HIDDEN_PACKAGES])
            val (nextFavorites, nextHidden) = applyFavoritesBatch(packageNames, currentHidden)
            prefs[KEY_FAVORITE_PACKAGES] = encodePackageList(nextFavorites)
            if (nextHidden != currentHidden) {
                prefs[KEY_HIDDEN_PACKAGES] = encodePackageList(nextHidden)
            }
        }
    }

    suspend fun setHidden(packageName: String, hidden: Boolean) {
        dataStore.edit { prefs ->
            val hiddenList = decodePackageList(prefs[KEY_HIDDEN_PACKAGES]).toMutableList()
            if (hidden) {
                if (!hiddenList.contains(packageName)) {
                    hiddenList.add(packageName)
                }
                val favorites = decodePackageList(prefs[KEY_FAVORITE_PACKAGES]).filterNot { it == packageName }
                prefs[KEY_FAVORITE_PACKAGES] = encodePackageList(favorites)
            } else {
                hiddenList.removeAll { it == packageName }
            }
            prefs[KEY_HIDDEN_PACKAGES] = encodePackageList(hiddenList)
        }
    }

    suspend fun saveFavoriteOrder(orderedPackages: List<String>) {
        dataStore.edit { prefs ->
            prefs[KEY_FAVORITE_PACKAGES] = encodePackageList(orderedPackages)
        }
    }

    suspend fun saveCustomAppOrder(orderedPackages: List<String>) {
        dataStore.edit { prefs ->
            prefs[KEY_CUSTOM_APP_ORDER] = encodePackageList(orderedPackages)
        }
    }

    suspend fun setAppsViewMode(viewMode: AppsViewMode) {
        dataStore.edit { prefs ->
            prefs[KEY_APPS_VIEW_MODE] = viewMode.name
        }
    }

    suspend fun setAppsSortOrder(sortOrder: AppsSortOrder) {
        dataStore.edit { prefs ->
            prefs[KEY_APPS_SORT_ORDER] = sortOrder.name
        }
    }

    suspend fun recordAppLaunch(packageName: String) {
        if (packageName.isBlank()) return
        dataStore.edit { prefs ->
            val current = AppOrganizer.decodeLaunchCounts(prefs[KEY_APP_LAUNCH_COUNTS]).toMutableMap()
            current[packageName] = (current[packageName] ?: 0) + 1
            prefs[KEY_APP_LAUNCH_COUNTS] = AppOrganizer.encodeLaunchCounts(current)
        }
    }

    suspend fun moveAppToFolder(
        packageName: String,
        folderId: String,
        folderName: String,
    ) {
        dataStore.edit { prefs ->
            val current = AppOrganizer.decodeFoldersJson(prefs[KEY_APP_FOLDERS])
            val updated = AppOrganizer.movePackageToFolder(
                existingFolders = current,
                packageName = packageName,
                targetFolderId = folderId,
                targetFolderName = folderName,
            )
            prefs[KEY_APP_FOLDERS] = AppOrganizer.encodeFoldersJson(updated)
        }
    }

    suspend fun removeAppFromFolders(packageName: String) {
        dataStore.edit { prefs ->
            val current = AppOrganizer.decodeFoldersJson(prefs[KEY_APP_FOLDERS])
            val updated = AppOrganizer.removePackageFromFolders(
                existingFolders = current,
                packageName = packageName,
            )
            prefs[KEY_APP_FOLDERS] = AppOrganizer.encodeFoldersJson(updated)
        }
    }

    suspend fun deleteAppFolder(folderId: String) {
        dataStore.edit { prefs ->
            val current = AppOrganizer.decodeFoldersJson(prefs[KEY_APP_FOLDERS])
            val updated = AppOrganizer.deleteFolder(current, folderId)
            prefs[KEY_APP_FOLDERS] = AppOrganizer.encodeFoldersJson(updated)
        }
    }

    suspend fun setWeatherCity(city: String) {
        val cleaned = city.trim()
        dataStore.edit { prefs ->
            val previous = prefs[KEY_WEATHER_CITY].orEmpty()
            prefs[KEY_WEATHER_CITY] = cleaned
            if (!previous.equals(cleaned, ignoreCase = true) || cleaned.isEmpty()) {
                prefs.remove(KEY_WEATHER_LATITUDE)
                prefs.remove(KEY_WEATHER_LONGITUDE)
                prefs.remove(KEY_WEATHER_TEMP_C)
                prefs.remove(KEY_WEATHER_CODE)
                prefs.remove(KEY_WEATHER_IS_NIGHT)
                prefs.remove(KEY_WEATHER_UPDATED_AT)
                prefs.remove(KEY_WEATHER_CLOUD_COVER)
                prefs.remove(KEY_WEATHER_PRECIPITATION)
                prefs.remove(KEY_WEATHER_SUNRISE_MS)
                prefs.remove(KEY_WEATHER_SUNSET_MS)
                prefs.remove(KEY_WEATHER_TIMEZONE)
            }
        }
    }

    suspend fun saveWeatherCache(
        city: String,
        latitude: Double,
        longitude: Double,
        temperatureCelsius: Double,
        weatherCode: Int,
        isNight: Boolean,
        updatedAtMillis: Long,
    ) {
        dataStore.edit { prefs ->
            prefs[KEY_WEATHER_CITY] = city
            prefs[KEY_WEATHER_LATITUDE] = latitude
            prefs[KEY_WEATHER_LONGITUDE] = longitude
            prefs[KEY_WEATHER_TEMP_C] = temperatureCelsius
            prefs[KEY_WEATHER_CODE] = weatherCode
            prefs[KEY_WEATHER_IS_NIGHT] = isNight
            prefs[KEY_WEATHER_UPDATED_AT] = updatedAtMillis
        }
    }

    suspend fun saveWeatherLocation(
        city: String,
        latitude: Double,
        longitude: Double,
    ) {
        val cleaned = city.trim()
        dataStore.edit { prefs ->
            prefs[KEY_WEATHER_CITY] = cleaned
            prefs[KEY_WEATHER_LATITUDE] = latitude
            prefs[KEY_WEATHER_LONGITUDE] = longitude
        }
    }

    suspend fun saveFullWeatherSnapshot(snapshot: WeatherSnapshot) {
        dataStore.edit { prefs ->
            prefs[KEY_WEATHER_CITY] = snapshot.cityName
            prefs[KEY_WEATHER_LATITUDE] = snapshot.latitude
            prefs[KEY_WEATHER_LONGITUDE] = snapshot.longitude
            prefs[KEY_WEATHER_TEMP_C] = snapshot.temperatureCelsius
            prefs[KEY_WEATHER_CODE] = snapshot.wmoCode
            prefs[KEY_WEATHER_IS_NIGHT] = !snapshot.isDay
            prefs[KEY_WEATHER_UPDATED_AT] = snapshot.updatedAtMillis
            prefs[KEY_WEATHER_CLOUD_COVER] = snapshot.cloudCoverPercent.coerceIn(0, 100)
            prefs[KEY_WEATHER_PRECIPITATION] = snapshot.precipitationMm
            prefs[KEY_WEATHER_SUNRISE_MS] = snapshot.sunriseEpochMillis
            prefs[KEY_WEATHER_SUNSET_MS] = snapshot.sunsetEpochMillis
            prefs[KEY_WEATHER_TIMEZONE] = snapshot.timezoneId
        }
    }

    suspend fun setDynamicWallpaperEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_DYNAMIC_WALLPAPER_ENABLED] = enabled
        }
    }

    suspend fun setDynamicWallpaperSkyOnlyHome(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_DYNAMIC_WALLPAPER_SKY_ONLY_HOME] = enabled
        }
    }

    suspend fun setDynamicWallpaperChristmasMode(mode: io.pureg.launcher.feature.wallpaper.domain.ChristmasWallpaperMode) {
        dataStore.edit { prefs ->
            prefs[KEY_DYNAMIC_WALLPAPER_CHRISTMAS_MODE] = mode.storedValue
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_ONBOARDING_COMPLETED] = completed
        }
    }


    suspend fun setPrivateDnsConfig(modeName: String, customHost: String) {
        dataStore.edit { prefs ->
            prefs[KEY_PRIVATE_DNS_MODE] = modeName
            prefs[KEY_PRIVATE_DNS_CUSTOM_HOST] = customHost
        }
    }

    suspend fun setDreamShowClock(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_DREAM_SHOW_CLOCK] = enabled }
    }

    suspend fun setDreamShowWeather(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_DREAM_SHOW_WEATHER] = enabled }
    }

    suspend fun setDreamShowWeekday(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_DREAM_SHOW_WEEKDAY] = enabled }
    }

    suspend fun setDreamShowNowPlaying(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_DREAM_SHOW_NOW_PLAYING] = enabled }
    }

    suspend fun setHomeButtonInterceptEnabled(enabled: Boolean) {
        cacheHomeInterceptEnabledSync(appContext, enabled)
        dataStore.edit { prefs -> prefs[KEY_HOME_BUTTON_INTERCEPT_ENABLED] = enabled }
    }

    suspend fun setAccessibilityDisclosureDeclined(declined: Boolean) {
        if (declined) {
            setHomeRedirectPromptDismissedSync(appContext, true)
        }
        dataStore.edit { prefs -> prefs[KEY_ACCESSIBILITY_DISCLOSURE_DECLINED] = declined }
    }

    suspend fun setWatchNextIncludeAppChannels(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_WATCH_NEXT_INCLUDE_APP_CHANNELS] = enabled }
    }

    suspend fun setShowWatchNextDiagnostics(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_SHOW_WATCH_NEXT_DIAGNOSTICS] = enabled }
    }

    suspend fun setContinueWatchingHeroEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_CONTINUE_WATCHING_HERO_ENABLED] = enabled }
    }

    suspend fun setWatchNextBackdropEdgeToEdge(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_WATCH_NEXT_BACKDROP_EDGE_TO_EDGE] = enabled }
    }

    suspend fun setTmdbEnrichmentEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_TMDB_ENRICHMENT_ENABLED] = enabled }
    }

    suspend fun setAutoCheckUpdatesOnStartup(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_AUTO_CHECK_UPDATES_ON_STARTUP] = enabled }
    }

    suspend fun setLastAutoUpdateCheckMillis(millis: Long) {
        dataStore.edit { prefs -> prefs[KEY_LAST_AUTO_UPDATE_CHECK_MILLIS] = millis }
    }

    suspend fun setTmdbReadAccessToken(token: String) {
        val clean = token.trim()
        if (clean.isEmpty()) {
            decryptedTokenCache.putEncrypted(SLOT_TMDB_TOKEN, "", "")
            dataStore.edit { prefs -> prefs.remove(KEY_TMDB_READ_ACCESS_TOKEN) }
            return
        }
        // Fail-closed: se a cifra falhar, NÃO gravar nada (nem texto limpo) e sinalizar.
        val encrypted = tokenCipher.encrypt(clean)
        if (encrypted.isEmpty()) {
            lastTokenEncryptFailure = tokenCipher.lastEncryptFailure ?: "unknown"
            return
        }
        lastTokenEncryptFailure = null
        decryptedTokenCache.putEncrypted(SLOT_TMDB_TOKEN, encrypted, clean)
        dataStore.edit { prefs -> prefs[KEY_TMDB_READ_ACCESS_TOKEN] = encrypted }
    }

    suspend fun setSimklAccessToken(token: String) {
        val clean = token.trim()
        if (clean.isEmpty()) {
            decryptedTokenCache.putEncrypted(SLOT_SIMKL_TOKEN, "", "")
            dataStore.edit { prefs -> prefs.remove(KEY_SIMKL_ACCESS_TOKEN) }
            return
        }
        val encrypted = tokenCipher.encrypt(clean)
        if (encrypted.isEmpty()) {
            lastTokenEncryptFailure = tokenCipher.lastEncryptFailure ?: "unknown"
            return
        }
        lastTokenEncryptFailure = null
        decryptedTokenCache.putEncrypted(SLOT_SIMKL_TOKEN, encrypted, clean)
        dataStore.edit { prefs -> prefs[KEY_SIMKL_ACCESS_TOKEN] = encrypted }
    }

    /** Última falha de cifragem ao guardar token (`null` = última gravação OK). */
    @Volatile
    var lastTokenEncryptFailure: String? = null
        private set

    private fun triggerLegacyTokensMigration() {
        if (!tokenMigrationStarted.compareAndSet(false, true)) return
        migrationScope.launch {
            runCatching {
                dataStore.edit { prefs ->
                    // Fail-closed na migração: só substitui por texto cifrado quando a
                    // cifra tiver sucesso; em falha mantém o legado (sem apagar por engano)
                    // e regista a falha para feedback. Nunca escreve claro "novo".
                    val rawTmdb = prefs[KEY_TMDB_READ_ACCESS_TOKEN].orEmpty()
                    if (tokenCipher.needsEncryptionMigration(rawTmdb)) {
                        val encTmdb = tokenCipher.encrypt(rawTmdb)
                        if (encTmdb.isNotEmpty()) prefs[KEY_TMDB_READ_ACCESS_TOKEN] = encTmdb
                        else lastTokenEncryptFailure = tokenCipher.lastEncryptFailure ?: "unknown"
                    }
                    val rawSimkl = prefs[KEY_SIMKL_ACCESS_TOKEN].orEmpty()
                    if (tokenCipher.needsEncryptionMigration(rawSimkl)) {
                        val encSimkl = tokenCipher.encrypt(rawSimkl)
                        if (encSimkl.isNotEmpty()) prefs[KEY_SIMKL_ACCESS_TOKEN] = encSimkl
                        else lastTokenEncryptFailure = tokenCipher.lastEncryptFailure ?: "unknown"
                    }
                }
            }
        }
    }

    suspend fun setSimklPlaybackTarget(targetName: String) {
        dataStore.edit { prefs -> prefs[KEY_SIMKL_PLAYBACK_TARGET] = targetName }
    }

    suspend fun setWatchNextPackageEnabled(packageName: String, enabled: Boolean) {
        val cleaned = packageName.trim()
        if (cleaned.isEmpty()) return
        dataStore.edit { prefs ->
            val current = prefs[KEY_DISABLED_WATCH_NEXT_PACKAGES].orEmpty()
            val updated = updateDisabledPackagesSet(
                current = current,
                packageName = cleaned,
                enabled = enabled,
            )
            if (updated.isEmpty()) {
                prefs.remove(KEY_DISABLED_WATCH_NEXT_PACKAGES)
            } else {
                prefs[KEY_DISABLED_WATCH_NEXT_PACKAGES] = updated
            }
        }
    }

    suspend fun setPersonalMessageEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_PERSONAL_MESSAGE_ENABLED] = enabled }
    }

    suspend fun setPersonalMessageFeedUrl(feedUrl: String) {
        val cleaned = feedUrl.trim()
        dataStore.edit { prefs ->
            val previous = prefs[KEY_PERSONAL_MESSAGE_FEED_URL].orEmpty()
            prefs[KEY_PERSONAL_MESSAGE_FEED_URL] = cleaned
            if (previous != cleaned || cleaned.isEmpty()) {
                prefs.remove(KEY_PERSONAL_MESSAGE_CACHED_CONTENT)
                prefs.remove(KEY_PERSONAL_MESSAGE_LAST_SYNC_MILLIS)
                prefs.remove(KEY_PERSONAL_MESSAGE_OPENED_SIGNATURE)
            }
        }
    }

    suspend fun savePersonalMessageSyncCache(content: String, syncedAtMillis: Long) {
        dataStore.edit { prefs ->
            prefs[KEY_PERSONAL_MESSAGE_CACHED_CONTENT] = content
            prefs[KEY_PERSONAL_MESSAGE_LAST_SYNC_MILLIS] = syncedAtMillis
        }
    }

    suspend fun setPersonalMessageOpenedSignature(signature: String) {
        dataStore.edit { prefs -> prefs[KEY_PERSONAL_MESSAGE_OPENED_SIGNATURE] = signature }
    }

    companion object {
        private val KEY_DEVICE_MODE_OVERRIDE = stringPreferencesKey("device_mode_override")
        private val KEY_TV_SHORTCUTS_ENABLED = booleanPreferencesKey("tv_shortcuts_enabled")
        private val KEY_MEMORY_PROFILE_MODE = stringPreferencesKey("memory_profile_mode")
        private val KEY_FORCE_ULTRA_LIGHT_MODE = booleanPreferencesKey("force_ultra_light_mode")
        private val KEY_LIQUID_GLASS_ENABLED = booleanPreferencesKey("liquid_glass_enabled")
        private val KEY_LIQUID_CLOCK_ENABLED = booleanPreferencesKey("liquid_clock_enabled")
        private val KEY_PREFERRED_LANGUAGE_TAG = stringPreferencesKey("preferred_language_tag")
        private val KEY_MENU_THEME_MODE = stringPreferencesKey("menu_theme_mode")
        private val KEY_MATERIAL_VARIANT = stringPreferencesKey("material_variant")
        private val KEY_NOTHING_VARIANT = stringPreferencesKey("nothing_variant")
        private val KEY_NOTHING_DOT_DENSITY = stringPreferencesKey("nothing_dot_density")
        private val KEY_NOTHING_DOT_MATRIX_CLOCK_ENABLED = booleanPreferencesKey("nothing_dot_matrix_clock_enabled")
        private val KEY_LIQUID_GLASS_VARIANT = stringPreferencesKey("liquid_glass_variant")
        private val KEY_APP_ICON_SHAPE = stringPreferencesKey("app_icon_shape")
        private val KEY_APP_ICON_SIZE = stringPreferencesKey("app_icon_size")
        private val KEY_DOMINANT_ICON_ACCENT_ENABLED = booleanPreferencesKey("dominant_icon_accent_enabled")
        private val KEY_SHOW_WIDGETS_TAB = booleanPreferencesKey("show_widgets_tab")
        private val KEY_WIDGET_ORDER = stringPreferencesKey("widget_order")
        private val KEY_WIDGET_DISABLED = stringSetPreferencesKey("widget_disabled")
        private val KEY_WIDGET_SIZES = stringPreferencesKey("widget_sizes")
        private val KEY_MEDIA_ISLAND_ENABLED = booleanPreferencesKey("media_island_enabled")
        private val KEY_TOPBAR_VPN_BADGE_ENABLED = booleanPreferencesKey("topbar_vpn_badge_enabled")
        private val KEY_EXPRESSIVE_FOCUS_SCALE_ENABLED = booleanPreferencesKey("expressive_focus_scale_enabled")
        private val KEY_STATIC_WALLPAPER_STYLE = stringPreferencesKey("static_wallpaper_style")
        private val KEY_FAVORITE_PACKAGES = stringPreferencesKey("favorite_packages")
        private val KEY_HIDDEN_PACKAGES = stringPreferencesKey("hidden_packages")
        private val KEY_CUSTOM_APP_ORDER = stringPreferencesKey("custom_app_order")
        private val KEY_APPS_VIEW_MODE = stringPreferencesKey("apps_view_mode")
        private val KEY_APPS_SORT_ORDER = stringPreferencesKey("apps_sort_order")
        private val KEY_APP_LAUNCH_COUNTS = stringPreferencesKey("app_launch_counts")
        private val KEY_APP_FOLDERS = stringPreferencesKey("app_folders")
        private val KEY_WEATHER_CITY = stringPreferencesKey("weather_city")
        private val KEY_WEATHER_LATITUDE = doublePreferencesKey("weather_latitude")
        private val KEY_WEATHER_LONGITUDE = doublePreferencesKey("weather_longitude")
        private val KEY_WEATHER_TEMP_C = doublePreferencesKey("weather_temp_c")
        private val KEY_WEATHER_CODE = intPreferencesKey("weather_code")
        private val KEY_WEATHER_IS_NIGHT = booleanPreferencesKey("weather_is_night")
        private val KEY_WEATHER_UPDATED_AT = longPreferencesKey("weather_updated_at")
        private val KEY_WEATHER_CLOUD_COVER = intPreferencesKey("weather_cloud_cover")
        private val KEY_WEATHER_PRECIPITATION = doublePreferencesKey("weather_precipitation")
        private val KEY_WEATHER_SUNRISE_MS = longPreferencesKey("weather_sunrise_ms")
        private val KEY_WEATHER_SUNSET_MS = longPreferencesKey("weather_sunset_ms")
        private val KEY_WEATHER_TIMEZONE = stringPreferencesKey("weather_timezone")
        private val KEY_DYNAMIC_WALLPAPER_ENABLED = booleanPreferencesKey("dynamic_wallpaper_enabled")
        private val KEY_DYNAMIC_WALLPAPER_SKY_ONLY_HOME = booleanPreferencesKey("dynamic_wallpaper_sky_only_home")
        private val KEY_DYNAMIC_WALLPAPER_CHRISTMAS_MODE = stringPreferencesKey("dynamic_wallpaper_christmas_mode")
        private val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        private val KEY_ACCESSIBILITY_DISCLOSURE_DECLINED =
            booleanPreferencesKey("accessibility_disclosure_declined")
        private val KEY_WALLPAPER_REMOTE_MANIFEST_URL = stringPreferencesKey("wallpaper_remote_manifest_url")
        private val KEY_PRIVATE_DNS_MODE = stringPreferencesKey("private_dns_mode")
        private val KEY_PRIVATE_DNS_CUSTOM_HOST = stringPreferencesKey("private_dns_custom_host")
        private val KEY_DREAM_SHOW_CLOCK = booleanPreferencesKey("dream_show_clock")
        private val KEY_DREAM_SHOW_WEATHER = booleanPreferencesKey("dream_show_weather")
        private val KEY_DREAM_SHOW_WEEKDAY = booleanPreferencesKey("dream_show_weekday")
        private val KEY_DREAM_SHOW_NOW_PLAYING = booleanPreferencesKey("dream_show_now_playing")
        private val KEY_HOME_BUTTON_INTERCEPT_ENABLED =
            booleanPreferencesKey("home_button_intercept_enabled")
        private val KEY_WATCH_NEXT_INCLUDE_APP_CHANNELS = booleanPreferencesKey("watch_next_include_app_channels")
        private val KEY_SHOW_WATCH_NEXT_DIAGNOSTICS = booleanPreferencesKey("show_watch_next_diagnostics")
        private val KEY_DISABLED_WATCH_NEXT_PACKAGES = stringSetPreferencesKey("disabled_watch_next_packages")
        private val KEY_CONTINUE_WATCHING_HERO_ENABLED = booleanPreferencesKey("continue_watching_hero_enabled")
        private val KEY_WATCH_NEXT_BACKDROP_EDGE_TO_EDGE = booleanPreferencesKey("watch_next_backdrop_edge_to_edge")
        private val KEY_GLASS_DAY_NIGHT_MODE = stringPreferencesKey("glass_day_night_mode")
        private val KEY_WATCH_NEXT_CARD_FORMAT = stringPreferencesKey("watch_next_card_format")
        private val KEY_TMDB_READ_ACCESS_TOKEN = stringPreferencesKey("tmdb_read_access_token")
        private val KEY_TMDB_ENRICHMENT_ENABLED = booleanPreferencesKey("tmdb_enrichment_enabled")
        private val KEY_SIMKL_ACCESS_TOKEN = stringPreferencesKey("simkl_access_token")
        private val KEY_SIMKL_PLAYBACK_TARGET = stringPreferencesKey("simkl_playback_target")
        private val KEY_AUTO_CHECK_UPDATES_ON_STARTUP = booleanPreferencesKey("auto_check_updates_on_startup")
        private val KEY_LAST_AUTO_UPDATE_CHECK_MILLIS = longPreferencesKey("last_auto_update_check_millis")
        private val KEY_PERSONAL_MESSAGE_ENABLED = booleanPreferencesKey("personal_message_enabled")
        private val KEY_PERSONAL_MESSAGE_FEED_URL = stringPreferencesKey("personal_message_feed_url")
        private val KEY_PERSONAL_MESSAGE_CACHED_CONTENT = stringPreferencesKey("personal_message_cached_content")
        private val KEY_PERSONAL_MESSAGE_LAST_SYNC_MILLIS = longPreferencesKey("personal_message_last_sync_millis")
        private val KEY_PERSONAL_MESSAGE_OPENED_SIGNATURE = stringPreferencesKey("personal_message_opened_signature")

        private const val LIST_SEPARATOR = ","
        internal const val LOCALE_CACHE_NAME = "pureg_locale_cache"
        private const val LOCALE_CACHE_KEY = "preferred_language_tag"
        private const val VPN_CACHE_KEY = "active_vpn_dns_host"
        private const val VPN_AUTO_START_CACHE_KEY = "vpn_dns_auto_start_enabled"
        internal const val HOME_INTERCEPT_CACHE_KEY = "home_button_intercept_enabled"
        private const val SLOT_TMDB_TOKEN = "tmdb"
        private const val SLOT_SIMKL_TOKEN = "simkl"
        private const val WATCH_NEXT_PERM_DENIED_KEY = "watch_next_perm_denied"
        private const val WATCH_NEXT_GRANTED_ADB_KEY = "watch_next_granted_adb"
        private const val FORCE_ULTRA_LIGHT_CACHE_KEY = "force_ultra_light_mode"
        private const val ACCESSIBILITY_WAS_CONNECTED_KEY = "accessibility_was_connected"
        private const val HOME_REDIRECT_PROMPT_DISMISSED_KEY = "home_redirect_prompt_dismissed"

        private fun decodePackageList(raw: String?): List<String> {
            if (raw.isNullOrBlank()) return emptyList()
            return raw.split(LIST_SEPARATOR)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
        }

        private fun encodePackageList(packages: List<String>): String {
            return packages.map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
                .joinToString(LIST_SEPARATOR)
        }

        internal fun updateDisabledPackagesSet(
            current: Set<String>,
            packageName: String,
            enabled: Boolean,
        ): Set<String> {
            val cleaned = packageName.trim()
            if (cleaned.isEmpty()) return current
            val updated = current.toMutableSet()
            if (enabled) {
                updated.remove(cleaned)
            } else {
                updated.add(cleaned)
            }
            return updated
        }

        /**
         * Cache síncrono mínimo exclusivamente para aplicação imediata do idioma
         * em attachBaseContext antes da inflação da UI (especialmente em Android < 13).
         */
        fun readCachedLanguageTag(context: Context): String {
            return context.getSharedPreferences(LOCALE_CACHE_NAME, Context.MODE_PRIVATE)
                .getString(LOCALE_CACHE_KEY, LauncherPreferences.SYSTEM_LANGUAGE_TAG)
                .orEmpty()
        }

        private fun saveLanguageCache(context: Context, languageTag: String) {
            context.getSharedPreferences(LOCALE_CACHE_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(LOCALE_CACHE_KEY, languageTag)
                .apply()
        }

        fun readCachedVpnHostname(context: Context): String? {
            return context.getSharedPreferences(LOCALE_CACHE_NAME, Context.MODE_PRIVATE)
                .getString(VPN_CACHE_KEY, null)
                ?.takeIf { it.isNotBlank() }
        }

        fun cacheVpnHostnameSync(context: Context, hostname: String?) {
            context.getSharedPreferences(LOCALE_CACHE_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(VPN_CACHE_KEY, hostname.orEmpty())
                .apply()
        }

        fun readCachedHomeInterceptEnabled(context: Context): Boolean {
            return context.getSharedPreferences(LOCALE_CACHE_NAME, Context.MODE_PRIVATE)
                .getBoolean(HOME_INTERCEPT_CACHE_KEY, true)
        }

        fun cacheHomeInterceptEnabledSync(context: Context, enabled: Boolean) {
            context.getSharedPreferences(LOCALE_CACHE_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(HOME_INTERCEPT_CACHE_KEY, enabled)
                .apply()
        }

        /**
         * Normaliza os favoritos selecionados numa única operação em lote e remove qualquer
         * pacote adicionado da lista de ocultos.
         */
        internal fun applyFavoritesBatch(
            packageNames: List<String>,
            currentHiddenPackages: List<String>,
        ): Pair<List<String>, List<String>> {
            val orderedDistinct = packageNames.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (orderedDistinct.isEmpty()) {
                return emptyList<String>() to currentHiddenPackages
            }
            val selectedSet = orderedDistinct.toHashSet()
            val updatedHidden = currentHiddenPackages.filterNot { it in selectedSet }
            return orderedDistinct to updatedHidden
        }

        fun isWatchNextPermissionPermanentlyDenied(context: Context): Boolean {
            return context.getSharedPreferences(LOCALE_CACHE_NAME, Context.MODE_PRIVATE)
                .getBoolean(WATCH_NEXT_PERM_DENIED_KEY, false)
        }

        fun setWatchNextPermissionPermanentlyDenied(context: Context, denied: Boolean) {
            context.getSharedPreferences(LOCALE_CACHE_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(WATCH_NEXT_PERM_DENIED_KEY, denied)
                .apply()
        }

        fun isWatchNextGrantedViaAdb(context: Context): Boolean {
            return context.getSharedPreferences(LOCALE_CACHE_NAME, Context.MODE_PRIVATE)
                .getBoolean(WATCH_NEXT_GRANTED_ADB_KEY, false)
        }

        fun setWatchNextGrantedViaAdb(context: Context, grantedViaAdb: Boolean) {
            context.getSharedPreferences(LOCALE_CACHE_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(WATCH_NEXT_GRANTED_ADB_KEY, grantedViaAdb)
                .apply()
        }

        fun readCachedForceUltraLightMode(context: Context): Boolean {
            return context.getSharedPreferences(LOCALE_CACHE_NAME, Context.MODE_PRIVATE)
                .getBoolean(FORCE_ULTRA_LIGHT_CACHE_KEY, false)
        }

        fun wasAccessibilityPreviouslyConnected(context: Context): Boolean {
            return context.getSharedPreferences(LOCALE_CACHE_NAME, Context.MODE_PRIVATE)
                .getBoolean(ACCESSIBILITY_WAS_CONNECTED_KEY, false)
        }

        fun setAccessibilityWasConnectedSync(context: Context, connected: Boolean) {
            context.getSharedPreferences(LOCALE_CACHE_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(ACCESSIBILITY_WAS_CONNECTED_KEY, connected)
                .apply()
        }

        /**
         * Auditoria M4: quando o utilizador escolhe "Não voltar a mostrar" no diálogo de
         * redirecionamento do botão Home, o modal deixa de bloquear todos os arranques
         * frios (o acesso manual continua disponível nas Definições).
         */
        fun isHomeRedirectPromptDismissed(context: Context): Boolean {
            return context.getSharedPreferences(LOCALE_CACHE_NAME, Context.MODE_PRIVATE)
                .getBoolean(HOME_REDIRECT_PROMPT_DISMISSED_KEY, false)
        }

        fun setHomeRedirectPromptDismissedSync(context: Context, dismissed: Boolean) {
            context.getSharedPreferences(LOCALE_CACHE_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(HOME_REDIRECT_PROMPT_DISMISSED_KEY, dismissed)
                .apply()
        }

        fun readCachedVpnAutoStartEnabled(context: Context): Boolean {
            return context.getSharedPreferences(LOCALE_CACHE_NAME, Context.MODE_PRIVATE)
                .getBoolean(VPN_AUTO_START_CACHE_KEY, false)
        }

        fun cacheVpnAutoStartEnabledSync(context: Context, enabled: Boolean) {
            context.getSharedPreferences(LOCALE_CACHE_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(VPN_AUTO_START_CACHE_KEY, enabled)
                .apply()
        }

        fun cacheForceUltraLightModeSync(context: Context, enabled: Boolean) {
            context.getSharedPreferences(LOCALE_CACHE_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(FORCE_ULTRA_LIGHT_CACHE_KEY, enabled)
                .apply()
        }
    }
}
