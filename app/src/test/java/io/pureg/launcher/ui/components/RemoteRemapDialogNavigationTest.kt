package io.pureg.launcher.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RemoteRemapDialogNavigationTest {

    private fun readSource(): String {
        val candidates = listOf(
            File("app/src/main/java/io/pureg/launcher/ui/components/RemoteRemapDialog.kt"),
            File("src/main/java/io/pureg/launcher/ui/components/RemoteRemapDialog.kt"),
        )
        return candidates.first { it.isFile }.readText()
    }

    @Test
    fun `BACK respeita os 4 niveis hierarquicos sem fechar o dialogo a partir da coluna direita`() {
        // Nível 1: aprendizagem de tecla ativa tem prioridade máxima
        assertEquals(
            RemoteRemapBackPolicy.BackOutcome.CancelLearning,
            RemoteRemapBackPolicy.resolveBackAction(
                isLearningKey = true,
                isActionPickerOpen = true,
                isFocusInRightPane = true,
            ),
        )
        assertEquals(
            RemoteRemapBackPolicy.BackOutcome.CancelLearning,
            RemoteRemapBackPolicy.resolveBackAction(
                isLearningKey = true,
                isActionPickerOpen = false,
                isFocusInRightPane = false,
            ),
        )

        // Nível 2: seletor de ação aberto fecha apenas o seletor
        assertEquals(
            RemoteRemapBackPolicy.BackOutcome.CloseActionPicker,
            RemoteRemapBackPolicy.resolveBackAction(
                isLearningKey = false,
                isActionPickerOpen = true,
                isFocusInRightPane = true,
            ),
        )

        // Nível 3: foco na coluna direita regressa à coluna esquerda sem fechar o diálogo
        assertEquals(
            RemoteRemapBackPolicy.BackOutcome.ReturnToLeftPane,
            RemoteRemapBackPolicy.resolveBackAction(
                isLearningKey = false,
                isActionPickerOpen = false,
                isFocusInRightPane = true,
            ),
        )

        // Nível 4: foco na coluna esquerda (ou cabeçalho/Fechar) fecha o diálogo
        assertEquals(
            RemoteRemapBackPolicy.BackOutcome.CloseDialog,
            RemoteRemapBackPolicy.resolveBackAction(
                isLearningKey = false,
                isActionPickerOpen = false,
                isFocusInRightPane = false,
            ),
        )
    }

    @Test
    fun `contrato de foco garante regresso com fallback para addButtonFocusRequester e suporte RTL`() {
        val src = readSource()
        assertTrue(
            "tenta focar o item selecionado apenas quando anexado",
            src.contains("attachedSelectedStorageKey == selectedMapping.storageKey") &&
                src.contains("runCatching { selectedLeftItemFocusRequester.requestFocus() }.isSuccess"),
        )
        assertTrue(
            "fallback garantido para addButtonFocusRequester",
            src.contains("runCatching { addButtonFocusRequester.requestFocus() }.isSuccess"),
        )
        assertTrue(
            "respeita RTL em onPreviewKeyEvent (KeyDown)",
            src.contains("LayoutDirection.Rtl") &&
                src.contains("Key.DirectionRight") &&
                src.contains("Key.DirectionLeft") &&
                src.contains("keyEvent.type == KeyEventType.KeyDown && keyEvent.key == returnToLeftKey"),
        )
        assertTrue(
            "rastreia isFocusInRightPane em ambas as colunas",
            src.contains(".onFocusChanged { if (it.hasFocus) isFocusInRightPane = false }") &&
                src.contains(".onFocusChanged { if (it.hasFocus) isFocusInRightPane = true }"),
        )
        assertTrue(
            "aplica returnToLeftKeyModifier na coluna direita (Remover e gestos)",
            src.split(".then(returnToLeftKeyModifier)").size >= 3,
        )
        assertTrue(
            "canFocus desbloqueia ao sair de isLearningKey",
            src.contains(".focusProperties { canFocus = !isLearningKey }"),
        )
    }
}
