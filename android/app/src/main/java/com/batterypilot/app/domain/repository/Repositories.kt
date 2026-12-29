package com.batterypilot.app.domain.repository

import com.batterypilot.app.domain.model.AppLanguage
import com.batterypilot.app.domain.model.BatterySnapshot
import com.batterypilot.app.domain.model.ChargerCableTest
import com.batterypilot.app.domain.model.ChargingSession
import com.batterypilot.app.domain.model.CurrentPolarityMode
import com.batterypilot.app.domain.model.CurrentUnitMode
import com.batterypilot.app.domain.model.HistoryPoint
import com.batterypilot.app.domain.model.OvernightDrainTest
import com.batterypilot.app.domain.model.TemperatureUnit
import com.batterypilot.app.domain.model.ThemeMode
import com.batterypilot.app.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import java.io.File

interface BatteryRepository {
    fun observeSnapshotsSince(sinceMs: Long): Flow<List<BatterySnapshot>>
    fun observeChargingSessions(): Flow<List<ChargingSession>>
    fun observeActiveChargingSession(): Flow<ChargingSession?>
    fun observeCompletedCapacitySessions(): Flow<List<ChargingSession>>
    fun observeOvernightTests(): Flow<List<OvernightDrainTest>>
    fun observeActiveOvernightTest(): Flow<OvernightDrainTest?>
    fun observeChargerTests(): Flow<List<ChargerCableTest>>
    fun observeActiveChargerTest(): Flow<ChargerCableTest?>
    fun observeCycleHistory(): Flow<List<HistoryPoint>>
    fun observeCumulativeChargedPercent(): Flow<Double>
    fun observeTodayChargedPercent(): Flow<Double>

    suspend fun recordSnapshotIfUseful(snapshot: BatterySnapshot, force: Boolean = false): Boolean
    suspend fun updateChargingSessionWithSnapshot(snapshot: BatterySnapshot)
    suspend fun finalizeActiveChargingSession(finalSnapshot: BatterySnapshot)
    suspend fun startOvernightTest(snapshot: BatterySnapshot): Long
    suspend fun stopOvernightTest(snapshot: BatterySnapshot): OvernightDrainTest?
    suspend fun startChargerTest(label: String, snapshot: BatterySnapshot): Long
    suspend fun updateActiveChargerTest(snapshot: BatterySnapshot)
    suspend fun stopChargerTest(snapshot: BatterySnapshot): ChargerCableTest?
    suspend fun deleteChargerTest(id: Long)
    suspend fun pruneOldRecords(retentionDays: Int): Int
    suspend fun clearAllData()

    suspend fun getAllSnapshots(): List<BatterySnapshot>
    suspend fun getAllSessions(): List<ChargingSession>
    suspend fun getAllOvernightTests(): List<OvernightDrainTest>
}

interface PreferencesRepository {
    val preferences: Flow<UserPreferences>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setLanguage(language: AppLanguage)
    suspend fun setTemperatureUnit(unit: TemperatureUnit)
    suspend fun setDesignCapacityMah(capacityMah: Int)
    suspend fun toggleChargingAlert(percent: Int)
    suspend fun setNotificationsEnabled(enabled: Boolean)
    suspend fun setBackgroundServiceEnabled(enabled: Boolean)
    suspend fun setAnimationsEnabled(enabled: Boolean)
    suspend fun setRepeatingLimitAlarmEnabled(enabled: Boolean)
    suspend fun setChargeLimitAlarmPercent(percent: Int)
    suspend fun setCurrentUnitMode(mode: CurrentUnitMode)
    suspend fun setCurrentPolarityMode(mode: CurrentPolarityMode)
    suspend fun setHighTempAlertC(tempC: Float)
    suspend fun setChargingTempWarningC(tempC: Float)
    suspend fun setLowBatteryAlertPercent(percent: Int)
    suspend fun setOvernightReminderEnabled(enabled: Boolean)
    suspend fun setUnusualDrainAlertEnabled(enabled: Boolean)
    suspend fun setMonitoringEnabled(enabled: Boolean)
    suspend fun setHistoryRetentionDays(days: Int)
    suspend fun setBatteryReplacementDate(epochMs: Long?)
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun resetPreferences()
}

interface ReportRepository {
    suspend fun exportCsvReport(): Result<File>
    suspend fun exportPdfReport(): Result<File>
    suspend fun exportJsonBackup(): Result<File>
    suspend fun restoreJsonBackup(jsonContent: String): Result<Int>
}
