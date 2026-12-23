package io.pureg.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.glass.PureGTvDialog
import androidx.tv.material3.Border
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.feature.personalmessage.PersonalMessageParser
import io.pureg.launcher.feature.personalmessage.PersonalMessageSource
import io.pureg.launcher.feature.personalmessage.ResolvedPersonalMessage
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme

/**
 * Diálogo modal elegante para leitura integral de mensagens diárias ou surpresas mais longas.
 */
@Composable
fun PersonalMessageReaderDialog(
    message: ResolvedPersonalMessage,
    onDismiss: () -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    val closeFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { closeFocusRequester.requestFocus() }
    }

    val badgeLabel = when (message.source) {
        PersonalMessageSource.SURPRISE -> stringResource(R.string.personal_message_badge_surprise)
        PersonalMessageSource.SPECIAL_DATE -> stringResource(R.string.personal_message_badge_special_date)
        PersonalMessageSource.DAILY -> stringResource(R.string.personal_message_badge_daily)
    }

    PureGTvDialog(onDismissRequest = onDismiss) {
        PureGGlassDialogSurface(
            modifier = Modifier
                .widthIn(min = 480.dp, max = 680.dp)
                .heightIn(max = 470.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .background(scheme.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_message_envelope),
                            contentDescription = null,
                            tint = scheme.primaryFixed,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        PureGStatusPill(
                            text = badgeLabel,
                            containerColor = scheme.primaryContainer,
                            contentColor = scheme.onPrimaryContainer,
                        )
                        Text(
                            text = message.promptText,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Medium,
                            ),
                            color = scheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .background(
                            color = scheme.cardSurface,
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(scheme.cardRadius),
                        )
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                ) {
                    Text(
                        text = message.messageText,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 18.sp,
                            lineHeight = 27.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = scheme.onSurface,
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                ) {
                    PureGFilterChip(
                        label = stringResource(R.string.app_menu_close),
                        selected = true,
                        onClick = onDismiss,
                        modifier = Modifier.focusRequester(closeFocusRequester),
                    )
                }
            }
        }
    }
}

/**
 * Diálogo navegável por D-Pad para colar e guardar o URL HTTPS `.txt` (ex.: GitHub Gist secreto).
 */
@Composable
fun PersonalMessageUrlDialog(
    currentUrl: String,
    onDismiss: () -> Unit,
    onSaveUrl: (String) -> Unit,
) {
    val scheme = LocalPureGVisualScheme.current
    var urlInput by remember(currentUrl) { mutableStateOf(currentUrl) }
    var showValidationError by remember { mutableStateOf(false) }
    val inputFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { inputFocusRequester.requestFocus() }
    }

    val trySave: () -> Unit = {
        val trimmed = urlInput.trim()
        if (trimmed.isEmpty()) {
            onSaveUrl("")
            onDismiss()
        } else {
            val normalized = PersonalMessageParser.normalizeFeedUrl(trimmed)
            if (normalized != null) {
                showValidationError = false
                onSaveUrl(normalized)
                onDismiss()
            } else {
                showValidationError = true
            }
        }
    }

    PureGTvDialog(onDismissRequest = onDismiss) {
        PureGGlassDialogSurface(
            modifier = Modifier
                .widthIn(min = 480.dp, max = 680.dp)
                .heightIn(max = 470.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.personal_message_url_dialog_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.personal_message_url_dialog_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                }

                PureGTvTextField(
                    value = urlInput,
                    onValueChange = {
                        urlInput = it
                        if (showValidationError) {
                            showValidationError = false
                        }
                    },
                    placeholder = stringResource(R.string.personal_message_url_input_placeholder),
                    isError = showValidationError,
                    keyboardType = KeyboardType.Uri,
                    onImeDone = trySave,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(inputFocusRequester),
                )

                if (showValidationError) {
                    Text(
                        text = stringResource(R.string.personal_message_url_invalid),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.error,
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PureGFilterChip(
                        label = stringResource(R.string.personal_message_url_save),
                        selected = true,
                        onClick = trySave,
                    )
                    PureGFilterChip(
                        label = stringResource(R.string.personal_message_url_clear),
                        selected = false,
                        onClick = {
                            onSaveUrl("")
                            onDismiss()
                        },
                    )
                    PureGFilterChip(
                        label = stringResource(R.string.app_menu_close),
                        selected = false,
                        onClick = onDismiss,
                    )
                }
            }
        }
    }
}
