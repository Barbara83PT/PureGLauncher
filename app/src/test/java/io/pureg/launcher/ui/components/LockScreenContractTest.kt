package io.pureg.launcher.ui.components

import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.feature.wallpaper.ui.SkyAnimationPausePolicy
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.resolveVisualScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LockScreenContractTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `ecra de bloqueio cobre os 9 perfis e desbloqueia exclusivamente com BACK no comando`() {
        val overlaySrc = appFile("src/main/java/io/pureg/launcher/ui/components/PureGScreensaverOverlay.kt").readText()
        val dreamSrc = appFile("src/main/java/io/pureg/launcher/feature/screensaver/PureGDreamService.kt").readText()
        for (profile in PureGDesignProfile.entries) {
            assertTrue(
                "PureGScreensaverOverlay tem de cobrir o perfil ${profile.name}",
                overlaySrc.contains("PureGDesignProfile.${profile.name}"),
            )
        }
        assertTrue(
            "PureGScreensaverOverlay tem de desbloquear apenas com KEYCODE_BACK",
            overlaySrc.contains("KeyEvent.KEYCODE_BACK"),
        )
        assertFalse(
            "PureGScreensaverOverlay não deve usar .clickable que dispara com DPAD OK",
            overlaySrc.contains(".clickable("),
        )
        // Layout e tokens visuais unificados entre tecla Voltar e PureGDreamService
        assertTrue(overlaySrc.contains("PureGAmbientScreensaverContent("))
        assertTrue(overlaySrc.contains("resolveAmbientScreensaverStyle("))
        assertTrue(dreamSrc.contains("resolveAmbientScreensaverStyle("))
        assertTrue(overlaySrc.contains("resolveAmbientPillMaxWidthsDp("))
        assertTrue(dreamSrc.contains("resolveAmbientPillMaxWidthsDp("))
        assertTrue(overlaySrc.contains("repeatOnLifecycle(Lifecycle.State.STARTED)"))
        assertTrue(overlaySrc.contains("SmoothGpuMarqueeText("))
        assertTrue(overlaySrc.contains("WeatherConditionIcon("))
        assertTrue(dreamSrc.contains("resolveWeatherGlyphKind("))
        assertFalse("Layout antigo de barra inferior deve estar removido", overlaySrc.contains("BloqueioMaterialTonal"))

        val ptStrings = appFile("src/main/res/values-pt-rPT/strings.xml").readText()
        val enStrings = appFile("src/main/res/values/strings.xml").readText()
        assertTrue(ptStrings.contains("<string name=\"screensaver_exit_hint\">Premir Voltar para desbloquear</string>"))
        assertTrue(enStrings.contains("<string name=\"screensaver_exit_hint\">Press Back to unlock</string>"))
    }

    @Test
    fun `resolveAmbientScreensaverStyle e resolveAmbientPillMaxWidthsDp impedem sobreposicao em qualquer resolucao`() {
        for (profile in PureGDesignProfile.entries) {
            val dayStyle = resolveAmbientScreensaverStyle(profile, resolveVisualScheme(profile, DayPeriod.DAY))
            val nightStyle = resolveAmbientScreensaverStyle(profile, resolveVisualScheme(profile, DayPeriod.NIGHT))
            assertEquals(999f, dayStyle.pillRadiusDp, 0.001f)
            assertEquals(999f, nightStyle.pillRadiusDp, 0.001f)
            assertEquals(profile == PureGDesignProfile.NOTHING_DOT, dayStyle.showNothingDot)
            assertTrue(dayStyle.plaqueRadiusDp > 0f && nightStyle.plaqueRadiusDp > 0f)
        }

        // Em 720p (640dp), 1080p (960dp) e 4K (1920dp) as duas pílulas + margens + gap mínimo cabem sempre
        for (widthDp in listOf(640f, 960f, 1280f, 1920f)) {
            val both = resolveAmbientPillMaxWidthsDp(widthDp, hasWeather = true, hasMedia = true)
            val total = both.weatherMaxWidthDp +
                both.mediaMaxWidthDp +
                AMBIENT_HORIZONTAL_MARGIN_DP * 2f +
                AMBIENT_PILL_MIN_GAP_DP
            assertTrue(
                "Sobreposição detetada em ${widthDp}dp (total=${total}dp)",
                total <= widthDp + 0.01f,
            )
            assertTrue(both.weatherMaxWidthDp > 0f && both.mediaMaxWidthDp > 0f)
        }

        val onlyMedia = resolveAmbientPillMaxWidthsDp(960f, hasWeather = false, hasMedia = true)
        assertEquals(0f, onlyMedia.weatherMaxWidthDp, 0.001f)
        assertTrue(onlyMedia.mediaMaxWidthDp in 400f..480f)
    }

    @Test
    fun `pre-visualizacao do protetor a partir das Definicoes mostra o ceu vivo atras do relogio`() {
        val settingsSrc = appFile("src/main/java/io/pureg/launcher/ui/screens/SettingsScreen.kt").readText()
        val mainSrc = appFile("src/main/java/io/pureg/launcher/MainActivity.kt").readText()

        assertFalse(
            "SettingsScreen não pode abrir o diálogo opaco local do protetor",
            settingsSrc.contains("showScreensaverPreviewOverlay"),
        )
        assertFalse(
            "SettingsScreen não deve instanciar PureGScreensaverOverlay localmente",
            settingsSrc.contains("PureGScreensaverOverlay("),
        )
        assertTrue(
            "O cartão Pré-visualizar deve encaminhar para o callback do overlay global",
            settingsSrc.contains("onOpenScreensaverPreview = onOpenScreensaverPreview"),
        )
        assertTrue(settingsSrc.contains("externalScreensaverActive"))
        assertTrue(
            "MainActivity deve abrir o overlay global do protetor a partir das Definições",
            mainSrc.contains("onOpenScreensaverPreview = { showScreensaverOverlay = true }"),
        )
        assertTrue(mainSrc.contains("externalScreensaverActive = isScreensaverActive"))
        assertTrue(
            "O overlay global usa o céu vivo sem diálogo opaco quando o wallpaper dinâmico está ativo",
            mainSrc.contains("useDialog = !hasLiveDynamicWallpaper") &&
                mainSrc.contains("transparentBackground = hasLiveDynamicWallpaper"),
        )
        assertTrue(
            "A política de pausa recebe o estado do protetor para retomar o céu na pré-visualização",
            mainSrc.contains("isScreensaverActive = isScreensaverActive"),
        )
        assertFalse(
            "Pré-visualização explícita do protetor mantém o céu vivo animado mesmo com Definições abertas",
            SkyAnimationPausePolicy.shouldPauseWallpaperAnimation(
                isSettingsOpen = true,
                hasFullscreenOrModalOverlay = false,
                isPreviewMode = false,
                isScreensaverActive = true,
            ),
        )
        assertTrue(
            "Sem pré-visualização, Definições continuam a pausar o céu (0 frames)",
            SkyAnimationPausePolicy.shouldPauseWallpaperAnimation(
                isSettingsOpen = true,
                hasFullscreenOrModalOverlay = false,
                isPreviewMode = false,
                isScreensaverActive = false,
            ),
        )
    }
}
