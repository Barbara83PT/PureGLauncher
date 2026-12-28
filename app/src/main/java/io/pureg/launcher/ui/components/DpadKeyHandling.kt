package io.pureg.launcher.ui.components

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type

/**
 * Representa o tipo de evento de tecla normalizado, independente de APIs de UI,
 * permitindo validar toda a máquina de estados em testes unitários JVM.
 */
internal enum class DpadKeyAction {
    Down,
    Up,
    Other,
}

/**
 * Efeito visual de pressão a sincronizar com o `MutableInteractionSource` do cartão TV.
 */
internal enum class DpadPressEffect {
    StartPress,
    ReleasePress,
    CancelPress,
}

/**
 * Ação de alto nível resultante de um evento de tecla num mosaico de aplicação.
 */
internal sealed interface AppTileKeyAction {
    data object Click : AppTileKeyAction
    data object FinishMove : AppTileKeyAction
    data object LongClick : AppTileKeyAction
    data class MoveDelta(val delta: Int) : AppTileKeyAction
}

/**
 * Resultado completo do processamento de uma tecla num [PureGAppIconCard].
 */
internal data class AppTileKeyOutcome(
    val consumed: Boolean,
    val pressEffect: DpadPressEffect? = null,
    val action: AppTileKeyAction? = null,
)

/**
 * Conjunto de códigos de tecla de confirmação aceites pelo `Surface` do Compose TV.
 */
internal object DpadConfirmKeys {
    fun isConfirmKeyCode(keyCode: Int): Boolean =
        keyCode == AndroidKeyEvent.KEYCODE_DPAD_CENTER ||
            keyCode == AndroidKeyEvent.KEYCODE_ENTER ||
            keyCode == AndroidKeyEvent.KEYCODE_NUMPAD_ENTER
}

internal fun KeyEvent.toDpadKeyAction(): DpadKeyAction = when (type) {
    KeyEventType.KeyDown -> DpadKeyAction.Down
    KeyEventType.KeyUp -> DpadKeyAction.Up
    else -> DpadKeyAction.Other
}

/**
 * Protege modais abertos durante uma pressão longa (como o [AppContextMenuDialog]):
 * consome repetições residuais (`repeatCount > 0`) e o `KeyUp` órfão ao levantar o dedo,
 * evitando que a primeira ação do menu seja ativada nem feche o diálogo imediatamente.
 */
internal class DpadConfirmKeyGuard {
    private val activeFreshPressKeys = mutableSetOf<Int>()

    /**
     * Devolve `true` quando o evento pertence a uma pressão anterior à abertura do modal
     * e deve ser consumido antes de chegar ao `Surface.onKeyEvent` dos botões internos.
     */
    fun shouldConsume(
        keyCode: Int,
        action: DpadKeyAction,
        repeatCount: Int,
        isLongPress: Boolean = false,
    ): Boolean {
        if (!DpadConfirmKeys.isConfirmKeyCode(keyCode)) {
            return false
        }
        return when (action) {
            DpadKeyAction.Down -> {
                if (repeatCount == 0 && !isLongPress) {
                    activeFreshPressKeys.add(keyCode)
                    false
                } else {
                    !activeFreshPressKeys.contains(keyCode)
                }
            }

            DpadKeyAction.Up -> !activeFreshPressKeys.remove(keyCode)

            DpadKeyAction.Other -> false
        }
    }

    fun onPreviewKeyEvent(event: KeyEvent): Boolean {
        val native = event.nativeKeyEvent
        return shouldConsume(
            keyCode = native.keyCode,
            action = event.toDpadKeyAction(),
            repeatCount = native.repeatCount,
            isLongPress = native.isLongPress,
        )
    }

    fun reset() {
        activeFreshPressKeys.clear()
    }
}

/**
 * Controlador de teclas D-Pad do [PureGAppIconCard].
 *
 * Trata teclas de confirmação (`DPAD_CENTER`, `ENTER`, `NUMPAD_ENTER`) diretamente em
 * `onPreviewKeyEvent` para impedir duas falhas do `handleDPadEnter` interno do
 * `androidx.tv.material3.Surface`: disparar clique num `KeyUp` órfão sem `KeyDown` prévio
 * e deixar o estado interno `isLongClick` preso em `true` quando o foco muda para o modal.
 */
internal class AppTileDpadKeyHandler {
    private var activeConfirmKeyCode: Int? = null
    private var longPressTriggered: Boolean = false

    fun handleKeyEvent(
        keyCode: Int,
        action: DpadKeyAction,
        repeatCount: Int,
        isBeingMoved: Boolean,
        gridColumns: Int,
        isLongPress: Boolean = false,
        isRtl: Boolean = false,
    ): AppTileKeyOutcome {
        if (DpadConfirmKeys.isConfirmKeyCode(keyCode)) {
            return handleConfirmKey(
                keyCode = keyCode,
                action = action,
                repeatCount = repeatCount,
                isBeingMoved = isBeingMoved,
                isLongPress = isLongPress,
            )
        }

        if (!isBeingMoved &&
            action == DpadKeyAction.Up &&
            keyCode == AndroidKeyEvent.KEYCODE_MENU
        ) {
            return AppTileKeyOutcome(
                consumed = true,
                action = AppTileKeyAction.LongClick,
            )
        }

        if (isBeingMoved && action == DpadKeyAction.Down) {
            val horizontalSign = if (isRtl) -1 else 1
            val delta = when (keyCode) {
                AndroidKeyEvent.KEYCODE_DPAD_LEFT -> -horizontalSign
                AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> horizontalSign
                AndroidKeyEvent.KEYCODE_DPAD_UP -> if (gridColumns > 1) -gridColumns else null
                AndroidKeyEvent.KEYCODE_DPAD_DOWN -> if (gridColumns > 1) gridColumns else null
                else -> return AppTileKeyOutcome(consumed = false)
            }
            return AppTileKeyOutcome(
                consumed = true,
                action = delta?.let(AppTileKeyAction::MoveDelta),
            )
        }

        return AppTileKeyOutcome(consumed = false)
    }

    fun onPreviewKeyEvent(
        event: KeyEvent,
        isBeingMoved: Boolean,
        gridColumns: Int,
        isRtl: Boolean = false,
    ): AppTileKeyOutcome {
        val native = event.nativeKeyEvent
        return handleKeyEvent(
            keyCode = native.keyCode,
            action = event.toDpadKeyAction(),
            repeatCount = native.repeatCount,
            isBeingMoved = isBeingMoved,
            gridColumns = gridColumns,
            isLongPress = native.isLongPress,
            isRtl = isRtl,
        )
    }

    fun resetOnFocusLost(): DpadPressEffect? {
        val hadState = activeConfirmKeyCode != null || longPressTriggered
        activeConfirmKeyCode = null
        longPressTriggered = false
        return if (hadState) DpadPressEffect.CancelPress else null
    }

    private fun handleConfirmKey(
        keyCode: Int,
        action: DpadKeyAction,
        repeatCount: Int,
        isBeingMoved: Boolean,
        isLongPress: Boolean,
    ): AppTileKeyOutcome {
        return when (action) {
            DpadKeyAction.Down -> {
                if (repeatCount == 0 && !isLongPress) {
                    activeConfirmKeyCode = keyCode
                    longPressTriggered = false
                    AppTileKeyOutcome(
                        consumed = true,
                        pressEffect = DpadPressEffect.StartPress,
                    )
                } else if (!isBeingMoved &&
                    (repeatCount == 1 || isLongPress) &&
                    activeConfirmKeyCode == keyCode &&
                    !longPressTriggered
                ) {
                    longPressTriggered = true
                    AppTileKeyOutcome(
                        consumed = true,
                        pressEffect = DpadPressEffect.CancelPress,
                        action = AppTileKeyAction.LongClick,
                    )
                } else {
                    AppTileKeyOutcome(consumed = true)
                }
            }

            DpadKeyAction.Up -> {
                val matchedPress = activeConfirmKeyCode == keyCode
                val wasLongPress = longPressTriggered
                activeConfirmKeyCode = null
                longPressTriggered = false

                if (matchedPress && !wasLongPress) {
                    AppTileKeyOutcome(
                        consumed = true,
                        pressEffect = DpadPressEffect.ReleasePress,
                        action = if (isBeingMoved) {
                            AppTileKeyAction.FinishMove
                        } else {
                            AppTileKeyAction.Click
                        },
                    )
                } else {
                    AppTileKeyOutcome(
                        consumed = true,
                        pressEffect = DpadPressEffect.CancelPress,
                    )
                }
            }

            DpadKeyAction.Other -> AppTileKeyOutcome(consumed = false)
        }
    }
}
