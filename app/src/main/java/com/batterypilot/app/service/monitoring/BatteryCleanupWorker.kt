package com.batterypilot.app.service.monitoring

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.batterypilot.app.BatteryPilotApp
import kotlinx.coroutines.flow.first

/**
 * Deferred WorkManager task run only once every 24 hours (when charging or idle-friendly)
 * to prune expired history rows and keep Room database small and fast.
 */
class BatteryCleanupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? BatteryPilotApp ?: return Result.success()
        return runCatching {
            val prefs = app.container.preferencesRepository.preferences.first()
            app.container.batteryRepository.pruneOldRecords(prefs.historyRetentionDays)
            Result.success()
        }.getOrElse { Result.retry() }
    }
}
