package com.batterypilot.app.domain.model

data class BatterySnapshot(
    val id: Long = 0,
    val timestampMs: Long,
    val levelPercent: Int,
    val status: BatteryChargeStatus,
    val plugType: BatteryPlugType,
    val temperatureC: Float?,
    val voltageMv: Int?,
    val currentMa: Double?,
    val chargeCounterMah: Double?,
    val powerWatts: Double?,
    val technology: String?,
    val isScreenOn: Boolean,
    val hardwareCycleCount: Int? = null,
    val systemHealthLabel: String = "Good",
    val chargingTechLabel: String? = null
)

data class ChargingSession(
    val id: Long = 0,
    val startTimeMs: Long,
    val endTimeMs: Long?,
    val startLevelPercent: Int,
    val endLevelPercent: Int,
    val plugType: BatteryPlugType,
    val averageCurrentMa: Double?,
    val peakCurrentMa: Double?,
    val averageVoltageMv: Int?,
    val averagePowerWatts: Double?,
    val maxTemperatureC: Float?,
    val averageTemperatureC: Float?,
    val accumulatedChargeMah: Double,
    val estimatedFullCapacityMah: Double?,
    val speedCategory: ChargeSpeedCategory,
    val isActive: Boolean,
    val usedHardwareChargeCounter: Boolean
) {
    val durationMs: Long
        get() = ((endTimeMs ?: System.currentTimeMillis()) - startTimeMs).coerceAtLeast(0L)
    val deltaPercent: Int
        get() = (endLevelPercent - startLevelPercent).coerceAtLeast(0)
}

data class OvernightDrainTest(
    val id: Long = 0,
    val startTimeMs: Long,
    val endTimeMs: Long?,
    val startLevelPercent: Int,
    val endLevelPercent: Int?,
    val startTempC: Float?,
    val endTempC: Float?,
    val startElapsedRealtimeMs: Long = 0L,
    val startUptimeMs: Long = 0L,
    val endElapsedRealtimeMs: Long? = null,
    val endUptimeMs: Long? = null,
    val deepSleepPercent: Double? = null,
    val isActive: Boolean,
    val notes: String = ""
) {
    val durationMs: Long
        get() = ((endTimeMs ?: System.currentTimeMillis()) - startTimeMs).coerceAtLeast(0L)
    val totalDrainPercent: Int?
        get() = endLevelPercent?.let { (startLevelPercent - it).coerceAtLeast(0) }
    val avgDrainPerHour: Double?
        get() {
            val lost = totalDrainPercent ?: return null
            val hours = durationMs / 3_600_000.0
            if (hours < 0.05) return null
            return lost / hours
        }
}

data class ChargerCableTest(
    val id: Long = 0,
    val label: String,
    val startTimeMs: Long,
    val endTimeMs: Long?,
    val startLevelPercent: Int,
    val endLevelPercent: Int,
    val startTempC: Float?,
    val maxTempC: Float?,
    val averageCurrentMa: Double?,
    val peakCurrentMa: Double?,
    val averagePowerWatts: Double?,
    val sampleCount: Int,
    val isActive: Boolean
) {
    val durationMs: Long
        get() = ((endTimeMs ?: System.currentTimeMillis()) - startTimeMs).coerceAtLeast(0L)
    val tempRiseC: Float?
        get() = if (startTempC != null && maxTempC != null) (maxTempC - startTempC) else null
}

data class BatteryHealthEstimate(
    val designCapacityMah: Double?,
    val designCapacitySource: DataSourceTag,
    val estimatedFullCapacityMah: Double?,
    val estimatedCapacitySource: DataSourceTag,
    val healthPercent: Double?,
    val remainingCapacityMah: Double?,
    val confidence: ConfidenceLevel,
    val validSessionCount: Int,
    val totalAnalyzedDeltaPercent: Int,
    val degradationPercent: Double?,
    val capacityHistoryPoints: List<HistoryPoint>,
    val hardwareCycleCount: Int?,
    val replacementDateEpochMs: Long?
)

data class HistoryPoint(
    val timestampMs: Long,
    val value: Double,
    val label: String = ""
)

data class DrainAnalysis(
    val hourlyDrainPercent: Double?,
    val dailyDrainPercent: Double?,
    val screenOnDrainPerHour: Double?,
    val screenOffDrainPerHour: Double?,
    val idleDrainPerHour: Double?,
    val overnightDrainAvgPerHour: Double?,
    val avgDeepSleepPercent: Double?,
    val dischargeRateMa: Double?,
    val screenOnDurationMs: Long,
    val screenOffDurationMs: Long,
    val avgChargingDurationMs: Long,
    val avgDischargingDurationMs: Long
)

data class TemperatureStats(
    val currentC: Float?,
    val minC: Float?,
    val maxC: Float?,
    val avgC: Float?,
    val avgChargingC: Float?,
    val avgDischargingC: Float?,
    val history: List<HistoryPoint>
)

data class DiagnosisItem(
    val id: String,
    val severity: DiagnosisSeverity,
    val titleResKey: String,
    val summary: String,
    val recommendation: String,
    val basis: String
)

data class DeviceCapabilities(
    val model: String,
    val manufacturer: String,
    val androidVersion: String,
    val sdkInt: Int,
    val supportsCurrentNow: Boolean,
    val supportsCurrentAverage: Boolean,
    val supportsChargeCounter: Boolean,
    val supportsCycleCountApi: Boolean,
    val isDualCellFastChargeLikely: Boolean,
    val notes: List<String>
)

data class AppScreenTimeEntry(
    val packageName: String,
    val appLabel: String,
    val foregroundTimeMs: Long
)

sealed interface AppScreenTimeResult {
    data class PermissionRequired(val explanation: String) : AppScreenTimeResult
    data class Available(
        val entries: List<AppScreenTimeEntry>,
        val notice: String
    ) : AppScreenTimeResult
    data class Unavailable(val reason: String) : AppScreenTimeResult
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val manualDesignCapacityMah: Int = 0,
    val enabledChargingAlerts: Set<Int> = setOf(20, 80, 90, 100),
    val notificationsEnabled: Boolean = true,
    val backgroundServiceEnabled: Boolean = false,
    val animationsEnabled: Boolean = true,
    val repeatingLimitAlarmEnabled: Boolean = false,
    val chargeLimitAlarmPercent: Int = 80,
    val currentUnitMode: CurrentUnitMode = CurrentUnitMode.AUTO,
    val currentPolarityMode: CurrentPolarityMode = CurrentPolarityMode.AUTO,
    val highTempAlertC: Float = 40.0f,
    val chargingTempWarningC: Float = 42.0f,
    val lowBatteryAlertPercent: Int = 20,
    val overnightReminderEnabled: Boolean = true,
    val unusualDrainAlertEnabled: Boolean = true,
    val idleDrainAlertThresholdPerHour: Float = 2.0f,
    val monitoringEnabled: Boolean = true,
    val historyRetentionDays: Int = 90,
    val batteryReplacementDateMs: Long? = null,
    val onboardingCompleted: Boolean = false
)
