package io.pureg.launcher.feature.dns

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import io.pureg.launcher.R

const val DEFAULT_PRIVATE_DNS_HOST = "dns.adguard-dns.com"

enum class PrivateDnsMode {
    OFF,
    ADGUARD_DEFAULT,
    CLOUDFLARE,
    GOOGLE,
    QUAD9,
    CUSTOM,
}

/**
 * Mapeia [PrivateDnsMode] para o respetivo recurso de string localizado (nunca expõe o nome cru do enum na UI).
 */
object PrivateDnsLabels {
    @StringRes
    fun modeLabelRes(mode: PrivateDnsMode): Int = when (mode) {
        PrivateDnsMode.OFF -> R.string.dns_preset_automatic
        PrivateDnsMode.ADGUARD_DEFAULT -> R.string.dns_preset_adguard
        PrivateDnsMode.CLOUDFLARE -> R.string.dns_preset_cloudflare
        PrivateDnsMode.GOOGLE -> R.string.dns_preset_google
        PrivateDnsMode.QUAD9 -> R.string.dns_preset_quad9
        PrivateDnsMode.CUSTOM -> R.string.dns_preset_custom
    }

    /** Nome do preset quando o hostname ativo corresponde a um dos servidores conhecidos. */
    @StringRes
    fun labelResForHostname(hostname: String?): Int? = when (hostname?.trim()?.lowercase(java.util.Locale.ROOT)) {
        "dns.adguard-dns.com" -> R.string.dns_preset_adguard
        "one.one.one.one", "1dot1dot1dot1.cloudflare-dns.com" -> R.string.dns_preset_cloudflare
        "dns.google" -> R.string.dns_preset_google
        "dns.quad9.net" -> R.string.dns_preset_quad9
        else -> null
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
