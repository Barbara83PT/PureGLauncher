package io.pureg.launcher.ui.components

import android.app.ActivityManager
import android.content.Context
import android.os.StatFs
import androidx.compose.runtime.Immutable

/**
 * Leitura leve do estado do sistema para o widget de estado no tema Nothing.
 *
 * Feita **uma única vez** ao abrir (sem polling agressivo nem wake locks):
 * memória via [ActivityManager.MemoryInfo] e armazenamento via [StatFs] no próprio
 * `Context`. Devolve valores já em GB para a UI não formatar por frame.
 */
@Immutable
data class SettingsSystemStatus(
    val ramUsedGb: Float = 0f,
    val ramTotalGb: Float = 0f,
    val storageUsedGb: Float = 0f,
    val storageTotalGb: Float = 0f,
)

fun readSettingsSystemStatus(context: Context): SettingsSystemStatus = runCatching {
    val activityManager = context.getSystemService(ActivityManager::class.java)
    val memoryInfo = ActivityManager.MemoryInfo().also { activityManager?.getMemoryInfo(it) }
    val totalBytes = memoryInfo.totalMem
    val usedBytes = (memoryInfo.totalMem - memoryInfo.availMem).coerceAtLeast(0L)

    val stat = StatFs(context.filesDir?.absolutePath ?: "/data")
    val storageTotal = stat.blockCountLong * stat.blockSizeLong
    val storageFree = stat.availableBlocksLong * stat.blockSizeLong
    val storageUsed = (storageTotal - storageFree).coerceAtLeast(0L)

    SettingsSystemStatus(
        ramUsedGb = bytesToGb(usedBytes),
        ramTotalGb = bytesToGb(totalBytes),
        storageUsedGb = bytesToGb(storageUsed),
        storageTotalGb = bytesToGb(storageTotal),
    )
}.getOrDefault(SettingsSystemStatus())

private fun bytesToGb(bytes: Long): Float = (bytes / 1_073_741_824.0).toFloat()
