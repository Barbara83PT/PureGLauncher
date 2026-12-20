package io.pureg.launcher.ui.components

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FocusSelectionDebouncerTest {

    @Test
    fun `seleciona automaticamente apenas apos 100 ms de foco continuo`() = runTest {
        val debouncer = FocusSelectionDebouncer(scope = this, debounceMillis = 100L)
        val selected = mutableListOf<String>()

        debouncer.onItemFocusChanged(
            key = "WATCH_NEXT",
            isFocused = true,
            isAlreadySelected = false,
            onSelect = { selected += "WATCH_NEXT" },
        )

        advanceTimeBy(99L)
        runCurrent()
        assertEquals(emptyList<String>(), selected)

        advanceTimeBy(1L)
        runCurrent()
        assertEquals(listOf("WATCH_NEXT"), selected)
    }

    @Test
    fun `navegacao rapida entre abas cancela item anterior e seleciona apenas o destino final`() = runTest {
        val debouncer = FocusSelectionDebouncer(scope = this, debounceMillis = 100L)
        val selected = mutableListOf<String>()

        debouncer.onItemFocusChanged(
            key = "WATCH_NEXT",
            isFocused = true,
            isAlreadySelected = false,
            onSelect = { selected += "WATCH_NEXT" },
        )
        advanceTimeBy(45L)
        debouncer.onItemFocusChanged(
            key = "WATCH_NEXT",
            isFocused = false,
            isAlreadySelected = false,
            onSelect = { selected += "WATCH_NEXT" },
        )
        debouncer.onItemFocusChanged(
            key = "APPS",
            isFocused = true,
            isAlreadySelected = false,
            onSelect = { selected += "APPS" },
        )

        advanceTimeBy(99L)
        runCurrent()
        assertEquals(emptyList<String>(), selected)

        advanceTimeBy(1L)
        runCurrent()
        assertEquals(listOf("APPS"), selected)
    }

    @Test
    fun `perder foco para fora do grupo antes de 100 ms cancela selecao`() = runTest {
        val debouncer = FocusSelectionDebouncer(scope = this, debounceMillis = 100L)
        val selected = mutableListOf<String>()

        debouncer.onItemFocusChanged(
            key = "SETTINGS",
            isFocused = true,
            isAlreadySelected = false,
            onSelect = { selected += "SETTINGS" },
        )
        advanceTimeBy(50L)
        debouncer.onItemFocusChanged(
            key = "SETTINGS",
            isFocused = false,
            isAlreadySelected = false,
            onSelect = { selected += "SETTINGS" },
        )

        advanceTimeBy(200L)
        runCurrent()
        assertEquals(emptyList<String>(), selected)
    }

    @Test
    fun `confirmNow ao premir OK seleciona de imediato sem disparo duplicado`() = runTest {
        val debouncer = FocusSelectionDebouncer(scope = this, debounceMillis = 100L)
        val selected = mutableListOf<String>()

        debouncer.onItemFocusChanged(
            key = "CUSTOM",
            isFocused = true,
            isAlreadySelected = false,
            onSelect = { selected += "CUSTOM" },
        )
        advanceTimeBy(20L)
        debouncer.confirmNow { selected += "CUSTOM" }

        assertEquals(listOf("CUSTOM"), selected)

        advanceTimeBy(200L)
        runCurrent()
        assertEquals(listOf("CUSTOM"), selected)
    }

    @Test
    fun `ignora item ja selecionado e nao cancela destino novo quando perda de foco antiga chega depois`() = runTest {
        val debouncer = FocusSelectionDebouncer(scope = this, debounceMillis = 100L)
        val selected = mutableListOf<String>()

        debouncer.onItemFocusChanged(
            key = "HOME",
            isFocused = true,
            isAlreadySelected = true,
            onSelect = { selected += "HOME" },
        )
        debouncer.onItemFocusChanged(
            key = "APPS",
            isFocused = true,
            isAlreadySelected = false,
            onSelect = { selected += "APPS" },
        )
        // Perda de foco tardia do item anterior não deve cancelar o destino atual ("APPS").
        debouncer.onItemFocusChanged(
            key = "HOME",
            isFocused = false,
            isAlreadySelected = true,
            onSelect = { selected += "HOME" },
        )

        advanceTimeBy(100L)
        runCurrent()
        assertEquals(listOf("APPS"), selected)
    }

    @Test
    fun `cancelar ao focar botao manual como Definicoes impede selecao pendente de aba`() = runTest {
        val debouncer = FocusSelectionDebouncer(scope = this, debounceMillis = 100L)
        val selected = mutableListOf<String>()

        debouncer.onItemFocusChanged(
            key = "APPS",
            isFocused = true,
            isAlreadySelected = false,
            onSelect = { selected += "APPS" },
        )
        advanceTimeBy(40L)
        debouncer.cancel()

        advanceTimeBy(200L)
        runCurrent()
        assertEquals(emptyList<String>(), selected)
    }

    @Test
    fun `isVisuallySelected oculta item anterior no proprio frame quando foco muda para irmao`() = runTest {
        val debouncer = FocusSelectionDebouncer(scope = this, debounceMillis = 40L)

        // Foco inicial em HOME (selecionado)
        debouncer.onItemFocusChanged(
            key = "HOME",
            isFocused = true,
            isAlreadySelected = true,
            onSelect = {},
        )
        assertTrue(debouncer.isVisuallySelected("HOME", isSelected = true))
        assertFalse(debouncer.isVisuallySelected("WATCH_NEXT", isSelected = false))

        // Foco muda para WATCH_NEXT antes do estado selecionado mudar: HOME apaga de imediato
        debouncer.onItemFocusChanged(
            key = "HOME",
            isFocused = false,
            isAlreadySelected = true,
            onSelect = {},
        )
        debouncer.onItemFocusChanged(
            key = "WATCH_NEXT",
            isFocused = true,
            isAlreadySelected = false,
            onSelect = {},
        )
        assertEquals("WATCH_NEXT", debouncer.activeFocusedKey)
        assertFalse(debouncer.isVisuallySelected("HOME", isSelected = true))

        // Ao descer para o conteúdo (foco sai do grupo), o item selecionado recupera o destaque
        debouncer.onItemFocusChanged(
            key = "WATCH_NEXT",
            isFocused = false,
            isAlreadySelected = true,
            onSelect = {},
        )
        assertNull(debouncer.activeFocusedKey)
        assertTrue(debouncer.isVisuallySelected("WATCH_NEXT", isSelected = true))
    }

    @Test
    fun `notifyManualItemFocus limpa destaque de aba anterior e cancela debounce`() = runTest {
        val debouncer = FocusSelectionDebouncer(scope = this, debounceMillis = 40L)
        val selected = mutableListOf<String>()

        debouncer.onItemFocusChanged(
            key = "APPS",
            isFocused = true,
            isAlreadySelected = false,
            onSelect = { selected += "APPS" },
        )
        debouncer.notifyManualItemFocus(key = "SETTINGS", isFocused = true)

        assertEquals("SETTINGS", debouncer.activeFocusedKey)
        assertFalse(debouncer.isVisuallySelected("HOME", isSelected = true))

        advanceTimeBy(100L)
        runCurrent()
        assertEquals(emptyList<String>(), selected)
    }
}
