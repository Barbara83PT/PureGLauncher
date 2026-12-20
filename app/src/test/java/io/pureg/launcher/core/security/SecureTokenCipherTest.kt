package io.pureg.launcher.core.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.SecureRandom
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * Testes unitários JVM para [SecureTokenCipher]: cifragem AES-GCM, decifragem round-trip,
 * migração transparente de tokens legados em texto simples e fallback seguro perante falhas do Keystore.
 */
class SecureTokenCipherTest {

    private class InMemoryAesKeyProvider(
        private val slot: String = SecureTokenCipher.SLOT_LOCAL_AES,
        private val key: SecretKey? = generateTestAes256Key(),
        private val throwOnEncrypt: Boolean = false,
        private val throwOnDecrypt: Boolean = false,
    ) : TokenKeyProvider {
        override fun getOrCreateEncryptKey(): Pair<String, SecretKey>? {
            if (throwOnEncrypt) throw IllegalStateException("Keystore indisponivel")
            return key?.let { slot to it }
        }

        override fun getDecryptKey(slot: String): SecretKey? {
            if (throwOnDecrypt) throw IllegalStateException("Keystore indisponivel")
            return if (slot == this.slot) key else null
        }

        companion object {
            fun generateTestAes256Key(): SecretKey {
                val raw = ByteArray(32).also { SecureRandom().nextBytes(it) }
                return SecretKeySpec(raw, "AES")
            }
        }
    }

    @Test
    fun `cifra e decifra tokens Simkl e TMDB em round-trip com IV unico por operacao`() {
        val cipher = SecureTokenCipher(InMemoryAesKeyProvider())
        val simklToken = "<TOKEN_DE_TESTE>_simkl_987654"
        val tmdbToken = "<TOKEN_DE_TESTE>_tmdb_jwt_exemplo"

        val encSimkl1 = cipher.encrypt(simklToken)
        val encSimkl2 = cipher.encrypt(simklToken)
        val encTmdb = cipher.encrypt(tmdbToken)

        assertTrue(cipher.isEncrypted(encSimkl1))
        assertTrue(cipher.isEncrypted(encTmdb))
        assertFalse(encSimkl1.contains(simklToken))
        assertFalse(encTmdb.contains(tmdbToken))
        assertNotEquals("Cada cifragem deve gerar um IV distinto", encSimkl1, encSimkl2)

        assertEquals(simklToken, cipher.decrypt(encSimkl1))
        assertEquals(simklToken, cipher.decrypt(encSimkl2))
        assertEquals(tmdbToken, cipher.decrypt(encTmdb))
    }

    @Test
    fun `migra transparentemente tokens legados em texto simples sem desconectar a sessao`() {
        val cipher = SecureTokenCipher(InMemoryAesKeyProvider())
        val legacyPlaintext = "<TOKEN_DE_TESTE>_legado_simkl"

        assertFalse(cipher.isEncrypted(legacyPlaintext))
        assertTrue(cipher.needsEncryptionMigration(legacyPlaintext))
        assertEquals(legacyPlaintext, cipher.decrypt(legacyPlaintext))

        val migrated = cipher.encrypt(legacyPlaintext)
        assertTrue(cipher.isEncrypted(migrated))
        assertFalse(cipher.needsEncryptionMigration(migrated))
        assertEquals(legacyPlaintext, cipher.decrypt(migrated))
    }

    @Test
    fun `falha de cifra e fail-closed sem nunca gravar texto limpo`() {
        val failingProvider = InMemoryAesKeyProvider(throwOnEncrypt = true)
        val cipher = SecureTokenCipher(failingProvider)
        val token = "<TOKEN_DE_TESTE>_fallback"

        val stored = cipher.encrypt(token)
        assertEquals("", stored)
        assertFalse(stored.contains(token))
        assertTrue(cipher.lastEncryptFailure != null)
    }

    @Test
    fun `payload cifrado corrompido ou com chave perdida devolve vazio sem crash`() {
        val writerCipher = SecureTokenCipher(InMemoryAesKeyProvider())
        val encrypted = writerCipher.encrypt("<TOKEN_DE_TESTE>_segredo")

        // Outra instância com chave diferente simula perda da chave do Keystore
        val differentKeyCipher = SecureTokenCipher(InMemoryAesKeyProvider())
        assertEquals("", differentKeyCipher.decrypt(encrypted))

        // Payload malformado
        assertEquals("", writerCipher.decrypt("${SecureTokenCipher.PREFIX_V1}local:invalido"))
        assertEquals("", writerCipher.decrypt("${SecureTokenCipher.PREFIX_V1}local:!!!:@@@"))
        assertEquals("", writerCipher.decrypt(""))
        assertEquals("", writerCipher.decrypt(null))
    }
}
