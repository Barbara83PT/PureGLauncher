package io.pureg.launcher.feature.wallpaper.ui

import androidx.lifecycle.Lifecycle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WallpaperLifecycleAssetPolicyTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(File(relativePath), File("app/$relativePath"))
        return candidates.first { it.exists() }
    }

    @Test
    fun `politica de ciclo de vida liberta bitmaps em ON_STOP e reativa em ON_START`() {
        assertEquals(false, WallpaperLifecycleAssetPolicy.shouldHoldAssetsForEvent(Lifecycle.Event.ON_STOP))
        assertEquals(true, WallpaperLifecycleAssetPolicy.shouldHoldAssetsForEvent(Lifecycle.Event.ON_START))
        assertNull(WallpaperLifecycleAssetPolicy.shouldHoldAssetsForEvent(Lifecycle.Event.ON_PAUSE))
        assertNull(WallpaperLifecycleAssetPolicy.shouldHoldAssetsForEvent(Lifecycle.Event.ON_RESUME))

        assertTrue(WallpaperLifecycleAssetPolicy.isInitiallyActive(Lifecycle.State.STARTED))
        assertTrue(WallpaperLifecycleAssetPolicy.isInitiallyActive(Lifecycle.State.RESUMED))
        assertFalse(WallpaperLifecycleAssetPolicy.isInitiallyActive(Lifecycle.State.CREATED))
        assertFalse(WallpaperLifecycleAssetPolicy.isInitiallyActive(Lifecycle.State.DESTROYED))
    }

    @Test
    fun `camadas de wallpaper, sampler backdrop e dialogo QR observam ON_STOP para libertar recursos`() {
        val minimalSky = appFile("src/main/java/io/pureg/launcher/feature/wallpaper/ui/MinimalSkyWallpaperLayer.kt").readText()
        val customPhoto = appFile("src/main/java/io/pureg/launcher/feature/wallpaper/ui/CustomPhotoWeatherLayer.kt").readText()
        val backdropSampler = appFile("src/main/java/io/pureg/launcher/ui/glass/WallpaperBackdropSampler.kt").readText()
        val qrDialog = appFile("src/main/java/io/pureg/launcher/feature/wallpaper/ui/CustomPhotoQrDialog.kt").readText()

        assertTrue(minimalSky.contains("WallpaperLifecycleAssetPolicy.shouldHoldAssetsForEvent"))
        assertTrue(customPhoto.contains("WallpaperLifecycleAssetPolicy.shouldHoldAssetsForEvent"))
        assertTrue(backdropSampler.contains("WallpaperLifecycleAssetPolicy.shouldHoldAssetsForEvent"))
        assertTrue(qrDialog.contains("Lifecycle.Event.ON_STOP"))
        assertTrue(qrDialog.contains("requestFocusAfterDismiss()"))
    }
}
