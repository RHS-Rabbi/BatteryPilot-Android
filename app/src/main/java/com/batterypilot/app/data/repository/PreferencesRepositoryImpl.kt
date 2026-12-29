package com.batterypilot.app.data.repository

import com.batterypilot.app.data.preferences.UserPreferencesDataStore
import com.batterypilot.app.domain.model.AppLanguage
import com.batterypilot.app.domain.model.CurrentPolarityMode
import com.batterypilot.app.domain.model.CurrentUnitMode
import com.batterypilot.app.domain.model.TemperatureUnit
import com.batterypilot.app.domain.model.ThemeMode
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.Flow

class PreferencesRepositoryImpl(
    private val dataStore: UserPreferencesDataStore
) : PreferencesRepository {
    override val preferences: Flow<UserPreferences> = dataStore.preferencesFlow
    override suspend fun setThemeMode(mode: ThemeMode) = dataStore.updateThemeMode(mode)
    override suspend fun setLanguage(language: AppLanguage) = dataStore.updateLanguage(language)
    override suspend fun setTemperatureUnit(unit: TemperatureUnit) = dataStore.updateTemperatureUnit(unit)
    override suspend fun setDesignCapacityMah(capacityMah: Int) = dataStore.updateDesignCapacityMah(capacityMah)
    override suspend fun toggleChargingAlert(percent: Int) = dataStore.toggleChargingAlert(percent)
    override suspend fun setNotificationsEnabled(enabled: Boolean) = dataStore.updateNotificationsEnabled(enabled)
    override suspend fun setBackgroundServiceEnabled(enabled: Boolean) = dataStore.updateBackgroundServiceEnabled(enabled)
    override suspend fun setAnimationsEnabled(enabled: Boolean) = dataStore.updateAnimationsEnabled(enabled)
    override suspend fun setRepeatingLimitAlarmEnabled(enabled: Boolean) = dataStore.updateRepeatingLimitAlarmEnabled(enabled)
    override suspend fun setChargeLimitAlarmPercent(percent: Int) = dataStore.updateChargeLimitAlarmPercent(percent)
    override suspend fun setCurrentUnitMode(mode: CurrentUnitMode) = dataStore.updateCurrentUnitMode(mode)
    override suspend fun setCurrentPolarityMode(mode: CurrentPolarityMode) = dataStore.updateCurrentPolarityMode(mode)
    override suspend fun setHighTempAlertC(tempC: Float) = dataStore.updateHighTempAlert(tempC)
    override suspend fun setChargingTempWarningC(tempC: Float) = dataStore.updateChargingTempWarning(tempC)
    override suspend fun setLowBatteryAlertPercent(percent: Int) = dataStore.updateLowBatteryAlert(percent)
    override suspend fun setOvernightReminderEnabled(enabled: Boolean) = dataStore.updateOvernightReminder(enabled)
    override suspend fun setUnusualDrainAlertEnabled(enabled: Boolean) = dataStore.updateUnusualDrainAlert(enabled)
    override suspend fun setMonitoringEnabled(enabled: Boolean) = dataStore.updateMonitoringEnabled(enabled)
    override suspend fun setHistoryRetentionDays(days: Int) = dataStore.updateHistoryRetentionDays(days)
    override suspend fun setBatteryReplacementDate(epochMs: Long?) = dataStore.updateReplacementDate(epochMs)
    override suspend fun setOnboardingCompleted(completed: Boolean) = dataStore.updateOnboardingCompleted(completed)
    override suspend fun resetPreferences() = dataStore.resetAll()
}
