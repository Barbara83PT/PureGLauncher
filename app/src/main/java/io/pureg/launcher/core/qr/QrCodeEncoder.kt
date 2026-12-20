package io.pureg.launcher.core.qr

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.util.EnumMap

/**
 * Geração do QR Code do fluxo Simkl (OAuth2 Device Authorization).
 *
 * O payload é sempre puro e testável na JVM ([buildPayload]); o bitmap só é produzido no
 * dispositivo, em `Dispatchers.Default` e a 220×220 px (1/4 de um banner 16:9 de TV),
 * para não pesar no orçamento de RAM das boxes com <= 2 GB.
 */
object SimklQrPayload {

    const val FALLBACK_BASE_URL = "https://simkl.com/pin"

    /**
     * URL a codificar no QR:
     * 1. `verification_uri_complete` devolvido por `POST /oauth2/device`;
     * 2. fallback `https://simkl.com/pin?code=<user_code>`;
     * 3. sem código, apenas a página base.
     */
    fun buildPayload(verificationUriComplete: String?, userCode: String): String {
        val complete = verificationUriComplete?.trim().orEmpty()
        if (complete.isNotEmpty()) return complete
        val code = userCode.trim()
        return if (code.isEmpty()) {
            FALLBACK_BASE_URL
        } else {
            "$FALLBACK_BASE_URL?code=$code"
        }
    }
}

/**
 * Escritor de QR Code minimalista sobre `zxing:core` (apenas `QRCodeWriter`, sem leitor).
 */
object SimklQrWriter {

    const val DEFAULT_SIZE_PX = 220
    /** Quiet zone mínima (ISO 18004 exige 4 módulos) — em unidades do próprio zxing. */
    const val QUIET_ZONE_MODULES = 4

    /**
     * Matriz de módulos para [payload]. `null` se o payload for vazio ou exceder a
     * capacidade — o chamador cai no texto simples.
     */
    fun encode(
        payload: String,
        sizePx: Int = DEFAULT_SIZE_PX,
        quietZoneModules: Int = QUIET_ZONE_MODULES,
    ): BitMatrix? {
        val clean = payload.trim()
        if (clean.isEmpty()) return null
        val hints = EnumMap<EncodeHintType, Any>(EncodeHintType::class.java).apply {
            put(EncodeHintType.CHARACTER_SET, "UTF-8")
            put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M)
            put(EncodeHintType.MARGIN, quietZoneModules)
        }
        return runCatching {
            com.google.zxing.qrcode.QRCodeWriter().encode(
                clean,
                BarcodeFormat.QR_CODE,
                sizePx.coerceIn(120, 480),
                sizePx.coerceIn(120, 480),
                hints,
            )
        }.getOrNull()
    }
}
