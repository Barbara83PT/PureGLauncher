package io.pureg.launcher.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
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
import io.pureg.launcher.feature.profiles.ProfilePinPolicy
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Diálogo de desbloqueio por PIN reutilizável (Definições a partir de perfil restrito).
 *
 * Reutiliza [PinKeypadDialogContent] com o modo `UNLOCK`: verifica o PIN em
 * `Dispatchers.Default` (PBKDF2 nunca bloqueia a UI), conta falhas e respeita o lockout
 * persistido. Ao verificar com sucesso chama [onUnlocked]; ao fechar sem desbloquear
 * chama [onDismiss]. O foco volta ao botão que abriu via [onClosedFocusRequester].
 */
@Composable
fun PinUnlockDialog(
    currentPinHashEncoded: String?,
    failedAttempts: Int,
    lockedUntilMillis: Long,
    onUnlocked: () -> Unit,
    onDismiss: () -> Unit,
    onSetPin: (encoded: String?, failedAttempts: Int, lockedUntilMillis: Long) -> Unit = { _, _, _ -> },
    onClosedFocusRequester: FocusRequester? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    var localFailed by remember(failedAttempts) { mutableStateOf(failedAttempts) }
    var localLockedUntil by remember(lockedUntilMillis) { mutableStateOf(lockedUntilMillis) }
    var pinMessage by remember { mutableStateOf<String?>(null) }
    var pinBusy by remember { mutableStateOf(false) }
    val pinScope = rememberCoroutineScope()
    val closeFocus = remember { FocusRequester() }

    fun close() {
        onDismiss()
        runCatching { onClosedFocusRequester?.requestFocus() }
    }

    LaunchedEffect(Unit) {
        runCatching { closeFocus.requestFocus() }
    }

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
                modifier = Modifier.widthIn(min = 520.dp, max = 760.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.profiles_pin_enter),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = scheme.headlineFont,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                fontSize = 20.sp,
                            ),
                            color = scheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Visible,
                            modifier = Modifier.weight(1f),
                        )
                        UnlockActionChip(
                            label = stringResource(R.string.app_menu_close),
                            onClick = { close() },
                            modifier = Modifier.focusRequester(closeFocus),
                        )
                    }

                    PinKeypadDialogContent(
                        mode = PinMode.UNLOCK,
                        hasPin = true,
                        locked = localLockedUntil > System.currentTimeMillis(),
                        message = pinMessage,
                        onCancel = { close() },
                        onCloseAll = { close() },
                        onComplete = { pin ->
                            if (pinBusy) return@PinKeypadDialogContent
                            pinBusy = true
                            pinScope.launch {
                                try {
                                    val now = System.currentTimeMillis()
                                    val state = ProfilePinPolicy.AttemptState(localFailed, localLockedUntil).normalized(now)
                                    if (state.isLocked(now)) {
                                        pinMessage = "LOCKED"
                                    } else {
                                        val verified = withContext(Dispatchers.Default) {
                                            runCatching {
                                                ProfilePinPolicy.verifyPin(
                                                    pin,
                                                    ProfilePinPolicy.StoredPin.decode(currentPinHashEncoded),
                                                )
                                            }.getOrDefault(false)
                                        }
                                        if (verified) {
                                            localFailed = 0
                                            localLockedUntil = 0L
                                            onSetPin(currentPinHashEncoded, 0, 0L)
                                            pinMessage = null
                                            onUnlocked()
                                        } else {
                                            val next = state.onFailure(now)
                                            localFailed = next.failedCount
                                            localLockedUntil = next.lockedUntilMillis
                                            onSetPin(currentPinHashEncoded, next.failedCount, next.lockedUntilMillis)
                                            pinMessage = if (next.isLocked(now)) "LOCKED" else "WRONG"
                                        }
                                    }
                                } finally {
                                    pinBusy = false
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun UnlockActionChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = LocalPureGVisualScheme.current
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(999.dp)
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
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            ),
            color = if (isFocused) scheme.itemFocusedText else scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Visible,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
        )
    }
}
