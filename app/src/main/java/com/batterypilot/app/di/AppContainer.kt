package com.batterypilot.app.di

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.batterypilot.app.data.database.BatteryPilotDatabase
import com.batterypilot.app.data.preferences.UserPreferencesDataStore
import com.batterypilot.app.data.repository.BatteryRepositoryImpl
import com.batterypilot.app.data.repository.PreferencesRepositoryImpl
import com.batterypilot.app.data.repository.ReportRepositoryImpl
import com.batterypilot.app.domain.repository.BatteryRepository
import com.batterypilot.app.domain.repository.PreferencesRepository
import com.batterypilot.app.domain.repository.ReportRepository
import com.batterypilot.app.domain.usecase.AnalyzeDrainUseCase
import com.batterypilot.app.domain.usecase.CalculateBatteryHealthUseCase
import com.batterypilot.app.domain.usecase.ComputeTemperatureStatsUseCase
import com.batterypilot.app.domain.usecase.RunDiagnosisUseCase
import com.batterypilot.app.service.battery.AppUsageReader
import com.batterypilot.app.service.battery.BatteryManagerReader
import com.batterypilot.app.service.battery.DeviceCapabilityDetector
import com.batterypilot.app.service.battery.DeviceInfoReader
import com.batterypilot.app.service.monitoring.BatteryCleanupWorker
import com.batterypilot.app.service.monitoring.BatteryEventMonitor
import com.batterypilot.app.service.notification.BatteryAlertEvaluator
import com.batterypilot.app.service.notification.BatteryNotificationHelper
import java.util.concurrent.TimeUnit

/**
 * Lightweight manual dependency container (avoids reflection/DI framework overhead).
 */
class AppContainer(private val context: Context) {
    val database: BatteryPilotDatabase by lazy { BatteryPilotDatabase.getInstance(context) }
    val preferencesDataStore: UserPreferencesDataStore by lazy { UserPreferencesDataStore(context) }

    val batteryManagerReader: BatteryManagerReader by lazy { BatteryManagerReader(context) }
    val deviceCapabilityDetector: DeviceCapabilityDetector by lazy { DeviceCapabilityDetector(context) }
    val deviceInfoReader: DeviceInfoReader by lazy { DeviceInfoReader(context) }
    val appUsageReader: AppUsageReader by lazy { AppUsageReader(context) }

    val notificationHelper: BatteryNotificationHelper by lazy { BatteryNotificationHelper(context) }
    val alertEvaluator: BatteryAlertEvaluator by lazy { BatteryAlertEvaluator(notificationHelper) }

    val calculateHealthUseCase: CalculateBatteryHealthUseCase by lazy { CalculateBatteryHealthUseCase() }
    val analyzeDrainUseCase: AnalyzeDrainUseCase by lazy { AnalyzeDrainUseCase() }
    val computeTemperatureStatsUseCase: ComputeTemperatureStatsUseCase by lazy { ComputeTemperatureStatsUseCase() }
    val runDiagnosisUseCase: RunDiagnosisUseCase by lazy { RunDiagnosisUseCase() }

    val batteryRepository: BatteryRepository by lazy { BatteryRepositoryImpl(database) }
    val preferencesRepository: PreferencesRepository by lazy { PreferencesRepositoryImpl(preferencesDataStore) }
    val reportRepository: ReportRepository by lazy {
        ReportRepositoryImpl(
            context = context,
            batteryRepository = batteryRepository,
            preferencesRepository = preferencesRepository,
            calculateHealthUseCase = calculateHealthUseCase,
            analyzeDrainUseCase = analyzeDrainUseCase,
            tempStatsUseCase = computeTemperatureStatsUseCase,
            diagnosisUseCase = runDiagnosisUseCase
        )
    }

    val batteryEventMonitor: BatteryEventMonitor by lazy {
        BatteryEventMonitor(
            context = context,
            reader = batteryManagerReader,
            batteryRepository = batteryRepository,
            preferencesRepository = preferencesRepository,
            alertEvaluator = alertEvaluator
        )
    }

    fun scheduleMaintenanceWork() {
        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<BatteryCleanupWorker>(24, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "batterypilot_daily_cleanup",
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
