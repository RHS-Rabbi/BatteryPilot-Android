package com.batterypilot.app.data.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "battery_snapshots",
    indices = [Index(value = ["timestampMs"], unique = true)]
)
data class BatterySnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val levelPercent: Int,
    val status: String,
    val plugType: String,
    val temperatureC: Float?,
    val voltageMv: Int?,
    val currentMa: Double?,
    val chargeCounterMah: Double?,
    val powerWatts: Double?,
    val technology: String?,
    val isScreenOn: Boolean,
    val hardwareCycleCount: Int?
)

@Entity(
    tableName = "charging_sessions",
    indices = [Index(value = ["startTimeMs"])]
)
data class ChargingSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startTimeMs: Long,
    val endTimeMs: Long?,
    val startLevelPercent: Int,
    val endLevelPercent: Int,
    val plugType: String,
    val averageCurrentMa: Double?,
    val peakCurrentMa: Double?,
    val averageVoltageMv: Int?,
    val averagePowerWatts: Double?,
    val maxTemperatureC: Float?,
    val averageTemperatureC: Float?,
    val accumulatedChargeMah: Double,
    val estimatedFullCapacityMah: Double?,
    val speedCategory: String,
    val isActive: Boolean,
    val usedHardwareChargeCounter: Boolean,
    val sampleCount: Int = 1,
    val lastSampleTimeMs: Long = startTimeMs,
    val lastChargeCounterMah: Double? = null
)

@Entity(
    tableName = "overnight_drain_tests",
    indices = [Index(value = ["startTimeMs"])]
)
data class OvernightDrainTestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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
)

@Entity(
    tableName = "charger_cable_tests",
    indices = [Index(value = ["startTimeMs"])]
)
data class ChargerCableTestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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
    val sampleCount: Int = 1,
    val isActive: Boolean = true
)

@Entity(
    tableName = "cycle_records",
    indices = [Index(value = ["dateKey"], unique = true)]
)
data class CycleRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateKey: String, // yyyy-MM-dd
    val timestampMs: Long,
    val chargedPercentAdded: Double,
    val sessionCount: Int
)
