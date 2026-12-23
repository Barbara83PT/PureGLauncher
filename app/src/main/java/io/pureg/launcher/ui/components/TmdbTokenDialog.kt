package io.pureg.launcher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.ui.glass.PureGSideSheet
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.themes.glass.GlassOverlayCardShell
import io.pureg.launcher.ui.themes.nothing.NothingOverlayCardShell

/**
 * Painel lateral estilo TV para configurar ou limpar o TMDB Read Access Token (opcional).
 * Dá foco inicial diretamente ao campo do token (nunca no botão «Fechar»).
 */
@Composable
fun TmdbTokenDialog(
    initialToken: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    var tokenText by remember(initialToken) { mutableStateOf(initialToken) }
    val firstFocus = remember { FocusRequester() }

    fun close() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }

    LaunchedEffect(Unit) {
        runCatching { firstFocus.requestFocus() }
    }

    val tmdbContent: @Composable ColumnScope.() -> Unit = {
        val ultraLight = LocalPerformanceProfile.current.ultraLightActive
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalFadingEdges(
                    topHeight = if (scrollState.canScrollBackward) 12.dp else 0.dp,
                    bottomHeight = if (scrollState.canScrollForward) 16.dp else 0.dp,
                    enabled = !ultraLight,
                )
                .verticalScroll(scrollState)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_tmdb_token_dialog_hint),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = scheme.bodyFont,
                    fontSize = 14.sp,
                ),
                color = scheme.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )

            PureGTvTextField(
                value = tokenText,
                onValueChange = { tokenText = it },
                placeholder = stringResource(R.string.settings_tmdb_token_title),
                isSecret = true,
                keyboardType = KeyboardType.Password,
                onImeDone = {
                    onSave(tokenText.trim())
                    close()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(firstFocus),
            )
        }
    }

    val tmdbFooter: @Composable ColumnScope.() -> Unit = {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PureGFilterChip(
                label = stringResource(android.R.string.ok),
                selected = true,
                onClick = {
                    onSave(tokenText.trim())
                    close()
                },
            )
            if (tokenText.isNotBlank()) {
                PureGFilterChip(
                    label = stringResource(R.string.settings_tmdb_token_clear),
                    selected = false,
                    onClick = {
                        onSave("")
                        close()
                    },
                )
            }
            if (!scheme.profile.isNothing) {
                PureGFilterChip(
                    label = stringResource(android.R.string.cancel),
                    selected = false,
                    onClick = { close() },
                )
            }
        }
    }

    when {
        scheme.profile.isNothing -> NothingOverlayCardShell(
            title = stringResource(R.string.settings_tmdb_token_title),
            onDismiss = { close() },
            fillMaxSafeHeight = false,
            onClosedFocusRequester = onClosedFocusRequester,
            footerContent = tmdbFooter,
            content = tmdbContent,
        )
        scheme.profile.isGlass -> GlassOverlayCardShell(
            title = stringResource(R.string.settings_tmdb_token_title),
            onDismiss = { close() },
            fillMaxSafeHeight = false,
            onClosedFocusRequester = onClosedFocusRequester,
            footerContent = tmdbFooter,
            content = tmdbContent,
        )
        else -> PureGSideSheet(
            title = stringResource(R.string.settings_tmdb_token_title),
            onDismiss = { close() },
            fillMaxSafeHeight = false,
            onClosedFocusRequester = onClosedFocusRequester,
            footerContent = tmdbFooter,
            content = tmdbContent,
        )
    }
}
