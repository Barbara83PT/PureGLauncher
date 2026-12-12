package io.pureg.launcher.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Bloco plano direto de Definições (sem acordeão legado Nuvio): título + conteúdo
 * empilhado com respiro de foco. As panes por secção vivem neste pacote e são
 * compostas pelo orquestrador `SettingsScreen`; a lógica de callbacks/foco
 * mantém-se exatamente a mesma de antes da modularização.
 */
@Composable
fun SettingsFlatSection(
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        content()
    }
}
