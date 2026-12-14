package io.pureg.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.theme.PureGPillShape

/**
 * Diálogo temático para configurar ou limpar o TMDB Read Access Token (opcional).
 *
 * Integrado no sistema visual comum (`PureGGlassDialogSurface` + `LocalPureGVisualScheme`),
 * herda os 9 temas × Dia/Noite, o véu desfocado do host e a safe-area 48/27. Ao fechar,
 * devolve o foco ao botão que o abriu via [onClosedFocusRequester].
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
        runCatching { onClosedFocusRequester?.requestFocus() }
    }

    LaunchedEffect(Unit) { runCatching { firstFocus.requestFocus() } }
    BackHandler { close() }

    Dialog(
        onDismissRequest = { close() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false),
    ) {
        Box(modifier = Modifier.padding(horizontal = 48.dp, vertical = 27.dp)) {
            PureGGlassDialogSurface(
                shape = RoundedCornerShape(scheme.cardRadius),
                cornerRadius = scheme.cardRadius,
                fallbackContainerColor = scheme.sheetSurface,
                modifier = Modifier.widthIn(min = 520.dp, max = 780.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_tmdb_token_title),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = scheme.headlineFont,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = scheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Visible,
                            modifier = Modifier.weight(1f),
                        )
                        TmdbDialogChip(
                            label = stringResource(R.string.app_menu_close),
                            onClick = { close() },
                            modifier = Modifier.focusRequester(firstFocus),
                        )
                    }
                    Text(
                        text = stringResource(R.string.settings_tmdb_token_dialog_hint),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = scheme.bodyFont),
                        color = scheme.onSurfaceVariant,
                        maxLines = 4,
                        overflow = TextOverflow.Visible,
                    )
                    BasicTextField(
                        value = tokenText,
                        onValueChange = { tokenText = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = scheme.onSurface,
                            fontSize = 14.sp,
                            fontFamily = scheme.bodyFont,
                        ),
                        cursorBrush = SolidColor(scheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(scheme.cardSurface, RoundedCornerShape(scheme.cardRadius))
                            .border(BorderStroke(1.dp, scheme.sheetBorder), RoundedCornerShape(scheme.cardRadius))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        TmdbDialogChip(
                            label = stringResource(android.R.string.cancel),
                            onClick = { close() },
                        )
                        if (tokenText.isNotBlank()) {
                            TmdbDialogChip(
                                label = stringResource(R.string.settings_tmdb_token_clear),
                                onClick = {
                                    onSave("")
                                    close()
                                },
                            )
                        }
                        TmdbDialogChip(
                            label = stringResource(android.R.string.ok),
                            onClick = {
                                onSave(tokenText.trim())
                                close()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TmdbDialogChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    var isFocused by remember { mutableStateOf(false) }
    val shape = if (scheme.chipRadius >= 900.dp) PureGPillShape else RoundedCornerShape(scheme.chipRadius)
    Surface(
        onClick = onClick,
        modifier = modifier.onFocusChanged { isFocused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = scheme.itemNormalBg,
            contentColor = scheme.itemNormalText,
            focusedContainerColor = scheme.itemFocusedBg,
            focusedContentColor = scheme.itemFocusedText,
            pressedContainerColor = scheme.itemFocusedBg,
            pressedContentColor = scheme.itemFocusedText,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, scheme.itemNormalBorder), shape = shape),
            focusedBorder = Border(BorderStroke(scheme.focusBorderWidth, scheme.itemFocusedBorder), shape = shape),
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = scheme.focusScale),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = scheme.labelFont,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = if (isFocused) scheme.itemFocusedText else scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Visible,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
        )
    }
}
