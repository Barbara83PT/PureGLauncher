package io.pureg.launcher.feature.homebutton

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteKeyEventEngineTest {

    private class FakeClockAndScheduler {
        var now: Long = 1_000L
        val scheduled = mutableListOf<Pair<Runnable, Long>>()
        val immediate = mutableListOf<Runnable>()

        fun postDelayed(runnable: Runnable, delayMs: Long) {
            scheduled.add(runnable to (now + delayMs))
        }

        fun removeCallbacks(runnable: Runnable) {
            scheduled.removeAll { it.first === runnable }
        }

        fun postImmediate(runnable: Runnable) {
            immediate.add(runnable)
        }

        fun advanceBy(ms: Long) {
            now += ms
            val due = scheduled.filter { it.second <= now }.toList()
            scheduled.removeAll { it.second <= now }
            due.forEach { it.first.run() }
        }

        fun drainImmediate() {
            val copy = immediate.toList()
            immediate.clear()
            copy.forEach { it.run() }
        }
    }

    private fun createEngine(
        scheduler: FakeClockAndScheduler,
        mappings: Map<String, RemoteKeyMapping>,
        homeIntercept: () -> Boolean = { true },
        executed: MutableList<RemoteKeyAction> = mutableListOf(),
        homeRedirects: MutableList<Long> = mutableListOf(),
    ): RemoteKeyEventEngine = RemoteKeyEventEngine(
        nowMs = { scheduler.now },
        postDelayed = scheduler::postDelayed,
        removeCallbacks = scheduler::removeCallbacks,
        postImmediate = scheduler::postImmediate,
        findMapping = { kc, sc ->
            val exact = RemoteRemapStore.storageKeyFor(kc, sc)
            exact?.let { mappings[it] } ?: if (kc != KeyEvent.KEYCODE_UNKNOWN && sc > 0) mappings["sc_$sc"] else null
        },
        isHomeInterceptActive = homeIntercept,
        onExecuteAction = { action, _ -> executed.add(action) },
        onExecuteDefaultFallback = { executed.add(RemoteKeyAction.Default) },
        onRedirectHome = { homeRedirects.add(scheduler.now) },
    )

    @Test
    fun `toque simples sem duplo toque dispara imediatamente no ACTION_UP com simetria DOWN e UP`() {
        val scheduler = FakeClockAndScheduler()
        val executed = mutableListOf<RemoteKeyAction>()
        val star = RemoteKeyMapping(
            keyCode = KeyEvent.KEYCODE_BOOKMARK,
            scanCode = 156,
            label = "Favorito",
            singleAction = RemoteKeyAction.OpenPureGApps,
        )
        val engine = createEngine(scheduler, mapOf(star.storageKey to star), executed = executed)

        // ACTION_DOWN consome mas NÃO dispara ainda a ação
        assertTrue(engine.onKeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BOOKMARK, 156, repeatCount = 0))
        assertTrue("Toque simples não deve disparar no ACTION_DOWN", executed.isEmpty())

        // Repetições ao segurar não disparam nada e são consumidas
        assertTrue(engine.onKeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BOOKMARK, 156, repeatCount = 1))
        assertTrue(engine.onKeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BOOKMARK, 156, repeatCount = 2))
        assertTrue(executed.isEmpty())

        // ACTION_UP consome (simetria) e dispara imediatamente (0 ms de espera, sem callbacks pendentes)
        assertTrue(engine.onKeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BOOKMARK, 156, repeatCount = 0))
        assertEquals(listOf(RemoteKeyAction.OpenPureGApps), executed)
        assertTrue("Sem duplo toque não deve agendar timeout", scheduler.scheduled.isEmpty())
    }

    @Test
    fun `repeatCount maior que 0 nao reinicia temporizador de toque longo e nao dispara toque simples no UP`() {
        val scheduler = FakeClockAndScheduler()
        val executed = mutableListOf<RemoteKeyAction>()
        val mapping = RemoteKeyMapping(
            keyCode = KeyEvent.KEYCODE_PROG_RED,
            scanCode = 398,
            label = "Vermelha",
            singleAction = RemoteKeyAction.OpenPureGHome,
            longAction = RemoteKeyAction.OpenScreensaver,
        )
        val engine = createEngine(scheduler, mapOf(mapping.storageKey to mapping), executed = executed)

        assertTrue(engine.onKeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_PROG_RED, 398, repeatCount = 0))
        assertEquals(1, scheduler.scheduled.size)

        // Segurar o botão durante 200ms gera repeatCount > 0 — não pode reiniciar o timer
        scheduler.advanceBy(200L)
        assertTrue(engine.onKeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_PROG_RED, 398, repeatCount = 1))
        assertEquals(1, scheduler.scheduled.size)

        // Mais 280ms (total 480ms): dispara toque longo e limpa callbacks
        scheduler.advanceBy(280L)
        assertEquals(listOf(RemoteKeyAction.OpenScreensaver), executed)
        assertTrue(scheduler.scheduled.isEmpty())

        // Ao largar, ACTION_UP devolve true (simetria) mas NÃO dispara toque simples
        assertTrue(engine.onKeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_PROG_RED, 398, repeatCount = 0))
        assertEquals(listOf(RemoteKeyAction.OpenScreensaver), executed)
    }

    @Test
    fun `duplo toque e flushPendingSinglePressNow funcionam sem perder toque simples`() {
        val scheduler = FakeClockAndScheduler()
        val executed = mutableListOf<RemoteKeyAction>()
        val keyA = RemoteKeyMapping(
            keyCode = KeyEvent.KEYCODE_PROG_GREEN,
            scanCode = 399,
            label = "Verde",
            singleAction = RemoteKeyAction.OpenPureGApps,
            doubleAction = RemoteKeyAction.OpenPureGSettings,
        )
        val keyB = RemoteKeyMapping(
            keyCode = KeyEvent.KEYCODE_PROG_BLUE,
            scanCode = 401,
            label = "Azul",
            singleAction = RemoteKeyAction.OpenScreensaver,
        )
        val engine = createEngine(
            scheduler,
            mapOf(keyA.storageKey to keyA, keyB.storageKey to keyB),
            executed = executed,
        )

        // 1.º toque em A -> agenda single press (300ms)
        assertTrue(engine.onKeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_PROG_GREEN, 399, 0))
        assertTrue(engine.onKeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_PROG_GREEN, 399, 0))
        assertTrue(executed.isEmpty())

        // 2.º toque em A dentro da janela de 300ms -> dispara duplo toque
        scheduler.advanceBy(120L)
        assertTrue(engine.onKeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_PROG_GREEN, 399, 0))
        assertTrue(engine.onKeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_PROG_GREEN, 399, 0))
        assertEquals(listOf(RemoteKeyAction.OpenPureGSettings), executed)

        // Novo 1.º toque em A seguido de tecla B dentro de 300ms -> flush executa toque simples de A
        executed.clear()
        assertTrue(engine.onKeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_PROG_GREEN, 399, 0))
        assertTrue(engine.onKeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_PROG_GREEN, 399, 0))
        scheduler.advanceBy(100L)
        assertTrue(engine.onKeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_PROG_BLUE, 401, 0))
        assertTrue(engine.onKeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_PROG_BLUE, 401, 0))
        assertEquals(
            listOf(RemoteKeyAction.OpenPureGApps, RemoteKeyAction.OpenScreensaver),
            executed,
        )
    }

    @Test
    fun `botoes KEYCODE_UNKNOWN distinguem-se estritamente por scanCode sem colisoes`() {
        assertEquals("sc_701", RemoteRemapStore.storageKeyFor(KeyEvent.KEYCODE_UNKNOWN, 701))
        assertEquals("sc_702", RemoteRemapStore.storageKeyFor(KeyEvent.KEYCODE_UNKNOWN, 702))
        assertNull(RemoteRemapStore.storageKeyFor(KeyEvent.KEYCODE_UNKNOWN, 0))
        assertNull(RemoteRemapStore.storageKeyFor(KeyEvent.KEYCODE_UNKNOWN, -1))

        val scheduler = FakeClockAndScheduler()
        val executed = mutableListOf<RemoteKeyAction>()
        val oem1 = RemoteKeyMapping(
            keyCode = KeyEvent.KEYCODE_UNKNOWN,
            scanCode = 701,
            label = "OEM 701",
            singleAction = RemoteKeyAction.OpenPureGApps,
        )
        val oem2 = RemoteKeyMapping(
            keyCode = KeyEvent.KEYCODE_UNKNOWN,
            scanCode = 702,
            label = "OEM 702",
            singleAction = RemoteKeyAction.OpenPureGSettings,
        )
        val engine = createEngine(
            scheduler,
            mapOf(oem1.storageKey to oem1, oem2.storageKey to oem2),
            executed = executed,
        )

        assertTrue(engine.onKeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_UNKNOWN, 701, 0))
        assertTrue(engine.isMatchingActiveDownKey(KeyEvent.KEYCODE_UNKNOWN, 701))
        assertFalse(
            "Tecla KEYCODE_UNKNOWN com scanCode diferente não pode dar match",
            engine.isMatchingActiveDownKey(KeyEvent.KEYCODE_UNKNOWN, 702),
        )
        assertTrue(engine.onKeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_UNKNOWN, 701, 0))
        assertEquals(listOf(RemoteKeyAction.OpenPureGApps), executed)
    }

    @Test
    fun `modo de aprendizagem ignora ACTION_UP orfao, rejeita (0,0) e protege teclas de navegacao`() {
        val scheduler = FakeClockAndScheduler()
        val engine = createEngine(scheduler, emptyMap())
        val learned = mutableListOf<Pair<Int, Int>>()
        engine.setKeyLearningCallback { kc, sc -> learned.add(kc to sc) }

        // ACTION_UP órfão (ex.: soltar tecla após abrir modo aprendizagem) devolve false e não captura
        assertFalse(engine.onKeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BOOKMARK, 156, 0))
        assertTrue(learned.isEmpty())

        // Teclas protegidas (DPAD, ENTER, BACK) devolvem sempre false
        assertFalse(engine.onKeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER, 23, 0))
        assertFalse(engine.onKeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK, 4, 0))
        assertTrue(learned.isEmpty())

        // Evento inválido (keyCode=0, scanCode=0) é rejeitado
        assertFalse(engine.onKeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_UNKNOWN, 0, 0))
        assertTrue(learned.isEmpty())

        // Tecla OEM válida (keyCode=0, scanCode=705) é capturada em ACTION_DOWN e o seu ACTION_UP é absorvido
        assertTrue(engine.onKeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_UNKNOWN, 705, 0))
        scheduler.drainImmediate()
        assertEquals(listOf(KeyEvent.KEYCODE_UNKNOWN to 705), learned)
        assertTrue(engine.onKeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_UNKNOWN, 705, 0))
    }

    @Test
    fun `ACTION_UP sem DOWN consumido devolve false e repeatCount sem DOWN consumido devolve false`() {
        val scheduler = FakeClockAndScheduler()
        val mapping = RemoteKeyMapping(
            keyCode = KeyEvent.KEYCODE_MENU,
            scanCode = 139,
            label = "Menu",
            singleAction = RemoteKeyAction.OpenPureGSettings,
        )
        val engine = createEngine(scheduler, mapOf(mapping.storageKey to mapping))

        // Repeat órfão sem DOWN inicial consumido
        assertFalse(engine.onKeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MENU, 139, repeatCount = 1))
        // UP órfão sem DOWN inicial consumido
        assertFalse(engine.onKeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MENU, 139, repeatCount = 0))
    }
}
