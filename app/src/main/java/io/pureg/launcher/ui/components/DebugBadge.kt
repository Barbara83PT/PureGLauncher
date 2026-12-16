package io.pureg.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.BuildConfig
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Selo **DEBUG** não focável (só `BuildConfig.DEBUG`): cápsula âmbar alinhada aos tokens
 * do Stitch (`#F59E0B` / `#EAB308`) com texto escuro a 12.sp.
 * Deliberadamente **sem** `focusable()`/`clickable()` — nunca entra na cadeia D-Pad.
 */
@Composable
fun DebugBadge(
    modifier: Modifier = Modifier,
    showVersion: Boolean = false,
) {
    if (!BuildConfig.DEBUG) return
    val scheme = LocalPureGVisualScheme.current
    val label = if (showVersion) "DEBUG · v${BuildConfig.VERSION_NAME}" else "DEBUG"
    Box(
        modifier = modifier
            .background(scheme.debugBadgeBg, RoundedCornerShape(999.dp))
            .border(1.dp, scheme.debugBadgeFg.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = scheme.debugBadgeFg,
            maxLines = 1,
        )
    }
}
