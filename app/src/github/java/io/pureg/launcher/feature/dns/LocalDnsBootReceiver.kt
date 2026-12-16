package io.pureg.launcher.feature.dns

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import io.pureg.launcher.core.preferences.LauncherPreferencesRepository

/**
 * Restaura automaticamente o túnel VPN DNS local após reiniciar a box (apenas flavor `github`),
 * quando o utilizador o tinha deixado explicitamente ativo e já concedeu consentimento VPN.
 */
class LocalDnsBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        val appContext = context?.applicationContext ?: return
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        if (!LauncherPreferencesRepository.readCachedVpnAutoStartEnabled(appContext)) {
            return
        }
        if (VpnService.prepare(appContext) != null) {
            return
        }
        val targetHost = LauncherPreferencesRepository.readCachedVpnHostname(appContext)
            ?.let(PrivateDnsValidator::normalizeHostname)
            ?.takeIf(PrivateDnsValidator::isValidHostname)
            ?: DEFAULT_PRIVATE_DNS_HOST
        PureGLocalDnsVpnService.start(appContext, targetHost)
    }
}
