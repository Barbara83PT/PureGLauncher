package io.pureg.launcher.ui.themes.nothing

import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.ui.components.resolveAmbientScreensaverStyle
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.resolveVisualScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NothingVisualRefinementContractTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `Continuar a Ver Nothing garante contraste de cabecalhos no Dia e margem e fade lateral`() {
        val src = appFile("src/main/java/io/pureg/launcher/ui/themes/nothing/NothingWatchNext.kt").readText()
        assertTrue(src.contains("val headerPlateBg = scheme.surfaceContainerLow.copy(alpha = 0.78f)"))
        assertTrue(src.contains("bottom = 32.dp"))
        assertTrue(src.contains("bottomHeight = if (scheme.isDay) 0.dp else 20.dp"))
        assertTrue(src.contains("canScrollForward"))
        assertTrue(src.contains(".width(if (isPoster) 136.dp else 204.dp)"))
    }

    @Test
    fun `Início e Aplicacoes Nothing preservam dot-matrix e evitam blocos pretos ou brancos fechados no Dia`() {
        val homeModSrc = appFile("src/main/java/io/pureg/launcher/ui/themes/nothing/NothingHome.kt").readText()
        assertTrue(homeModSrc.contains("dayFocusedBg = scheme.surfaceContainerHighest.copy(alpha = 0.94f)"))
        assertTrue(homeModSrc.contains("dotGridAlpha = if (scheme.isDay) 0.08f else 0.06f"))
        assertTrue(homeModSrc.contains("moonInfo.phase.labelRes"))
        assertTrue(homeModSrc.contains("moonInfo.illuminationPercent"))

        val appsModSrc = appFile("src/main/java/io/pureg/launcher/ui/themes/nothing/NothingApps.kt").readText()
        assertTrue(appsModSrc.contains("scheme.surfaceContainerLow.copy(alpha = 0.72f)"))
        assertTrue(appsModSrc.contains("dotGridAlpha = if (scheme.isDay) 0.08f else 0.06f"))

        val homeSrc = appFile("src/main/java/io/pureg/launcher/ui/screens/HomeScreen.kt").readText()
        assertTrue(homeSrc.contains("isNothingDay -> Color.White.copy(alpha = 0.64f)"))
        assertTrue(homeSrc.contains("scheme.profile.isNothing && scheme.isDay -> scheme.surfaceContainerLow.copy(alpha = 0.74f)"))

        val iconCardSrc = appFile("src/main/java/io/pureg/launcher/ui/components/PureGAppIconCard.kt").readText()
        assertTrue(iconCardSrc.contains("else -> Color(0xFF0B0B0D).copy(alpha = 0.86f)"))
    }

    @Test
    fun `Protetor de ecra Nothing reduz opacidade no Dia e exibe icone meteorologico preservando ponto vermelho`() {
        val nothingDay = resolveAmbientScreensaverStyle(
            PureGDesignProfile.NOTHING_DOT,
            resolveVisualScheme(PureGDesignProfile.NOTHING_DOT, DayPeriod.DAY),
        )
        val nothingNight = resolveAmbientScreensaverStyle(
            PureGDesignProfile.NOTHING_DOT,
            resolveVisualScheme(PureGDesignProfile.NOTHING_DOT, DayPeriod.NIGHT),
        )
        val dayAlpha = (nothingDay.surfaceColorArgb ushr 24) and 0xFF
        assertTrue("Opacidade do cartão Nothing Dia deve ser reduzida (< 0x90), era 0x${dayAlpha.toString(16)}", dayAlpha < 0x90)
        assertEquals(0xBD0B0B0D.toInt(), nothingNight.surfaceColorArgb)
        assertTrue(nothingDay.showNothingDot)

        val screensaverSrc = appFile("src/main/java/io/pureg/launcher/ui/themes/nothing/NothingScreensaver.kt").readText()
        assertTrue(screensaverSrc.contains("WeatherConditionIcon("))
        assertTrue(screensaverSrc.contains("Color.White.copy(alpha = 0.50f)"))

        val dreamSrc = appFile("src/main/java/io/pureg/launcher/feature/screensaver/PureGDreamService.kt").readText()
        assertTrue(dreamSrc.contains("pill.addView(iconView, 1)"))
    }
}
