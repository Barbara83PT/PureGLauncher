package io.pureg.launcher.feature.updater

import android.content.Context
import android.content.Intent
import io.pureg.launcher.MainActivity

/**
 * Abstração simples de persistência para testar [PostUpdateRelaunchStore] na JVM sem Android.
 */
internal interface PostUpdateRelaunchStorage {
    fun readTimestampMs(): Long
    fun writeTimestampMsSync(timestampMs: Long)
    fun clearSync()
}

/**
 * Coordena o registo e consumo atómico do pedido de reabertura automática da PureG Launcher
 * imediatamente após uma auto-atualização via `PackageInstaller`, evitando ficar preso no
 * launcher de origem (ex.: LauncherX) após o processo ser substituído.
 */
object PostUpdateRelaunchStore {
    private const val PREFS_NAME = "pureg_post_update_relaunch"
    private const val KEY_PENDING_RELAUNCH_MS = "pending_self_update_relaunch_ms"
    internal const val MAX_RELAUNCH_WINDOW_MS = 120_000L

    private fun androidStorage(context: Context): PostUpdateRelaunchStorage {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return object : PostUpdateRelaunchStorage {
            override fun readTimestampMs(): Long = prefs.getLong(KEY_PENDING_RELAUNCH_MS, 0L)
            override fun writeTimestampMsSync(timestampMs: Long) {
                prefs.edit().putLong(KEY_PENDING_RELAUNCH_MS, timestampMs).commit()
            }
            override fun clearSync() {
                prefs.edit().remove(KEY_PENDING_RELAUNCH_MS).commit()
            }
        }
    }

    @Synchronized
    fun markPending(
        context: Context,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        markPending(androidStorage(context), nowMs)
    }

    @Synchronized
    internal fun markPending(
        storage: PostUpdateRelaunchStorage,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        runCatching { storage.writeTimestampMsSync(nowMs) }
    }

    @Synchronized
    fun clearPending(context: Context) {
        clearPending(androidStorage(context))
    }

    @Synchronized
    internal fun clearPending(storage: PostUpdateRelaunchStorage) {
        runCatching { storage.clearSync() }
    }

    @Synchronized
    internal fun consumePendingIfValid(
        storage: PostUpdateRelaunchStorage,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean {
        val savedMs = runCatching { storage.readTimestampMs() }.getOrDefault(0L)
        if (savedMs <= 0L) return false
        runCatching { storage.clearSync() }
        return isTimestampWithinWindow(savedMs, nowMs)
    }

    internal fun isTimestampWithinWindow(savedMs: Long, nowMs: Long): Boolean {
        if (savedMs <= 0L) return false
        val ageMs = nowMs - savedMs
        return ageMs in 0L until MAX_RELAUNCH_WINDOW_MS
    }

    fun tryRelaunchIfPending(
        context: Context,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean {
        val shouldRelaunch = consumePendingIfValid(androidStorage(context), nowMs)
        if (!shouldRelaunch) return false
        val appContext = context.applicationContext
        val launchIntent = Intent(appContext, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_HOME)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
        }
        return runCatching {
            appContext.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }
}
