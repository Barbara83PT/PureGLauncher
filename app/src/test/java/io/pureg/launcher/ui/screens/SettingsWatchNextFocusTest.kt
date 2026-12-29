package io.pureg.launcher.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsWatchNextFocusTest {

    @Test
    fun `sem servicos o primeiro item e Hero e o ultimo e Metadados TMDB`() {
        val items = buildWatchNextFocusItems(serviceCount = 0)

        assertEquals(WatchNextFocusKeys.HERO, items.first().key)
        assertTrue(items.first().isFirstItem)
        assertEquals(WatchNextFocusKeys.ADVANCED_TMDB, items.last().key)
        assertTrue(items.last().isLastItem)
        assertEquals(5, items.size)
    }

    @Test
    fun `o acesso a continuar a ver nunca e o primeiro item`() {
        listOf(0, 1, 4).forEach { serviceCount ->
            val items = buildWatchNextFocusItems(serviceCount = serviceCount)
            val access = items.first { it.key == WatchNextFocusKeys.ACCESS }
            assertFalse(
                "'Acesso a Continuar a Ver' não pode reclamar o foco inicial",
                access.isFirstItem,
            )
        }
    }

    @Test
    fun `existe exatamente um primeiro e um ultimo item`() {
        listOf(0, 1, 4).forEach { serviceCount ->
            val items = buildWatchNextFocusItems(serviceCount = serviceCount)
            assertEquals(1, items.count { it.isFirstItem })
            assertEquals(1, items.count { it.isLastItem })
        }
    }

    @Test
    fun `a ordem vertical e hero, formato, acesso, canais, servicos e metadados TMDB`() {
        val items = buildWatchNextFocusItems(serviceCount = 3)
        assertEquals(
            listOf(
                WatchNextFocusKeys.HERO,
                WatchNextFocusKeys.CARD_FORMAT,
                WatchNextFocusKeys.ACCESS,
                WatchNextFocusKeys.CHANNELS,
                WatchNextFocusKeys.service(0),
                WatchNextFocusKeys.service(1),
                WatchNextFocusKeys.service(2),
                WatchNextFocusKeys.ADVANCED_TMDB,
            ),
            items.map { it.key },
        )
    }

    @Test
    fun `com servicos o ultimo item continua a ser Avancado TMDB no fundo`() {
        val items = buildWatchNextFocusItems(serviceCount = 4)
        val last = items.last()
        assertEquals(WatchNextFocusKeys.ADVANCED_TMDB, last.key)
        assertTrue(last.isLastItem)
        assertFalse(items.first { it.key == WatchNextFocusKeys.service(3) }.isLastItem)
    }

    @Test
    fun `a fila de formato de cartoes nao salta para a barra superior nem cancela para baixo`() {
        val items = buildWatchNextFocusItems(serviceCount = 2)
        val target = items.first { it.key == WatchNextFocusKeys.CARD_FORMAT }
        assertFalse(target.isFirstItem)
        assertFalse(target.isLastItem)
    }

    @Test
    fun `o painel direito usa contentor rolavel nao-preguicoso`() {
        assertTrue(SettingsDetailPanePolicy.USES_EAGER_SCROLL_CONTAINER)
    }

    @Test
    fun `so o primeiro item da lista pode subir para a barra superior`() {
        listOf(0, 1, 4).forEach { serviceCount ->
            val items = buildWatchNextFocusItems(serviceCount = serviceCount)
            items.forEach { item ->
                assertEquals(
                    "apenas ${WatchNextFocusKeys.HERO} pode subir à barra superior",
                    item.isFirstItem,
                    SettingsDetailPanePolicy.canClimbToTopBar(item),
                )
            }
        }
        assertTrue(SettingsDetailPanePolicy.ONLY_FIRST_ITEM_CLIMBS_TO_TOP_BAR)
    }

    @Test
    fun `fora de Glass o primeiro item e Formato de Cartoes sem Hero`() {
        val items = buildWatchNextFocusItems(serviceCount = 1, includeHero = false)
        assertEquals(WatchNextFocusKeys.CARD_FORMAT, items.first().key)
        assertTrue(items.first().isFirstItem)
        assertFalse(items.any { it.key == WatchNextFocusKeys.HERO })
        assertEquals(WatchNextFocusKeys.ADVANCED_TMDB, items.last().key)
        assertTrue(items.last().isLastItem)
    }

    @Test
    fun `cada item exceto o primeiro tem um item anterior para onde subir`() {
        listOf(0, 2, 5).forEach { serviceCount ->
            val items = buildWatchNextFocusItems(serviceCount = serviceCount)
            items.drop(1).forEachIndexed { index, item ->
                assertFalse(
                    "o item ${item.key} (posição ${index + 1}) não pode ser o primeiro",
                    item.isFirstItem,
                )
            }
        }
    }
}
