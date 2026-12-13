package io.pureg.launcher.core.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream

/**
 * Contrato do helper de leitura limitada: nunca devolve mais do que o teto e nunca
 * carrega o corpo inteiro quando ele excede o limite (proteção de memória em boxes ≤ 2 GB).
 */
class BoundedHttpReaderTest {

    @Test
    fun `le o corpo completo quando esta abaixo do teto`() {
        val payload = "conteudo curto"
        val result = BoundedHttpReader.readBoundedUtf8(
            ByteArrayInputStream(payload.toByteArray(Charsets.UTF_8)),
            maxBytes = 1024,
        )
        assertEquals(payload, result)
    }

    @Test
    fun `trunca no teto sem ler o resto`() {
        val payload = "a".repeat(10_000)
        val result = BoundedHttpReader.readBoundedUtf8(
            ByteArrayInputStream(payload.toByteArray(Charsets.UTF_8)),
            maxBytes = 100,
        )
        assertEquals(100, result.length)
        assertTrue(result.all { it == 'a' })
    }

    @Test
    fun `respeita exatamente o teto`() {
        val payload = "b".repeat(512)
        val result = BoundedHttpReader.readBoundedUtf8(
            ByteArrayInputStream(payload.toByteArray(Charsets.UTF_8)),
            maxBytes = 512,
        )
        assertEquals(512, result.length)
    }

    @Test
    fun `stream vazio devolve string vazia`() {
        val result = BoundedHttpReader.readBoundedUtf8(
            ByteArrayInputStream(ByteArray(0)),
            maxBytes = 1024,
        )
        assertEquals("", result)
    }

    @Test
    fun `decodifica UTF-8 multibyte dentro do teto`() {
        val payload = "PureG — coração 🎬"
        val result = BoundedHttpReader.readBoundedUtf8(
            ByteArrayInputStream(payload.toByteArray(Charsets.UTF_8)),
            maxBytes = BoundedHttpReader.MAX_JSON_BYTES,
        )
        assertEquals(payload, result)
    }

    @Test
    fun `teto invalido e rejeitado`() {
        try {
            BoundedHttpReader.readBoundedUtf8(ByteArrayInputStream(ByteArray(0)), maxBytes = 0)
            fail("devia ter rejeitado maxBytes=0")
        } catch (_: IllegalArgumentException) {
            // esperado
        }
    }

    @Test
    fun `tetos por defeito sao generosos para JSON e pequenos para feeds`() {
        // JSON Simkl/TMDB: teto generoso para não truncar bibliotecas grandes.
        assertTrue(BoundedHttpReader.MAX_JSON_BYTES >= 2 * 1024 * 1024)
        assertTrue(BoundedHttpReader.MAX_JSON_BYTES <= 8 * 1024 * 1024)
        // Feed de texto: continua pequeno (512 KB, como antes).
        assertEquals(512 * 1024, BoundedHttpReader.MAX_FEED_BYTES)
    }

    @Test
    fun `exceedsTetos compara corretamente`() {
        assertTrue(BoundedHttpReader.exceedsTetos(5_000_000L, BoundedHttpReader.MAX_JSON_BYTES))
        assertFalse(BoundedHttpReader.exceedsTetos(1_000_000L, BoundedHttpReader.MAX_JSON_BYTES))
        assertFalse(BoundedHttpReader.exceedsTetos(-1L, BoundedHttpReader.MAX_JSON_BYTES))
    }
}
