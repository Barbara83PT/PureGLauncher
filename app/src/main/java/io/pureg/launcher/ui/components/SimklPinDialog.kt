package io.pureg.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.feature.watchnext.SimklAuthError
import io.pureg.launcher.feature.watchnext.SimklPinAuthClient
import io.pureg.launcher.feature.watchnext.SimklPinCode
import io.pureg.launcher.feature.watchnext.SimklPinPollResult
import io.pureg.launcher.ui.glass.PureGSideSheet
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.glass.PureGTvDialog
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import io.pureg.launcher.ui.themes.glass.GlassOverlayCardShell
import io.pureg.launcher.ui.themes.nothing.NothingOverlayCardShell
import kotlinx.coroutines.delay

/**
 * Diálogo de autenticação Simkl por PIN (OAuth TV flow) com `PureGTvDialog`, scroll seguro para 720p,
 * foco D-Pad inicial automático e mensagem amigável quando offline.
 */
@Composable
fun SimklPinDialog(
    clientId: String,
    onAuthorized: (String) -> Unit,
    onDismiss: () -> Unit,
    onClosedFocusRequester: FocusRequester? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val authClient = remember {
        SimklPinAuthClient(
            appVersionProvider = { io.pureg.launcher.BuildConfig.VERSION_NAME },
        )
    }
    var pinCode by remember { mutableStateOf<SimklPinCode?>(null) }
    var remainingSeconds by remember { mutableIntStateOf(0) }
    var isExpired by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<SimklAuthError?>(null) }
    var retryNonce by remember { mutableIntStateOf(0) }
    val cancelFocusRequester = remember { FocusRequester() }
    val retryFocusRequester = remember { FocusRequester() }

    val canRetry = isExpired || failure != null
    fun close() {
        onDismiss()
        onClosedFocusRequester.requestFocusAfterDismiss()
    }

    val dialogTitle = stringResource(R.string.settings_simkl_pin_dialog_title)
    val simklPinColumn: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val activePin = pinCode
                when {
                    failure != null -> {
                        val failureText = when (val f = failure) {
                            SimklAuthError.ClientIdMissing ->
                                stringResource(R.string.settings_simkl_missing_client_id)
                            is SimklAuthError.Http -> if (f.code <= 0) {
                                stringResource(R.string.settings_simkl_pin_offline_error)
                            } else {
                                stringResource(R.string.settings_simkl_pin_error_http, f.code)
                            }
                            is SimklAuthError.Malformed ->
                                stringResource(R.string.settings_simkl_pin_error)
                            null -> stringResource(R.string.settings_simkl_pin_error)
                        }
                        Text(
                            text = failureText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    isExpired -> {
                        Text(
                            text = stringResource(R.string.settings_simkl_pin_expired),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                    activePin == null -> {
                        Text(
                            text = stringResource(R.string.settings_simkl_pin_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    else -> {
                        Text(
                            text = stringResource(
                                R.string.settings_simkl_pin_instructions,
                                activePin.verificationUrl.removePrefix("https://"),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        // QR com o verification_uri_complete (leitura imediata pelo telemóvel)
                        // mantendo o código XXXX-XXXX visível para introdução manual.
                        SimklQrCode(
                            verificationUriComplete = activePin.verificationUriComplete,
                            userCode = activePin.userCode,
                        )
                        val pinShape = RoundedCornerShape(scheme.cardRadius)
                        Box(
                            modifier = Modifier
                                .background(
                                    if (scheme.profile.isMaterial) scheme.surfaceContainerHigh else scheme.cardSurface,
                                    pinShape,
                                )
                                .then(
                                    if (scheme.profile.isMaterial) Modifier else Modifier.border(1.dp, scheme.outlineVariant, pinShape),
                                )
                                .padding(horizontal = 28.dp, vertical = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = activePin.userCode,
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 6.sp,
                                ),
                                color = scheme.primary,
                            )
                        }
                        Text(
                            text = stringResource(R.string.settings_simkl_pin_waiting, remainingSeconds),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (canRetry) {
                        PureGFilterChip(
                            label = stringResource(R.string.settings_simkl_pin_retry),
                            selected = true,
                            onClick = { retryNonce += 1 },
                            modifier = Modifier.focusRequester(retryFocusRequester),
                        )
                    }
                    PureGFilterChip(
                        label = stringResource(android.R.string.cancel),
                        selected = !canRetry,
                        onClick = { close() },
                        modifier = Modifier.focusRequester(cancelFocusRequester),
                    )
                }
            }
    }
    LaunchedEffect(canRetry) {
        val target = if (canRetry) retryFocusRequester else cancelFocusRequester
        runCatching { target.requestFocus() }
    }

    LaunchedEffect(clientId, retryNonce) {
        pinCode = null
        isExpired = false
        failure = null

        val authorization = authClient.requestDeviceAuthorization(clientId)
        val requested = authorization.pinCode
        if (requested == null) {
            failure = authorization.error ?: SimklAuthError.Malformed(null)
            return@LaunchedEffect
        }
        pinCode = requested
        remainingSeconds = requested.expiresInSeconds

        var elapsed = 0
        var pollIntervalSeconds = requested.intervalSeconds
        while (elapsed < requested.expiresInSeconds) {
            delay((pollIntervalSeconds * 1000L).coerceAtLeast(3000L))
            elapsed += pollIntervalSeconds
            remainingSeconds = (requested.expiresInSeconds - elapsed).coerceAtLeast(0)

            when (val res = authClient.pollDeviceToken(clientId, requested.deviceCode)) {
                is SimklPinPollResult.Authorized -> {
                    onAuthorized(res.accessToken)
                    return@LaunchedEffect
                }
                SimklPinPollResult.Expired -> {
                    isExpired = true
                    return@LaunchedEffect
                }
                is SimklPinPollResult.SlowDown -> {
                    // O servidor pede para abrandar: aumenta o intervalo sem reiniciar o fluxo.
                    pollIntervalSeconds += res.intervalSeconds.coerceIn(1, 30)
                }
                is SimklPinPollResult.Error -> {
                    failure = SimklAuthError.Http(-1, res.message)
                    return@LaunchedEffect
                }
                SimklPinPollResult.Pending -> Unit
            }
        }
        isExpired = true
    }

    if (scheme.profile.isMaterial) {
        PureGSideSheet(
            title = dialogTitle,
            onDismiss = { close() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
        ) {
            simklPinColumn()
        }
        return
    }

    if (scheme.profile.isGlass) {
        // Lote 2B — Glass (Apple tvOS): cartão flutuante à direita em vez do diálogo centrado.
        GlassOverlayCardShell(
            title = dialogTitle,
            onDismiss = { close() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
        ) { simklPinColumn() }
        return
    }

    if (scheme.profile.isNothing) {
        // Lote 2B — Nothing (Dot-Matrix Modular): side-sheet técnico à direita (PIN Simkl).
        NothingOverlayCardShell(
            title = dialogTitle,
            onDismiss = { close() },
            fillMaxSafeHeight = true,
            onClosedFocusRequester = onClosedFocusRequester,
        ) { simklPinColumn() }
        return
    }

    PureGTvDialog(onDismissRequest = { close() }) {
        PureGGlassDialogSurface(
            modifier = Modifier
                .widthIn(min = 500.dp, max = 720.dp)
                .heightIn(max = 470.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = dialogTitle,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 4.dp),
                )
                simklPinColumn()
            }
        }
    }
}
