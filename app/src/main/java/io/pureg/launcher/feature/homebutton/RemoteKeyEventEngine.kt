package io.pureg.launcher.feature.homebutton

import android.view.KeyEvent

/**
 * Motor puro (testável em JVM) de interceção e deteção de gestos do comando de TV:
 * - Garante simetria estrita `ACTION_DOWN` / `ACTION_UP` via `(consumedDownKeyCode, consumedDownScanCode)`;
 * - Absorve `repeatCount > 0` apenas quando o `ACTION_DOWN` inicial foi consumido por este motor;
 * - Distingue teclas `KEYCODE_UNKNOWN` (`0`) estritamente por `scanCode > 0` (sem colisões);
 * - Dispara toque simples sem duplo toque imediatamente no `ACTION_UP` (0 ms de espera);
 * - Captura modo de aprendizagem exclusivamente em `ACTION_DOWN` (`repeatCount == 0`), ignorando `ACTION_UP` órfãos.
 */
internal class RemoteKeyEventEngine(
    private val nowMs: () -> Long,
    private val postDelayed: (Runnable, Long) -> Unit,
    private val removeCallbacks: (Runnable) -> Unit,
    private val postImmediate: (Runnable) -> Unit,
    private val findMapping: (keyCode: Int, scanCode: Int) -> RemoteKeyMapping?,
    private val isHomeInterceptActive: () -> Boolean,
    private val onExecuteAction: (RemoteKeyAction, Int) -> Unit,
    private val onExecuteDefaultFallback: (Int) -> Unit,
    private val onRedirectHome: () -> Unit,
    private val longPressThresholdMs: Long = DEFAULT_LONG_PRESS_THRESHOLD_MS,
    private val doubleTapWindowMs: Long = DEFAULT_DOUBLE_TAP_WINDOW_MS,
    private val redirectDebounceMs: Long = DEFAULT_REDIRECT_DEBOUNCE_MS,
    private val learningUpSwallowTimeoutMs: Long = DEFAULT_LEARNING_UP_SWALLOW_TIMEOUT_MS,
) {
    @Volatile
    private var keyLearningCallback: ((keyCode: Int, scanCode: Int) -> Unit)? = null

    private var lastRedirectElapsedMs: Long = 0L

    // Par (keyCode, scanCode) cujo ACTION_DOWN foi efetivamente consumido (return true)
    private var consumedDownKeyCode: Int? = null
    private var consumedDownScanCode: Int? = null

    private var activeDownMapping: RemoteKeyMapping? = null
    private var activeDownKeyStorage: String? = null
    private var activeDownKeyCode: Int = KeyEvent.KEYCODE_UNKNOWN
    private var activeDownScanCode: Int = 0
    private var longPressTriggeredForActiveKey: Boolean = false
    private var pendingLongPressRunnable: Runnable? = null
    private var pendingSinglePressKeyStorage: String? = null
    private var pendingSinglePressRunnable: Runnable? = null

    private var swallowLearningUpKeyCode: Int? = null
    private var swallowLearningUpScanCode: Int? = null
    private var swallowLearningExpiresAtMs: Long = 0L

    fun setKeyLearningCallback(callback: ((keyCode: Int, scanCode: Int) -> Unit)?) {
        keyLearningCallback = callback
    }

    fun onKeyEvent(
        action: Int,
        keyCode: Int,
        scanCode: Int,
        repeatCount: Int,
    ): Boolean {
        // Nunca intercetar teclas vitais de navegação/energia
        if (RemoteRemapStore.isProtectedKeyCode(keyCode)) {
            return false
        }

        // Modo de deteção/aprendizagem: captura estritamente em ACTION_DOWN (repeatCount == 0).
        // ACTION_UP órfãos (ex.: soltar DPAD_CENTER/ENTER) são ignorados (return false)
        // salvo se corresponderem a um DOWN que nós próprios consumimos.
        val learner = keyLearningCallback
        if (learner != null) {
            if (action == KeyEvent.ACTION_DOWN) {
                if (repeatCount > 0) {
                    return matchesConsumedDown(keyCode, scanCode)
                }
                if (keyCode == KeyEvent.KEYCODE_UNKNOWN && scanCode <= 0) {
                    return false
                }
                markConsumedDown(keyCode, scanCode)
                swallowLearningUpKeyCode = keyCode
                swallowLearningUpScanCode = scanCode
                swallowLearningExpiresAtMs = nowMs() + learningUpSwallowTimeoutMs
                keyLearningCallback = null
                postImmediate(Runnable { learner.invoke(keyCode, scanCode) })
                return true
            }
            if (action == KeyEvent.ACTION_UP && matchesConsumedDown(keyCode, scanCode)) {
                clearConsumedDown()
                clearLearningSwallow()
                return true
            }
            return false
        }

        // Absorve repetições e ACTION_UP da tecla recém-aprendida para não abrir apps do sistema
        val pendingSwallowKc = swallowLearningUpKeyCode
        if (pendingSwallowKc != null) {
            if (nowMs() > swallowLearningExpiresAtMs) {
                clearLearningSwallow()
            } else {
                val pendingSwallowSc = swallowLearningUpScanCode ?: 0
                if (keysMatch(pendingSwallowKc, pendingSwallowSc, keyCode, scanCode)) {
                    if (action == KeyEvent.ACTION_UP) {
                        clearLearningSwallow()
                        clearConsumedDown()
                    }
                    return true
                }
            }
        }

        // Repetições de tecla (segurar o botão): nunca re-dispara nem reinicia temporizadores;
        // devolve true apenas se o DOWN inicial tiver sido consumido por nós.
        if (action == KeyEvent.ACTION_DOWN && repeatCount > 0) {
            return matchesConsumedDown(keyCode, scanCode)
        }

        val matchingActiveDown = action == KeyEvent.ACTION_UP &&
            activeDownMapping != null &&
            isMatchingActiveDownKey(keyCode, scanCode)

        val mapping = if (matchingActiveDown) {
            activeDownMapping
        } else {
            findMapping(keyCode, scanCode)
        }

        val hasAnyCustomAction = mapping != null && mapping.hasCustomAction

        if (!hasAnyCustomAction) {
            if (action == KeyEvent.ACTION_UP && matchesConsumedDown(keyCode, scanCode)) {
                clearConsumedDown()
                cancelPendingLongPress()
                clearActiveDown()
                longPressTriggeredForActiveKey = false
                return true
            }
            if (keyCode == KeyEvent.KEYCODE_HOME && isHomeInterceptActive()) {
                if (action == KeyEvent.ACTION_DOWN) {
                    markConsumedDown(keyCode, scanCode)
                    val now = nowMs()
                    if (now - lastRedirectElapsedMs >= redirectDebounceMs) {
                        lastRedirectElapsedMs = now
                        onRedirectHome()
                    }
                    return true
                }
                if (action == KeyEvent.ACTION_UP && matchesConsumedDown(keyCode, scanCode)) {
                    clearConsumedDown()
                    return true
                }
            }
            return false
        }

        val activeMapping = mapping ?: return false
        val keyId = activeMapping.storageKey

        return when (action) {
            KeyEvent.ACTION_DOWN -> {
                markConsumedDown(keyCode, scanCode)
                cancelPendingLongPress()

                // Se outro botão diferente foi premido durante a janela de duplo toque, executa logo o pendente
                if (pendingSinglePressKeyStorage != null && pendingSinglePressKeyStorage != keyId) {
                    flushPendingSinglePressNow()
                }

                // Se já havia um toque simples pendente para esta mesma tecla -> Duplo Toque!
                if (pendingSinglePressKeyStorage == keyId && activeMapping.doubleAction != RemoteKeyAction.Default) {
                    cancelPendingSinglePress()
                    clearActiveDown()
                    longPressTriggeredForActiveKey = true
                    onExecuteAction(activeMapping.doubleAction, activeMapping.keyCode)
                    return true
                }

                activeDownMapping = activeMapping
                activeDownKeyStorage = keyId
                activeDownKeyCode = keyCode
                activeDownScanCode = scanCode
                longPressTriggeredForActiveKey = false

                val hasLong = activeMapping.longAction != RemoteKeyAction.Default
                if (hasLong) {
                    val runnable = Runnable {
                        pendingLongPressRunnable = null
                        if (activeDownKeyStorage == keyId) {
                            longPressTriggeredForActiveKey = true
                            cancelPendingSinglePress()
                            onExecuteAction(activeMapping.longAction, activeMapping.keyCode)
                        }
                    }
                    pendingLongPressRunnable = runnable
                    postDelayed(runnable, longPressThresholdMs)
                }
                true
            }

            KeyEvent.ACTION_UP -> {
                val wasConsumedDown = matchesConsumedDown(keyCode, scanCode)
                cancelPendingLongPress()
                if (activeDownKeyStorage == keyId && !longPressTriggeredForActiveKey) {
                    val hasDouble = activeMapping.doubleAction != RemoteKeyAction.Default
                    if (hasDouble) {
                        cancelPendingSinglePress()
                        pendingSinglePressKeyStorage = keyId
                        val singleRunnable = Runnable {
                            if (pendingSinglePressKeyStorage == keyId) {
                                pendingSinglePressKeyStorage = null
                                pendingSinglePressRunnable = null
                                executeSingleActionOrFallback(activeMapping)
                            }
                        }
                        pendingSinglePressRunnable = singleRunnable
                        postDelayed(singleRunnable, doubleTapWindowMs)
                    } else {
                        // Sem duplo toque configurado: dispara imediatamente no ACTION_UP (0 ms de espera)
                        executeSingleActionOrFallback(activeMapping)
                    }
                }
                if (wasConsumedDown) {
                    clearConsumedDown()
                }
                clearActiveDown()
                longPressTriggeredForActiveKey = false
                wasConsumedDown
            }

            else -> false
        }
    }

    fun reset() {
        cancelPendingLongPress()
        cancelPendingSinglePress()
        clearActiveDown()
        clearConsumedDown()
        clearLearningSwallow()
        longPressTriggeredForActiveKey = false
    }

    internal fun isMatchingActiveDownKey(keyCode: Int, scanCode: Int): Boolean {
        if (activeDownMapping == null) return false
        return keysMatch(activeDownKeyCode, activeDownScanCode, keyCode, scanCode)
    }

    private fun markConsumedDown(keyCode: Int, scanCode: Int) {
        consumedDownKeyCode = keyCode
        consumedDownScanCode = scanCode
    }

    private fun clearConsumedDown() {
        consumedDownKeyCode = null
        consumedDownScanCode = null
    }

    private fun matchesConsumedDown(keyCode: Int, scanCode: Int): Boolean {
        val expectedKc = consumedDownKeyCode ?: return false
        val expectedSc = consumedDownScanCode ?: 0
        return keysMatch(expectedKc, expectedSc, keyCode, scanCode)
    }

    private fun keysMatch(
        expectedKeyCode: Int,
        expectedScanCode: Int,
        actualKeyCode: Int,
        actualScanCode: Int,
    ): Boolean {
        if (expectedKeyCode != KeyEvent.KEYCODE_UNKNOWN) {
            return actualKeyCode == expectedKeyCode
        }
        return actualKeyCode == KeyEvent.KEYCODE_UNKNOWN &&
            expectedScanCode > 0 &&
            actualScanCode == expectedScanCode
    }

    private fun clearActiveDown() {
        activeDownMapping = null
        activeDownKeyStorage = null
        activeDownKeyCode = KeyEvent.KEYCODE_UNKNOWN
        activeDownScanCode = 0
    }

    private fun clearLearningSwallow() {
        swallowLearningUpKeyCode = null
        swallowLearningUpScanCode = null
        swallowLearningExpiresAtMs = 0L
    }

    private fun cancelPendingLongPress() {
        pendingLongPressRunnable?.let { removeCallbacks(it) }
        pendingLongPressRunnable = null
    }

    private fun cancelPendingSinglePress() {
        pendingSinglePressRunnable?.let { removeCallbacks(it) }
        pendingSinglePressRunnable = null
        pendingSinglePressKeyStorage = null
    }

    private fun flushPendingSinglePressNow() {
        val runnable = pendingSinglePressRunnable ?: return
        removeCallbacks(runnable)
        pendingSinglePressRunnable = null
        runnable.run()
        pendingSinglePressKeyStorage = null
    }

    private fun executeSingleActionOrFallback(mapping: RemoteKeyMapping) {
        if (mapping.singleAction != RemoteKeyAction.Default) {
            onExecuteAction(mapping.singleAction, mapping.keyCode)
        } else {
            onExecuteDefaultFallback(mapping.keyCode)
        }
    }

    companion object {
        const val DEFAULT_REDIRECT_DEBOUNCE_MS = 450L
        const val DEFAULT_LONG_PRESS_THRESHOLD_MS = 480L
        const val DEFAULT_DOUBLE_TAP_WINDOW_MS = 300L
        const val DEFAULT_LEARNING_UP_SWALLOW_TIMEOUT_MS = 2_000L
    }
}
