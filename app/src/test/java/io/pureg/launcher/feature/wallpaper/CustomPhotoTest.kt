package io.pureg.launcher.feature.wallpaper

import androidx.exifinterface.media.ExifInterface
import io.pureg.launcher.feature.wallpaper.data.CustomPhotoProcessor
import io.pureg.launcher.feature.wallpaper.data.LocalPhotoUploadServer
import io.pureg.launcher.feature.wallpaper.domain.CustomPhotoWeatherIntensity
import io.pureg.launcher.feature.wallpaper.domain.WallpaperSourceMode
import io.pureg.launcher.feature.wallpaper.ui.DynamicWallpaperUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class CustomPhotoTest {

    @Test
    fun `token validation accepts exact match and rejects mismatch or empty`() {
        val token = LocalPhotoUploadServer.generateSessionToken()
        assertEquals(10, token.length)
        assertTrue(LocalPhotoUploadServer.isTokenValid(token, token))
        assertFalse(LocalPhotoUploadServer.isTokenValid(token, token.lowercase()))
        assertFalse(LocalPhotoUploadServer.isTokenValid(token, ""))
        assertFalse(LocalPhotoUploadServer.isTokenValid("", token))
        assertFalse(LocalPhotoUploadServer.isTokenValid(token, "WRONGTKN12"))
    }

    @Test
    fun `upload validation returns 403 for invalid token and 413 over 20 MB`() {
        val token = "ABCD2345EF"
        assertEquals(
            403,
            LocalPhotoUploadServer.resolveUploadValidationError(token, "INVALID", 1024L),
        )
        assertEquals(
            400,
            LocalPhotoUploadServer.resolveUploadValidationError(token, token, null),
        )
        assertEquals(
            400,
            LocalPhotoUploadServer.resolveUploadValidationError(token, token, 0L),
        )
        assertEquals(
            413,
            LocalPhotoUploadServer.resolveUploadValidationError(
                token,
                token,
                CustomPhotoProcessor.MAX_FILE_SIZE_BYTES + 1L,
            ),
        )
        assertNull(
            LocalPhotoUploadServer.resolveUploadValidationError(
                token,
                token,
                CustomPhotoProcessor.MAX_FILE_SIZE_BYTES,
            ),
        )
    }

    @Test
    fun `processor failure maps to expected HTTP status codes`() {
        assertEquals(
            413,
            LocalPhotoUploadServer.mapProcessorFailureToHttpStatus(
                CustomPhotoProcessor.ErrorReason.FILE_TOO_LARGE,
            ),
        )
        assertEquals(
            415,
            LocalPhotoUploadServer.mapProcessorFailureToHttpStatus(
                CustomPhotoProcessor.ErrorReason.UNSUPPORTED_FORMAT,
            ),
        )
        assertEquals(
            422,
            LocalPhotoUploadServer.mapProcessorFailureToHttpStatus(
                CustomPhotoProcessor.ErrorReason.DECODE_FAILED,
            ),
        )
    }

    @Test
    fun `magic bytes detection supports JPEG PNG WebP and rejects invalid headers`() {
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0, 0, 0, 0, 0, 0, 0, 0)
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0)
        val webp = byteArrayOf(
            'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
            0x24, 0x00, 0x00, 0x00,
            'W'.code.toByte(), 'E'.code.toByte(), 'B'.code.toByte(), 'P'.code.toByte(),
        )
        val gif = byteArrayOf('G'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), '8'.code.toByte(), '9'.code.toByte(), 'a'.code.toByte(), 0, 0, 0, 0, 0, 0)
        val html = "<html><body>nope</body></html>".toByteArray()

        assertEquals(
            CustomPhotoProcessor.SupportedImageFormat.JPEG,
            CustomPhotoProcessor.detectImageFormat(jpeg),
        )
        assertEquals(
            CustomPhotoProcessor.SupportedImageFormat.PNG,
            CustomPhotoProcessor.detectImageFormat(png),
        )
        assertEquals(
            CustomPhotoProcessor.SupportedImageFormat.WEBP,
            CustomPhotoProcessor.detectImageFormat(webp),
        )
        assertNull(CustomPhotoProcessor.detectImageFormat(gif))
        assertNull(CustomPhotoProcessor.detectImageFormat(html))
    }

    @Test
    fun `private IPv4 detector accepts RFC1918 and rejects loopback or public`() {
        assertTrue(LocalPhotoUploadServer.isPrivateIpv4(InetAddress.getByName("192.168.0.10")))
        assertTrue(LocalPhotoUploadServer.isPrivateIpv4(InetAddress.getByName("10.0.0.5")))
        assertTrue(LocalPhotoUploadServer.isPrivateIpv4(InetAddress.getByName("172.16.10.2")))
        assertFalse(LocalPhotoUploadServer.isPrivateIpv4(InetAddress.getByName("127.0.0.1")))
        assertFalse(LocalPhotoUploadServer.isPrivateIpv4(InetAddress.getByName("169.254.1.1")))
        assertFalse(LocalPhotoUploadServer.isPrivateIpv4(InetAddress.getByName("8.8.8.8")))
    }

    @Test
    fun `upload HTML embeds session token and upload endpoint`() {
        val token = "TOKEN9999X"
        val html = LocalPhotoUploadServer.buildUploadPageHtml(token)
        assertNotNull(html)
        assertTrue(html.contains(token))
        assertTrue(html.contains("/upload?t="))
        assertTrue(html.contains("accept=\"image/*\""))
    }

    @Test
    fun `calculateSafeInSampleSize downsamples huge photos and preserves normal ones`() {
        assertEquals(
            1,
            CustomPhotoProcessor.calculateSafeInSampleSize(1920, 1080, ExifInterface.ORIENTATION_NORMAL),
        )
        assertEquals(
            2,
            CustomPhotoProcessor.calculateSafeInSampleSize(4000, 3000, ExifInterface.ORIENTATION_NORMAL),
        )
        assertEquals(
            4,
            CustomPhotoProcessor.calculateSafeInSampleSize(8000, 6000, ExifInterface.ORIENTATION_NORMAL),
        )
        assertEquals(
            2,
            CustomPhotoProcessor.calculateSafeInSampleSize(3000, 4000, ExifInterface.ORIENTATION_ROTATE_90),
        )
    }

    @Test
    fun `computeCenterCropScale covers 1920x1080 for landscape portrait and rotated images`() {
        val exact = CustomPhotoProcessor.computeCenterCropScale(1920, 1080, ExifInterface.ORIENTATION_NORMAL)
        assertEquals(1.0f, exact, 0.001f)

        val fourByThree = CustomPhotoProcessor.computeCenterCropScale(1600, 1200, ExifInterface.ORIENTATION_NORMAL)
        assertEquals(1.2f, fourByThree, 0.001f)
        assertTrue(1600f * fourByThree >= 1920f)
        assertTrue(1200f * fourByThree >= 1080f)

        val rotatedPortrait = CustomPhotoProcessor.computeCenterCropScale(1080, 1920, ExifInterface.ORIENTATION_ROTATE_90)
        assertEquals(1.0f, rotatedPortrait, 0.001f)
    }

    @Test
    fun `strip luminance distinguishes bright top strip from dark bottom strip`() {
        val width = 16
        val height = 100
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()
        val pixels = IntArray(width * height) { index ->
            val y = index / width
            if (y < 50) white else black
        }

        val topLuma = CustomPhotoProcessor.computeStripLuminanceFromPixels(
            pixels = pixels,
            width = width,
            height = height,
            startYFraction = 0f,
            endYFraction = 0.25f,
            stepPx = 1,
        )
        val bottomLuma = CustomPhotoProcessor.computeStripLuminanceFromPixels(
            pixels = pixels,
            width = width,
            height = height,
            startYFraction = 0.68f,
            endYFraction = 1f,
            stepPx = 1,
        )

        assertEquals(1.0f, topLuma, 0.01f)
        assertEquals(0.0f, bottomLuma, 0.01f)
    }

    @Test
    fun `fallback returns DYNAMIC_SCENIC when custom photo is missing or invalid`() {
        assertEquals(
            WallpaperSourceMode.DYNAMIC_SCENIC,
            CustomPhotoProcessor.resolveEffectiveSourceModeFromValidity(
                configuredMode = WallpaperSourceMode.CUSTOM_PHOTO,
                hasValidPhoto = false,
            ),
        )
        assertEquals(
            WallpaperSourceMode.CUSTOM_PHOTO,
            CustomPhotoProcessor.resolveEffectiveSourceModeFromValidity(
                configuredMode = WallpaperSourceMode.CUSTOM_PHOTO,
                hasValidPhoto = true,
            ),
        )
        assertEquals(
            WallpaperSourceMode.DYNAMIC_SCENIC,
            CustomPhotoProcessor.resolveEffectiveSourceModeFromValidity(
                configuredMode = WallpaperSourceMode.DYNAMIC_SCENIC,
                hasValidPhoto = true,
            ),
        )
    }

    @Test
    fun `source mode and weather intensity parsing plus nightDimming defaults`() {
        assertEquals(WallpaperSourceMode.DYNAMIC_SCENIC, WallpaperSourceMode.fromStored(null))
        assertEquals(WallpaperSourceMode.DYNAMIC_SCENIC, WallpaperSourceMode.fromStored("unknown"))
        assertEquals(WallpaperSourceMode.CUSTOM_PHOTO, WallpaperSourceMode.fromStored("custom_photo"))

        assertEquals(CustomPhotoWeatherIntensity.SUBTLE, CustomPhotoWeatherIntensity.fromStored(null))
        assertEquals(CustomPhotoWeatherIntensity.OFF, CustomPhotoWeatherIntensity.fromStored("OFF"))
        assertEquals(CustomPhotoWeatherIntensity.NORMAL, CustomPhotoWeatherIntensity.fromStored("normal"))
        assertEquals(CustomPhotoWeatherIntensity.SUBTLE, CustomPhotoWeatherIntensity.fromStored("invalid"))

        val defaults = DynamicWallpaperUiState()
        assertEquals(WallpaperSourceMode.DYNAMIC_SCENIC, defaults.sourceMode)
        assertEquals(CustomPhotoWeatherIntensity.SUBTLE, defaults.customPhotoWeatherIntensity)
        assertTrue(defaults.customPhotoNightDimming)
        assertEquals(0.5f, defaults.customPhotoTopLuma, 0.001f)
        assertEquals(0.5f, defaults.customPhotoBottomLuma, 0.001f)
    }
}
