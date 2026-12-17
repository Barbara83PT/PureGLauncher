package io.pureg.launcher.feature.dns

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivateDnsValidatorTest {

    @Test
    fun `normalizeHostname limpa esquemas portas barras e espacos`() {
        assertEquals(
            "dns.adguard-dns.com",
            PrivateDnsValidator.normalizeHostname("  TLS://DNS.AdGuard-DNS.com:853/dns-query  "),
        )
        assertEquals(
            "one.one.one.one",
            PrivateDnsValidator.normalizeHostname("https://one.one.one.one/"),
        )
    }

    @Test
    fun `isValidHostname aceita FQDNs validos e rejeita entradas malformadas`() {
        assertTrue(PrivateDnsValidator.isValidHostname("dns.adguard-dns.com"))
        assertTrue(PrivateDnsValidator.isValidHostname("one.one.one.one"))
        assertTrue(PrivateDnsValidator.isValidHostname("dns.quad9.net"))

        assertFalse(PrivateDnsValidator.isValidHostname(""))
        assertFalse(PrivateDnsValidator.isValidHostname("localhost"))
        assertFalse(PrivateDnsValidator.isValidHostname("-bad.example.com"))
        assertFalse(PrivateDnsValidator.isValidHostname("dns.example.com;rm -rf /"))
        assertFalse(PrivateDnsValidator.isValidHostname("192.0.2.10"))
    }

    @Test
    fun `resolveTargetHostname e buildAdbGrantCommand funcionam para todos os modos`() {
        assertEquals(
            "dns.adguard-dns.com",
            PrivateDnsValidator.resolveTargetHostname(PrivateDnsMode.ADGUARD_DEFAULT, ""),
        )
        assertNull(PrivateDnsValidator.resolveTargetHostname(PrivateDnsMode.OFF, "dns.adguard-dns.com"))
        assertEquals(
            "dns.quad9.net",
            PrivateDnsValidator.resolveTargetHostname(PrivateDnsMode.CUSTOM, "DNS.QUAD9.NET"),
        )
        assertEquals(
            "adb shell pm grant io.pureg.launcher android.permission.WRITE_SECURE_SETTINGS",
            PrivateDnsValidator.buildAdbGrantCommand("io.pureg.launcher"),
        )
    }

    @Test
    fun `presets rapidos resolvem os anfitrioes DoT conhecidos`() {
        assertNull(PrivateDnsValidator.resolveTargetHostname(PrivateDnsMode.OFF, ""))
        assertEquals(
            "dns.adguard-dns.com",
            PrivateDnsValidator.resolveTargetHostname(PrivateDnsMode.ADGUARD_DEFAULT, ""),
        )
        assertEquals(
            "one.one.one.one",
            PrivateDnsValidator.resolveTargetHostname(PrivateDnsMode.CLOUDFLARE, ""),
        )
        assertEquals(
            "dns.google",
            PrivateDnsValidator.resolveTargetHostname(PrivateDnsMode.GOOGLE, ""),
        )
        assertEquals(
            "dns.quad9.net",
            PrivateDnsValidator.resolveTargetHostname(PrivateDnsMode.QUAD9, ""),
        )
        assertTrue(PrivateDnsValidator.isValidHostname(PrivateDnsValidator.CLOUDFLARE_PRIVATE_DNS_HOST))
        assertTrue(PrivateDnsValidator.isValidHostname(PrivateDnsValidator.GOOGLE_PRIVATE_DNS_HOST))
        assertTrue(PrivateDnsValidator.isValidHostname(PrivateDnsValidator.QUAD9_PRIVATE_DNS_HOST))
    }

    @Test
    fun `labelResForHostname reconhece os presets e devolve null no desconhecido`() {
        assertEquals(
            io.pureg.launcher.R.string.dns_preset_adguard,
            PrivateDnsLabels.labelResForHostname("DNS.AdGuard-DNS.com"),
        )
        assertEquals(
            io.pureg.launcher.R.string.dns_preset_cloudflare,
            PrivateDnsLabels.labelResForHostname("one.one.one.one"),
        )
        assertEquals(
            io.pureg.launcher.R.string.dns_preset_google,
            PrivateDnsLabels.labelResForHostname("dns.google"),
        )
        assertEquals(
            io.pureg.launcher.R.string.dns_preset_quad9,
            PrivateDnsLabels.labelResForHostname("dns.quad9.net"),
        )
        assertNull(PrivateDnsLabels.labelResForHostname("dns.example.org"))
        assertNull(PrivateDnsLabels.labelResForHostname(null))
    }
}
