package io.pureg.launcher.feature.wallpaper.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.pureg.launcher.PureGApplication
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Sincronização periódica em segundo plano (15 min, mínimo suportado pelo WorkManager)
 * para atualizar previsão Open-Meteo e packs sazonais.
 */
class WeatherSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? PureGApplication ?: return Result.failure()
        val container = app.container
        val prefs = container.preferencesRepository.preferences.first()
        if (!prefs.dynamicWallpaperEnabled) {
            cancelPeriodic(applicationContext)
            return Result.success()
        }
        if (prefs.weatherCity.isBlank()) {
            // Sem cidade guardada: mantém estado limpo sem tentar deteção automática.
            return Result.success()
        }

        val ok = container.dynamicWallpaperRepository.syncNow()
        return when {
            ok -> Result.success()
            runAttemptCount < 3 -> Result.retry()
            else -> Result.failure()
        }
    }

    companion object {
        const val UNIQUE_WORK_NAME = "pureg_wallpaper_weather_sync"

        fun syncScheduling(context: Context, dynamicWallpaperEnabled: Boolean) {
            if (dynamicWallpaperEnabled) {
                schedulePeriodic(context)
            } else {
                cancelPeriodic(context)
            }
        }

        fun schedulePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<WeatherSyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
            )
        }

        fun cancelPeriodic(context: Context) {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
