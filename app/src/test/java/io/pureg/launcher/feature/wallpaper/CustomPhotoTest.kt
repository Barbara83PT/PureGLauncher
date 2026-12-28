package io.pureg.launcher.feature.wallpaper

import androidx.exifinterface.media.ExifInterface
import io.pureg.launcher.core.preferences.LauncherPreferences
import io.pureg.launcher.core.wallpaper.WeatherCondition
import io.pureg.launcher.feature.wallpaper.data.CustomPhotoProcessor
import io.pureg.launcher.feature.wallpaper.data.LocalPhotoUploadServer
import io.pureg.launcher.feature.wallpaper.domain.CustomPhotoWeatherIntensity
import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.domain.WallpaperSourceMode
import io.pureg.launcher.feature.wallpaper.ui.DynamicWallpaperUiState
import io.pureg.launcher.feature.wallpaper.ui.NIGHT_DIMMING_ALPHA
import io.pureg.launcher.feature.wallpaper.ui.computeConveyorPaneGeometry
import io.pureg.launcher.feature.wallpaper.ui.computePeriodicPhase
import io.pureg.launcher.feature.wallpaper.ui.resolveCustomPhotoNightDimmingAlpha
import io.pureg.launcher.feature.wallpaper.ui.resolveCustomPhotoOverlaySpec
import io.pureg.launcher.feature.wallpaper.ui.resolveCustomPhotoSolarGlowOriginX
import io.pureg.launcher.ui.LauncherViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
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
    fun `fallback returns MINIMAL_SKY when custom photo is missing or invalid`() {
        assertEquals(
            WallpaperSourceMode.MINIMAL_SKY,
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
            WallpaperSourceMode.MINIMAL_SKY,
            CustomPhotoProcessor.resolveEffectiveSourceModeFromValidity(
                configuredMode = WallpaperSourceMode.MINIMAL_SKY,
                hasValidPhoto = true,
            ),
        )
    }

    @Test
    fun `source mode and weather intensity parsing plus nightDimming defaults`() {
        assertEquals(WallpaperSourceMode.MINIMAL_SKY, WallpaperSourceMode.fromStored(null))
        assertEquals(WallpaperSourceMode.MINIMAL_SKY, WallpaperSourceMode.fromStored("unknown"))
        assertEquals(WallpaperSourceMode.MINIMAL_SKY, WallpaperSourceMode.fromStored("DYNAMIC_SCENIC"))
        assertEquals(WallpaperSourceMode.CUSTOM_PHOTO, WallpaperSourceMode.fromStored("custom_photo"))

        assertEquals(CustomPhotoWeatherIntensity.SUBTLE, CustomPhotoWeatherIntensity.fromStored(null))
        assertEquals(CustomPhotoWeatherIntensity.OFF, CustomPhotoWeatherIntensity.fromStored("OFF"))
        assertEquals(CustomPhotoWeatherIntensity.NORMAL, CustomPhotoWeatherIntensity.fromStored("normal"))
        assertEquals(CustomPhotoWeatherIntensity.SUBTLE, CustomPhotoWeatherIntensity.fromStored("invalid"))

        val defaults = DynamicWallpaperUiState()
        assertEquals(WallpaperSourceMode.MINIMAL_SKY, defaults.sourceMode)
        assertEquals(CustomPhotoWeatherIntensity.SUBTLE, defaults.customPhotoWeatherIntensity)
        assertTrue(defaults.customPhotoNightDimming)
        assertEquals(0.5f, defaults.customPhotoTopLuma, 0.001f)
        assertEquals(0.5f, defaults.customPhotoBottomLuma, 0.001f)
    }

    @Test
    fun `resolveCustomPhotoOverlaySpec uses 2-layer parallax in Animated and clean single-layer overlays plus subtle storm lightning in Static`() {
        val off = resolveCustomPhotoOverlaySpec(WeatherCondition.RAIN, CustomPhotoWeatherIntensity.OFF, isNight = false, isAnimated = true)
        assertEquals(0f, off.rainFarAlpha, 0.001f)
        assertEquals(0f, off.lowMistAlpha, 0.001f)
        assertEquals(0f, off.upperCloudsAlpha, 0.001f)

        val rainAnim = resolveCustomPhotoOverlaySpec(WeatherCondition.RAIN, CustomPhotoWeatherIntensity.NORMAL, isNight = false, isAnimated = true)
        val rainStatic = resolveCustomPhotoOverlaySpec(WeatherCondition.RAIN, CustomPhotoWeatherIntensity.NORMAL, isNight = false, isAnimated = false)
        assertTrue(rainAnim.rainFarAlpha > 0.3f && rainAnim.rainNearAlpha > 0.4f)
        assertTrue("Chuva estática em Modo B deve mostrar 1 camada subtil", rainStatic.rainFarAlpha in 0.25f..0.45f)
        assertEquals(0f, rainStatic.rainNearAlpha, 0.001f)
        assertTrue(rainStatic.lowMistAlpha > 0.1f)

        val snowAnim = resolveCustomPhotoOverlaySpec(WeatherCondition.SNOW, CustomPhotoWeatherIntensity.SUBTLE, isNight = false, isAnimated = true)
        val snowStatic = resolveCustomPhotoOverlaySpec(WeatherCondition.SNOW, CustomPhotoWeatherIntensity.SUBTLE, isNight = false, isAnimated = false)
        assertTrue(snowAnim.snowFarAlpha > 0.25f && snowAnim.snowNearAlpha > 0.35f)
        assertTrue("Neve estática em Modo B deve mostrar 1 camada suave", snowStatic.snowFarAlpha in 0.20f..0.40f)
        assertEquals(0f, snowStatic.snowNearAlpha, 0.001f)

        val stormAnim = resolveCustomPhotoOverlaySpec(WeatherCondition.STORM, CustomPhotoWeatherIntensity.NORMAL, isNight = true, isAnimated = true, isDryStorm = false)
        val stormStatic = resolveCustomPhotoOverlaySpec(WeatherCondition.STORM, CustomPhotoWeatherIntensity.NORMAL, isNight = true, isAnimated = false, isDryStorm = false)
        assertTrue(stormAnim.needLightning)
        assertEquals(0f, stormAnim.staticLightningBoltAlpha, 0.001f)
        assertTrue(stormAnim.rainFarAlpha > 0.4f && stormAnim.rainNearAlpha > 0.5f)
        assertTrue(stormStatic.needLightning)
        assertTrue("Trovoada estática em Modo B deve mostrar relâmpago distante subtil", stormStatic.staticLightningBoltAlpha in 0.25f..0.45f)
        assertTrue(stormStatic.rainFarAlpha in 0.30f..0.50f)
        assertEquals(0f, stormStatic.rainNearAlpha, 0.001f)

        val dryStormAnim = resolveCustomPhotoOverlaySpec(WeatherCondition.STORM, CustomPhotoWeatherIntensity.NORMAL, isNight = true, isAnimated = true, isDryStorm = true)
        val dryStormStatic = resolveCustomPhotoOverlaySpec(WeatherCondition.STORM, CustomPhotoWeatherIntensity.NORMAL, isNight = true, isAnimated = false, isDryStorm = true)
        assertTrue("Trovoada seca mantém nuvens escuras e relâmpago", dryStormAnim.needLightning && dryStormAnim.stormCanopyAlpha > 0.2f)
        assertEquals("Trovoada seca não deve desenhar chuva (Animado)", 0f, dryStormAnim.rainFarAlpha, 0.001f)
        assertEquals(0f, dryStormAnim.rainNearAlpha, 0.001f)
        assertEquals("Trovoada seca não deve desenhar chuva (Estático)", 0f, dryStormStatic.rainFarAlpha, 0.001f)
        assertTrue(dryStormStatic.staticLightningBoltAlpha in 0.25f..0.45f)

        val hailAnim = resolveCustomPhotoOverlaySpec(WeatherCondition.STORM, CustomPhotoWeatherIntensity.NORMAL, isNight = true, isAnimated = true, hasHail = true)
        val hailStatic = resolveCustomPhotoOverlaySpec(WeatherCondition.STORM, CustomPhotoWeatherIntensity.NORMAL, isNight = true, isAnimated = false, hasHail = true)
        assertTrue("Modo B em trovoada com granizo ativa granizo em Animado", hailAnim.hailFarAlpha > 0.4f && hailAnim.hailNearAlpha > 0.35f)
        assertTrue("Modo B em trovoada com granizo ativa granizo em Estático", hailStatic.hailFarAlpha > 0.35f)
        assertTrue(hailAnim.needLightning && hailStatic.staticLightningBoltAlpha > 0.25f)

        val fog = resolveCustomPhotoOverlaySpec(WeatherCondition.FOG, CustomPhotoWeatherIntensity.NORMAL, isNight = false, isAnimated = false)
        assertTrue(fog.lowMistAlpha >= 0.6f)

        val sunDay = resolveCustomPhotoOverlaySpec(WeatherCondition.CLEAR, CustomPhotoWeatherIntensity.NORMAL, isNight = false, isAnimated = true)
        val sunNight = resolveCustomPhotoOverlaySpec(WeatherCondition.CLEAR, CustomPhotoWeatherIntensity.NORMAL, isNight = true, isAnimated = true)
        assertTrue(sunDay.sunGlowStrength > 0.9f)
        assertEquals(0f, sunNight.sunGlowStrength, 0.001f)
    }

    @Test
    fun `Mode B night dimming transitions gradually across twilight and solar glow moves left to right`() {
        assertEquals(0f, resolveCustomPhotoNightDimmingAlpha(false, DayPeriod.NIGHT, -15f), 0.0001f)
        assertEquals(0f, resolveCustomPhotoNightDimmingAlpha(true, DayPeriod.SUNSET, -1.5f), 0.0001f)
        val midTwilight = resolveCustomPhotoNightDimmingAlpha(true, DayPeriod.NIGHT, -7.0f)
        assertTrue("Crepúsculo (-7°) deve ficar a meio entre 0% e 20%", midTwilight in 0.08f..0.12f)
        assertEquals(NIGHT_DIMMING_ALPHA, resolveCustomPhotoNightDimmingAlpha(true, DayPeriod.NIGHT, -13.0f), 0.0001f)
        assertEquals(NIGHT_DIMMING_ALPHA, resolveCustomPhotoNightDimmingAlpha(true, DayPeriod.NIGHT, Float.NaN), 0.0001f)
        assertEquals(0f, resolveCustomPhotoNightDimmingAlpha(true, DayPeriod.DAY, Float.NaN), 0.0001f)

        val morningX = resolveCustomPhotoSolarGlowOriginX(DayPeriod.SUNRISE, 5f, isSolarAfternoon = false, sunArcProgress = 0.08f)
        val noonX = resolveCustomPhotoSolarGlowOriginX(DayPeriod.DAY, 48f, isSolarAfternoon = false, sunArcProgress = 0.50f)
        val sunsetX = resolveCustomPhotoSolarGlowOriginX(DayPeriod.SUNSET, 5f, isSolarAfternoon = true, sunArcProgress = 0.92f)
        assertTrue("Manhã deve começar à esquerda", morningX < 0.25f)
        assertTrue("Meio-dia deve ficar centrado", noonX in 0.45f..0.55f)
        assertTrue("Tarde/pôr do sol deve deslocar para a direita", sunsetX > 0.75f)
        assertTrue(morningX < noonX && noonX < sunsetX)
    }

    @Test
    fun `invalid custom photo fallback notifies once and clears persisted custom photo metadata`() {
        assertTrue(
            LauncherViewModel.shouldNotifyInvalidCustomPhotoFallback(
                LauncherPreferences(wallpaperSourceMode = WallpaperSourceMode.CUSTOM_PHOTO, customPhotoUpdatedAt = 0L),
            ),
        )
        assertTrue(
            LauncherViewModel.shouldNotifyInvalidCustomPhotoFallback(
                LauncherPreferences(wallpaperSourceMode = WallpaperSourceMode.MINIMAL_SKY, customPhotoUpdatedAt = 12345L),
            ),
        )
        assertFalse(
            LauncherViewModel.shouldNotifyInvalidCustomPhotoFallback(
                LauncherPreferences(wallpaperSourceMode = WallpaperSourceMode.MINIMAL_SKY, customPhotoUpdatedAt = 0L),
            ),
        )

        val vmSrc = listOf(
            File("app/src/main/java/io/pureg/launcher/ui/LauncherViewModel.kt"),
            File("src/main/java/io/pureg/launcher/ui/LauncherViewModel.kt"),
        ).first { it.exists() }.readText()
        val fallbackBlock = vmSrc
            .substringAfter("fun fallbackFromInvalidCustomPhoto()")
            .substringBefore("private val customPhotoUploadServer")
        assertTrue("Fallback de foto inválida deve limpar metadados", fallbackBlock.contains("clearCustomPhotoMetadata()"))
        assertTrue("Fallback de foto inválida deve sinalizar aviso breve", fallbackBlock.contains("customPhotoFallbackErrorNonceFlow"))
    }

    @Test
    fun `Mode B continuous clock and conveyor never reset on weather changes or wrap inside viewport`() {
        val customSrc = listOf(
            File("app/src/main/java/io/pureg/launcher/feature/wallpaper/ui/CustomPhotoWeatherLayer.kt"),
            File("src/main/java/io/pureg/launcher/feature/wallpaper/ui/CustomPhotoWeatherLayer.kt"),
        ).first { it.exists() }.readText()
        assertFalse("Modo B não deve aplicar módulo fixo global % 14_400f", customSrc.contains("% 14_400f"))
        assertTrue("Modo B deve usar acumulador monotónico Double", customSrc.contains("mutableDoubleStateOf(0.0)"))
        assertTrue("Modo B deve chavear o relógio apenas em (isAnimated, lifecycleOwner)", customSrc.contains("LaunchedEffect(isAnimated, lifecycleOwner)"))
        assertTrue("Modo B deve pausar o relógio em ON_STOP", customSrc.contains("repeatOnLifecycle(Lifecycle.State.STARTED)"))

        val start = computeConveyorPaneGeometry(1280f, computePeriodicPhase(0.0, 150.0))
        val end = computeConveyorPaneGeometry(1280f, 1f)
        assertTrue(start.rightPx <= 0.01f)
        assertTrue(end.leftPx >= 1279.99f)
    }
}
