package io.pureg.launcher.core.system

import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.content.pm.Signature
import android.os.Build
import java.security.MessageDigest
import java.util.Locale

/**
 * Auxiliar partilhado de verificação criptográfica de pacotes e permissões `signature`.
 */
object PackageTrustHelper {

    sealed interface SignatureTrustResult {
        data class Trusted(val matchedFingerprint: String) : SignatureTrustResult
        data object RejectedUntrustedHost : SignatureTrustResult
        data object RejectedMissingSignaturePermission : SignatureTrustResult
        data object RejectedSignatureMismatch : SignatureTrustResult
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

    fun verifySignatureTrust(
        hostFingerprints: Set<String>,
        partnerFingerprints: Set<String>,
        pinnedOfficialFingerprint: String?,
        requiresSignaturePermission: Boolean,
        permissionMatchesContract: Boolean,
        isDebugBuild: Boolean = false,
    ): SignatureTrustResult {
        if (!requiresSignaturePermission || !permissionMatchesContract) {
            return SignatureTrustResult.RejectedMissingSignaturePermission
        }

        val normalizedHost = hostFingerprints.mapNotNull(::normalizeFingerprint).toSet()
        val normalizedPartner = partnerFingerprints.mapNotNull(::normalizeFingerprint).toSet()
        if (normalizedHost.isEmpty() || normalizedPartner.isEmpty()) {
            return SignatureTrustResult.RejectedSignatureMismatch
        }

        val normalizedPin = normalizeFingerprint(pinnedOfficialFingerprint)
        if (normalizedPin == null && !isDebugBuild) {
            return SignatureTrustResult.RejectedUntrustedHost
        }
        if (normalizedPin != null) {
            if (normalizedPin !in normalizedHost) {
                return SignatureTrustResult.RejectedUntrustedHost
            }
            if (normalizedPin !in normalizedPartner) {
                return SignatureTrustResult.RejectedSignatureMismatch
            }
            return SignatureTrustResult.Trusted(normalizedPin)
        }

        val matched = normalizedHost.intersect(normalizedPartner).firstOrNull()
            ?: return SignatureTrustResult.RejectedSignatureMismatch

        return SignatureTrustResult.Trusted(matched)
    }

    fun isPermissionSignatureProtected(
        pm: PackageManager,
        permissionName: String,
    ): Boolean {
        return runCatching {
            @Suppress("DEPRECATION")
            val permInfo = pm.getPermissionInfo(permissionName, 0)
            val protection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                permInfo.protection
            } else {
                @Suppress("DEPRECATION")
                (permInfo.protectionLevel and PermissionInfo.PROTECTION_MASK_BASE)
            }
            protection == PermissionInfo.PROTECTION_SIGNATURE
        }.getOrDefault(false)
    }

    fun readPackageSha256Fingerprints(
        pm: PackageManager,
        packageName: String,
    ): Set<String> {
        return runCatching {
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val pkgInfo = pm.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
                )
                signingCertificates(pkgInfo)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                @Suppress("DEPRECATION")
                val pkgInfo = pm.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                signingCertificates(pkgInfo)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES).signatures.orEmpty()
            }

            signatures.map { sig ->
                computeSha256Fingerprint(sig.toByteArray())
            }.toSet()
        }.getOrDefault(emptySet())
    }

    private fun signingCertificates(pkgInfo: PackageInfo): Array<Signature> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return emptyArray()
        val signingInfo = pkgInfo.signingInfo ?: return emptyArray()
        return if (signingInfo.hasMultipleSigners()) {
            signingInfo.apkContentsSigners ?: emptyArray()
        } else {
            signingInfo.signingCertificateHistory ?: emptyArray()
        }
    }
}
