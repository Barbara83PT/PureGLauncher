package io.pureg.launcher.feature.dns

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Implementação inativa para o flavor `playStore`: não declara nem referencia `VpnService`
 * ou `BIND_VPN_SERVICE`, cumprindo integralmente a política da Google Play Store.
 */
class FlavorLocalDnsVpnGateway : LocalDnsVpnGateway {
    private val runningFlow = MutableStateFlow(false)
    private val hostnameFlow = MutableStateFlow<String?>(null)

    override val isSupported: Boolean = false
    override val isRunning: StateFlow<Boolean> = runningFlow.asStateFlow()
    override val activeHostname: StateFlow<String?> = hostnameFlow.asStateFlow()

    override fun prepareConsentIntent(context: Context): Intent? = null

    override fun start(context: Context, hostname: String) = Unit

    override fun stop(context: Context) = Unit
}

fun createFlavorLocalDnsVpnGateway(): LocalDnsVpnGateway = FlavorLocalDnsVpnGateway()
