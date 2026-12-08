package io.pureg.launcher.feature.dns

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import io.pureg.launcher.R

const val DEFAULT_PRIVATE_DNS_HOST = "dns.adguard-dns.com"

enum class PrivateDnsMode {
    OFF,
    ADGUARD_DEFAULT,
    CUSTOM,
}

/**
 * Mapeia [PrivateDnsMode] para o respetivo recurso de string localizado (nunca expõe o nome cru do enum na UI).
 */
object PrivateDnsLabels {
    @StringRes
    fun modeLabelRes(mode: PrivateDnsMode): Int = when (mode) {
        PrivateDnsMode.OFF -> R.string.dns_mode_off
        PrivateDnsMode.ADGUARD_DEFAULT -> R.string.dns_mode_adguard
        PrivateDnsMode.CUSTOM -> R.string.dns_mode_custom
    }
}

@Immutable
data class PrivateDnsState(
    val configuredMode: PrivateDnsMode = PrivateDnsMode.ADGUARD_DEFAULT,
    val customHostname: String = "",
    val effectiveHostname: String? = DEFAULT_PRIVATE_DNS_HOST,
    val hasWriteSecureSettings: Boolean = false,
    val systemMode: String? = null,
    val systemSpecifier: String? = null,
    val isLocalVpnSupported: Boolean = false,
    val isLocalVpnActive: Boolean = false,
    val activeLocalVpnHostname: String? = null,
) {
    val isSystemHostnameActive: Boolean
        get() = systemMode == "hostname" && !systemSpecifier.isNullOrBlank()
}

sealed interface ApplyDnsResult {
    data class AppliedViaSystem(val activeHostname: String?) : ApplyDnsResult
    data object LocalVpnStopped : ApplyDnsResult
    data object PermissionRequired : ApplyDnsResult
    data object InvalidHostname : ApplyDnsResult
    data object Failed : ApplyDnsResult
}
