package io.pureg.launcher.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.pureg.launcher.core.performance.LocalPerformanceProfile
import io.pureg.launcher.ui.glass.PureGSideSheet
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.themes.glass.GlassOverlayCardShell
import io.pureg.launcher.ui.themes.nothing.NothingOverlayActionButton
import io.pureg.launcher.ui.themes.nothing.NothingOverlayCardShell
import kotlinx.coroutines.launch
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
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
    onClosedFocusRequester: FocusRequester? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val closeFocusRequester = remember { FocusRequester() }
    val bodyFocusRequester = remember { FocusRequester() }
    val bodyScrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val scrollStepPx = with(LocalDensity.current) { 72.dp.roundToPx() }
    var isBodyFocused by remember { mutableStateOf(false) }

    fun close() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }

    LaunchedEffect(Unit) {
        runCatching { closeFocusRequester.requestFocus() }
    }

    LaunchedEffect(bodyScrollState.maxValue) {
        if (bodyScrollState.maxValue > 0) {
            runCatching { bodyFocusRequester.requestFocus() }
        }
    }

    val badgeLabel = when (message.source) {
        PersonalMessageSource.SURPRISE -> stringResource(R.string.personal_message_badge_surprise)
        PersonalMessageSource.SPECIAL_DATE -> stringResource(R.string.personal_message_badge_special_date)
        PersonalMessageSource.DAILY -> stringResource(R.string.personal_message_badge_daily)
    }

    val bodyShape = androidx.compose.foundation.shape.RoundedCornerShape(scheme.cardRadius)

    val readerBody: @Composable ColumnScope.() -> Unit = {
        Box(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .heightIn(min = 80.dp, max = 300.dp)
                .clip(bodyShape)
                .background(color = scheme.cardSurface, shape = bodyShape)
                .border(
                    width = if (isBodyFocused) scheme.focusBorderWidth else 1.dp,
                    color = if (isBodyFocused) scheme.itemFocusedBorder else scheme.outlineVariant.copy(alpha = 0.35f),
                    shape = bodyShape,
                )
                .focusRequester(bodyFocusRequester)
                .onFocusChanged { isBodyFocused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown && bodyScrollState.maxValue > 0) {
                        when (event.key) {
                            Key.DirectionDown -> {
                                if (bodyScrollState.value < bodyScrollState.maxValue) {
                                    scope.launch {
                                        val next = (bodyScrollState.value + scrollStepPx).coerceAtMost(bodyScrollState.maxValue)
                                        if (ultraLight) bodyScrollState.scrollTo(next) else bodyScrollState.animateScrollTo(next)
                                    }
                                    true
                                } else {
                                    false
                                }
                            }
                            Key.DirectionUp -> {
                                if (bodyScrollState.value > 0) {
                                    scope.launch {
                                        val prev = (bodyScrollState.value - scrollStepPx).coerceAtLeast(0)
                                        if (ultraLight) bodyScrollState.scrollTo(prev) else bodyScrollState.animateScrollTo(prev)
                                    }
                                    true
                                } else {
                                    false
                                }
                            }
                            else -> false
                        }
                    } else {
                        false
                    }
                }
                .focusable()
                .verticalFadingEdges(
                    topHeight = if (bodyScrollState.canScrollBackward) 12.dp else 0.dp,
                    bottomHeight = if (bodyScrollState.canScrollForward) 16.dp else 0.dp,
                    enabled = !ultraLight,
                )
                .verticalScroll(bodyScrollState)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Text(
                text = message.messageText,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 17.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = scheme.onSurface,
            )
        }
    }

    val readerFooter: @Composable ColumnScope.() -> Unit = {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
        ) {
            if (scheme.profile.isNothing) {
                NothingOverlayActionButton(
                    label = stringResource(R.string.app_menu_close),
                    primary = true,
                    onClick = { close() },
                    modifier = Modifier.focusRequester(closeFocusRequester),
                )
            } else {
                PureGFilterChip(
                    label = stringResource(R.string.app_menu_close),
                    selected = true,
                    onClick = { close() },
                    modifier = Modifier.focusRequester(closeFocusRequester),
                )
            }
        }
    }

    val readerHeaderEnd: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        val openContainer = if (scheme.isDay) Color(0x2416A34A) else Color(0xFF123C2C)
        val openTint = if (scheme.isDay) Color(0xFF16A34A) else Color(0xFF22C55E)
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(openContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_message_envelope_open),
                contentDescription = null,
                tint = openTint,
                modifier = Modifier.size(18.dp),
            )
        }
    }

    when {
        scheme.profile.isNothing -> NothingOverlayCardShell(
            title = badgeLabel,
            subtitle = message.promptText,
            onDismiss = { close() },
            panelWidth = 480.dp,
            fillMaxSafeHeight = false,
            onClosedFocusRequester = onClosedFocusRequester,
            headerEndContent = readerHeaderEnd,
            footerContent = readerFooter,
            content = readerBody,
        )
        scheme.profile.isGlass -> GlassOverlayCardShell(
            title = badgeLabel,
            subtitle = message.promptText,
            onDismiss = { close() },
            panelWidth = 480.dp,
            panelMaxWidth = 480.dp,
            fillMaxSafeHeight = false,
            onClosedFocusRequester = onClosedFocusRequester,
            headerEndContent = readerHeaderEnd,
            footerContent = readerFooter,
            content = readerBody,
        )
        else -> PureGSideSheet(
            title = badgeLabel,
            subtitle = message.promptText,
            onDismiss = { close() },
            width = 440.dp,
            fillMaxSafeHeight = false,
            onClosedFocusRequester = onClosedFocusRequester,
            headerEndContent = readerHeaderEnd,
            footerContent = readerFooter,
            content = readerBody,
        )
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
    onClosedFocusRequester: FocusRequester? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val ultraLight = LocalPerformanceProfile.current.ultraLightActive
    val scrollState = rememberScrollState()
    var urlInput by remember(currentUrl) { mutableStateOf(currentUrl) }
    var showValidationError by remember { mutableStateOf(false) }
    val inputFocusRequester = remember { FocusRequester() }

    fun close() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }

    LaunchedEffect(Unit) {
        runCatching { inputFocusRequester.requestFocus() }
    }

    val trySave: () -> Unit = {
        val trimmed = urlInput.trim()
        if (trimmed.isEmpty()) {
            onSaveUrl("")
            close()
        } else {
            val normalized = PersonalMessageParser.normalizeFeedUrl(trimmed)
            if (normalized != null) {
                showValidationError = false
                onSaveUrl(normalized)
                close()
            } else {
                showValidationError = true
            }
        }
    }

    val urlBody: @Composable ColumnScope.() -> Unit = {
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
        }
    }

    val urlFooter: @Composable ColumnScope.() -> Unit = {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (scheme.profile.isNothing) {
                NothingOverlayActionButton(
                    label = stringResource(R.string.personal_message_url_save),
                    primary = true,
                    onClick = trySave,
                )
                NothingOverlayActionButton(
                    label = stringResource(R.string.personal_message_url_clear),
                    primary = false,
                    onClick = {
                        onSaveUrl("")
                        close()
                    },
                )
            } else {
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
                        close()
                    },
                )
                PureGFilterChip(
                    label = stringResource(R.string.app_menu_close),
                    selected = false,
                    onClick = { close() },
                )
            }
        }
    }

    when {
        scheme.profile.isNothing -> NothingOverlayCardShell(
            title = stringResource(R.string.personal_message_url_dialog_title),
            subtitle = stringResource(R.string.personal_message_url_dialog_subtitle),
            onDismiss = { close() },
            fillMaxSafeHeight = false,
            onClosedFocusRequester = onClosedFocusRequester,
            footerContent = urlFooter,
            content = urlBody,
        )
        scheme.profile.isGlass -> GlassOverlayCardShell(
            title = stringResource(R.string.personal_message_url_dialog_title),
            subtitle = stringResource(R.string.personal_message_url_dialog_subtitle),
            onDismiss = { close() },
            fillMaxSafeHeight = false,
            onClosedFocusRequester = onClosedFocusRequester,
            footerContent = urlFooter,
            content = urlBody,
        )
        else -> PureGSideSheet(
            title = stringResource(R.string.personal_message_url_dialog_title),
            subtitle = stringResource(R.string.personal_message_url_dialog_subtitle),
            onDismiss = { close() },
            fillMaxSafeHeight = false,
            onClosedFocusRequester = onClosedFocusRequester,
            footerContent = urlFooter,
            content = urlBody,
        )
    }
}
