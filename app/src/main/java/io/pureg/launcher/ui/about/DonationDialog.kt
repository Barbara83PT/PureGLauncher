package io.pureg.launcher.ui.about

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.ui.components.PureGFilterChip
import io.pureg.launcher.ui.components.PureGStatusPill
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.glass.PureGTvDialog
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Diálogo dedicado de apoio ao projeto (**Doações**), com códigos QR de **Euro (€)**
 * e **Dólar ($)** lado a lado em tamanho confortável para leitura à distância em TV.
 *
 * Adapta-se automaticamente aos 3 temas oficiais (PureG Material, PureG Glass e PureG Nothing)
 * em Modo Dia e Modo Noite, mantendo sempre a cápsula dos códigos QR em branco puro
 * (`#FFFFFF`) para garantir leitura imediata por qualquer câmara de telemóvel.
 */
@Composable
fun DonationDialog(
    onDismiss: () -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val closeFocusRequester = remember { FocusRequester() }

    fun dismissWithRestore() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }

    LaunchedEffect(Unit) {
        runCatching { closeFocusRequester.requestFocus() }
    }

    PureGTvDialog(onDismissRequest = { dismissWithRestore() }) {
        PureGGlassDialogSurface(
            modifier = Modifier
                .widthIn(min = 580.dp, max = 720.dp)
                .heightIn(max = 470.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 28.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.donation_dialog_title),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = scheme.headlineFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                        ),
                        color = scheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.donation_dialog_subtitle),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DonationQrCard(
                        currencyLabel = stringResource(R.string.donation_currency_eur),
                        currencyBadge = "EUR · €",
                        qrDrawableRes = R.drawable.qr_donation_eur,
                        contentDescription = stringResource(R.string.donation_qr_eur_desc),
                        modifier = Modifier.weight(1f),
                    )
                    DonationQrCard(
                        currencyLabel = stringResource(R.string.donation_currency_usd),
                        currencyBadge = "USD · $",
                        qrDrawableRes = R.drawable.qr_donation_usd,
                        contentDescription = stringResource(R.string.donation_qr_usd_desc),
                        modifier = Modifier.weight(1f),
                    )
                }

                Text(
                    text = stringResource(R.string.donation_dialog_hint),
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                PureGFilterChip(
                    label = stringResource(R.string.app_menu_close),
                    selected = false,
                    onClick = { dismissWithRestore() },
                    modifier = Modifier.focusRequester(closeFocusRequester),
                )
            }
        }
    }
}

@Composable
private fun DonationQrCard(
    currencyLabel: String,
    currencyBadge: String,
    @DrawableRes qrDrawableRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val cardShape = RoundedCornerShape(scheme.cardRadius)
    val qrShape = RoundedCornerShape(scheme.cardRadius.coerceAtMost(16.dp))

    Surface(
        shape = cardShape,
        colors = SurfaceDefaults.colors(
            containerColor = scheme.cardSurface,
            contentColor = scheme.onSurface,
        ),
        border = Border(
            border = BorderStroke(1.dp, scheme.outlineVariant),
            shape = cardShape,
        ),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = currencyLabel,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = scheme.headlineFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                PureGStatusPill(
                    text = currencyBadge,
                    containerColor = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer,
                    maxLines = 1,
                )
            }

            // Cápsula branca pura (nunca invertida em Modo Noite) para leitura imediata em TV
            Box(
                modifier = Modifier
                    .size(204.dp)
                    .clip(qrShape)
                    .background(Color.White)
                    .border(1.dp, scheme.outlineVariant.copy(alpha = 0.5f), qrShape)
                    .padding(8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(qrDrawableRes),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(188.dp),
                )
            }
        }
    }
}
