package io.pureg.launcher.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Controla a seleção automática por foco D-Pad com debounce curto (100 ms por omissão).
 * Partilhar uma única instância por grupo de abas, filtros ou categorias cancela
 * imediatamente a seleção pendente do item anterior durante navegação rápida e evita
 * recomposições desnecessárias em dispositivos com pouca RAM (<= 2 GB).
 */
internal class FocusSelectionDebouncer(
    private val scope: CoroutineScope,
    private val debounceMillis: Long = DEFAULT_DEBOUNCE_MILLIS,
) {
    private var pendingJob: Job? = null
    private var pendingKey: Any? = null

    /**
     * Identificador do item atualmente focado dentro do grupo de navegação, atualizado no próprio frame.
     * Permite ocultar imediatamente o destaque `selected` do item anterior durante a transição.
     */
    var activeFocusedKey by mutableStateOf<Any?>(null)
        private set

    fun onItemFocusChanged(
        key: Any,
        isFocused: Boolean,
        isAlreadySelected: Boolean,
        onSelect: () -> Unit,
    ) {
        if (!isFocused) {
            if (activeFocusedKey == key) {
                activeFocusedKey = null
            }
            if (pendingKey == key) {
                cancel()
            }
            return
        }

        activeFocusedKey = key

        if (isAlreadySelected) {
            cancel()
            return
        }

        if (pendingKey == key && pendingJob?.isActive == true) {
            return
        }

        pendingJob?.cancel()
        pendingKey = key
        pendingJob = scope.launch {
            delay(debounceMillis.coerceAtLeast(0L))
            pendingKey = null
            onSelect()
        }
    }

    /**
     * Regista o foco de um botão do mesmo grupo que requer confirmação por OK (ex.: Definições/Ocultas),
     * anulando qualquer seleção pendente e evitando que o item anterior pareça selecionado em paralelo.
     */
    fun notifyManualItemFocus(key: Any, isFocused: Boolean) {
        if (isFocused) {
            activeFocusedKey = key
            cancel()
        } else if (activeFocusedKey == key) {
            activeFocusedKey = null
        }
    }

    /**
     * Só apresenta o estado `selected` quando o grupo não está focado ou quando o próprio item tem o foco,
     * evitando que dois itens pareçam ativos ao mesmo tempo ao navegar com as setas.
     */
    fun isVisuallySelected(key: Any, isSelected: Boolean): Boolean {
        val focused = activeFocusedKey
        return isSelected && (focused == null || focused == key)
    }

    /**
     * Executa de imediato a ação de seleção (ex.: ao premir OK) e anula qualquer
     * agendamento de debounce em curso para evitar disparo duplicado.
     */
    fun confirmNow(onSelect: () -> Unit) {
        cancel()
        onSelect()
    }

    fun cancel() {
        pendingJob?.cancel()
        pendingJob = null
        pendingKey = null
    }

    companion object {
        const val DEFAULT_DEBOUNCE_MILLIS = 40L
    }
}

@Composable
internal fun rememberFocusSelectionDebouncer(
    debounceMillis: Long = FocusSelectionDebouncer.DEFAULT_DEBOUNCE_MILLIS,
): FocusSelectionDebouncer {
    val scope = rememberCoroutineScope()
    val debouncer = remember(scope, debounceMillis) {
        FocusSelectionDebouncer(
            scope = scope,
            debounceMillis = debounceMillis,
        )
    }
    DisposableEffect(debouncer) {
        onDispose { debouncer.cancel() }
    }
    return debouncer
}

/**
 * Seleciona automaticamente um item de navegação/filtro após estabilizar o foco D-Pad.
 */
internal fun Modifier.autoSelectOnFocus(
    debouncer: FocusSelectionDebouncer,
    key: Any,
    isSelected: Boolean,
    onFocusStateChange: ((Boolean) -> Unit)? = null,
    onSelect: () -> Unit,
): Modifier = onFocusChanged { focusState ->
    val focused = focusState.isFocused
    onFocusStateChange?.invoke(focused)
    debouncer.onItemFocusChanged(
        key = key,
        isFocused = focused,
        isAlreadySelected = isSelected,
        onSelect = onSelect,
    )
}
