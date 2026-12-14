package io.pureg.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Almofada clara atrás de títulos de secção desenhados diretamente sobre o wallpaper
 * (ex.: "Aplicações Favoritas" e "Continuar a Ver" no Início).
 *
 * Em Dia (Glass/Nothing) aplica um véu claro translúcido com cantos arredondados
 * para o título escuro manter contraste sobre zonas escuras da paisagem; nos restantes
 * casos é um no-op.
 */
@Composable
fun Modifier.sectionTitleBackdrop(): Modifier {
    val scheme = LocalPureGVisualScheme.current
    val backdrop = scheme.sectionTitleBackdrop
    if (backdrop.alpha <= 0f) return this
    val shape = RoundedCornerShape(scheme.chipRadius.coerceAtMost(12.dp))
    return this
        .background(backdrop, shape)
        .padding(horizontal = 12.dp, vertical = 4.dp)
}
