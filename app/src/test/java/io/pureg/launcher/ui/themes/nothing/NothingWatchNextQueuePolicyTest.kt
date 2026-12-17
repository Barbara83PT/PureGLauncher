package io.pureg.launcher.ui.themes.nothing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contrato da política de fila do tema PureG Nothing (Lote 1):
 * - A grelha de cartões modulares recebe exatamente os primeiros 3 itens da fila real;
 * - A faixa compacta "próximos na fila" recebe os restantes, sem esconder nem duplicar itens;
 * - Filas pequenas (0–3 itens) não geram faixa compacta.
 */
class NothingWatchNextQueuePolicyTest {

    @Test
    fun `split divides queue into hero cards and next row without losing items`() {
        val queue = listOf("a", "b", "c", "d", "e", "f")

        val (hero, next) = NothingWatchNextQueuePolicy.split(queue)

        assertEquals(listOf("a", "b", "c"), hero)
        assertEquals(listOf("d", "e", "f"), next)
        assertEquals(queue, hero + next)
    }

    @Test
    fun `split with small queue leaves next row empty`() {
        val queue = listOf("a", "b")

        val (hero, next) = NothingWatchNextQueuePolicy.split(queue)

        assertEquals(queue, hero)
        assertTrue(next.isEmpty())
    }

    @Test
    fun `split with empty queue yields empty halves`() {
        val (hero, next) = NothingWatchNextQueuePolicy.split(emptyList<String>())

        assertTrue(hero.isEmpty())
        assertTrue(next.isEmpty())
    }

    @Test
    fun `split with exact hero count puts everything in the grid`() {
        val queue = listOf("a", "b", "c")

        val (hero, next) = NothingWatchNextQueuePolicy.split(queue)

        assertEquals(queue, hero)
        assertTrue(next.isEmpty())
    }
}
