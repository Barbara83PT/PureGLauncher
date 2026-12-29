package io.pureg.launcher.feature.updater

import android.content.Context

/**
 * Snapshot persistido do histórico pós-OTA e de eventual atualização iniciada.
 */
data class UpdateHistorySnapshot(
    val pendingFromVersion: String? = null,
    val pendingFromVersionCode: Int = 0,
    val pendingToVersion: String? = null,
    val pendingToVersionCode: Int = 0,
    val pendingStartedAtEpochMs: Long = 0L,
    val lastUpdatedFromVersion: String? = null,
    val lastUpdatedToVersion: String? = null,
    val lastUpdatedAtEpochMs: Long = 0L,
    val postUpdateAcknowledged: Boolean = true,
) {
    val shouldShowPostUpdateConfirmation: Boolean
        get() = !postUpdateAcknowledged &&
            UpdaterVersionSummaryPolicy.isDistinctVersionTransition(
                fromVersion = lastUpdatedFromVersion,
                toVersion = lastUpdatedToVersion,
            ) &&
            lastUpdatedAtEpochMs > 0L
}

/**
 * Abstração de persistência para permitir testes unitários JVM sem Android.
 */
internal interface UpdateHistoryStorage {
    fun read(): UpdateHistorySnapshot
    fun writeSync(snapshot: UpdateHistorySnapshot)
}

/**
 * Persiste a versão alvo antes de lançar o instalador do sistema e deteta a subida real
 * de `versionCode` no arranque seguinte para apresentar «Atualizado de vA para vX».
 */
class UpdateHistoryStore internal constructor(
    private val storage: UpdateHistoryStorage,
) {
    constructor(context: Context) : this(androidStorage(context))

    @Synchronized
    fun readSnapshot(): UpdateHistorySnapshot =
        runCatching { storage.read() }.getOrDefault(UpdateHistorySnapshot())

    @Synchronized
    fun recordInstallStarted(
        fromVersionName: String,
        fromVersionCode: Int,
        toVersionName: String,
        toVersionCode: Int,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): UpdateHistorySnapshot {
        val current = readSnapshot()
        val updated = current.copy(
            pendingFromVersion = fromVersionName.trim().ifEmpty { null },
            pendingFromVersionCode = fromVersionCode.coerceAtLeast(0),
            pendingToVersion = toVersionName.trim().ifEmpty { null },
            pendingToVersionCode = toVersionCode.coerceAtLeast(0),
            pendingStartedAtEpochMs = nowEpochMs,
        )
        runCatching { storage.writeSync(updated) }
        return updated
    }

    @Synchronized
    fun clearPendingInstall(): UpdateHistorySnapshot {
        val current = readSnapshot()
        if (current.pendingFromVersion == null && current.pendingToVersion == null) {
            return current
        }
        val updated = current.copy(
            pendingFromVersion = null,
            pendingFromVersionCode = 0,
            pendingToVersion = null,
            pendingToVersionCode = 0,
            pendingStartedAtEpochMs = 0L,
        )
        runCatching { storage.writeSync(updated) }
        return updated
    }

    /**
     * Promove a instalação pendente para o histórico concluído quando `currentVersionCode`
     * é estritamente superior ao `pendingFromVersionCode` guardado antes da instalação.
     */
    @Synchronized
    fun detectPostUpdateOnStartup(
        currentVersionName: String,
        currentVersionCode: Int,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): UpdateHistorySnapshot {
        val current = readSnapshot()
        val pendingFromVersion = current.pendingFromVersion
        val pendingFromCode = current.pendingFromVersionCode
        if (pendingFromVersion.isNullOrBlank() || pendingFromCode <= 0) {
            return current
        }
        if (currentVersionCode > pendingFromCode) {
            val resolvedToVersion = currentVersionName.trim()
                .ifEmpty { current.pendingToVersion.orEmpty() }
            val updated = UpdateHistorySnapshot(
                pendingFromVersion = null,
                pendingFromVersionCode = 0,
                pendingToVersion = null,
                pendingToVersionCode = 0,
                pendingStartedAtEpochMs = 0L,
                lastUpdatedFromVersion = pendingFromVersion,
                lastUpdatedToVersion = resolvedToVersion.ifEmpty { null },
                lastUpdatedAtEpochMs = nowEpochMs,
                postUpdateAcknowledged = false,
            )
            runCatching { storage.writeSync(updated) }
            return updated
        }
        return current
    }

    /**
     * Regista sucesso direto devolvido por `PackageInstaller.Session`.
     */
    @Synchronized
    fun recordInstallSuccess(
        fromVersionName: String,
        toVersionName: String,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): UpdateHistorySnapshot {
        val cleanFrom = fromVersionName.trim()
        val cleanTo = toVersionName.trim()
        if (cleanFrom.isEmpty() || cleanTo.isEmpty()) {
            return clearPendingInstall()
        }
        val updated = UpdateHistorySnapshot(
            pendingFromVersion = null,
            pendingFromVersionCode = 0,
            pendingToVersion = null,
            pendingToVersionCode = 0,
            pendingStartedAtEpochMs = 0L,
            lastUpdatedFromVersion = cleanFrom,
            lastUpdatedToVersion = cleanTo,
            lastUpdatedAtEpochMs = nowEpochMs,
            postUpdateAcknowledged = false,
        )
        runCatching { storage.writeSync(updated) }
        return updated
    }

    @Synchronized
    fun acknowledgePostUpdateConfirmation(): UpdateHistorySnapshot {
        val current = readSnapshot()
        if (current.postUpdateAcknowledged) return current
        val updated = current.copy(postUpdateAcknowledged = true)
        runCatching { storage.writeSync(updated) }
        return updated
    }

    companion object {
        private const val PREFS_NAME = "pureg_update_history"
        private const val KEY_PENDING_FROM_VERSION = "pending_from_version"
        private const val KEY_PENDING_FROM_VERSION_CODE = "pending_from_version_code"
        private const val KEY_PENDING_TO_VERSION = "pending_to_version"
        private const val KEY_PENDING_TO_VERSION_CODE = "pending_to_version_code"
        private const val KEY_PENDING_STARTED_AT_MS = "pending_started_at_epoch_ms"
        private const val KEY_LAST_FROM_VERSION = "last_updated_from_version"
        private const val KEY_LAST_TO_VERSION = "last_updated_to_version"
        private const val KEY_LAST_AT_MS = "last_updated_at_epoch_ms"
        private const val KEY_POST_UPDATE_ACK = "post_update_acknowledged"

        private fun androidStorage(context: Context): UpdateHistoryStorage {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return object : UpdateHistoryStorage {
                override fun read(): UpdateHistorySnapshot = UpdateHistorySnapshot(
                    pendingFromVersion = prefs.getString(KEY_PENDING_FROM_VERSION, null)?.takeIf { it.isNotBlank() },
                    pendingFromVersionCode = prefs.getInt(KEY_PENDING_FROM_VERSION_CODE, 0),
                    pendingToVersion = prefs.getString(KEY_PENDING_TO_VERSION, null)?.takeIf { it.isNotBlank() },
                    pendingToVersionCode = prefs.getInt(KEY_PENDING_TO_VERSION_CODE, 0),
                    pendingStartedAtEpochMs = prefs.getLong(KEY_PENDING_STARTED_AT_MS, 0L),
                    lastUpdatedFromVersion = prefs.getString(KEY_LAST_FROM_VERSION, null)?.takeIf { it.isNotBlank() },
                    lastUpdatedToVersion = prefs.getString(KEY_LAST_TO_VERSION, null)?.takeIf { it.isNotBlank() },
                    lastUpdatedAtEpochMs = prefs.getLong(KEY_LAST_AT_MS, 0L),
                    postUpdateAcknowledged = prefs.getBoolean(KEY_POST_UPDATE_ACK, true),
                )

                override fun writeSync(snapshot: UpdateHistorySnapshot) {
                    prefs.edit()
                        .putString(KEY_PENDING_FROM_VERSION, snapshot.pendingFromVersion)
                        .putInt(KEY_PENDING_FROM_VERSION_CODE, snapshot.pendingFromVersionCode)
                        .putString(KEY_PENDING_TO_VERSION, snapshot.pendingToVersion)
                        .putInt(KEY_PENDING_TO_VERSION_CODE, snapshot.pendingToVersionCode)
                        .putLong(KEY_PENDING_STARTED_AT_MS, snapshot.pendingStartedAtEpochMs)
                        .putString(KEY_LAST_FROM_VERSION, snapshot.lastUpdatedFromVersion)
                        .putString(KEY_LAST_TO_VERSION, snapshot.lastUpdatedToVersion)
                        .putLong(KEY_LAST_AT_MS, snapshot.lastUpdatedAtEpochMs)
                        .putBoolean(KEY_POST_UPDATE_ACK, snapshot.postUpdateAcknowledged)
                        .commit()
                }
            }
        }
    }
}
