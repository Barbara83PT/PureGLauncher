package io.pureg.launcher.feature.dns

import java.util.Locale

/**
 * Validação pura e normalização de servidores DNS Privado (DNS-over-TLS).
 */
object PrivateDnsValidator {

    const val CLOUDFLARE_PRIVATE_DNS_HOST = "one.one.one.one"
    const val GOOGLE_PRIVATE_DNS_HOST = "dns.google"
    const val QUAD9_PRIVATE_DNS_HOST = "dns.quad9.net"

    private val LABEL_REGEX = Regex("^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$")
    private val TLD_REGEX = Regex("^[a-z]{2,63}$")

    fun normalizeHostname(raw: String): String {
        var cleaned = raw.trim().lowercase(Locale.ROOT)
        for (prefix in listOf("tls://", "https://", "http://")) {
            if (cleaned.startsWith(prefix)) {
                cleaned = cleaned.removePrefix(prefix)
            }
        }
        val slashIndex = cleaned.indexOf('/')
        if (slashIndex >= 0) {
            cleaned = cleaned.substring(0, slashIndex)
        }
        val portIndex = cleaned.indexOf(':')
        if (portIndex >= 0) {
            cleaned = cleaned.substring(0, portIndex)
        }
        return cleaned.trimEnd('.')
    }

    fun isValidHostname(hostname: String): Boolean {
        val normalized = normalizeHostname(hostname)
        if (normalized.length !in 3..253) return false
        if (normalized.any { it.isWhitespace() }) return false
        val labels = normalized.split('.')
        if (labels.size < 2) return false
        if (labels.any { !LABEL_REGEX.matches(it) }) return false
        val tld = labels.last()
        return TLD_REGEX.matches(tld)
    }

    fun resolveTargetHostname(mode: PrivateDnsMode, customHost: String): String? {
        return when (mode) {
            PrivateDnsMode.OFF -> null
            PrivateDnsMode.ADGUARD_DEFAULT -> DEFAULT_PRIVATE_DNS_HOST
            PrivateDnsMode.CLOUDFLARE -> CLOUDFLARE_PRIVATE_DNS_HOST
            PrivateDnsMode.GOOGLE -> GOOGLE_PRIVATE_DNS_HOST
            PrivateDnsMode.QUAD9 -> QUAD9_PRIVATE_DNS_HOST
            PrivateDnsMode.CUSTOM -> {
                val normalized = normalizeHostname(customHost)
                normalized.takeIf { isValidHostname(it) }
            }
        }
    }

    fun buildAdbGrantCommand(packageName: String): String {
        return "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"
    }
}
