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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        DotIndicator(color = tokens.focusDot, sizeDp = 10.dp)
        Text(
            text = stringResource(R.string.nothing_apps_header_format, appCount).uppercase(),
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = scheme.displayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                lineHeight = 24.sp,
                letterSpacing = 1.sp,
            ),
            color = scheme.onSurface,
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
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(scheme.sheetSurface, panelShape)
            .border(1.dp, scheme.sheetBorder, panelShape)
            .then(
                Modifier.nothingPanelDotGrid(
                    ultraLightActive = ultraLight,
                    dotColor = scheme.onSurface.copy(alpha = 0.06f),
                ),
            )
            .padding(12.dp),
    ) {
        content()
    }
}
