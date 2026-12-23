package io.pureg.launcher.ui.themes.nothing

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.ui.components.OnboardingNavigationPolicy
import io.pureg.launcher.ui.components.verticalFadingEdges
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Lote 2C — Assistente inicial exclusivo do tema `PureG Nothing` (Dot-Matrix Modular,
 * Stitch `nothing_os_onboarding_passo_1/2/3/4`): layout assimétrico técnico (`12.dp`,
 * altura segura `<= 470.dp`) com **numeração Dot-Matrix gigante `01 / 02 / 03 / 04` em
 * `#D71921`** na coluna esquerda, pontos de progresso (ativo `12.dp` vermelho,
 * concluído sólido, pendente com hairline) no cabeçalho e **painel de seleção
 * modular na coluna direita** — reutilizando os composables de passos internos
 * extraídos em `OnboardingSetupDialog.kt` (3 temas diretos no Passo 1, Divulgação
 * Proeminente integrada no Passo 2, Cidade no Passo 3, Favoritas rápidas no Passo 4). O `BACK`
 * passo-a-passo e a política «Saltar» permanecem em `OnboardingNavigationPolicy`.
 * Nada toca nos layouts do Material (`MaterialOnboardingCard`) nem do Glass.
 */
@Composable
internal fun NothingOnboardingCard(
    step: Int,
    totalSteps: Int,
    stepTitles: List<String>,
    detailScrollState: ScrollState,
    content: @Composable () -> Unit,
    footer: @Composable () -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val tokens = rememberNothingDotTokens()
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val panelShape = nothingPanelShape(scheme)
    val stepDescription = when (step) {
        0 -> stringResource(R.string.nothing_onboarding_step_theme_desc)
        1 -> stringResource(R.string.nothing_onboarding_step_home_desc)
        2 -> stringResource(R.string.onboarding_city_desc)
        else -> stringResource(R.string.onboarding_favorites_desc)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 48.dp, vertical = 27.dp),
        contentAlignment = Alignment.Center,
    ) {
        val isCompactHeight = maxHeight < 380.dp
        val isCompactWidth = maxWidth < 720.dp
        val leftColumnScrollState = rememberScrollState()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 1000.dp)
                .heightIn(max = if (isCompactHeight) maxHeight else 470.dp)
                .fillMaxHeight()
                .clip(panelShape)
                .background(scheme.surface, panelShape)
                .border(BorderStroke(1.dp, scheme.sheetBorder), panelShape)
                .nothingPanelDotGrid(
                    ultraLightActive = ultraLight,
                    dotColor = scheme.onSurface.copy(alpha = 0.06f),
                )
                .padding(
                    horizontal = if (isCompactWidth) 14.dp else 20.dp,
                    vertical = if (isCompactHeight) 12.dp else 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 12.dp),
        ) {
            // Cabeçalho técnico: marca + indicador de progresso em pontos
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DotIndicator(color = tokens.focusDot, sizeDp = 10.dp)
                Text(
                    text = stringResource(R.string.nothing_onboarding_title).uppercase(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.headlineFont,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(modifier = Modifier.weight(1f))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    repeat(totalSteps) { index ->
                        val isDone = index < step
                        val isActive = index == step
                        Box(
                            modifier = Modifier
                                .size(if (isActive) 12.dp else 10.dp)
                                .background(
                                    when {
                                        isActive -> tokens.focusDot
                                        isDone -> scheme.onSurface
                                        else -> scheme.surfaceContainerHigh
                                    },
                                    CircleShape,
                                )
                                .then(
                                    if (isActive || isDone) {
                                        Modifier
                                    } else {
                                        Modifier.border(
                                            BorderStroke(1.dp, scheme.outline),
                                            CircleShape,
                                        )
                                    },
                                ),
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(scheme.dividerSubtle),
            )

            // Layout assimétrico: numeração gigante à esquerda + seleção modular à direita
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(if (isCompactWidth) 0.34f else 0.42f)
                        .fillMaxHeight()
                        .verticalFadingEdges(
                            topHeight = if (leftColumnScrollState.canScrollBackward) 12.dp else 0.dp,
                            bottomHeight = if (leftColumnScrollState.canScrollForward) 14.dp else 0.dp,
                            enabled = !ultraLight,
                        )
                        .verticalScroll(leftColumnScrollState),
                    verticalArrangement = Arrangement.spacedBy(
                        if (isCompactHeight) 6.dp else 10.dp,
                        if (leftColumnScrollState.maxValue > 0) Alignment.Top else Alignment.CenterVertically,
                    ),
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "0${step + 1}",
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontFamily = scheme.displayFont,
                                fontSize = if (isCompactHeight) 56.sp else 96.sp,
                                lineHeight = if (isCompactHeight) 54.sp else 88.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = tokens.focusDot,
                            modifier = Modifier.alignByBaseline(),
                        )
                        Text(
                            text = "/ 0$totalSteps",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = scheme.displayFont,
                                fontSize = if (isCompactHeight) 16.sp else 22.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier
                                .alignByBaseline()
                                .padding(start = if (isCompactHeight) 4.dp else 8.dp),
                        )
                    }
                    Text(
                        text = stepTitles.getOrElse(step) { "" }.uppercase(),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = scheme.headlineFont,
                            fontSize = if (isCompactHeight) 18.sp else 24.sp,
                            lineHeight = if (isCompactHeight) 22.sp else 28.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                        ),
                        color = scheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stepDescription,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = scheme.bodyFont,
                            fontSize = if (isCompactHeight) 12.sp else 14.sp,
                            lineHeight = if (isCompactHeight) 16.sp else 20.sp,
                        ),
                        color = scheme.onSurfaceVariant,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(scheme.dividerSubtle),
                )

                // Coluna direita: painel de seleção modular (cartão bento `12.dp` + grelha)
                Column(
                    modifier = Modifier
                        .weight(if (isCompactWidth) 0.66f else 0.58f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 10.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(nothingPanelShape(scheme))
                            .background(scheme.cardSurface, nothingPanelShape(scheme))
                            .border(
                                BorderStroke(1.dp, scheme.sheetBorder),
                                nothingPanelShape(scheme),
                            )
                            .nothingPanelDotGrid(
                                ultraLightActive = ultraLight,
                                dotColor = scheme.onSurface.copy(alpha = 0.06f),
                            )
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalFadingEdges(
                                    topHeight = if (detailScrollState.canScrollBackward) 14.dp else 0.dp,
                                    bottomHeight = if (detailScrollState.canScrollForward) 18.dp else 0.dp,
                                    enabled = !ultraLight,
                                )
                                .verticalScroll(detailScrollState)
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            content()
                        }
                    }

                    footer()
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(scheme.dividerSubtle),
            )

            // Rodapé técnico: dicas D-Pad · BACK passo-a-passo
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NothingMonoLabel(
                    text = stringResource(R.string.nothing_onboarding_footer_nav),
                    color = scheme.onSurfaceVariant,
                    fontSizeSp = 10,
                )
                Box(modifier = Modifier.weight(1f))
                NothingMonoLabel(
                    text = stringResource(R.string.nothing_onboarding_footer_back),
                    color = scheme.onSurfaceVariant,
                    fontSizeSp = 10,
                )
            }
        }
    }
}

/**
 * Rodapé de navegação Nothing do Assistente: `SALTAR` (sempre visível, inclusive
 * no 1.º passo), `VOLTAR` (a partir do 2.º passo) e `SEGUINTE/CONCLUIR` primário
 * em vermelho cirúrgico — botões técnicos `8.dp` (zero pílulas `999.dp`) com
 * ponte D-Pad corpo↔rodapé idêntica à de `OnboardingFooterRow`.
 */
@Composable
internal fun NothingOnboardingFooterRow(
    step: Int,
    onSkip: () -> Unit,
    onBack: () -> Unit,
    onNextOrFinish: () -> Unit,
    bodyFirstFocusRequester: FocusRequester,
    footerFocusRequester: FocusRequester,
    hasFocusableBody: Boolean = true,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val bridgeModifier = Modifier.focusProperties {
            up = if (hasFocusableBody) bodyFirstFocusRequester else FocusRequester.Cancel
            down = FocusRequester.Cancel
        }
        if (OnboardingNavigationPolicy.shouldShowSkipButton(step)) {
            NothingOverlayActionButton(
                label = stringResource(R.string.onboarding_skip),
                primary = false,
                onClick = onSkip,
                modifier = bridgeModifier.focusRequester(footerFocusRequester),
            )
        }
        if (step > 0) {
            NothingOverlayActionButton(
                label = stringResource(R.string.onboarding_back),
                primary = false,
                onClick = onBack,
                modifier = bridgeModifier,
            )
        }
        NothingOverlayActionButton(
            label = if (step < OnboardingNavigationPolicy.TOTAL_STEPS - 1) {
                stringResource(R.string.onboarding_next)
            } else {
                stringResource(R.string.onboarding_finish)
            },
            primary = true,
            onClick = onNextOrFinish,
            modifier = bridgeModifier,
        )
    }
}
