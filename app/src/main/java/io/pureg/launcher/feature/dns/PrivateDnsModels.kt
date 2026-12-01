package io.pureg.launcher.feature.dns

import androidx.compose.runtime.Immutable

const val DEFAULT_PRIVATE_DNS_HOST = "dns.adguard-dns.com"

enum class PrivateDnsMode {
    OFF,
    ADGUARD_DEFAULT,
    CUSTOM,
}

@Immutable
data class PrivateDnsState(
    val configuredMode: PrivateDnsMode = PrivateDnsMode.ADGUARD_DEFAULT,
    val customHostname: String = "",
    val effectiveHostname: String? = DEFAULT_PRIVATE_DNS_HOST,
    val hasWriteSecureSettings: Boolean = false,
    val systemMode: String? = null,
    val systemSpecifier: String? = null,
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
