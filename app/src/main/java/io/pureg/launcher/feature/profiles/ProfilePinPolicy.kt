package io.pureg.launcher.feature.profiles

import io.pureg.launcher.BuildConfig
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

enum class ProfileKind(val storedValue: String) {
    ADMIN("ADMIN"),
    CHILD("CHILD"),
    GUEST("GUEST"),
    ;

    companion object {
        fun fromStored(raw: String?): ProfileKind = entries.firstOrNull {
            it.storedValue.equals(raw, ignoreCase = true)
        } ?: ADMIN
    }
}

data class LauncherProfile(
    val id: String,
    val name: String,
    val kind: ProfileKind,
    val colorIndex: Int = 0,
    val blockedPackages: Set<String> = emptySet(),
) {
    val isRestricted: Boolean get() = kind != ProfileKind.ADMIN
}

/**
 * PIN parental seguro: PBKDF2WithHmacSHA256 + salt aleatório de 128 bits.
 * Nunca guarda o PIN em texto limpo. Inclui lockout após 5 falhas seguidas.
 */
object ProfilePinPolicy {
    const val PIN_LENGTH = 4
    const val MAX_FAILED_ATTEMPTS = 5
    const val LOCKOUT_MILLIS = 30_000L
    private const val PBKDF2_ITERATIONS = 60_000
    private const val SALT_BYTES = 16
    private const val KEY_BITS = 256
    private const val SEPARATOR = ":"

    data class StoredPin(val saltBase64: String, val hashBase64: String) {
        fun encode(): String = saltBase64 + SEPARATOR + hashBase64
        companion object {
            fun decode(raw: String?): StoredPin? {
                val parts = raw?.split(SEPARATOR, limit = 2) ?: return null
                if (parts.size != 2 || parts.any { it.isBlank() }) return null
                return StoredPin(parts[0], parts[1])
            }
        }
    }

    data class AttemptState(val failedCount: Int = 0, val lockedUntilMillis: Long = 0L) {
        fun isLocked(nowMillis: Long): Boolean = lockedUntilMillis > nowMillis
        fun onFailure(nowMillis: Long): AttemptState {
            val next = failedCount + 1
            return if (next >= MAX_FAILED_ATTEMPTS) {
                AttemptState(failedCount = next, lockedUntilMillis = nowMillis + LOCKOUT_MILLIS)
            } else {
                copy(failedCount = next)
            }
        }
        fun onSuccess(): AttemptState = AttemptState()
        fun normalized(nowMillis: Long): AttemptState =
            if (lockedUntilMillis in 1..nowMillis) AttemptState() else this
    }

    fun isValidPinFormat(pin: String): Boolean = pin.length == PIN_LENGTH && pin.all { it.isDigit() }

    fun hashPin(pin: String, salt: ByteArray = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }): StoredPin {
        require(isValidPinFormat(pin)) { "PIN invalido" }
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
        val hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        val enc = java.util.Base64.getEncoder()
        return StoredPin(enc.encodeToString(salt), enc.encodeToString(hash))
    }

    fun verifyPin(pin: String, stored: StoredPin?): Boolean {
        if (stored == null || !isValidPinFormat(pin)) return false
        val enc = java.util.Base64.getEncoder()
        val dec = java.util.Base64.getDecoder()
        val salt = runCatching { dec.decode(stored.saltBase64) }.getOrNull() ?: return false
        val expected = runCatching { dec.decode(stored.hashBase64) }.getOrNull() ?: return false
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
        val actual = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return MessageDigest.isEqual(expected, actual)
    }

    /** Serializa perfis restritos (+ admin) de forma tolerante para DataStore. */
    fun encodeProfiles(profiles: List<LauncherProfile>): String =
        profiles.joinToString(";") { profile ->
            listOf(
                profile.id,
                profile.kind.storedValue,
                profile.colorIndex.toString(),
                profile.blockedPackages.sorted().joinToString(","),
                encodeName(profile.name),
            ).joinToString("|")
        }

    fun decodeProfiles(raw: String?): List<LauncherProfile> {
        val parsed = raw?.split(";")?.mapNotNull { chunk ->
            val parts = chunk.split("|", limit = 5)
            if (parts.size < 5) return@mapNotNull null
            LauncherProfile(
                id = parts[0].ifBlank { return@mapNotNull null },
                kind = ProfileKind.fromStored(parts[1]),
                colorIndex = parts[2].toIntOrNull() ?: 0,
                blockedPackages = parts[3].split(",").filter { it.isNotBlank() }.toSet(),
                name = decodeName(parts[4]),
            )
        }.orEmpty()
        val admin = parsed.firstOrNull { it.kind == ProfileKind.ADMIN }
        val rest = parsed.filter { it.kind != ProfileKind.ADMIN }
        return listOf(admin ?: LauncherProfile(id = "admin", name = "Admin", kind = ProfileKind.ADMIN)) + rest
    }

    private fun encodeName(name: String): String =
        java.util.Base64.getEncoder().encodeToString(name.toByteArray(Charsets.UTF_8))

    private fun decodeName(encoded: String): String =
        runCatching { String(java.util.Base64.getDecoder().decode(encoded), Charsets.UTF_8) }
            .getOrDefault(encoded)

    /** Filtro parental puro: perfil restrito esconde apps bloqueadas. */
    fun filterBlockedApps(active: LauncherProfile, packages: List<String>): List<String> =
        if (!active.isRestricted) packages else packages.filterNot { it in active.blockedPackages }

    fun isSearchSettingsVisible(active: LauncherProfile, hasPin: Boolean): Boolean =
        !active.isRestricted || !hasPin

    /**
     * Gate puro de desbloqueio por PIN: é necessário PIN quando há um PIN definido e a
     * ação pedida sai do âmbito restrito — voltar para o perfil **Administrador** ou
     * entrar nas **Definições** a partir de um perfil restrito. Sem PIN definido, nenhuma
     * ação pede desbloqueio (não há segredo a proteger). Função pura e testável na JVM.
     */
    fun requiresPinUnlock(
        activeProfile: LauncherProfile,
        hasPin: Boolean,
        targetIsRestricted: Boolean,
        enteringSettings: Boolean,
    ): Boolean {
        if (!hasPin) return false
        if (enteringSettings && activeProfile.isRestricted) return true
        return activeProfile.isRestricted && !targetIsRestricted
    }
}

/** Notificacao real derivada de estado existente (nunca ficticia). */
enum class NotificationKind {
    NOW_PLAYING,
    CONTINUE_WATCHING_PERMISSION,
    SIMKL_NOT_CONNECTED,
    ACCESSIBILITY,
    UPDATE_AVAILABLE,
    DEBLOAT_BRIDGE,
}

object NotificationPolicy {
    fun buildKinds(
        hasNowPlaying: Boolean,
        hasContinueWatchingPermission: Boolean,
        isSimklConnected: Boolean,
        isAccessibilityActive: Boolean,
        hasUpdateAvailable: Boolean,
        isDebloatIncluded: Boolean,
        isDebloatReady: Boolean,
    ): List<NotificationKind> {
        val out = mutableListOf<NotificationKind>()
        if (hasNowPlaying) out += NotificationKind.NOW_PLAYING
        if (!hasContinueWatchingPermission) out += NotificationKind.CONTINUE_WATCHING_PERMISSION
        if (!isSimklConnected) out += NotificationKind.SIMKL_NOT_CONNECTED
        if (!isAccessibilityActive) out += NotificationKind.ACCESSIBILITY
        // Flavor: updater/debloat so existem no GitHub (BuildConfig).
        if (BuildConfig.ENABLE_GITHUB_UPDATER && hasUpdateAvailable) out += NotificationKind.UPDATE_AVAILABLE
        if (BuildConfig.ENABLE_COMPANION_BRIDGE && isDebloatIncluded && !isDebloatReady) {
            out += NotificationKind.DEBLOAT_BRIDGE
        }
        return out
    }
}
