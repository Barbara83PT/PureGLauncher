package io.pureg.launcher.core.system

import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.PermissionInfo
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
            val permInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPermissionInfo(permissionName, 0)
            } else {
                @Suppress("DEPRECATION")
                pm.getPermissionInfo(permissionName, 0)
            }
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
            val pkgInfo: PackageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
            }

            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val signingInfo = pkgInfo.signingInfo
                when {
                    signingInfo == null -> emptyArray()
                    signingInfo.hasMultipleSigners() -> signingInfo.apkContentsSigners
                    else -> signingInfo.signingCertificateHistory
                }
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.signatures.orEmpty()
            }

            signatures.map { sig ->
                WidgetSignatureVerifier.computeSha256Fingerprint(sig.toByteArray())
            }.toSet()
        }.getOrDefault(emptySet())
    }
}
