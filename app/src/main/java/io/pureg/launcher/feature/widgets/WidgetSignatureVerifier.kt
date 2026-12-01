package io.pureg.launcher.feature.widgets

import java.security.MessageDigest
import java.util.Locale

/**
 * Verificação criptográfica SHA-256 e proteção contra forks para widgets oficiais `PureGLauncherWidget`.
 */
object WidgetSignatureVerifier {

    sealed interface WidgetTrustResult {
        data class Trusted(val matchedFingerprint: String) : WidgetTrustResult
        data object RejectedUntrustedHost : WidgetTrustResult
        data object RejectedMissingSignaturePermission : WidgetTrustResult
        data object RejectedSignatureMismatch : WidgetTrustResult
    }

    fun computeSha256Fingerprint(certBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        return digest.joinToString(":") { byte ->
            String.format(Locale.US, "%02X", byte.toInt() and 0xFF)
        }
    }

    fun normalizeFingerprint(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val hex = raw.trim()
            .replace(":", "")
            .replace(" ", "")
            .uppercase(Locale.US)
        if (hex.length != 64 || !hex.all { it in '0'..'9' || it in 'A'..'F' }) {
            return null
        }
        return hex.chunked(2).joinToString(":")
    }

    fun verifyPluginTrust(
        hostFingerprints: Set<String>,
        pluginFingerprints: Set<String>,
        pinnedOfficialFingerprint: String?,
        requiresSignaturePermission: Boolean,
        permissionMatchesContract: Boolean,
    ): WidgetTrustResult {
        if (!requiresSignaturePermission || !permissionMatchesContract) {
            return WidgetTrustResult.RejectedMissingSignaturePermission
        }

        val normalizedHost = hostFingerprints.mapNotNull(::normalizeFingerprint).toSet()
        val normalizedPlugin = pluginFingerprints.mapNotNull(::normalizeFingerprint).toSet()
        if (normalizedHost.isEmpty() || normalizedPlugin.isEmpty()) {
            return WidgetTrustResult.RejectedSignatureMismatch
        }

        val normalizedPin = normalizeFingerprint(pinnedOfficialFingerprint)
        if (normalizedPin != null) {
            if (normalizedPin !in normalizedHost) {
                return WidgetTrustResult.RejectedUntrustedHost
            }
            if (normalizedPin !in normalizedPlugin) {
                return WidgetTrustResult.RejectedSignatureMismatch
            }
            return WidgetTrustResult.Trusted(normalizedPin)
        }

        val matched = normalizedHost.intersect(normalizedPlugin).firstOrNull()
            ?: return WidgetTrustResult.RejectedSignatureMismatch

        return WidgetTrustResult.Trusted(matched)
    }
}
