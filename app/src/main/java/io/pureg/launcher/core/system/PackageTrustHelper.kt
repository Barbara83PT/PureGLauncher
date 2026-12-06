package io.pureg.launcher.core.system

import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
import android.content.pm.Signature
import android.os.Build
import io.pureg.launcher.feature.widgets.WidgetSignatureVerifier

/**
 * Auxiliar partilhado de verificação criptográfica de pacotes e permissões `signature`.
 */
internal object PackageTrustHelper {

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
                WidgetSignatureVerifier.computeSha256Fingerprint(sig.toByteArray())
            }.toSet()
        }.getOrDefault(emptySet())
    }

    private fun signingCertificates(pkgInfo: PackageInfo): Array<Signature> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return emptyArray()
        val signingInfo = pkgInfo.signingInfo ?: return emptyArray()
        return if (signingInfo.hasMultipleSigners()) {
            signingInfo.apkContentsSigners
        } else {
            signingInfo.signingCertificateHistory
        }
    }
}
