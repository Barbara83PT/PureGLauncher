package io.pureg.launcher.ui.about

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.R
import io.pureg.launcher.ui.components.PureGStatusPill
import io.pureg.launcher.ui.components.applyHorizontalFocus
import io.pureg.launcher.ui.screens.LocalSettingsTopBarFocusRequester
import io.pureg.launcher.ui.theme.PureGTokens
import io.pureg.launcher.ui.theme.TvFocusDefaults

/**
 * Painel **Acerca / Créditos e Apoiar** desenhado em duas colunas equilibradas
 * para ecrãs 16:9 (1920×1080), sem cortes nem scroll forçado, totalmente navegável por D-Pad.
 */
@Composable
fun AboutSettingsPane(
    editionLabel: String,
    firstItemFocusRequester: FocusRequester,
    backToLeftFocusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val topBarFocusRequester = LocalSettingsTopBarFocusRequester.current
    val layoutDirection = LocalLayoutDirection.current
    val showDonationCard = BuildConfig.ENABLE_GITHUB_UPDATER && CreditsConfig.SHOW_DONATION_QR && !CreditsConfig.IS_PLACEHOLDER_QR
    var showPrivacyPolicyDialog by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.Top,
    ) {
        // Coluna Esquerda: Identidade PureG Launcher + Créditos + Política de Privacidade
        // SEM scroll interno: o scroll vertical vive só no modal (AboutSettingsModal).
        // Dois verticalScroll aninhados (externo + este, com fillMaxHeight) rebentam
        // com constraints infinitas — crash detetado pelo androidTest T4d.
        Column(
            modifier = Modifier
                .weight(if (showDonationCard) 0.54f else 1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Cartão de Identidade da Marca
            Surface(
                onClick = {},
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(firstItemFocusRequester)
                    .focusProperties {
                        applyHorizontalFocus(
                            layoutDirection = layoutDirection,
                            start = backToLeftFocusRequester,
                            end = if (!showDonationCard) FocusRequester.Cancel else null,
                        )
                        if (topBarFocusRequester != null) {
                            up = topBarFocusRequester
                        }
                    },
                shape = ClickableSurfaceDefaults.shape(shape = MaterialTheme.shapes.medium),
                colors = TvFocusDefaults.cardColors(
                    containerColor = PureGTokens.SurfaceCard,
                    focusedContainerColor = PureGTokens.SurfaceCardFocused,
                ),
                border = TvFocusDefaults.cardBorder(MaterialTheme.shapes.medium),
                scale = TvFocusDefaults.cardScale(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Faixa fina de destaque adaptada ao tema ativo
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(PureGTokens.AccentBarBrush),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_pureg_launcher_brand),
                            contentDescription = stringResource(R.string.app_name),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(80.dp)
                                .clip(RoundedCornerShape(16.dp)),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                ),
                                color = PureGTokens.OnSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Visible,
                            )
                            PureGStatusPill(
                                text = stringResource(R.string.app_version_format, BuildConfig.VERSION_NAME),
                                containerColor = PureGTokens.PrimaryContainer,
                                contentColor = PureGTokens.TextIce,
                                maxLines = 1,
                            )
                            Text(
                                text = stringResource(R.string.about_brand_tagline),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = PureGTokens.OnSurfaceSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Visible,
                            )
                        }
                    }
                }
            }

            // Cartão de Créditos
            Surface(
                onClick = {},
                modifier = Modifier
                    .fillMaxWidth()
                    .focusProperties {
                        applyHorizontalFocus(
                            layoutDirection = layoutDirection,
                            start = backToLeftFocusRequester,
                            end = if (!showDonationCard) FocusRequester.Cancel else null,
                        )
                    },
                shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(20.dp)),
                colors = TvFocusDefaults.cardColors(
                    containerColor = PureGTokens.SurfaceCard,
                    focusedContainerColor = PureGTokens.SurfaceCardFocused,
                ),
                border = TvFocusDefaults.cardBorder(RoundedCornerShape(20.dp)),
                scale = TvFocusDefaults.cardScale(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.about_credits_title),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                        ),
                        color = PureGTokens.TextIce,
                    )
                    CreditsConfig.entries.forEach { entry ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = entry.role,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                ),
                                color = PureGTokens.Accent,
                                maxLines = 1,
                                overflow = TextOverflow.Visible,
                            )
                            Text(
                                text = entry.value,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                color = PureGTokens.OnSurfaceSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Visible,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.about_tmdb_disclaimer),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = io.pureg.launcher.ui.theme.PureGColors.OnSurfaceMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Visible,
                    )
                }
            }

            // Cartão focável por D-Pad: Política de Privacidade (obrigatório para Google Play Store)
            Surface(
                onClick = { showPrivacyPolicyDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusProperties {
                        applyHorizontalFocus(
                            layoutDirection = layoutDirection,
                            start = backToLeftFocusRequester,
                            end = if (!showDonationCard) FocusRequester.Cancel else null,
                        )
                    },
                shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(18.dp)),
                colors = TvFocusDefaults.cardColors(
                    containerColor = PureGTokens.SurfaceCard,
                    focusedContainerColor = PureGTokens.SurfaceCardFocused,
                ),
                border = TvFocusDefaults.cardBorder(RoundedCornerShape(18.dp)),
                scale = TvFocusDefaults.cardScale(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.privacy_policy_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                            ),
                            color = PureGTokens.OnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Visible,
                        )
                        Text(
                            text = stringResource(R.string.about_privacy_policy_card_desc),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = PureGTokens.OnSurfaceSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Visible,
                        )
                    }
                    PureGStatusPill(
                        text = stringResource(R.string.about_privacy_policy_open_badge),
                        containerColor = PureGTokens.PrimaryContainer,
                        contentColor = PureGTokens.TextIce,
                        maxLines = 1,
                    )
                }
            }
        }

        // Coluna Direita: Apoiar o Projeto ("Pagar um café") com Código QR
        if (showDonationCard) {
            Surface(
                onClick = {},
                modifier = Modifier
                    .weight(0.46f)
                    .fillMaxHeight()
                    .focusProperties {
                        applyHorizontalFocus(
                            layoutDirection = layoutDirection,
                            end = FocusRequester.Cancel,
                        )
                        if (topBarFocusRequester != null) {
                            up = topBarFocusRequester
                        }
                    },
                shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(20.dp)),
                colors = TvFocusDefaults.cardColors(
                    containerColor = PureGTokens.SurfaceCard,
                    focusedContainerColor = PureGTokens.SurfaceCardFocused,
                ),
                border = TvFocusDefaults.cardBorder(RoundedCornerShape(20.dp)),
                scale = TvFocusDefaults.cardScale(),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Faixa fina com gradiente quente oficial PureG Dev
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(PureGTokens.AccentBarBrush),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.about_support_title),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                            ),
                            color = PureGTokens.OnSurface,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = stringResource(R.string.about_support_desc),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = PureGTokens.OnSurfaceSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Visible,
                        )

                        // Contentor QR com fundo branco sólido e quiet zone >= 12.dp
                        Box(
                            modifier = Modifier
                                .size(164.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .padding(12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            QrCodePlaceholderGraphic(
                                seed = CreditsConfig.DONATION_URL,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        if (CreditsConfig.IS_PLACEHOLDER_QR) {
                            PureGStatusPill(
                                text = stringResource(R.string.about_qr_placeholder_badge),
                                containerColor = PureGTokens.WarningContainer,
                                contentColor = PureGTokens.BrandCoral,
                                maxLines = 2,
                            )
                        } else {
                            Text(
                                text = CreditsConfig.DONATION_URL,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                                color = PureGTokens.Accent,
                                maxLines = 1,
                                overflow = TextOverflow.Visible,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPrivacyPolicyDialog) {
        PrivacyPolicyDialog(
            onDismiss = { showPrivacyPolicyDialog = false },
        )
    }
}

/**
 * Gráfico QR de exemplo determinístico e de alto contraste (preto sobre branco)
 * para reserva visual até ser substituído pelo QR definitivo em [CreditsConfig].
 */
@Composable
private fun QrCodePlaceholderGraphic(
    seed: String,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val grid = 21
        val cell = size.minDimension / grid.toFloat()
        val dark = PureGTokens.QrDarkColor

        fun drawFinder(startCol: Int, startRow: Int) {
            for (r in 0 until 7) {
                for (c in 0 until 7) {
                    val isOuter = r == 0 || r == 6 || c == 0 || c == 6
                    val isInner = r in 2..4 && c in 2..4
                    if (isOuter || isInner) {
                        drawRect(
                            color = dark,
                            topLeft = Offset((startCol + c) * cell, (startRow + r) * cell),
                            size = Size(cell + 0.5f, cell + 0.5f),
                        )
                    }
                }
            }
        }

        drawFinder(0, 0)
        drawFinder(grid - 7, 0)
        drawFinder(0, grid - 7)

        val hashSeed = seed.hashCode()
        for (r in 0 until grid) {
            for (c in 0 until grid) {
                val inTopLeft = r < 8 && c < 8
                val inTopRight = r < 8 && c >= grid - 8
                val inBottomLeft = r >= grid - 8 && c < 8
                if (inTopLeft || inTopRight || inBottomLeft) continue

                val bit = ((r * 31 + c * 17 + hashSeed) ushr ((r + c) and 7)) and 1
                if (bit == 1) {
                    drawRect(
                        color = dark,
                        topLeft = Offset(c * cell, r * cell),
                        size = Size(cell + 0.5f, cell + 0.5f),
                    )
                }
            }
        }
    }
}
