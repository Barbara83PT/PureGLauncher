package io.pureg.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.pureg.launcher.R
import io.pureg.launcher.feature.watchnext.SimklAuthError
import io.pureg.launcher.feature.watchnext.SimklPinAuthClient
import io.pureg.launcher.feature.watchnext.SimklPinCode
import io.pureg.launcher.feature.watchnext.SimklPinPollResult
import io.pureg.launcher.ui.glass.PureGGlassDialogSurface
import io.pureg.launcher.ui.theme.PureGColors
import io.pureg.launcher.ui.theme.PureGTokens
import kotlinx.coroutines.delay

/**
 * Diálogo de autenticação Simkl por PIN (OAuth TV flow) com suporte para Liquid Glass
 * e cancelamento automático das coroutines ao fechar o diálogo.
 */
@Composable
fun SimklPinDialog(
    clientId: String,
    onAuthorized: (String) -> Unit,
    onDismiss: () -> Unit,
) {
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

    Dialog(onDismissRequest = onDismiss) {
        PureGGlassDialogSurface(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.settings_simkl_pin_dialog_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = PureGTokens.OnSurface,
                )

                val activePin = pinCode
                when {
                    failure != null -> {
                        // Distingue config em falta de falha de rede/HTTP (código visível).
                        val failureText = when (val f = failure) {
                            SimklAuthError.ClientIdMissing ->
                                stringResource(R.string.settings_simkl_missing_client_id)
                            is SimklAuthError.Http ->
                                stringResource(R.string.settings_simkl_pin_error_http, f.code)
                            is SimklAuthError.Malformed ->
                                stringResource(R.string.settings_simkl_pin_error)
                            null -> stringResource(R.string.settings_simkl_pin_error)
                        }
                        Text(
                            text = failureText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PureGTokens.OnSurfaceSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                    isExpired -> {
                        Text(
                            text = stringResource(R.string.settings_simkl_pin_expired),
                            style = MaterialTheme.typography.bodyMedium,
                            color = PureGTokens.OnSurfaceSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                    activePin == null -> {
                        Text(
                            text = stringResource(R.string.settings_simkl_pin_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = PureGTokens.OnSurfaceSecondary,
                        )
                    }
                    else -> {
                        Text(
                            text = stringResource(
                                R.string.settings_simkl_pin_instructions,
                                activePin.verificationUrl.removePrefix("https://"),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = PureGTokens.OnSurfaceSecondary,
                            textAlign = TextAlign.Center,
                        )
                        // QR com o verification_uri_complete (leitura imediata pelo telemóvel)
                        // mantendo o código XXXX-XXXX visível para introdução manual.
                        SimklQrCode(
                            verificationUriComplete = activePin.verificationUriComplete,
                            userCode = activePin.userCode,
                        )
                        Box(
                            modifier = Modifier
                                .background(PureGColors.SurfaceContainer, RoundedCornerShape(16.dp))
                                .border(1.dp, PureGTokens.BorderStrong, RoundedCornerShape(16.dp))
                                .padding(horizontal = 28.dp, vertical = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = activePin.userCode,
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 6.sp,
                                ),
                                color = PureGColors.Primary,
                            )
                        }
                        Text(
                            text = stringResource(R.string.settings_simkl_pin_waiting, remainingSeconds),
                            style = MaterialTheme.typography.labelMedium,
                            color = PureGColors.OnSurfaceMuted,
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(onClick = onDismiss) {
                        Text(text = stringResource(android.R.string.cancel))
                    }
                    if (isExpired || failure != null) {
                        Button(onClick = { retryNonce += 1 }) {
                            Text(text = stringResource(R.string.settings_simkl_pin_retry))
                        }
                    }
                }
            }
        }
    }
}
