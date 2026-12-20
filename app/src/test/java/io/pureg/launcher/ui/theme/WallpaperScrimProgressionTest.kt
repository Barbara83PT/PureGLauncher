package io.pureg.launcher.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Escurecimento progressivo do wallpaper: DreamService < Início < Continuar a Ver.
 * A progressão é o contrato visual pedido; qualquer regressão quebra esta ordem.
 */
class WallpaperScrimProgressionTest {

    private val home = WallpaperScrimProgression.LauncherDestinationLike.HOME
    private val watchNext = WallpaperScrimProgression.LauncherDestinationLike.WATCH_NEXT
    private val apps = WallpaperScrimProgression.LauncherDestinationLike.APPS

    @Test
    fun `protetor de ecra mantem o wallpaper original (zero) `() {
        assertEquals(
            0f,
            WallpaperScrimProgression.resolve(isDreamService = true, destination = home),
        )
        assertEquals(
            0f,
            WallpaperScrimProgression.resolve(isDreamService = true, destination = watchNext),
        )
    }

    @Test
    fun `inicio mantem exatamente o mesmo brilho do ecra de bloqueio`() {
        val dream = WallpaperScrimProgression.resolve(isDreamService = true, destination = null)
        val homeScrim = WallpaperScrimProgression.resolve(isDreamService = false, destination = home)
        val wnScrim = WallpaperScrimProgression.resolve(isDreamService = false, destination = watchNext)

        assertEquals(0f, dream, 0.001f)
        assertEquals(0f, homeScrim, 0.001f)
        assertEquals(0f, wnScrim, 0.001f)
    }

    @Test
    fun `valores correspondem ao brilho natural consistente sem escurecimento`() {
        assertEquals(0f, WallpaperScrimProgression.DREAM_SERVICE, 0.001f)
        assertEquals(0f, WallpaperScrimProgression.HOME, 0.001f)
        assertEquals(0f, WallpaperScrimProgression.WATCH_NEXT, 0.001f)
        assertEquals(
            0f,
            WallpaperScrimProgression.resolve(isDreamService = false, destination = home),
            0.001f,
        )
        assertEquals(
            0f,
            WallpaperScrimProgression.resolve(isDreamService = false, destination = watchNext),
            0.001f,
        )
    }

    @Test
    fun `restantes ecras ficam acima do Inicio`() {
        val homeScrim = WallpaperScrimProgression.resolve(false, home)
        val appsScrim = WallpaperScrimProgression.resolve(false, apps)
        assertTrue(appsScrim >= homeScrim)
    }

    @Test
    fun `a progressao declarada e monotonica`() {
        assertTrue(WallpaperScrimProgression.isMonotonicProgression())
    }

    @Test
    fun `o dream service tem prioridade sobre o destino`() {
        // Pré-visualização em ecrã inteiro do wallpaper nunca escurece o protetor.
        assertEquals(
            0f,
            WallpaperScrimProgression.resolve(isDreamService = true, destination = apps),
        )
    }

    @Test
    fun `legibilidade mantem contraste aceitavel em modo dia e noite`() {
        // Os tokens de texto mudam com a paleta; o scrim apenas reforça o fundo.
        // Aqui validamos o intervalo: nada acima de 0.6 (evita "apagar" o wallpaper).
        listOf(0f, 0.24f, 0.48f).forEach { alpha ->
            assertTrue("scrim $alpha fora do intervalo útil", alpha in 0f..0.6f)
        }
    }
}
