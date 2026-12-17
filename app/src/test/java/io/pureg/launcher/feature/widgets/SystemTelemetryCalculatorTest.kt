package io.pureg.launcher.feature.widgets

import io.pureg.launcher.feature.widgets.SystemTelemetryCalculator.cpuPercent
import io.pureg.launcher.feature.widgets.SystemTelemetryCalculator.formatRate
import io.pureg.launcher.feature.widgets.SystemTelemetryCalculator.networkBytesPerSecond
import io.pureg.launcher.feature.widgets.SystemTelemetryCalculator.thermalStateFromStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Cálculos puros da telemetria do widget «Sistema & Rede»: velocidade da rede
 * (deltas, `UNSUPPORTED`, contadores reiniciados), formatação `KB/s` vs `MB/s`
 * e fallback térmico da CPU quando o SELinux bloqueia `cpufreq`.
 */
class SystemTelemetryCalculatorTest {

    @Test
    fun `velocidade da rede calcula delta sobre o intervalo`() {
        assertEquals(1000L, networkBytesPerSecond(previousBytes = 1000L, currentBytes = 2500L, intervalMillis = 1500L))
        assertEquals(133L, networkBytesPerSecond(previousBytes = 0L, currentBytes = 200L, intervalMillis = 1500L))
        assertEquals(0L, networkBytesPerSecond(previousBytes = 100L, currentBytes = 100L, intervalMillis = 1500L))
    }

    @Test
    fun `velocidade da rede ignora UNSUPPORTED negativos e intervalos invalidos`() {
        assertNull(networkBytesPerSecond(previousBytes = null, currentBytes = 1000L, intervalMillis = 1500L))
        assertNull(
            networkBytesPerSecond(
                previousBytes = SystemTelemetryCalculator.TRAFFIC_UNSUPPORTED,
                currentBytes = 1000L,
                intervalMillis = 1500L,
            ),
        )
        assertNull(networkBytesPerSecond(previousBytes = 100L, currentBytes = -1L, intervalMillis = 1500L))
        assertNull(networkBytesPerSecond(previousBytes = 100L, currentBytes = 1000L, intervalMillis = 0L))
        assertNull(networkBytesPerSecond(previousBytes = 100L, currentBytes = 1000L, intervalMillis = -5L))
    }

    @Test
    fun `velocidade da rede ignora contador reiniciado`() {
        assertNull(networkBytesPerSecond(previousBytes = 5000L, currentBytes = 100L, intervalMillis = 1500L))
    }

    @Test
    fun `formatacao limpa em B por s KB por s e MB por s`() {
        assertEquals("--", formatRate(null))
        assertEquals("--", formatRate(-1L))
        assertEquals("512 B/s", formatRate(512L))
        assertEquals("1023 B/s", formatRate(1023L))
        assertEquals("1 KB/s", formatRate(1024L))
        assertEquals("420 KB/s", formatRate(430_080L))
        assertEquals("1.0 MB/s", formatRate(1_048_576L))
        assertEquals("12.4 MB/s", formatRate(13_002_342L))
    }

    @Test
    fun `percentagem da CPU e media dos nucleos com limites coerentes`() {
        assertNull(cpuPercent(currentFrequenciesHz = emptyList(), maxFrequencyHz = 2_000_000L))
        assertNull(cpuPercent(currentFrequenciesHz = listOf(1_000_000L), maxFrequencyHz = 0L))
        assertNull(cpuPercent(currentFrequenciesHz = listOf(-1L, -1L), maxFrequencyHz = 2_000_000L))
        assertEquals(50f, cpuPercent(listOf(1_000_000L), 2_000_000L)!!, 0.001f)
        assertEquals(75f, cpuPercent(listOf(1_000_000L, 2_000_000L), 2_000_000L)!!, 0.001f)
        assertEquals(100f, cpuPercent(listOf(3_000_000L), 2_000_000L)!!, 0.001f)
        assertEquals(0f, cpuPercent(listOf(0L, 0L), 2_000_000L)!!, 0.001f)
    }

    @Test
    fun `fallback termico mapeia os estados nativos do PowerManager`() {
        assertEquals(CpuThermalState.NORMAL, thermalStateFromStatus(-1))
        assertEquals(CpuThermalState.NORMAL, thermalStateFromStatus(0))
        assertEquals(CpuThermalState.WARM, thermalStateFromStatus(1))
        assertEquals(CpuThermalState.HOT, thermalStateFromStatus(2))
        assertEquals(CpuThermalState.HOT, thermalStateFromStatus(3))
        assertEquals(CpuThermalState.CRITICAL, thermalStateFromStatus(4))
        assertEquals(CpuThermalState.CRITICAL, thermalStateFromStatus(5))
    }
}
