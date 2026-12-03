package io.pureg.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.pureg.launcher.ui.theme.PureGTokens

/**
 * Almofada clara atrás de títulos de secção desenhados diretamente sobre o wallpaper
 * (ex.: "Aplicações Favoritas" e "Continuar a Ver" no Início).
 *
 * No MONOCHROME_ADAPTIVE de Dia aplica um véu branco translúcido com cantos arredondados
 * para o título antracite manter contraste sobre zonas escuras da paisagem; nos restantes
 * temas e de noite é um no-op (o modificador devolve o layout sem desenhar nada).
 */
@Composable
fun Modifier.sectionTitleBackdrop(): Modifier {
    val backdrop = PureGTokens.SectionTitleBackdrop
    if (backdrop.alpha <= 0f) return this
    val shape = RoundedCornerShape(10.dp)
    return this
        .background(backdrop, shape)
        .padding(horizontal = 12.dp, vertical = 4.dp)
}
