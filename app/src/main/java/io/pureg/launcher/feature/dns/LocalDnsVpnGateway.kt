package io.pureg.launcher.feature.dns

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.StateFlow

/**
 * Porta de isolamento entre flavors (`github` vs `playStore`) para o fallback local de DNS via VPN.
 * No flavor `playStore`, o serviço `VpnService` não existe no manifesto nem no DEX (`isSupported = false`).
 */
interface LocalDnsVpnGateway {
    val isSupported: Boolean
    val isRunning: StateFlow<Boolean>
    val activeHostname: StateFlow<String?>

    fun prepareConsentIntent(context: Context): Intent?
    fun start(context: Context, hostname: String)
    fun stop(context: Context)
}
