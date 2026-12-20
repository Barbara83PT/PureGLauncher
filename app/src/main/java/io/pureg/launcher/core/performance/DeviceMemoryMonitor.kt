package io.pureg.launcher.core.performance

import android.app.ActivityManager
import android.content.Context

/**
 * Lê os indicadores reais de RAM disponível e o sinalizador de dispositivo com pouca RAM do sistema.
 */
class DeviceMemoryMonitor(context: Context) {
    private val appContext = context.applicationContext

    fun readSnapshot(): MemorySnapshot {
        val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return MemorySnapshot(isSystemLowRam = false, totalRamBytes = 0L)

        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memoryInfo)
        return MemorySnapshot(
            isSystemLowRam = activityManager.isLowRamDevice,
            totalRamBytes = memoryInfo.totalMem.coerceAtLeast(0L),
        )
    }

    fun buildProfile(forceUltraLight: Boolean): DeviceMemoryProfile {
        val snapshot = readSnapshot()
        return DeviceMemoryProfile.evaluate(
            isSystemLowRam = snapshot.isSystemLowRam,
            totalRamBytes = snapshot.totalRamBytes,
            forceUltraLight = forceUltraLight,
        )
    }

    data class MemorySnapshot(
        val isSystemLowRam: Boolean,
        val totalRamBytes: Long,
    )
}
