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
}
