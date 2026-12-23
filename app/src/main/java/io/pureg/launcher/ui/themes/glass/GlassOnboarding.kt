package io.pureg.launcher.ui.themes.glass

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.ui.components.verticalFadingEdges
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Lote 2C — Assistente inicial exclusivo do tema `PureG Glass`: cartão de vidro
 * translúcido CENTRADO a flutuar sobre o wallpaper em ecrã inteiro (raio `22.dp`,
 * brilho especular superior `1.dp` omitido no Modo Ultra-Leve, altura segura
 * `<= 470.dp`) com cabeçalho de passo, indicador discreto de 4 passos, corpo
 * rolável (reutiliza os composables de passo extraídos em `OnboardingSetupDialog`)
 * e rodapé fixo (Saltar/Voltar/Seguinte com ponte D-Pad corpo↔rodapé). O `BACK`
 * passo-a-passo e a política «Saltar» permanecem em `OnboardingNavigationPolicy`.
 * Nada toca nos layouts do Material (`MaterialOnboardingCard`) nem do Nothing.
 */
@Composable
internal fun GlassOnboardingCard(
    step: Int,
    totalSteps: Int,
    stepTitles: List<String>,
    detailScrollState: ScrollState,
    content: @Composable () -> Unit,
    footer: @Composable () -> Unit,
) {
    val tokens = rememberGlassTvOsTokens()
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val scheme = LocalPureGVisualScheme.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 48.dp, vertical = 27.dp),
        contentAlignment = Alignment.Center,
    ) {
        GlassTvOsPanel(
            tokens = tokens,
            ultraLight = ultraLight,
            cornerRadius = GlassTvOsDimensions.cardRadius,
            modifier = Modifier
                .fillMaxWidth(0.66f)
                .widthIn(max = 620.dp)
                .heightIn(max = 470.dp)
                .fillMaxHeight(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = 28.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Cabeçalho fixo do passo + indicador discreto de 3 passos
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = stepTitles.getOrElse(step) { "" },
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = scheme.headlineFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                lineHeight = 28.sp,
                            ),
                            color = tokens.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(totalSteps) { index ->
                            val isDone = index < step
                            val isActive = index == step
                            Box(
                                modifier = Modifier
                                    .size(if (isActive) 10.dp else 8.dp)
                                    .background(
                                        when {
                                            isActive -> scheme.primary
                                            isDone -> scheme.success
                                            else -> tokens.text.copy(alpha = 0.25f)
                                        },
                                        CircleShape,
                                    ),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(tokens.border),
                )

                // Corpo rolável com altura finita e folga para o focusScale 1.04
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalFadingEdges(topHeight = 14.dp, bottomHeight = 18.dp, enabled = !ultraLight)
                        .verticalScroll(detailScrollState)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    content()
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(tokens.border),
                )

                footer()
            }
        }
    }
}
