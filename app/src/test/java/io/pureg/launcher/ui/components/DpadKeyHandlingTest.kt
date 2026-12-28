package io.pureg.launcher.ui.components

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DpadKeyHandlingTest {

    @Test
    fun `guarda do modal consome repeticao e KeyUp orfao de OK ao abrir menu`() {
        val guard = DpadConfirmKeyGuard()

        assertTrue(guard.shouldConsume(KeyEvent.KEYCODE_DPAD_CENTER, DpadKeyAction.Down, repeatCount = 2))
        assertTrue(guard.shouldConsume(KeyEvent.KEYCODE_DPAD_CENTER, DpadKeyAction.Up, repeatCount = 0))

        assertTrue(guard.shouldConsume(KeyEvent.KEYCODE_ENTER, DpadKeyAction.Up, repeatCount = 0))
        assertTrue(guard.shouldConsume(KeyEvent.KEYCODE_NUMPAD_ENTER, DpadKeyAction.Up, repeatCount = 0))
    }

    @Test
    fun `guarda do modal permite novo clique completo apos descartar KeyUp orfao`() {
        val guard = DpadConfirmKeyGuard()

        // Libertaçao da pressao longa que abriu o menu deve ser ignorada
        assertTrue(guard.shouldConsume(KeyEvent.KEYCODE_DPAD_CENTER, DpadKeyAction.Up, repeatCount = 0))

        // Novo clique iniciado ja dentro do modal passa normalmente
        assertFalse(guard.shouldConsume(KeyEvent.KEYCODE_DPAD_CENTER, DpadKeyAction.Down, repeatCount = 0))
        assertFalse(guard.shouldConsume(KeyEvent.KEYCODE_DPAD_CENTER, DpadKeyAction.Up, repeatCount = 0))

        // Outro KeyUp sem novo Down volta a ser consumido
        assertTrue(guard.shouldConsume(KeyEvent.KEYCODE_DPAD_CENTER, DpadKeyAction.Up, repeatCount = 0))
    }

    @Test
    fun `guarda do modal permite repeticao de OK apenas se a pressao comecou dentro do modal`() {
        val guard = DpadConfirmKeyGuard()

        assertFalse(guard.shouldConsume(KeyEvent.KEYCODE_DPAD_CENTER, DpadKeyAction.Down, repeatCount = 0))
        assertFalse(guard.shouldConsume(KeyEvent.KEYCODE_DPAD_CENTER, DpadKeyAction.Down, repeatCount = 1))
        assertFalse(guard.shouldConsume(KeyEvent.KEYCODE_DPAD_CENTER, DpadKeyAction.Up, repeatCount = 0))
    }

    @Test
    fun `guarda do modal nao interfere com teclas direcionais nem Menu ou Back`() {
        val guard = DpadConfirmKeyGuard()

        val passiveKeys = listOf(
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_MENU,
            KeyEvent.KEYCODE_BACK,
        )

        passiveKeys.forEach { keyCode ->
            assertFalse(guard.shouldConsume(keyCode, DpadKeyAction.Down, repeatCount = 0))
            assertFalse(guard.shouldConsume(keyCode, DpadKeyAction.Up, repeatCount = 0))
        }
    }

    @Test
    fun `guarda do modal consome KeyDown com flag isLongPress mesmo com repeat zero`() {
        val guard = DpadConfirmKeyGuard()

        assertTrue(
            guard.shouldConsume(
                keyCode = KeyEvent.KEYCODE_DPAD_CENTER,
                action = DpadKeyAction.Down,
                repeatCount = 0,
                isLongPress = true,
            ),
        )
        assertTrue(guard.shouldConsume(KeyEvent.KEYCODE_DPAD_CENTER, DpadKeyAction.Up, repeatCount = 0))
    }

    @Test
    fun `mosaico executa clique curto em OK apenas quando Down e Up correspondem`() {
        val handler = AppTileDpadKeyHandler()

        val down = handler.handleKeyEvent(
            keyCode = KeyEvent.KEYCODE_DPAD_CENTER,
            action = DpadKeyAction.Down,
            repeatCount = 0,
            isBeingMoved = false,
            gridColumns = 5,
        )
        assertTrue(down.consumed)
        assertEquals(DpadPressEffect.StartPress, down.pressEffect)
        assertNull(down.action)

        val up = handler.handleKeyEvent(
            keyCode = KeyEvent.KEYCODE_DPAD_CENTER,
            action = DpadKeyAction.Up,
            repeatCount = 0,
            isBeingMoved = false,
            gridColumns = 5,
        )
        assertTrue(up.consumed)
        assertEquals(DpadPressEffect.ReleasePress, up.pressEffect)
        assertEquals(AppTileKeyAction.Click, up.action)
    }

    @Test
    fun `mosaico abre menu em pressao longa e nao dispara clique se perder foco e voltar`() {
        val handler = AppTileDpadKeyHandler()

        val down = handler.handleKeyEvent(
            keyCode = KeyEvent.KEYCODE_DPAD_CENTER,
            action = DpadKeyAction.Down,
            repeatCount = 0,
            isBeingMoved = false,
            gridColumns = 5,
        )
        assertEquals(DpadPressEffect.StartPress, down.pressEffect)

        val repeatOne = handler.handleKeyEvent(
            keyCode = KeyEvent.KEYCODE_DPAD_CENTER,
            action = DpadKeyAction.Down,
            repeatCount = 1,
            isBeingMoved = false,
            gridColumns = 5,
        )
        assertTrue(repeatOne.consumed)
        assertEquals(DpadPressEffect.CancelPress, repeatOne.pressEffect)
        assertEquals(AppTileKeyAction.LongClick, repeatOne.action)

        // Foco move-se para o menu antes de o utilizador levantar o dedo
        assertEquals(DpadPressEffect.CancelPress, handler.resetOnFocusLost())

        // Ao voltar para o mosaico, o primeiro clique curto em OK tem de abrir logo na 1a tentativa
        handler.handleKeyEvent(
            keyCode = KeyEvent.KEYCODE_DPAD_CENTER,
            action = DpadKeyAction.Down,
            repeatCount = 0,
            isBeingMoved = false,
            gridColumns = 5,
        )
        val nextUp = handler.handleKeyEvent(
            keyCode = KeyEvent.KEYCODE_DPAD_CENTER,
            action = DpadKeyAction.Up,
            repeatCount = 0,
            isBeingMoved = false,
            gridColumns = 5,
        )
        assertEquals(AppTileKeyAction.Click, nextUp.action)
    }

    @Test
    fun `mosaico em modo mover usa setas para mover e OK para concluir`() {
        val handler = AppTileDpadKeyHandler()

        val right = handler.handleKeyEvent(
            keyCode = KeyEvent.KEYCODE_DPAD_RIGHT,
            action = DpadKeyAction.Down,
            repeatCount = 0,
            isBeingMoved = true,
            gridColumns = 4,
        )
        assertTrue(right.consumed)
        assertEquals(AppTileKeyAction.MoveDelta(1), right.action)

        val downRow = handler.handleKeyEvent(
            keyCode = KeyEvent.KEYCODE_DPAD_DOWN,
            action = DpadKeyAction.Down,
            repeatCount = 0,
            isBeingMoved = true,
            gridColumns = 4,
        )
        assertTrue(downRow.consumed)
        assertEquals(AppTileKeyAction.MoveDelta(4), downRow.action)

        // Manter OK em modo mover nao reabre menu de contexto
        handler.handleKeyEvent(
            keyCode = KeyEvent.KEYCODE_DPAD_CENTER,
            action = DpadKeyAction.Down,
            repeatCount = 0,
            isBeingMoved = true,
            gridColumns = 4,
        )
        val heldMove = handler.handleKeyEvent(
            keyCode = KeyEvent.KEYCODE_DPAD_CENTER,
            action = DpadKeyAction.Down,
            repeatCount = 1,
            isBeingMoved = true,
            gridColumns = 4,
        )
        assertTrue(heldMove.consumed)
        assertNull(heldMove.action)

        // Soltar conclui movimento se nao houve long-press nem perda de foco
        val releaseMove = handler.handleKeyEvent(
            keyCode = KeyEvent.KEYCODE_DPAD_CENTER,
            action = DpadKeyAction.Up,
            repeatCount = 0,
            isBeingMoved = true,
            gridColumns = 4,
        )
        assertTrue(releaseMove.consumed)
        assertEquals(AppTileKeyAction.FinishMove, releaseMove.action)
    }

    @Test
    fun `mosaico ignora KeyUp orfao de OK e trata tecla Menu`() {
        val handler = AppTileDpadKeyHandler()

        val orphanUp = handler.handleKeyEvent(
            keyCode = KeyEvent.KEYCODE_DPAD_CENTER,
            action = DpadKeyAction.Up,
            repeatCount = 0,
            isBeingMoved = false,
            gridColumns = 4,
        )
        assertTrue(orphanUp.consumed)
        assertNull(orphanUp.action)

        val menuUp = handler.handleKeyEvent(
            keyCode = KeyEvent.KEYCODE_MENU,
            action = DpadKeyAction.Up,
            repeatCount = 0,
            isBeingMoved = false,
            gridColumns = 4,
        )
        assertTrue(menuUp.consumed)
        assertEquals(AppTileKeyAction.LongClick, menuUp.action)

        val menuWhileMoving = handler.handleKeyEvent(
            keyCode = KeyEvent.KEYCODE_MENU,
            action = DpadKeyAction.Up,
            repeatCount = 0,
            isBeingMoved = true,
            gridColumns = 4,
        )
        assertFalse(menuWhileMoving.consumed)
        assertNull(menuWhileMoving.action)
    }

    @Test
    fun `mosaico em modo mover inverte delta horizontal em RTL preservando vertical`() {
        val handler = AppTileDpadKeyHandler()

        val rtlLeft = handler.handleKeyEvent(
            keyCode = KeyEvent.KEYCODE_DPAD_LEFT,
            action = DpadKeyAction.Down,
            repeatCount = 0,
            isBeingMoved = true,
            gridColumns = 5,
            isRtl = true,
        )
        assertTrue(rtlLeft.consumed)
        assertEquals(AppTileKeyAction.MoveDelta(1), rtlLeft.action)

        val rtlRight = handler.handleKeyEvent(
            keyCode = KeyEvent.KEYCODE_DPAD_RIGHT,
            action = DpadKeyAction.Down,
            repeatCount = 0,
            isBeingMoved = true,
            gridColumns = 5,
            isRtl = true,
        )
        assertTrue(rtlRight.consumed)
        assertEquals(AppTileKeyAction.MoveDelta(-1), rtlRight.action)

        val rtlUp = handler.handleKeyEvent(
            keyCode = KeyEvent.KEYCODE_DPAD_UP,
            action = DpadKeyAction.Down,
            repeatCount = 0,
            isBeingMoved = true,
            gridColumns = 5,
            isRtl = true,
        )
        assertEquals(AppTileKeyAction.MoveDelta(-5), rtlUp.action)

        val rtlDown = handler.handleKeyEvent(
            keyCode = KeyEvent.KEYCODE_DPAD_DOWN,
            action = DpadKeyAction.Down,
            repeatCount = 0,
            isBeingMoved = true,
            gridColumns = 5,
            isRtl = true,
        )
        assertEquals(AppTileKeyAction.MoveDelta(5), rtlDown.action)
    }
}
