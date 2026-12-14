package io.pureg.launcher.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.google.zxing.common.BitMatrix
import io.pureg.launcher.R
import io.pureg.launcher.core.qr.SimklQrPayload
import io.pureg.launcher.core.qr.SimklQrWriter
import io.pureg.launcher.ui.theme.LocalPureGVisualScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * QR Code do login Simkl, legível à distância numa TV.
 *
 * - Payload: `verification_uri_complete` do `POST /oauth2/device` (fallback para
 *   `https://simkl.com/pin?code=<user_code>`).
 * - Matriz gerada em [Dispatchers.Default] e convertida num bitmap de 220×220 px
 *   (≈48 KB) com quiet zone branca de 4 módulos e alto contraste (#000 sobre #FFF),
 *   para qualquer telemóvel ler de imediato. Sem impacto no orçamento das boxes <= 2 GB.
 * - A cápsula branca mantém-se branca em Modo Dia e Modo Noite para garantir o
 *   contraste exigido pela norma do QR (nunca invertida pela paleta).
 */
@Composable
fun SimklQrCode(
    verificationUriComplete: String?,
    userCode: String,
    modifier: Modifier = Modifier,
    sizeDp: Int = 200,
) {
    val payload = remember(verificationUriComplete, userCode) {
        SimklQrPayload.buildPayload(verificationUriComplete, userCode)
    }
    var bitmap by remember(payload) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(payload) { mutableStateOf(false) }

    LaunchedEffect(payload) {
        failed = false
        bitmap = withContext(Dispatchers.Default) {
            val matrix = SimklQrWriter.encode(payload) ?: return@withContext null
            toBitmap(matrix)
        }
        if (bitmap == null) failed = true
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val scheme = LocalPureGVisualScheme.current
        val qrShape = RoundedCornerShape(scheme.cardRadius.coerceAtMost(16.dp))
        val activeBitmap = bitmap
        if (activeBitmap != null) {
            Box(
                modifier = Modifier
                    .size(sizeDp.dp)
                    .background(Color.White, qrShape)
                    .border(1.dp, scheme.outlineVariant, qrShape)
                    .padding(10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = remember(activeBitmap) { activeBitmap.asImageBitmap() },
                    contentDescription = stringResource(R.string.settings_simkl_qr_desc),
                    modifier = Modifier.size((sizeDp - 20).dp),
                )
            }
        } else if (!failed) {
            Box(
                modifier = Modifier
                    .size(sizeDp.dp)
                    .background(scheme.cardSurface, qrShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.settings_simkl_qr_loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        Text(
            text = stringResource(R.string.settings_simkl_qr_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
        )
    }
}

/** Converte a matriz do zxing num bitmap com margem branca já incluída (MARGIN=4). */
private fun toBitmap(matrix: BitMatrix): Bitmap {
    val width = matrix.width
    val height = matrix.height
    val pixels = IntArray(width * height) { index ->
        val x = index % width
        val y = index / width
        if (matrix.get(x, y)) QR_DARK else QR_LIGHT
    }
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, width, 0, 0, width, height)
    }
}

private const val QR_DARK = 0xFF000000.toInt()
private const val QR_LIGHT = 0xFFFFFFFF.toInt()
