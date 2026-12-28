package io.pureg.launcher.ui.themes.nothing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Cabeçalho técnico do ecrã Aplicações do tema **PureG Nothing** (Stitch
 * `nothing_os_aplica_es`): ponto cirúrgico + `APLICAÇÕES // N INSTALADAS` em letra
 * dot-matrix MAIÚSCULAS com espaçamento largo (contagem real do `LauncherUiState`).
 */
@Composable
internal fun NothingAppsHeaderRow(
    appCount: Int,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    val tokens = rememberNothingDotTokens()
    val headerBg = if (scheme.isDay) {
        Color.White.copy(alpha = 0.58f)
    } else {
        Color.Black.copy(alpha = 0.48f)
    }
    val headerShadow = if (scheme.isDay) {
        null
    } else {
        Shadow(
            color = Color.Black.copy(alpha = 0.80f),
            offset = Offset(0f, 1.5f),
            blurRadius = 6f,
        )
    }
    Row(
        modifier = modifier
            .padding(top = 2.dp)
            .background(headerBg, nothingChipShape(scheme))
            .border(1.dp, scheme.sheetBorder.copy(alpha = 0.7f), nothingChipShape(scheme))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        DotIndicator(color = tokens.focusDot, sizeDp = 10.dp)
        Text(
            text = stringResource(R.string.nothing_apps_header_format, appCount).uppercase(),
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = scheme.headlineFont,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                lineHeight = 22.sp,
                letterSpacing = 0.8.sp,
                shadow = headerShadow,
            ),
            color = if (scheme.isDay) scheme.onSurface else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Painel técnico `12.dp` que envolve a grelha de Aplicações Nothing (grelha dot-matrix 8.dp/6%). */
@Composable
internal fun NothingAppsGridPanel(
    content: @Composable () -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val panelShape = nothingPanelShape(scheme)
    val panelBg = if (scheme.isDay) {
        scheme.surfaceContainerLow.copy(alpha = 0.72f)
    } else {
        scheme.sheetSurface
    }
    val dotGridAlpha = if (scheme.isDay) 0.08f else 0.06f
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(panelBg, panelShape)
            .border(1.dp, scheme.sheetBorder, panelShape)
            .then(
                Modifier.nothingPanelDotGrid(
                    ultraLightActive = ultraLight,
                    dotColor = scheme.onSurface.copy(alpha = dotGridAlpha),
                ),
            )
            .padding(12.dp),
    ) {
        content()
    }
}
