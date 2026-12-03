package io.pureg.launcher.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsWatchNextFocusTest {

    @Test
    fun `sem servicos o primeiro item e o toggle Hero e o ultimo e o toggle de canais`() {
        val items = buildWatchNextFocusItems(serviceCount = 0)

        assertEquals(WatchNextFocusKeys.HERO, items.first().key)
        assertTrue(items.first().isFirstItem)
        assertEquals(WatchNextFocusKeys.CHANNELS, items.last().key)
        assertTrue(items.last().isLastItem)
        assertEquals(6, items.size)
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
    fun `a ordem vertical e hero, tmdb, simkl, chips, acesso, canais e servicos`() {
        val items = buildWatchNextFocusItems(serviceCount = 3)
        assertEquals(
            listOf(
                WatchNextFocusKeys.HERO,
                WatchNextFocusKeys.TMDB,
                WatchNextFocusKeys.SIMKL_ACCOUNT,
                WatchNextFocusKeys.SIMKL_PLAYBACK_TARGET,
                WatchNextFocusKeys.ACCESS,
                WatchNextFocusKeys.CHANNELS,
                WatchNextFocusKeys.service(0),
                WatchNextFocusKeys.service(1),
                WatchNextFocusKeys.service(2),
            ),
            items.map { it.key },
        )
    }

    @Test
    fun `com servicos o ultimo cartao de servico fecha a lista`() {
        val items = buildWatchNextFocusItems(serviceCount = 4)
        val last = items.last()
        assertEquals(WatchNextFocusKeys.service(3), last.key)
        assertTrue(last.isLastItem)
        assertFalse(items.first { it.key == WatchNextFocusKeys.CHANNELS }.isLastItem)
    }

    @Test
    fun `a fila de chips simkl nao salta para a barra superior nem cancela para baixo`() {
        val items = buildWatchNextFocusItems(serviceCount = 2)
        val target = items.first { it.key == WatchNextFocusKeys.SIMKL_PLAYBACK_TARGET }
        assertFalse(target.isFirstItem)
        assertFalse(target.isLastItem)
    }

    @Test
    fun `o painel direito usa contentor rolavel nao-preguicoso`() {
        // Com LazyColumn os cartões do topo eram desmontados ao descer e CIMA não tinha alvo.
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
