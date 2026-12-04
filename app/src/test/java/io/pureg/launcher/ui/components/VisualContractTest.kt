package io.pureg.launcher.ui.components

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contratos visuais verificados por inspeção de fonte (sem Compose na JVM):
 * 1. Os cartões de apps nunca aplicam filtro de cor — ícones sempre originais.
 * 2. O separador "Início" não tem a fila "Continuar a Ver" (vive na aba dedicada).
 */
class VisualContractTest {

    private val appRoot: File = run {
        val candidates = listOf(
            File("app/src/main/java/io/pureg/launcher"),
            File("src/main/java/io/pureg/launcher"),
            File("../app/src/main/java/io/pureg/launcher"),
        )
        candidates.firstOrNull { it.isDirectory } ?: File("app/src/main/java/io/pureg/launcher")
    }

    private fun read(relative: String): String {
        val file = File(appRoot, relative)
        assertTrue("ficheiro não encontrado: ${file.absolutePath}", file.isFile)
        return file.readText()
    }

    @Test
    fun `cartao de app nunca aplica filtro monocromatico aos icones`() {
        val source = read("ui/components/PureGAppIconCard.kt")

        // Nenhum ColorFilter monocromático é aplicado.
        assertFalse(
            "o cartão não pode usar MonochromeIconTransform",
            source.contains("MonochromeIconTransform"),
        )
        assertFalse(
            "o cartão não pode usar traitement/treatment monocromático",
            source.contains("monochromeFilter = "),
        )
        // O ColorFilter passado ao AsyncImage é explicitamente nulo.
        assertTrue(
            "deve existir um único iconColorFilter explicitamente nulo",
            source.contains("val iconColorFilter: ColorFilter? = null"),
        )
        source.lineSequence()
            .filter { it.contains("colorFilter =") }
            .forEach { line ->
                assertTrue(
                    "colorFilter tem de ser o nulo explícito, encontrado: $line",
                    line.contains("iconColorFilter"),
                )
            }
    }

    @Test
    fun `cartao de app mantem a etiqueta Telemovel em capsula propria`() {
        val source = read("ui/components/PureGAppIconCard.kt")
        assertTrue(source.contains("apps_badge_mobile"))
        // Badge de alto contraste no modo monocromático (cápsula antracite + texto branco).
        assertTrue(source.contains("MonochromeBadgeContainer"))
        assertTrue(source.contains("MonochromeBadgeContent"))
    }

    @Test
    fun `separador Inicio nao tem a fila Continuar a Ver`() {
        val source = read("ui/screens/HomeScreen.kt")
        assertFalse(
            "HomeScreen não pode renderizar ContinueWatchingHomeCard",
            source.contains("ContinueWatchingHomeCard"),
        )
        assertFalse(
            "HomeScreen não pode usar os itens de continue watching",
            source.contains("continueWatchingItems"),
        )
        assertFalse(
            "HomeScreen não pode usar o backdrop do Hero",
            source.contains("ContinueWatchingHeroBackdrop"),
        )
        // O Início continua a ter o que lhe pertence.
        assertTrue(source.contains("home_top_header"))
        assertTrue(source.contains("home_favorites_shelf"))
    }

    @Test
    fun `aba dedicada Continuar a Ver continua funcional`() {
        val source = read("ui/screens/WatchNextScreen.kt")
        assertTrue("a aba tem de continuar a existir", source.isNotBlank())
        assertTrue(
            "mantém o Hero/cartões da aba dedicada",
            source.contains("WatchNextPanoramicCard") || source.contains("WatchNextServiceLogo"),
        )
    }

    @Test
    fun `barra superior distingue foco de selecao`() {
        val source = read("ui/navigation/TopNavigationBar.kt")
        // A aba ativa tem indicador discreto e o item focado tem pílula/cápsula clara.
        assertTrue(source.contains("isNeutralSelected"))
        assertTrue(source.contains("showGradientColor"))
        assertTrue("BAIXO regressa ao conteúdo do ecrã ativo", source.contains("down = settingsDownFocusRequester"))
    }

    @Test
    fun `main activity usa progressao animada do scrim`() {
        val source = read("MainActivity.kt")
        assertTrue(
            "o scrim tem de ser animado (animateFloatAsState)",
            source.contains("animateFloatAsState") && source.contains("WallpaperScrimProgression"),
        )
    }
}
