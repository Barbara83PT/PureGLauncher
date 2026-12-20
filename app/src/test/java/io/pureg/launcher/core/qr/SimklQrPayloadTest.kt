package io.pureg.launcher.core.qr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Payload do QR do Simkl e integridade da matriz gerada.
 *
 * O payload é a causa direta do bug "QR não abre o PIN": o endpoint
 * `POST /oauth2/device` devolve `verification_uri_complete`, e é esse URL (não o
 * `verification_uri` base) que tem de ser codificado.
 */
class SimklQrPayloadTest {

    @Test
    fun `usa verification_uri_complete quando devolvido pelo Simkl`() {
        val complete = "https://simkl.com/pin?user_code=NYEP-70S7"
        assertEquals(
            complete,
            SimklQrPayload.buildPayload(complete, userCode = "NYEP-70S7"),
        )
    }

    @Test
    fun `fallback monta o URL com o user_code quando falta verification_uri_complete`() {
        assertEquals(
            "https://simkl.com/pin?code=NYEP-70S7",
            SimklQrPayload.buildPayload(verificationUriComplete = null, userCode = "NYEP-70S7"),
        )
        assertEquals(
            "https://simkl.com/pin?code=NYEP-70S7",
            SimklQrPayload.buildPayload("", "NYEP-70S7"),
        )
        assertEquals(
            "https://simkl.com/pin?code=NYEP-70S7",
            SimklQrPayload.buildPayload("   ", "  NYEP-70S7  "),
        )
    }

    @Test
    fun `sem codigo nenhum usa a pagina base do Simkl`() {
        assertEquals(
            SimklQrPayload.FALLBACK_BASE_URL,
            SimklQrPayload.buildPayload(null, ""),
        )
    }

    @Test
    fun `payload e um URL https do simkl e nao um codigo solto`() {
        val payload = SimklQrPayload.buildPayload(null, "AB12-CD34")
        assertTrue(payload.startsWith("https://simkl.com/pin"))
        assertTrue(payload.contains("AB12-CD34"))
        assertFalse("o payload não pode ser só o código", payload == "AB12-CD34")
    }

    @Test
    fun `matriz QR e gerada com tamanho valido e quiet zone`() {
        val payload = SimklQrPayload.buildPayload(
            "https://simkl.com/pin?user_code=NYEP-70S7",
            "NYEP-70S7",
        )
        val matrix = SimklQrWriter.encode(payload, sizePx = 220)
        assertNotNull("o zxing devia gerar a matriz", matrix)
        matrix!!
        assertTrue("lado mínimo", matrix.width >= 220)
        assertEquals("matriz quadrada", matrix.width, matrix.height)

        // Quiet zone: as 4 primeiras/últimas colunas e linhas têm de ser totalmente claras.
        val margin = SimklQrWriter.QUIET_ZONE_MODULES
        for (i in 0 until margin) {
            for (j in 0 until matrix.width) {
                assertFalse("linha superior $i devia ser clara", matrix.get(j, i))
                assertFalse("coluna esquerda $i devia ser clara", matrix.get(i, j))
            }
        }
        // E o interior tem de conter módulos escuros (não é uma imagem vazia).
        var dark = 0
        for (x in 0 until matrix.width) for (y in 0 until matrix.height) if (matrix.get(x, y)) dark++
        assertTrue("QR sem módulos escuros", dark > matrix.width)
    }

    @Test
    fun `payload vazio nao gera matriz`() {
        assertEquals(null, SimklQrWriter.encode("   "))
    }
}
