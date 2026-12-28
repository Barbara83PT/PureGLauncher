package io.pureg.launcher.core.qr

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.util.EnumMap

/**
 * Escritor de QR Code minimalista sobre `zxing:core` (apenas `QRCodeWriter`, sem leitor).
 */
object PureGQrWriter {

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
