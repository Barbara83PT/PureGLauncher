package io.pureg.launcher.ui.themes.material

import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.ui.components.verticalFadingEdges
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Lote 2C — Onboarding Material (LauncherX) em cartão dividido Material 3:
 * cabeçalho de marca + barra de progresso linear + indicadores de 4 passos à esquerda,
 * corpo rolável e rodapé fixo à direita. Usado apenas no tema PureG Material.
 */
@Composable
fun MaterialOnboardingCard(
    step: Int,
    totalSteps: Int,
    stepTitles: List<String>,
    detailScrollState: ScrollState,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
    footer: @Composable () -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val cardShape = RoundedCornerShape(scheme.cardRadius)
    val progress = ((step + 1).toFloat() / totalSteps.toFloat()).coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 48.dp, vertical = 27.dp),
        contentAlignment = Alignment.Center,
    ) {
        val isCompactWidth = maxWidth < 720.dp
        val isCompactHeight = maxHeight < 380.dp

        Surface(
            shape = cardShape,
            colors = androidx.tv.material3.SurfaceDefaults.colors(
                containerColor = scheme.sheetSurface,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = if (isCompactHeight) maxHeight else 470.dp)
                .fillMaxHeight(),
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.Top,
            ) {
                // Painel esquerdo: marca, progresso linear e 4 passos
                Column(
                    modifier = Modifier
                        .weight(if (isCompactWidth) 0.28f else 0.34f)
                        .fillMaxHeight()
                        .background(scheme.surfaceContainerLow)
                        .padding(
                            horizontal = if (isCompactWidth) 14.dp else 22.dp,
                            vertical = if (isCompactHeight) 12.dp else 20.dp,
                        ),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(scheme.surfaceContainerHigh, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(R.drawable.img_pureg_pg_symbol),
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = scheme.headlineFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                ),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Visible,
                            )
                            Text(
                                text = stringResource(R.string.onboarding_setup_subtitle),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = scheme.bodyFont,
                                    fontSize = 12.sp,
                                ),
                                color = scheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Visible,
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.onboarding_step_counter,
                                    step + 1,
                                    totalSteps,
                                ),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = scheme.labelFont,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(scheme.surfaceContainerHigh),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress)
                                    .fillMaxHeight()
                                    .background(scheme.primary),
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            stepTitles.forEachIndexed { idx, label ->
                                val isActive = idx == step
                                val isDone = idx < step
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isActive -> scheme.primary
                                                    isDone -> scheme.primaryContainer
                                                    else -> scheme.surfaceContainerHigh
                                                },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (isDone) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = scheme.onPrimaryContainer,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        } else {
                                            Text(
                                                text = "${idx + 1}",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                ),
                                                color = if (isActive) scheme.onPrimary else scheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = scheme.headlineFont,
                                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                                            fontSize = 14.sp,
                                        ),
                                        color = if (isActive || isDone) scheme.onSurface else scheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Visible,
                                    )
                                }
                            }
                        }
                    }
                }

                // Painel direito: título do passo + corpo rolável + rodapé fixo
                Column(
                    modifier = Modifier
                        .weight(if (isCompactWidth) 0.72f else 0.66f)
                        .fillMaxHeight()
                        .padding(
                            horizontal = if (isCompactWidth) 14.dp else 22.dp,
                            vertical = if (isCompactHeight) 12.dp else 18.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(
                                R.string.onboarding_step_counter,
                                step + 1,
                                totalSteps,
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = scheme.labelFont,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = scheme.primary,
                        )
                        Text(
                            text = stepTitles.getOrElse(step) { "" },
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = scheme.headlineFont,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 24.sp,
                            ),
                            color = scheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Visible,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(scheme.dividerSubtle),
                    )
                    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalFadingEdges(
                                topHeight = if (detailScrollState.canScrollBackward) 14.dp else 0.dp,
                                bottomHeight = if (detailScrollState.canScrollForward) 18.dp else 0.dp,
                                enabled = !ultraLight,
                            )
                            .verticalScroll(detailScrollState)
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        content()
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(scheme.dividerSubtle),
                    )
                    footer()
                }
            }
        }
    }
}
