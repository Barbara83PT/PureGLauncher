package io.pureg.launcher.feature.dns

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Implementação desativada após remoção do DNS Privado.
 */
class FlavorLocalDnsVpnGateway : LocalDnsVpnGateway {
    override val isSupported: Boolean = false
    override val isRunning: StateFlow<Boolean> = MutableStateFlow(false)
    override val activeHostname: StateFlow<String?> = MutableStateFlow(null)

    override fun prepareConsentIntent(context: Context): Intent? = null

    override fun start(context: Context, hostname: String) = Unit

    override fun stop(context: Context) = Unit
}

fun createFlavorLocalDnsVpnGateway(): LocalDnsVpnGateway = FlavorLocalDnsVpnGateway()
