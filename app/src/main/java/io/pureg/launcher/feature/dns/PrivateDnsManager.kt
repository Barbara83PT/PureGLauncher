package io.pureg.launcher.feature.dns

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Lê e aplica a configuração de DNS Privado via `Settings.Global` quando `WRITE_SECURE_SETTINGS`
 * está concedida, com controlo de fallback VPN local quando não está.
 */
class PrivateDnsManager(
    context: Context,
    private val localDnsVpnGateway: LocalDnsVpnGateway,
) {
    private val appContext = context.applicationContext

    fun hasWriteSecureSettings(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.WRITE_SECURE_SETTINGS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun readSystemPrivateDns(): Pair<String?, String?> {
        val resolver = appContext.contentResolver
        val mode = runCatching {
            Settings.Global.getString(resolver, KEY_PRIVATE_DNS_MODE)
        }.getOrNull()
        val specifier = runCatching {
            Settings.Global.getString(resolver, KEY_PRIVATE_DNS_SPECIFIER)
        }.getOrNull()
        return mode to specifier
    }

    fun applyToSystemGlobal(mode: PrivateDnsMode, customHost: String): ApplyDnsResult {
        val targetHost = if (mode == PrivateDnsMode.OFF) {
            null
        } else {
            PrivateDnsValidator.resolveTargetHostname(mode, customHost)
                ?: return ApplyDnsResult.InvalidHostname
        }

        if (!hasWriteSecureSettings()) {
            if (targetHost == null && localDnsVpnGateway.isSupported && localDnsVpnGateway.isRunning.value) {
                localDnsVpnGateway.stop(appContext)
                return ApplyDnsResult.LocalVpnStopped
            }
            return ApplyDnsResult.PermissionRequired
        }

        return try {
            val resolver = appContext.contentResolver
            if (targetHost == null) {
                Settings.Global.putString(resolver, KEY_PRIVATE_DNS_MODE, MODE_OFF)
                Settings.Global.putString(resolver, KEY_PRIVATE_DNS_SPECIFIER, "")
            } else {
                Settings.Global.putString(resolver, KEY_PRIVATE_DNS_MODE, MODE_HOSTNAME)
                Settings.Global.putString(resolver, KEY_PRIVATE_DNS_SPECIFIER, targetHost)
            }
            if (localDnsVpnGateway.isSupported && localDnsVpnGateway.isRunning.value) {
                localDnsVpnGateway.stop(appContext)
            }
            ApplyDnsResult.AppliedViaSystem(activeHostname = targetHost)
        } catch (_: SecurityException) {
            ApplyDnsResult.PermissionRequired
        } catch (_: RuntimeException) {
            ApplyDnsResult.Failed
        }
    }

    companion object {
        private const val KEY_PRIVATE_DNS_MODE = "private_dns_mode"
        private const val KEY_PRIVATE_DNS_SPECIFIER = "private_dns_specifier"
        private const val MODE_OFF = "off"
        private const val MODE_HOSTNAME = "hostname"
    }
}
