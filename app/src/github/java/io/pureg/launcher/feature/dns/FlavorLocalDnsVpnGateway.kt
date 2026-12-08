package io.pureg.launcher.feature.dns

import android.content.Context
import android.content.Intent
import android.net.VpnService
import kotlinx.coroutines.flow.StateFlow

/**
 * Implementação exclusiva do flavor `github`: encapsula o `PureGLocalDnsVpnService` (`BIND_VPN_SERVICE`).
 */
class FlavorLocalDnsVpnGateway : LocalDnsVpnGateway {
    override val isSupported: Boolean = true
    override val isRunning: StateFlow<Boolean> = PureGLocalDnsVpnService.isRunning
    override val activeHostname: StateFlow<String?> = PureGLocalDnsVpnService.activeHostname

    override fun prepareConsentIntent(context: Context): Intent? = VpnService.prepare(context)

    override fun start(context: Context, hostname: String) {
        PureGLocalDnsVpnService.start(context, hostname)
    }

    override fun stop(context: Context) {
        PureGLocalDnsVpnService.stop(context)
    }
}

fun createFlavorLocalDnsVpnGateway(): LocalDnsVpnGateway = FlavorLocalDnsVpnGateway()
