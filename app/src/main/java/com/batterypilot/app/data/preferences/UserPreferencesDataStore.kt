package com.batterypilot.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.batterypilot.app.domain.model.AppLanguage
import com.batterypilot.app.domain.model.CurrentPolarityMode
import com.batterypilot.app.domain.model.CurrentUnitMode
import com.batterypilot.app.domain.model.TemperatureUnit
import com.batterypilot.app.domain.model.ThemeMode
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.util.constants.BatteryConstants
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = BatteryConstants.DATASTORE_NAME
)

class UserPreferencesDataStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val TEMP_UNIT = stringPreferencesKey("temp_unit")
        val DESIGN_CAPACITY = intPreferencesKey("manual_design_capacity_mah")
        val CHARGING_ALERTS = stringSetPreferencesKey("charging_alert_targets")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val BG_SERVICE_ENABLED = booleanPreferencesKey("background_service_enabled")
        val ANIMATIONS_ENABLED = booleanPreferencesKey("animations_enabled")
        val REPEATING_ALARM_ENABLED = booleanPreferencesKey("repeating_limit_alarm_enabled")
        val CHARGE_LIMIT_ALARM_PERCENT = intPreferencesKey("charge_limit_alarm_percent")
        val CURRENT_UNIT_MODE = stringPreferencesKey("current_unit_mode")
        val CURRENT_POLARITY_MODE = stringPreferencesKey("current_polarity_mode")
        val HIGH_TEMP_ALERT = floatPreferencesKey("high_temp_alert_c")
        val CHARGING_TEMP_WARN = floatPreferencesKey("charging_temp_warning_c")
        val LOW_BATTERY_ALERT = intPreferencesKey("low_battery_alert_percent")
        val OVERNIGHT_REMINDER = booleanPreferencesKey("overnight_reminder_enabled")
        val UNUSUAL_DRAIN_ALERT = booleanPreferencesKey("unusual_drain_alert_enabled")
        val IDLE_DRAIN_THRESHOLD = floatPreferencesKey("idle_drain_threshold_per_hour")
        val MONITORING_ENABLED = booleanPreferencesKey("monitoring_enabled")
        val RETENTION_DAYS = intPreferencesKey("history_retention_days")
        val REPLACEMENT_DATE = longPreferencesKey("battery_replacement_date_ms")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val alertSet = prefs[Keys.CHARGING_ALERTS]
            ?.mapNotNull { it.toIntOrNull() }
            ?.toSet()
            ?: setOf(20, 80, 90, 100)

        UserPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            language = prefs[Keys.LANGUAGE]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                ?: AppLanguage.ENGLISH,
            temperatureUnit = prefs[Keys.TEMP_UNIT]?.let { runCatching { TemperatureUnit.valueOf(it) }.getOrNull() }
                ?: TemperatureUnit.CELSIUS,
            manualDesignCapacityMah = prefs[Keys.DESIGN_CAPACITY] ?: 0,
            enabledChargingAlerts = alertSet,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            backgroundServiceEnabled = prefs[Keys.BG_SERVICE_ENABLED] ?: false,
            animationsEnabled = prefs[Keys.ANIMATIONS_ENABLED] ?: true,
            repeatingLimitAlarmEnabled = prefs[Keys.REPEATING_ALARM_ENABLED] ?: false,
            chargeLimitAlarmPercent = prefs[Keys.CHARGE_LIMIT_ALARM_PERCENT] ?: BatteryConstants.DEFAULT_CHARGE_LIMIT_ALARM_PERCENT,
            currentUnitMode = prefs[Keys.CURRENT_UNIT_MODE]?.let { runCatching { CurrentUnitMode.valueOf(it) }.getOrNull() }
                ?: CurrentUnitMode.AUTO,
            currentPolarityMode = prefs[Keys.CURRENT_POLARITY_MODE]?.let { runCatching { CurrentPolarityMode.valueOf(it) }.getOrNull() }
                ?: CurrentPolarityMode.AUTO,
            highTempAlertC = prefs[Keys.HIGH_TEMP_ALERT] ?: BatteryConstants.DEFAULT_HIGH_TEMP_CELSIUS,
            chargingTempWarningC = prefs[Keys.CHARGING_TEMP_WARN] ?: BatteryConstants.DEFAULT_CHARGING_TEMP_WARNING_CELSIUS,
            lowBatteryAlertPercent = prefs[Keys.LOW_BATTERY_ALERT] ?: BatteryConstants.DEFAULT_LOW_BATTERY_THRESHOLD,
            overnightReminderEnabled = prefs[Keys.OVERNIGHT_REMINDER] ?: true,
            unusualDrainAlertEnabled = prefs[Keys.UNUSUAL_DRAIN_ALERT] ?: true,
            idleDrainAlertThresholdPerHour = prefs[Keys.IDLE_DRAIN_THRESHOLD] ?: BatteryConstants.DEFAULT_EXCESSIVE_IDLE_DRAIN_PER_HOUR,
            monitoringEnabled = prefs[Keys.MONITORING_ENABLED] ?: true,
            historyRetentionDays = prefs[Keys.RETENTION_DAYS] ?: BatteryConstants.DEFAULT_HISTORY_RETENTION_DAYS,
            batteryReplacementDateMs = prefs[Keys.REPLACEMENT_DATE],
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false
        )
    }

    suspend fun updateThemeMode(mode: ThemeMode) { context.dataStore.edit { it[Keys.THEME_MODE] = mode.name } }
    suspend fun updateLanguage(language: AppLanguage) { context.dataStore.edit { it[Keys.LANGUAGE] = language.name } }
    suspend fun updateTemperatureUnit(unit: TemperatureUnit) { context.dataStore.edit { it[Keys.TEMP_UNIT] = unit.name } }
    suspend fun updateDesignCapacityMah(capacityMah: Int) { context.dataStore.edit { it[Keys.DESIGN_CAPACITY] = capacityMah.coerceIn(0, 20_000) } }

    suspend fun toggleChargingAlert(targetPercent: Int) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.CHARGING_ALERTS]?.toMutableSet() ?: mutableSetOf("20", "80", "90", "100")
            val key = targetPercent.toString()
            if (current.contains(key)) current.remove(key) else current.add(key)
            prefs[Keys.CHARGING_ALERTS] = current
        }
    }

    suspend fun updateNotificationsEnabled(enabled: Boolean) { context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled } }
    suspend fun updateBackgroundServiceEnabled(enabled: Boolean) { context.dataStore.edit { it[Keys.BG_SERVICE_ENABLED] = enabled } }
    suspend fun updateAnimationsEnabled(enabled: Boolean) { context.dataStore.edit { it[Keys.ANIMATIONS_ENABLED] = enabled } }
    suspend fun updateRepeatingLimitAlarmEnabled(enabled: Boolean) { context.dataStore.edit { it[Keys.REPEATING_ALARM_ENABLED] = enabled } }
    suspend fun updateChargeLimitAlarmPercent(percent: Int) { context.dataStore.edit { it[Keys.CHARGE_LIMIT_ALARM_PERCENT] = percent.coerceIn(50, 100) } }
    suspend fun updateCurrentUnitMode(mode: CurrentUnitMode) { context.dataStore.edit { it[Keys.CURRENT_UNIT_MODE] = mode.name } }
    suspend fun updateCurrentPolarityMode(mode: CurrentPolarityMode) { context.dataStore.edit { it[Keys.CURRENT_POLARITY_MODE] = mode.name } }
    suspend fun updateHighTempAlert(tempC: Float) { context.dataStore.edit { it[Keys.HIGH_TEMP_ALERT] = tempC.coerceIn(32f, 55f) } }
    suspend fun updateChargingTempWarning(tempC: Float) { context.dataStore.edit { it[Keys.CHARGING_TEMP_WARN] = tempC.coerceIn(35f, 55f) } }
    suspend fun updateLowBatteryAlert(percent: Int) { context.dataStore.edit { it[Keys.LOW_BATTERY_ALERT] = percent.coerceIn(5, 40) } }
    suspend fun updateOvernightReminder(enabled: Boolean) { context.dataStore.edit { it[Keys.OVERNIGHT_REMINDER] = enabled } }
    suspend fun updateUnusualDrainAlert(enabled: Boolean) { context.dataStore.edit { it[Keys.UNUSUAL_DRAIN_ALERT] = enabled } }
    suspend fun updateMonitoringEnabled(enabled: Boolean) { context.dataStore.edit { it[Keys.MONITORING_ENABLED] = enabled } }
    suspend fun updateHistoryRetentionDays(days: Int) { context.dataStore.edit { it[Keys.RETENTION_DAYS] = days.coerceIn(7, 365) } }
    suspend fun updateOnboardingCompleted(completed: Boolean) { context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed } }

    suspend fun updateReplacementDate(epochMs: Long?) {
        context.dataStore.edit {
            if (epochMs == null) it.remove(Keys.REPLACEMENT_DATE)
            else it[Keys.REPLACEMENT_DATE] = epochMs
        }
    }

    suspend fun resetAll() {
        context.dataStore.edit { it.clear() }
    }
}
