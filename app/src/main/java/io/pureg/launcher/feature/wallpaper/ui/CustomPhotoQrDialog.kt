package io.pureg.launcher.feature.wallpaper.ui

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import com.google.zxing.common.BitMatrix
import io.pureg.launcher.R
import io.pureg.launcher.core.qr.SimklQrWriter
import io.pureg.launcher.feature.wallpaper.data.UploadServerState
import io.pureg.launcher.ui.glass.requestFocusAfterDismiss
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Diálogo Android TV **Enviar foto pelo telemóvel**:
 * - Mostra QR Code nítido sobre fundo branco com margem silenciosa e URL legível por baixo;
 * - Apresenta estado ao vivo (*À espera de ligação… / A receber… / Aplicada!*);
 * - Fecha automaticamente após feedback visual assim que a foto é aplicada;
 * - Botão **Cancelar** focado por D-Pad e encerramento garantido do servidor ao sair.
 */
@Composable
fun CustomPhotoQrDialog(
    serverState: UploadServerState,
    onStartServer: () -> Unit,
    onStopServer: () -> Unit,
    onDismiss: () -> Unit,
    onApplied: () -> Unit = {},
    onClosedFocusRequester: FocusRequester? = null,
) {
    val scheme = LocalPureGVisualScheme.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cancelFocusRequester = remember { FocusRequester() }
    val latestOnStopServer by rememberUpdatedState(onStopServer)
    val latestOnDismiss by rememberUpdatedState(onDismiss)

    DisposableEffect(Unit) {
        onStartServer()
        onDispose {
            latestOnStopServer()
            onClosedFocusRequester.requestFocusAfterDismiss()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                latestOnStopServer()
                latestOnDismiss()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { cancelFocusRequester.requestFocus() }
    }

    LaunchedEffect(serverState) {
        if (serverState is UploadServerState.Applied) {
            onApplied()
            delay(1_150L)
            onDismiss()
        }
    }

    val activeUrl = when (serverState) {
        is UploadServerState.Waiting -> serverState.url
        is UploadServerState.Receiving -> serverState.url
        else -> null
    }

    var qrBitmap by remember(activeUrl) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(activeUrl) {
        qrBitmap = if (activeUrl.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.Default) {
                val matrix = SimklQrWriter.encode(
                    payload = activeUrl,
                    sizePx = 240,
                    quietZoneModules = SimklQrWriter.QUIET_ZONE_MODULES,
                ) ?: return@withContext null
                renderQrBitmap(matrix)
            }
        }
    }

    val statusText = when (serverState) {
        UploadServerState.Idle,
        UploadServerState.Starting,
        -> stringResource(R.string.dw_qr_dialog_status_starting)
        is UploadServerState.Waiting -> stringResource(R.string.dw_qr_dialog_status_waiting)
        is UploadServerState.Receiving -> stringResource(R.string.dw_qr_dialog_status_receiving)
        is UploadServerState.Applied -> stringResource(R.string.dw_qr_dialog_status_applied)
        UploadServerState.TimedOut -> stringResource(R.string.dw_qr_dialog_status_timeout)
        is UploadServerState.Error -> when (serverState.reason) {
            UploadServerState.ServerError.NO_NETWORK ->
                stringResource(R.string.dw_qr_dialog_status_no_network)
            UploadServerState.ServerError.BIND_FAILED ->
                stringResource(R.string.dw_qr_dialog_status_error)
        }
    }

    val statusColor = when (serverState) {
        is UploadServerState.Applied -> Color(0xFF5EE39A)
        is UploadServerState.Receiving -> scheme.primary
        UploadServerState.TimedOut,
        is UploadServerState.Error,
        -> scheme.error
        else -> scheme.onSurfaceVariant
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false,
        ),
    ) {
        val dialogShape = RoundedCornerShape(scheme.cardRadius.coerceAtLeast(18.dp))
        Surface(
            modifier = Modifier
                .widthIn(min = 420.dp, max = 560.dp)
                .padding(horizontal = 24.dp),
            shape = dialogShape,
            colors = SurfaceDefaults.colors(
                containerColor = scheme.surfaceContainerHigh,
            ),
            border = Border(
                border = BorderStroke(1.dp, scheme.outlineVariant),
                shape = dialogShape,
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = stringResource(R.string.dw_qr_dialog_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = stringResource(R.string.dw_qr_dialog_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                val bitmap = qrBitmap
                if (bitmap != null) {
                    val qrShape = RoundedCornerShape(14.dp)
                    Box(
                        modifier = Modifier
                            .size(220.dp)
                            .background(Color.White, qrShape)
                            .border(1.dp, scheme.outlineVariant, qrShape)
                            .padding(12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            bitmap = remember(bitmap) { bitmap.asImageBitmap() },
                            contentDescription = stringResource(R.string.dw_qr_dialog_qr_desc),
                            modifier = Modifier.size(196.dp),
                        )
                    }
                }

                if (!activeUrl.isNullOrBlank()) {
                    Text(
                        text = activeUrl,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = scheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                }

                Text(
                    text = statusText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = statusColor,
                    textAlign = TextAlign.Center,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    val btnShape = RoundedCornerShape(scheme.chipRadius)
                    Surface(
                        onClick = onDismiss,
                        modifier = Modifier.focusRequester(cancelFocusRequester),
                        shape = ClickableSurfaceDefaults.shape(shape = btnShape),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = scheme.cardSurface,
                            focusedContainerColor = scheme.primary,
                            contentColor = scheme.onSurface,
                            focusedContentColor = scheme.onPrimary,
                        ),
                        border = ClickableSurfaceDefaults.border(
                            border = Border(BorderStroke(1.dp, scheme.outlineVariant), shape = btnShape),
                            focusedBorder = Border(BorderStroke(2.dp, scheme.primary), shape = btnShape),
                        ),
                    ) {
                        Text(
                            text = stringResource(R.string.dw_qr_dialog_cancel),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun renderQrBitmap(matrix: BitMatrix): Bitmap {
    val width = matrix.width
    val height = matrix.height
    val pixels = IntArray(width * height) { index ->
        if (matrix.get(index % width, index / width)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
    }
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, width, 0, 0, width, height)
    }
}
