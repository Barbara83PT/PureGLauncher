package io.pureg.launcher.feature.widgets

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.Build
import android.os.PowerManager
import android.os.StatFs
import java.io.File
import java.util.Locale
import kotlin.math.roundToLong

/** Tipo de ligação ativa mostrado no widget «Sistema & Rede». */
enum class SystemNetworkType { ETHERNET, WIFI }

/** Estado térmico nativo usado como fallback quando o SELinux bloqueia `cpufreq`. */
enum class CpuThermalState { NORMAL, WARM, HOT, CRITICAL }

/**
 * Telemetria em tempo real do widget «Sistema & Rede»: RAM + Armazenamento (fração
 * `0f..1f`), CPU em tempo real (com fallback térmico) e velocidade da rede (`↓/↑`).
 *
 * 100% compatível com Android 11–15 e Play Store: zero `adb shell`, zero permissões
 * perigosas — apenas `ActivityManager`, `StatFs`, `TrafficStats`, `ConnectivityManager`
 * e leitura tolerante de `/sys` (tudo embrulhado em `runCatching`, nunca lança).
 */
data class SystemTelemetrySnapshot(
    val ramUsedGb: Float = 0f,
    val ramTotalGb: Float = 0f,
    val ramFraction: Float = 0f,
    val storageUsedGb: Float = 0f,
    val storageTotalGb: Float = 0f,
    val storageFraction: Float = 0f,
    /** Percentagem média dos núcleos (`0f..100f`) ou `null` quando indisponível. */
    val cpuPercent: Float? = null,
    /** Preenchido apenas quando [cpuPercent] é `null` (fallback térmico nativo). */
    val cpuThermal: CpuThermalState? = null,
    val downloadBytesPerSecond: Long? = null,
    val uploadBytesPerSecond: Long? = null,
    val networkType: SystemNetworkType? = null,
)

/** Cálculos puros (testáveis em JVM) da telemetria do widget «Sistema & Rede». */
object SystemTelemetryCalculator {

    /** `TrafficStats.UNSUPPORTED` (`-1`): contadores indisponíveis no kernel/dispositivo. */
    const val TRAFFIC_UNSUPPORTED: Long = -1L

    /**
     * Velocidade em bytes/segundo a partir de dois contadores cumulativos e do
     * intervalo decorrido. Devolve `null` quando a amostra anterior é indisponível
     * ([TRAFFIC_UNSUPPORTED] ou negativo), o intervalo é inválido ou o contador
     * reiniciou (valor atual abaixo do anterior).
     */
    fun networkBytesPerSecond(previousBytes: Long?, currentBytes: Long, intervalMillis: Long): Long? {
        if (previousBytes == null || previousBytes < 0L || currentBytes < 0L) return null
        if (intervalMillis <= 0L) return null
        if (currentBytes < previousBytes) return null
        return ((currentBytes - previousBytes) * 1000.0 / intervalMillis).roundToLong()
    }

    /**
     * Formatação limpa de velocidade: `B/s` abaixo de 1 KB, `KB/s` inteiro entre
     * 1 KB e 1 MB e `MB/s` com 1 decimal acima (`↓ 12.4 MB/s · ↑ 420 KB/s`).
     * Amostras indisponíveis ficam como `--` (nunca `0 B/s` falso).
     */
    fun formatRate(bytesPerSecond: Long?): String {
        if (bytesPerSecond == null || bytesPerSecond < 0L) return "--"
        if (bytesPerSecond < 1024L) return "$bytesPerSecond B/s"
        val kbPerSecond = bytesPerSecond / 1024.0
        if (kbPerSecond < 1024.0) return "${kbPerSecond.roundToLong()} KB/s"
        val mbPerSecond = kbPerSecond / 1024.0
        return String.format(Locale.US, "%.1f MB/s", mbPerSecond)
    }

    /**
     * Percentagem média dos núcleos: `scaling_cur_freq` vs `cpuinfo_max_freq`
     * (valores acima do máximo são limitados, não descartados). Devolve `null`
     * sem dados válidos — nunca `0f` falso.
     */
    fun cpuPercent(currentFrequenciesHz: List<Long>, maxFrequencyHz: Long): Float? {
        if (maxFrequencyHz <= 0L) return null
        val valid = currentFrequenciesHz.filter { it >= 0L }
        if (valid.isEmpty()) return null
        val average = valid
            .map { it.toFloat().coerceAtMost(maxFrequencyHz.toFloat()) / maxFrequencyHz }
            .average()
        return (average * 100.0).coerceIn(0.0, 100.0).toFloat()
    }

    /**
     * Mapeia `PowerManager.getCurrentThermalStatus()` para o fallback térmico:
     * `NONE/UNAVAILABLE → Normal`, `LIGHT → Morno`, `MODERATE/SEVERE → Quente`,
     * `CRITICAL/SHUTDOWN → Crítico`.
     */
    fun thermalStateFromStatus(thermalStatus: Int): CpuThermalState = when {
        thermalStatus <= 0 -> CpuThermalState.NORMAL
        thermalStatus == 1 -> CpuThermalState.WARM
        thermalStatus <= 3 -> CpuThermalState.HOT
        else -> CpuThermalState.CRITICAL
    }
}

/**
 * Amostrador de telemetria mantendo os contadores cumulativos de tráfego entre
 * chamadas (o delta é calculado contra a amostra anterior). Corre apenas enquanto
 * o `WidgetsScreen` está composto (`LaunchedEffect`): `1500ms` normal, `4000ms`
 * no Modo Ultra-Leve.
 */
class SystemTelemetryMonitor(private val context: Context) {

    private var previousRxBytes: Long? = null
    private var previousTxBytes: Long? = null
    private var previousSampleMillis = 0L

    fun sample(nowMillis: Long = System.currentTimeMillis()): SystemTelemetrySnapshot {
        val intervalMillis = if (previousSampleMillis > 0L && nowMillis > previousSampleMillis) {
            nowMillis - previousSampleMillis
        } else {
            0L
        }
        val rxBytes = runCatching {
            TrafficStats.getTotalRxBytes()
        }.getOrDefault(SystemTelemetryCalculator.TRAFFIC_UNSUPPORTED)
        val txBytes = runCatching {
            TrafficStats.getTotalTxBytes()
        }.getOrDefault(SystemTelemetryCalculator.TRAFFIC_UNSUPPORTED)
        val download = SystemTelemetryCalculator.networkBytesPerSecond(previousRxBytes, rxBytes, intervalMillis)
        val upload = SystemTelemetryCalculator.networkBytesPerSecond(previousTxBytes, txBytes, intervalMillis)
        previousRxBytes = rxBytes.takeIf { it >= 0L }
        previousTxBytes = txBytes.takeIf { it >= 0L }
        previousSampleMillis = nowMillis

        val ram = readRam()
        val storage = readStorage()
        val cpuPercent = readCpuPercent()
        return SystemTelemetrySnapshot(
            ramUsedGb = ram.usedGb,
            ramTotalGb = ram.totalGb,
            ramFraction = ram.fraction,
            storageUsedGb = storage.usedGb,
            storageTotalGb = storage.totalGb,
            storageFraction = storage.fraction,
            cpuPercent = cpuPercent,
            cpuThermal = if (cpuPercent == null) readThermalState() else null,
            downloadBytesPerSecond = download,
            uploadBytesPerSecond = upload,
            networkType = readNetworkType(),
        )
    }

    private fun readRam(): ResourceUsageStatus = runCatching {
        val activityManager = context.getSystemService(ActivityManager::class.java)
        val info = ActivityManager.MemoryInfo().also { activityManager?.getMemoryInfo(it) }
        val totalBytes = info.totalMem.coerceAtLeast(0L)
        val usedBytes = (info.totalMem - info.availMem).coerceAtLeast(0L)
        ResourceUsageStatus(
            usedGb = bytesToGb(usedBytes),
            totalGb = bytesToGb(totalBytes),
            fraction = fractionOf(usedBytes, totalBytes),
        )
    }.getOrDefault(ResourceUsageStatus())

    private fun readStorage(): ResourceUsageStatus = runCatching {
        val stat = StatFs(context.filesDir?.absolutePath ?: "/data")
        val totalBytes = stat.blockCountLong * stat.blockSizeLong
        val freeBytes = stat.availableBlocksLong * stat.blockSizeLong
        val usedBytes = (totalBytes - freeBytes).coerceAtLeast(0L)
        ResourceUsageStatus(
            usedGb = bytesToGb(usedBytes),
            totalGb = bytesToGb(totalBytes),
            fraction = fractionOf(usedBytes, totalBytes),
        )
    }.getOrDefault(ResourceUsageStatus())

    /** Média percentual dos núcleos via sysfs; `null` se o SELinux bloquear ou devolver vazio. */
    private fun readCpuPercent(): Float? {
        val cpuRoot = File("/sys/devices/system/cpu")
        val coreDirs = runCatching {
            cpuRoot.listFiles()
                ?.filter { dir ->
                    val name = dir.name
                    name.startsWith("cpu") && name.length > 3 && name.drop(3).all { it.isDigit() } &&
                        File(dir, "cpufreq").isDirectory
                }
                ?.take(CPU_CORE_LIMIT)
                .orEmpty()
        }.getOrDefault(emptyList())
        if (coreDirs.isEmpty()) return null

        val globalMaxHz = readSysLong(File(cpuRoot, "cpu0/cpufreq/cpuinfo_max_freq"))
        var percentSum = 0f
        var counted = 0
        for (dir in coreDirs) {
            val currentHz = readSysLong(File(dir, "cpufreq/scaling_cur_freq")) ?: continue
            val maxHz = readSysLong(File(dir, "cpufreq/cpuinfo_max_freq")) ?: globalMaxHz ?: continue
            val percent = SystemTelemetryCalculator.cpuPercent(listOf(currentHz), maxHz) ?: continue
            percentSum += percent
            counted++
        }
        if (counted == 0) return null
        return (percentSum / counted).coerceIn(0f, 100f)
    }

    /** Fallback térmico nativo (`PowerManager.getCurrentThermalStatus()`). */
    private fun readThermalState(): CpuThermalState? = runCatching {
        val powerManager = context.getSystemService(PowerManager::class.java) ?: return@runCatching null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            SystemTelemetryCalculator.thermalStateFromStatus(powerManager.currentThermalStatus)
        } else {
            null
        }
    }.getOrNull()

    private fun readNetworkType(): SystemNetworkType? = runCatching {
        val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return@runCatching null
        val network = connectivity.activeNetwork ?: return@runCatching null
        val capabilities = connectivity.getNetworkCapabilities(network) ?: return@runCatching null
        when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> SystemNetworkType.ETHERNET
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> SystemNetworkType.WIFI
            else -> null
        }
    }.getOrNull()

    private fun readSysLong(file: File): Long? = runCatching {
        file.reader().use { reader -> reader.readText().trim().toLongOrNull() }
    }.getOrNull()

    private fun bytesToGb(bytes: Long): Float = (bytes / GB_IN_BYTES).toFloat()

    private fun fractionOf(usedBytes: Long, totalBytes: Long): Float =
        if (totalBytes > 0L) (usedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f) else 0f

    private data class ResourceUsageStatus(
        val usedGb: Float = 0f,
        val totalGb: Float = 0f,
        val fraction: Float = 0f,
    )

    private companion object {
        const val GB_IN_BYTES = 1_073_741_824.0
        const val CPU_CORE_LIMIT = 32
    }
}
