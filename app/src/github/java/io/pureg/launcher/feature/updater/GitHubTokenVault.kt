package io.pureg.launcher.feature.updater

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Cofre local cifrado (AndroidKeyStore AES-GCM com fallback para chave privada AES-256 em
 * `noBackupFilesDir` caso o HAL de hardware da box TV rejeite chaves do KeyStore) para guardar
 * o token GitHub PAT apenas na box.
 */
class GitHubTokenVault(context: Context) {
    sealed interface SaveResult {
        data object Success : SaveResult
        data class Failure(val detail: String) : SaveResult
    }

    private val appContext = context.applicationContext
    private val encryptedTokenFile = File(appContext.noBackupFilesDir, TOKEN_FILE_NAME)
    private val localKeyFile = File(appContext.noBackupFilesDir, LOCAL_KEY_FILE_NAME)
    private val repoConfigFile = File(appContext.noBackupFilesDir, REPO_FILE_NAME)

    fun saveToken(rawToken: String): SaveResult {
        val cleaned = sanitizeToken(rawToken)
        if (cleaned.isEmpty()) {
            clearToken()
            return SaveResult.Success
        }

        val plainBytes = cleaned.toByteArray(Charsets.UTF_8)
        var lastError = ""

        // 1) Tentar AndroidKeyStore AES-256-GCM (recriando alias caso tenha ficado invalidado)
        val ks256 = runCatching {
            encryptWithKeyStore(plainBytes, keySize = 256, alias = KEY_ALIAS_256)
        }.recoverCatching {
            deleteKeyStoreEntry(KEY_ALIAS_256)
            encryptWithKeyStore(plainBytes, keySize = 256, alias = KEY_ALIAS_256)
        }
        if (ks256.isSuccess) {
            return writePayload(ks256.getOrThrow())
        }
        lastError = ks256.exceptionOrNull()?.javaClass?.simpleName ?: "KeyStore256"

        // 2) Tentar AndroidKeyStore AES-128-GCM (algumas boxes limitam chaves a 128 bits)
        val ks128 = runCatching {
            encryptWithKeyStore(plainBytes, keySize = 128, alias = KEY_ALIAS_128)
        }
        if (ks128.isSuccess) {
            return writePayload(ks128.getOrThrow())
        }
        lastError = "$lastError/${ks128.exceptionOrNull()?.javaClass?.simpleName ?: "KeyStore128"}"

        // 3) Fallback local cifrado em armazenamento privado com permissões restritas ao utilizador da app
        val localEnc = runCatching {
            encryptWithLocalAesKey(plainBytes)
        }
        if (localEnc.isSuccess) {
            return writePayload(localEnc.getOrThrow())
        }

        val localErr = localEnc.exceptionOrNull()?.javaClass?.simpleName ?: "LocalAes"
        return SaveResult.Failure("$lastError/$localErr")
    }

    fun loadToken(): String? = runCatching {
        if (!encryptedTokenFile.isFile) return@runCatching null
        val payload = encryptedTokenFile.readBytes()
        if (payload.size < 3) return@runCatching null

        val firstByte = payload[0].toInt() and 0xFF
        val plaintext = when (firstByte) {
            FORMAT_KEYSTORE_256 -> decryptVersioned(payload, getExistingKeyStoreKey(KEY_ALIAS_256) ?: return@runCatching null)
            FORMAT_KEYSTORE_128 -> decryptVersioned(payload, getExistingKeyStoreKey(KEY_ALIAS_128) ?: return@runCatching null)
            FORMAT_LOCAL_AES -> decryptVersioned(payload, loadLocalFallbackKey() ?: return@runCatching null)
            else -> decryptLegacy(payload, getExistingKeyStoreKey(KEY_ALIAS_256) ?: return@runCatching null)
        }
        sanitizeToken(String(plaintext, Charsets.UTF_8)).takeIf { it.isNotEmpty() }
    }.getOrNull()

    fun clearToken() {
        runCatching { encryptedTokenFile.delete() }
        runCatching { localKeyFile.delete() }
    }

    fun hasToken(): Boolean = loadToken() != null

    fun saveRepoSlug(repoSlug: String) {
        val cleaned = GitHubVersionComparator.normalizeRepoSlug(repoSlug)
        if (!GitHubVersionComparator.isValidRepoSlug(cleaned)) return
        runCatching {
            repoConfigFile.parentFile?.mkdirs()
            repoConfigFile.writeText(cleaned, Charsets.UTF_8)
        }
    }

    fun loadRepoSlug(defaultSlug: String): String {
        val stored = runCatching {
            if (repoConfigFile.isFile) repoConfigFile.readText(Charsets.UTF_8).trim() else ""
        }.getOrDefault("")
        val normalized = GitHubVersionComparator.normalizeRepoSlug(stored)
        return normalized.takeIf { GitHubVersionComparator.isValidRepoSlug(it) } ?: defaultSlug
    }

    private fun writePayload(payload: ByteArray): SaveResult {
        return runCatching {
            encryptedTokenFile.parentFile?.mkdirs()
            encryptedTokenFile.writeBytes(payload)
            encryptedTokenFile.setReadable(false, false)
            encryptedTokenFile.setWritable(false, false)
            encryptedTokenFile.setReadable(true, true)
            encryptedTokenFile.setWritable(true, true)
            SaveResult.Success
        }.getOrElse { exc ->
            SaveResult.Failure(exc.javaClass.simpleName)
        }
    }

    private fun encryptWithKeyStore(plainBytes: ByteArray, keySize: Int, alias: String): ByteArray {
        val secretKey = getOrCreateKeyStoreKey(alias, keySize)
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val formatByte = if (keySize >= 256) FORMAT_KEYSTORE_256 else FORMAT_KEYSTORE_128
        return encodeVersionedPayload(formatByte, cipher.iv, cipher.doFinal(plainBytes))
    }

    private fun encryptWithLocalAesKey(plainBytes: ByteArray): ByteArray {
        val key = getOrCreateLocalFallbackKey()
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return encodeVersionedPayload(FORMAT_LOCAL_AES, iv, cipher.doFinal(plainBytes))
    }

    private fun encodeVersionedPayload(format: Int, iv: ByteArray, ciphertext: ByteArray): ByteArray {
        val payload = ByteArray(2 + iv.size + ciphertext.size)
        payload[0] = format.toByte()
        payload[1] = iv.size.toByte()
        System.arraycopy(iv, 0, payload, 2, iv.size)
        System.arraycopy(ciphertext, 0, payload, 2 + iv.size, ciphertext.size)
        return payload
    }

    private fun decryptVersioned(payload: ByteArray, key: SecretKey): ByteArray {
        val ivLength = payload[1].toInt() and 0xFF
        require(ivLength in 8..32 && payload.size > 2 + ivLength)
        val iv = payload.copyOfRange(2, 2 + ivLength)
        val ciphertext = payload.copyOfRange(2 + ivLength, payload.size)
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun decryptLegacy(payload: ByteArray, key: SecretKey): ByteArray {
        val ivLength = payload[0].toInt() and 0xFF
        require(ivLength in 8..32 && payload.size > 1 + ivLength)
        val iv = payload.copyOfRange(1, 1 + ivLength)
        val ciphertext = payload.copyOfRange(1 + ivLength, payload.size)
        val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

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
        private const val KEY_ALIAS_256 = "pureg_github_updater_aes_key"
        private const val KEY_ALIAS_128 = "pureg_github_updater_aes128_key"
        private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val TOKEN_FILE_NAME = "pureg_gh_updater.enc"
        private const val LOCAL_KEY_FILE_NAME = "pureg_gh_local.key"
        private const val REPO_FILE_NAME = "pureg_gh_repo.txt"
        private const val FORMAT_KEYSTORE_256 = 0x01
        private const val FORMAT_LOCAL_AES = 0x02
        private const val FORMAT_KEYSTORE_128 = 0x03

        fun sanitizeToken(rawToken: String?): String {
            var cleaned = rawToken?.trim().orEmpty()
                .removeSurrounding("\"")
                .removeSurrounding("'")
                .removeSurrounding("`")
                .trim()
            if (cleaned.startsWith("Bearer ", ignoreCase = true)) {
                cleaned = cleaned.substring("Bearer ".length).trim()
            } else if (cleaned.startsWith("token ", ignoreCase = true)) {
                cleaned = cleaned.substring("token ".length).trim()
            }
            return cleaned.filterNot { it.isWhitespace() }
        }

        fun maskToken(token: String?): String {
            val cleaned = sanitizeToken(token)
            if (cleaned.isEmpty()) return ""
            if (cleaned.length < 8) return "•".repeat(cleaned.length)
            return "••••" + cleaned.takeLast(4)
        }
    }
}
