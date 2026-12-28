package io.pureg.launcher

import io.pureg.launcher.core.preferences.DecryptedTokenCache
import io.pureg.launcher.feature.apps.DebouncedRefreshScheduler
import io.pureg.launcher.feature.screensaver.PureGDreamService
import io.pureg.launcher.ui.glass.BACKDROP_SOLAR_ELEVATION_QUANTIZATION_DEG
import io.pureg.launcher.ui.glass.quantizeBackdropSolarElevation
import io.pureg.launcher.ui.glass.shouldEnableBackdropSampler
import io.pureg.launcher.ui.theme.MenuThemeMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class Phase5PerformanceAndServicesTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `DebouncedRefreshScheduler agrega rajadas em 250ms e ignora pedidos apos close`() = runTest {
        val scanCount = AtomicInteger(0)
        val scheduler = DebouncedRefreshScheduler(
            scope = backgroundScope,
            debounceMs = 250L,
            onRefresh = { scanCount.incrementAndGet() },
        )

        assertTrue(scheduler.request())
        advanceTimeBy(100L)
        assertTrue(scheduler.request())
        advanceTimeBy(100L)
        assertTrue(scheduler.request())
        advanceTimeBy(249L)
        runCurrent()
        assertEquals("Rajadas dentro de 250ms não devem disparar antes do debounce", 0, scanCount.get())

        advanceTimeBy(2L)
        runCurrent()
        assertEquals("Rajada deve consolidar num único scan IPC", 1, scanCount.get())

        scheduler.close()
        assertFalse(scheduler.request())
        advanceUntilIdle()
        assertEquals(1, scanCount.get())
    }

    @Test
    fun `DecryptedTokenCache desencripta uma vez por valor e invalida quando token muda`() = runTest {
        val decryptCalls = AtomicInteger(0)
        val migrationCalls = AtomicInteger(0)
        val cache = DecryptedTokenCache(
            decryptFn = { raw ->
                decryptCalls.incrementAndGet()
                "plain_$raw"
            },
            shouldMigrateFn = { raw -> !raw.startsWith("enc:") },
            onNeedsMigration = { migrationCalls.incrementAndGet() },
        )

        // Token já cifrado: primeira leitura desencripta, repetições usam cache
        assertEquals("plain_enc:A", cache.getOrDecrypt("tmdb", "enc:A"))
        assertEquals("plain_enc:A", cache.getOrDecrypt("tmdb", "enc:A"))
        assertEquals("plain_enc:A", cache.getOrDecrypt("tmdb", "enc:A"))
        assertEquals(1, decryptCalls.get())
        assertEquals(0, migrationCalls.get())

        // Token alterado: volta a desencriptar
        assertEquals("plain_enc:B", cache.getOrDecrypt("tmdb", "enc:B"))
        assertEquals(2, decryptCalls.get())

        // Gravação direta evita desencriptação adicional na emissão seguinte
        cache.putEncrypted("tmdb", "enc:C", "plain_direct_C")
        assertEquals("plain_direct_C", cache.getOrDecrypt("tmdb", "enc:C"))
        assertEquals(2, decryptCalls.get())

        // Token legado aciona migração única
        assertEquals("plain_legacy_raw", cache.getOrDecrypt("tmdb_legacy", "legacy_raw"))
        assertEquals(1, migrationCalls.get())
        assertEquals("plain_legacy_raw", cache.getOrDecrypt("tmdb_legacy", "legacy_raw"))
        assertEquals(1, migrationCalls.get())
    }

    @Test
    fun `shouldEnableBackdropSampler desliga em Ultra-Leve e sem consumidor`() {
        assertFalse(
            shouldEnableBackdropSampler(
                ultraLightActive = true,
                isModalActive = true,
                menuThemeMode = MenuThemeMode.LIQUID_GLASS,
                enableLiquidClock = true,
            ),
        )
        assertFalse(
            shouldEnableBackdropSampler(
                ultraLightActive = false,
                isModalActive = false,
                menuThemeMode = MenuThemeMode.LIQUID_GLASS,
                enableLiquidClock = false,
            ),
        )
        assertFalse(
            shouldEnableBackdropSampler(
                ultraLightActive = false,
                isModalActive = false,
                menuThemeMode = MenuThemeMode.GOOGLE_TV,
                enableLiquidClock = true,
            ),
        )
        assertTrue(
            shouldEnableBackdropSampler(
                ultraLightActive = false,
                isModalActive = true,
                menuThemeMode = MenuThemeMode.LIQUID_GLASS,
                enableLiquidClock = false,
            ),
        )
        assertTrue(
            shouldEnableBackdropSampler(
                ultraLightActive = false,
                isModalActive = false,
                menuThemeMode = MenuThemeMode.LIQUID_GLASS,
                enableLiquidClock = true,
            ),
        )
    }

    @Test
    fun `PureGDreamService respeita TTL de meteorologia de 10 minutos e anula todas as views`() {
        val tenMin = 10L * 60L * 1000L
        val t0 = 1_000_000L
        assertTrue(PureGDreamService.shouldTriggerDreamWeatherSync(t0, lastAttemptMs = 0L, cachedUpdatedAtMs = 0L))
        assertFalse(PureGDreamService.shouldTriggerDreamWeatherSync(t0 + 60_000L, lastAttemptMs = t0, cachedUpdatedAtMs = t0))
        assertFalse(PureGDreamService.shouldTriggerDreamWeatherSync(t0 + 60_000L, lastAttemptMs = 0L, cachedUpdatedAtMs = t0))
        assertTrue(PureGDreamService.shouldTriggerDreamWeatherSync(t0 + tenMin, lastAttemptMs = t0, cachedUpdatedAtMs = t0))

        val dreamSrc = appFile("src/main/java/io/pureg/launcher/feature/screensaver/PureGDreamService.kt").readText()
        assertTrue(dreamSrc.contains("clearViewReferences()"))
        assertTrue(
            "DreamService deve usar descodificação descartável/isolada sem poluir a cache do Launcher",
            dreamSrc.contains("decodeDisposableAssetBitmap("),
        )
        assertFalse(
            "DreamService não deve limpar a cache partilhada do Launcher em onDreamingStopped",
            dreamSrc.contains("MinimalSkyAssetCache.clear()"),
        )
        assertFalse(
            "DreamService não deve popular MinimalSkyAssetCache.loadActiveSet",
            dreamSrc.contains("MinimalSkyAssetCache.loadActiveSet("),
        )
        assertFalse(
            "DreamService não deve popular MinimalSkyAssetCache.loadCustomPhotoOverlays",
            dreamSrc.contains("MinimalSkyAssetCache.loadCustomPhotoOverlays("),
        )
        listOf(
            "wallpaperImage = null",
            "clockPlaque = null",
            "clockText = null",
            "weekdayText = null",
            "weatherPill = null",
            "nothingDot = null",
            "weatherText = null",
            "nowPlayingContainer = null",
            "musicBadge = null",
            "nowPlayingTitle = null",
            "nowPlayingSubtitle = null",
        ).forEach { expected ->
            assertTrue("onDetachedFromWindow deve limpar $expected", dreamSrc.contains(expected))
        }
    }

    @Test
    fun `contratos PERF da Fase 5 estao aplicados nos componentes e servicos principais`() {
        val effectsSrc = appFile("src/main/java/io/pureg/launcher/ui/components/ExpressiveTileEffects.kt").readText()
        assertTrue(effectsSrc.contains("ModifierNodeElement"))
        assertTrue(effectsSrc.contains("DrawModifierNode"))
        assertTrue(effectsSrc.contains("CompositionLocalConsumerModifierNode"))
        assertFalse("ExpressiveTileEffects não deve usar Modifier.composed", effectsSrc.contains("composed {"))

        val appFetcherSrc = appFile("src/main/java/io/pureg/launcher/feature/apps/AppIconFetcher.kt").readText()
        assertFalse("Chamada morta MonochromeIconCache removida", appFetcherSrc.contains("MonochromeIconCache.recordBitmapIfNeeded"))
        assertTrue(appFetcherSrc.contains("isDrawableOpaque("))

        val cardsSrc = appFile("src/main/java/io/pureg/launcher/ui/components/PureGCards.kt").readText()
        assertTrue(cardsSrc.contains("LocalPerformanceProfile.current.ultraLightActive"))

        val minimalSkySrc = appFile("src/main/java/io/pureg/launcher/feature/wallpaper/ui/MinimalSkyWallpaperLayer.kt").readText()
        assertTrue(minimalSkySrc.contains("resolveEffectiveSkyMotionProfile"))
        assertTrue(minimalSkySrc.contains(".drawWithCache"))
        assertTrue(minimalSkySrc.contains("MinimalSkyAssetCache"))

        val prefsSrc = appFile("src/main/java/io/pureg/launcher/core/preferences/LauncherPreferencesRepository.kt").readText()
        assertTrue(prefsSrc.contains("ReplaceFileCorruptionHandler"))
        assertFalse("Flow.map não deve escrever SharedPreferences", prefsSrc.contains("syncCachedForceUltraLightModeIfNeeded"))

        val mainActivitySrc = appFile("src/main/java/io/pureg/launcher/MainActivity.kt").readText()
        val onResumeBlock = mainActivitySrc
            .substringAfter("override fun onResume()")
            .substringBefore("private val pendingRemapRoute")
        assertFalse("onResume não deve ler/escrever SharedPreferences diretamente", onResumeBlock.contains("setWatchNextPermissionPermanentlyDenied"))
        assertTrue(mainActivitySrc.contains("viewModel.onFirstFrameRendered()"))

        val nowPlayingSrc = appFile("src/main/java/io/pureg/launcher/feature/media/NowPlayingRepository.kt").readText()
        assertTrue(nowPlayingSrc.contains("fun close()"))
        assertTrue(nowPlayingSrc.contains("setConnectionListener(null)"))

        val installedAppsSrc = appFile("src/main/java/io/pureg/launcher/feature/apps/InstalledAppsRepository.kt").readText()
        assertTrue(installedAppsSrc.contains("fun close()"))
        assertTrue(installedAppsSrc.contains("unregisterReceiver(packageReceiver)"))

        val a11ySrc = appFile("src/main/java/io/pureg/launcher/feature/homebutton/PureGHomeAccessibilityService.kt").readText()
        assertTrue(a11ySrc.contains("OnSharedPreferenceChangeListener"))
        assertTrue(a11ySrc.contains("refreshHomeComponentsCacheAsync"))
        assertTrue(a11ySrc.contains("findMappingFromCache"))

        val mediaIslandSrc = appFile("src/main/java/io/pureg/launcher/ui/components/DynamicMediaIsland.kt").readText()
        assertTrue(mediaIslandSrc.contains("barFractionStates[index].value"))
    }

    @Test
    fun `WallpaperBackdropSampler quantizes solar elevation at 2 degree steps`() {
        assertEquals(2.0f, BACKDROP_SOLAR_ELEVATION_QUANTIZATION_DEG, 0.001f)
        assertEquals(999, quantizeBackdropSolarElevation(null))
        assertEquals(999, quantizeBackdropSolarElevation(Float.NaN))
        assertEquals(quantizeBackdropSolarElevation(10.0f), quantizeBackdropSolarElevation(10.8f))
        assertEquals(quantizeBackdropSolarElevation(10.0f), quantizeBackdropSolarElevation(9.4f))
        assertTrue(quantizeBackdropSolarElevation(10.0f) != quantizeBackdropSolarElevation(12.2f))
    }
}
