package io.pureg.launcher.feature.apps

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import io.pureg.launcher.ui.navigation.LauncherDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppIconStyleTest {

    @Test
    fun `valores guardados invalidos revertem para 16_9 e Medio`() {
        assertEquals(AppIconShape.BANNER, AppIconShape.fromStored(null))
        assertEquals(AppIconShape.BANNER, AppIconShape.fromStored("INVALID"))
        assertEquals(AppIconShape.SQUARE, AppIconShape.fromStored("SQUARE"))
        assertEquals(AppIconShape.CIRCLE, AppIconShape.fromStored("CIRCLE"))

        assertEquals(AppIconSize.MEDIUM, AppIconSize.fromStored(null))
        assertEquals(AppIconSize.MEDIUM, AppIconSize.fromStored("INVALID"))
        assertEquals(AppIconSize.SMALL, AppIconSize.fromStored("SMALL"))
        assertEquals(AppIconSize.LARGE, AppIconSize.fromStored("LARGE"))
    }

    @Test
    fun `formas usam os cantos e proporcoes exatos`() {
        assertEquals(16f / 9f, AppIconShape.BANNER.aspectRatio, 0.001f)
        assertEquals(RoundedCornerShape(14.dp), AppIconShape.BANNER.composeShape())

        assertEquals(1f, AppIconShape.SQUARE.aspectRatio, 0.001f)
        assertEquals(RoundedCornerShape(18.dp), AppIconShape.SQUARE.composeShape())

        assertEquals(1f, AppIconShape.CIRCLE.aspectRatio, 0.001f)
        assertEquals(CircleShape, AppIconShape.CIRCLE.composeShape())
    }

    @Test
    fun `tamanho predefinido cabe numa linha de TV 1080p sem cortar margem`() {
        val bannerMedium = AppIconStyleResolver.metricsFor(AppIconShape.BANNER, AppIconSize.MEDIUM)
        val bannerRowFiveCardsWidth = (bannerMedium.rowCardWidth.value * 5f) + (bannerMedium.rowSpacing.value * 4f)
        assertTrue(bannerMedium.rowCardWidth < 208.dp)
        assertEquals(6, bannerMedium.gridColumns)
        assertTrue("5 cartoes 16:9 Medios devem caber em 864.dp", bannerRowFiveCardsWidth <= 864f)

        val squareMedium = AppIconStyleResolver.metricsFor(AppIconShape.SQUARE, AppIconSize.MEDIUM)
        val squareRowSevenCardsWidth = (squareMedium.rowCardWidth.value * 7f) + (squareMedium.rowSpacing.value * 6f)
        assertEquals(7, squareMedium.gridColumns)
        assertTrue("7 icones quadrados Medios devem caber em 864.dp", squareRowSevenCardsWidth <= 864f)
    }

    @Test
    fun `escalas e resolucao de bitmaps respeitam baixa RAM em todos os modos`() {
        AppIconShape.entries.forEach { shape ->
            val small = AppIconStyleResolver.metricsFor(shape, AppIconSize.SMALL)
            val medium = AppIconStyleResolver.metricsFor(shape, AppIconSize.MEDIUM)
            val large = AppIconStyleResolver.metricsFor(shape, AppIconSize.LARGE)

            assertTrue(small.rowCardWidth < medium.rowCardWidth)
            assertTrue(medium.rowCardWidth < large.rowCardWidth)
            assertTrue(small.gridColumns > medium.gridColumns)
            assertTrue(medium.gridColumns > large.gridColumns)

            val (squareW, squareH) = medium.resolvePixelTargets(
                preferBanner = false,
                ultraLightActive = false,
            )
            assertEquals(squareW, squareH)
            assertTrue(squareW in 192..288)
            assertTrue(medium.ultraLightIconTargetPx <= 96)
        }
    }

    @Test
    fun `barra de navegacao principal inclui apenas Inicio, Continuar a Ver e Aplicacoes`() {
        assertEquals(
            listOf(
                LauncherDestination.HOME,
                LauncherDestination.WATCH_NEXT,
                LauncherDestination.APPS,
            ),
            LauncherDestination.primaryTabs,
        )
        assertFalse(LauncherDestination.entries.any { it.name == "WIDGETS" })
        assertFalse(LauncherDestination.entries.any { it.name == "NEWS" })
    }
}
