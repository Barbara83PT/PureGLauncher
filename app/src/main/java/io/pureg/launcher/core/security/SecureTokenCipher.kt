package io.pureg.launcher.core.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Fornecedor abstrato de chaves AES-GCM para cifragem de tokens persistidos em DataStore.
 * Permite injetar implementações puras em testes unitários JVM sem depender do Android Keystore.
 */
interface TokenKeyProvider {
    /** Obtém ou cria uma chave para cifrar, devolvendo `(identificadorDoSlot, chave)`. */
    fun getOrCreateEncryptKey(): Pair<String, SecretKey>?

    /** Obtém a chave existente associada a [slot] para decifragem, ou `null` se indisponível. */
    fun getDecryptKey(slot: String): SecretKey?
}

/**
 * Cifra e decifra tokens sensíveis (`simklAccessToken`, `tmdbReadAccessToken`) com `AES/GCM/NoPadding`.
 *
 * Características de resiliência:
 * - Formato versionado em texto: `enc:v1:<slot>:<iv_base64>:<ciphertext_base64>`;
 * - Migração transparente: valores legados em texto simples (sem prefixo `enc:v1:`) são lidos
 *   sem interromper sessões ativas e sinalizados via [needsEncryptionMigration] para reescrita;
 * - **Fail-closed ao cifrar**: se todos os fornecedores de chave falharem (Keystore + fallback
 *   local), `encrypt` devolve `""` e regista [lastEncryptFailure] — **nunca** devolve o token
 *   em texto limpo para gravar em DataStore. Quem chama deve mostrar feedback ao utilizador.
 */
class SecureTokenCipher(
    private val keyProvider: TokenKeyProvider,
    private val secureRandom: SecureRandom = SecureRandom(),
) {

    /** Última falha de cifragem (classe da exceção), para feedback na UI. `null` se OK. */
    @Volatile
    var lastEncryptFailure: String? = null
        private set

    fun isEncrypted(storedValue: String?): Boolean {
        val raw = storedValue?.trim().orEmpty()
        return raw.startsWith(PREFIX_V1)
    }

    fun needsEncryptionMigration(storedValue: String?): Boolean {
        val raw = storedValue?.trim().orEmpty()
        return raw.isNotEmpty() && !isEncrypted(raw)
    }

    /**
     * Cifra [plainToken] em formato `enc:v1:...`.
     * Se o token estiver vazio devolve `""`. **Fail-closed**: se todos os fornecedores de
     * chave falharem, devolve `""` e regista [lastEncryptFailure] — nunca texto limpo,
     * para jamais persistir um segredo sem cifrar em DataStore.
     */
    fun encrypt(plainToken: String): String {
        val clean = plainToken.trim()
        if (clean.isEmpty()) return ""
        if (isEncrypted(clean)) return clean

        lastEncryptFailure = null
        val keyEntry = runCatching { keyProvider.getOrCreateEncryptKey() }.getOrElse { error ->
            lastEncryptFailure = "keyProvider: ${error.javaClass.simpleName}"
            null
        } ?: run {
            if (lastEncryptFailure == null) lastEncryptFailure = "keyProvider: unavailable"
            return ""
        }

        return runCatching {
            val (slot, key) = keyEntry
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            if (slot.startsWith(SLOT_KEYSTORE_PREFIX)) {
                // O Android Keystore gera o IV internamente em modo ENCRYPT_MODE.
                cipher.init(Cipher.ENCRYPT_MODE, key)
            } else {
                val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
                cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            }
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(clean.toByteArray(Charsets.UTF_8))
            val ivB64 = Base64.getEncoder().encodeToString(iv)
            val ctB64 = Base64.getEncoder().encodeToString(ciphertext)
            "$PREFIX_V1$slot:$ivB64:$ctB64"
        }.getOrElse { error ->
            lastEncryptFailure = "cipher: ${error.javaClass.simpleName}"
            ""
        }
    }

    /**
     * Decifra [storedValue]. Valores legados em texto simples são devolvidos transparentemente.
     * Se um valor cifrado estiver corrompido ou a chave tiver sido perdida, devolve `""` sem crash.
     */
    fun decrypt(storedValue: String?): String {
        val raw = storedValue?.trim().orEmpty()
        if (raw.isEmpty()) return ""
        if (!raw.startsWith(PREFIX_V1)) {
            // Token legado em texto simples: leitura transparente para preservar a sessão ativa.
            return raw
        }

        val payload = raw.removePrefix(PREFIX_V1)
        val parts = payload.split(':')
        if (parts.size != 3) return ""

        val slot = parts[0]
        val ivB64 = parts[1]
        val ctB64 = parts[2]
        if (slot.isBlank() || ivB64.isBlank() || ctB64.isBlank()) return ""

        return runCatching {
            val key = keyProvider.getDecryptKey(slot) ?: return ""
            val iv = Base64.getDecoder().decode(ivB64)
            val ciphertext = Base64.getDecoder().decode(ctB64)
            val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8).trim()
        }.getOrDefault("")
    }

    companion object {
        const val PREFIX_V1 = "enc:v1:"
        const val SLOT_KEYSTORE_256 = "ks256"
        const val SLOT_KEYSTORE_128 = "ks128"
        const val SLOT_LOCAL_AES = "local"
        private const val SLOT_KEYSTORE_PREFIX = "ks"
        private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val GCM_IV_BYTES = 12

        fun forContext(context: Context): SecureTokenCipher =
            SecureTokenCipher(AndroidKeyStoreTokenKeyProvider(context.applicationContext))
    }
}

/**
 * Fornecedor real para Android:
 * 1) AndroidKeyStore AES-256-GCM (com recriação de alias se invalidado);
 * 2) AndroidKeyStore AES-128-GCM (boxes TV com limite de 128 bits no Keymaster);
 * 3) Fallback AES-256 em `noBackupFilesDir` com permissões estritas `0600`.
 */
private class AndroidKeyStoreTokenKeyProvider(
    context: Context,
) : TokenKeyProvider {

    private val localKeyFile = File(context.applicationContext.noBackupFilesDir, LOCAL_KEY_FILE_NAME)

    override fun getOrCreateEncryptKey(): Pair<String, SecretKey>? {
        val ks256 = runCatching {
            getOrCreateKeyStoreKey(KEY_ALIAS_256, keySize = 256)
        }.recoverCatching {
            deleteKeyStoreEntry(KEY_ALIAS_256)
            getOrCreateKeyStoreKey(KEY_ALIAS_256, keySize = 256)
        }.getOrNull()
        if (ks256 != null) return SecureTokenCipher.SLOT_KEYSTORE_256 to ks256

        val ks128 = runCatching {
            getOrCreateKeyStoreKey(KEY_ALIAS_128, keySize = 128)
        }.getOrNull()
        if (ks128 != null) return SecureTokenCipher.SLOT_KEYSTORE_128 to ks128

        val local = runCatching { getOrCreateLocalFallbackKey() }.getOrNull()
        if (local != null) return SecureTokenCipher.SLOT_LOCAL_AES to local

        return null
    }

    override fun getDecryptKey(slot: String): SecretKey? = runCatching {
        when (slot) {
            SecureTokenCipher.SLOT_KEYSTORE_256 -> getExistingKeyStoreKey(KEY_ALIAS_256)
            SecureTokenCipher.SLOT_KEYSTORE_128 -> getExistingKeyStoreKey(KEY_ALIAS_128)
            SecureTokenCipher.SLOT_LOCAL_AES -> loadLocalFallbackKey()
            else -> null
        }
    }.getOrNull()

    private fun getExistingKeyStoreKey(alias: String): SecretKey? {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        return keyStore.getKey(alias, null) as? SecretKey
    }

    private fun deleteKeyStoreEntry(alias: String) {
        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(alias)) {
                keyStore.deleteEntry(alias)
            }
        }
    }

    private fun getOrCreateKeyStoreKey(alias: String, keySize: Int): SecretKey {
        getExistingKeyStoreKey(alias)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(keySize)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun loadLocalFallbackKey(): SecretKey? {
        if (!localKeyFile.isFile) return null
        val bytes = localKeyFile.readBytes()
        if (bytes.size != 32) return null
        return SecretKeySpec(bytes, "AES")
    }

    private fun getOrCreateLocalFallbackKey(): SecretKey {
        loadLocalFallbackKey()?.let { return it }
        val keyBytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        localKeyFile.parentFile?.mkdirs()
        localKeyFile.writeBytes(keyBytes)
        localKeyFile.setReadable(false, false)
        localKeyFile.setWritable(false, false)
        localKeyFile.setReadable(true, true)
        localKeyFile.setWritable(true, true)
        return SecretKeySpec(keyBytes, "AES")
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS_256 = "pureg_prefs_token_aes256_key"
        private const val KEY_ALIAS_128 = "pureg_prefs_token_aes128_key"
        private const val LOCAL_KEY_FILE_NAME = "pureg_prefs_token_local.key"
    }
}
