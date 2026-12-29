package com.batterypilot.app.util.constants

object BatteryConstants {
    const val DATABASE_NAME = "batterypilot.db"
    const val DATASTORE_NAME = "batterypilot_preferences"

    // Default configurable limits
    const val DEFAULT_HIGH_TEMP_CELSIUS = 40.0f
    const val DEFAULT_CHARGING_TEMP_WARNING_CELSIUS = 42.0f
    const val DEFAULT_LOW_BATTERY_THRESHOLD = 20
    const val DEFAULT_CHARGE_LIMIT_ALARM_PERCENT = 80
    const val DEFAULT_ALARM_REPEAT_MINUTES = 5
    const val DEFAULT_EXCESSIVE_IDLE_DRAIN_PER_HOUR = 2.0f
    const val DEFAULT_HISTORY_RETENTION_DAYS = 90
    const val DEFAULT_SLOW_CHARGE_WATTS = 7.5f

    // Health estimation thresholds (strictly avoids bogus guesses from tiny charges)
    const val MIN_SESSION_DELTA_PERCENT_FOR_HEALTH = 15
    const val MIN_SESSION_DURATION_MS_FOR_HEALTH = 15 * 60 * 1000L // 15 minutes
    const val HIGH_CONFIDENCE_SESSION_COUNT = 5
    const val MEDIUM_CONFIDENCE_SESSION_COUNT = 2
    const val HIGH_CONFIDENCE_TOTAL_DELTA_PERCENT = 180
    const val MEDIUM_CONFIDENCE_TOTAL_DELTA_PERCENT = 60

    // Sampling guards to minimize DB writes & battery drain
    const val MIN_SNAPSHOT_INTERVAL_CHARGING_MS = 60_000L // 1 minute max while charging
    const val MIN_SNAPSHOT_INTERVAL_DISCHARGING_MS = 180_000L // 3 minutes max while discharging
    const val MIN_SNAPSHOT_INTERVAL_IDLE_MS = 600_000L // 10 minutes max while idle
    const val MIN_TEMP_CHANGE_DELTA_C = 0.8f
    const val MIN_VOLTAGE_CHANGE_DELTA_MV = 40

    // Available user-configurable charging alert targets
    val CHARGING_ALERT_TARGETS = listOf(20, 30, 50, 70, 80, 85, 90, 95, 100)

    // Notification channels
    const val CHANNEL_LIVE_MONITOR = "channel_live_monitor"
    const val CHANNEL_CHARGING_ALERTS = "channel_charging_alerts"
    const val CHANNEL_SAFETY_WARNINGS = "channel_safety_warnings"
    const val CHANNEL_LIMIT_ALARM = "channel_limit_alarm"

    // Fixed notification IDs
    const val NOTIFICATION_ID_FOREGROUND_SERVICE = 5001
    const val NOTIFICATION_ID_CHARGE_LIMIT_ALARM = 6001
}
