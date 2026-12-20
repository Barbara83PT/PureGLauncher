package io.pureg.launcher.feature.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Throttle da verificação automática de atualizações: primeira verificação,
 * janela persistida entre sessões e proteção contra relógio atrasado.
 */
class UpdateCheckThrottleTest {

    private val hour = 3_600_000L
    private val interval = UpdateCheckThrottle.AUTO_CHECK_INTERVAL_MILLIS

    @Test
    fun `janela por omissao e de 24 horas`() {
        assertEquals(24L * 60L * 60L * 1000L, interval)
    }

    @Test
    fun `primeira verificacao nunca verificou corre sempre`() {
        val now = 1_000_000L
        assertTrue(UpdateCheckThrottle.shouldRunCheck(lastCheckMillis = 0L, nowMillis = now, intervalMillis = interval))
        assertTrue(UpdateCheckThrottle.shouldRunCheck(lastCheckMillis = -1L, nowMillis = now, intervalMillis = interval))
    }

    @Test
    fun `dentro da janela nao corre de novo`() {
        val now = 10_000_000_000L
        assertFalse(UpdateCheckThrottle.shouldRunCheck(lastCheckMillis = now - 12 * hour, nowMillis = now, intervalMillis = interval))
        assertFalse(UpdateCheckThrottle.shouldRunCheck(lastCheckMillis = now - interval + 1L, nowMillis = now, intervalMillis = interval))
        assertFalse(UpdateCheckThrottle.shouldRunCheck(lastCheckMillis = now, nowMillis = now, intervalMillis = interval))
    }

    @Test
    fun `apos a janela completa corre de novo`() {
        val now = 10_000_000_000L
        assertTrue(UpdateCheckThrottle.shouldRunCheck(lastCheckMillis = now - interval, nowMillis = now, intervalMillis = interval))
        assertTrue(UpdateCheckThrottle.shouldRunCheck(lastCheckMillis = now - interval - 1L, nowMillis = now, intervalMillis = interval))
    }

    @Test
    fun `timestamp no futuro relógio atrasado nao repõe a verificação`() {
        val now = 10_000_000_000L
        assertFalse(UpdateCheckThrottle.shouldRunCheck(lastCheckMillis = now + hour, nowMillis = now, intervalMillis = interval))
    }

    @Test
    fun `intervalo invalido corre sempre e 12 horas configuravel`() {
        val now = 10_000_000_000L
        assertTrue(UpdateCheckThrottle.shouldRunCheck(lastCheckMillis = now, nowMillis = now, intervalMillis = 0L))
        assertTrue(UpdateCheckThrottle.shouldRunCheck(lastCheckMillis = now, nowMillis = now, intervalMillis = -5L))

        assertFalse(UpdateCheckThrottle.shouldRunCheck(lastCheckMillis = now - 12 * hour + 1L, nowMillis = now, intervalMillis = 12 * hour))
        assertTrue(UpdateCheckThrottle.shouldRunCheck(lastCheckMillis = now - 12 * hour, nowMillis = now, intervalMillis = 12 * hour))
    }
}
