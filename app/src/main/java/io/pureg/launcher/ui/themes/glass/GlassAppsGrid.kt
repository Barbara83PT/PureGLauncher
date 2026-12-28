package io.pureg.launcher.ui.themes.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Lote 1 — Contentor de grelha exclusivo do tema `PureG Glass` (Stitch
 * `pureg_glass_aplica_es`): painel de vidro translúcido com pega superior
 * discreta e grelha de aplicações no interior. A lógica de grelha, chaves,
 * `contentType` e restauração de foco de `AppsScreen` fica intacta — o painel
 * envolve apenas o visual.
 */
@Composable
fun GlassAppsGridContainer(
    modifier: Modifier = Modifier,
    showGrabber: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val tokens = rememberGlassTvOsTokens()
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive

    Box(
        modifier = modifier
            .fillMaxSize()
            .glassTvOsSurface(
                tokens = tokens,
                cornerRadius = GlassTvOsDimensions.cardRadius,
                ultraLight = ultraLight,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (showGrabber) {
                Box(
                    modifier = Modifier
                        .width(48.dp)
                        .height(4.dp)
                        .background(tokens.text.copy(alpha = 0.25f), CircleShape)
                        .align(Alignment.CenterHorizontally),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                content = content,
            )
        }
    }
}

/**
 * Faixa de aplicações ocultas exclusiva Glass (`pureg_glass_aplica_es_ocultas`):
 * pílula de vidro com o ícone olho e a contagem real de apps ocultas.
 */
@Composable
fun GlassHiddenAppsBanner(
    hiddenCount: Int,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberGlassTvOsTokens()
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val scheme = LocalPureGVisualScheme.current
    val bannerShape = RoundedCornerShape(14.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                if (ultraLight) tokens.glassStrong else tokens.glassBg,
                bannerShape,
            )
            .border(1.dp, tokens.border, bannerShape)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_visibility_off),
            contentDescription = null,
            tint = scheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = stringResource(R.string.apps_hidden_banner_format, hiddenCount),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = scheme.bodyFont,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
            ),
            color = tokens.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}
