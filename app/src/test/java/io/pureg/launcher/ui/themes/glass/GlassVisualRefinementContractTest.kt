package io.pureg.launcher.ui.themes.glass

import io.pureg.launcher.feature.wallpaper.domain.DayPeriod
import io.pureg.launcher.ui.components.resolveAmbientScreensaverStyle
import io.pureg.launcher.ui.theme.PureGDesignProfile
import io.pureg.launcher.ui.theme.resolveVisualScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GlassVisualRefinementContractTest {

    private fun appFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
        )
        return candidates.first { it.exists() }
    }

    @Test
    fun `Glass Day tokens oferecem vidro claro translucido com borda luminosa sem alterar Night`() {
        val day = resolveGlassTvOsTokens(isDay = true)
        val night = resolveGlassTvOsTokens(isDay = false)

        // Vidro claro translúcido reforçado para leitura nítida sobre céus noturnos
        assertTrue("glassBg Dia deve manter translucidez reforçada (0.68..0.80)", day.glassBg.alpha in 0.68f..0.80f)
        assertTrue("pillBg Dia deve manter translucidez reforçada (0.64..0.76)", day.pillBg.alpha in 0.64f..0.76f)
        assertTrue("cardRest Dia deve manter translucidez reforçada (0.64..0.78)", day.cardRest.alpha in 0.64f..0.78f)
        // Borda luminosa clara
        assertTrue("border Dia deve ser clara translúcida", day.border.red > 0.9f && day.border.alpha in 0.55f..0.75f)

        // Glass Night preservado
        assertEquals(0xC2121826.toInt(), (night.glassBg.value shr 32).toInt())
        assertEquals(0xB8182030.toInt(), (night.cardRest.value shr 32).toInt())
    }

    @Test
    fun `Continuar a Ver Glass atenua veu do backdrop no Dia e evita cortes na extremidade direita`() {
        val heroSrc = appFile("src/main/java/io/pureg/launcher/ui/components/ContinueWatchingHero.kt").readText()
        assertTrue(heroSrc.contains("if (scheme.isDay && scheme.profile.isGlass)"))
        assertTrue(heroSrc.contains("scheme.surface.copy(alpha = 0.52f)"))
        assertTrue(heroSrc.contains("scheme.surface.copy(alpha = 0.42f)"))

        val watchNextSrc = appFile("src/main/java/io/pureg/launcher/ui/themes/glass/GlassWatchNext.kt").readText()
        assertTrue(watchNextSrc.contains(".width(if (isPosterMode) 138.dp else 186.dp)"))
        assertTrue(watchNextSrc.contains("canScrollForward"))
        assertTrue(watchNextSrc.contains("endWidth = if (canScrollForward) 44.dp else 8.dp"))
    }

    @Test
    fun `Badge de favorito Glass usa circulo escuro translucido sem alterar Material nem Nothing`() {
        val iconCardSrc = appFile("src/main/java/io/pureg/launcher/ui/components/PureGAppIconCard.kt").readText()
        assertTrue(iconCardSrc.contains("scheme.profile.isGlass -> Color(0xFF101418).copy(alpha = 0.84f)"))
        assertTrue(iconCardSrc.contains("scheme.profile.isMaterial -> Color(0xFF131314).copy(alpha = 0.88f)"))
    }

    @Test
    fun `Protetor de ecra Glass reduz opacidade no Dia e exibe icone meteorologico preservando Material e Nothing`() {
        val glassDay = resolveAmbientScreensaverStyle(
            PureGDesignProfile.GLASS_CRISTAL,
            resolveVisualScheme(PureGDesignProfile.GLASS_CRISTAL, DayPeriod.DAY),
        )
        val glassNight = resolveAmbientScreensaverStyle(
            PureGDesignProfile.GLASS_CRISTAL,
            resolveVisualScheme(PureGDesignProfile.GLASS_CRISTAL, DayPeriod.NIGHT),
        )
        val dayAlpha = (glassDay.surfaceColorArgb ushr 24) and 0xFF
        assertTrue("Opacidade do cartão Glass Dia deve ser reduzida (< 0x85), era 0x${dayAlpha.toString(16)}", dayAlpha < 0x85)
        assertEquals(0xC2121826.toInt(), glassNight.surfaceColorArgb)

        val overlaySrc = appFile("src/main/java/io/pureg/launcher/ui/components/PureGScreensaverOverlay.kt").readText()
        assertTrue(overlaySrc.contains("scheme.profile.isMaterial || scheme.profile.isGlass"))

        val dreamSrc = appFile("src/main/java/io/pureg/launcher/feature/screensaver/PureGDreamService.kt").readText()
        assertTrue(dreamSrc.contains("fun updateDreamWeatherIcon(") || dreamSrc.contains("private fun updateDreamWeatherIcon("))
        assertTrue(dreamSrc.contains("val weatherIconReserveDp = if (profile.isNothing) 46f else 28f"))
    }
}
