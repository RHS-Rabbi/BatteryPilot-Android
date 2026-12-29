package com.batterypilot.app.service.notification

import com.batterypilot.app.domain.model.BatteryChargeStatus
import com.batterypilot.app.domain.model.BatterySnapshot
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.util.constants.BatteryConstants
import com.batterypilot.app.util.formatter.BatteryFormatters
import java.util.Calendar

/**
 * Evaluates event-driven charging alerts, repeating charge-limit alarm, temperature warnings,
 * low battery alerts, and overnight charging reminders.
 */
class BatteryAlertEvaluator(
    private val notificationHelper: BatteryNotificationHelper
) {
    private val firedChargingTargets = mutableSetOf<Int>()
    private var lastTempWarningTimeMs = 0L
    private var lastLowBatteryAlertLevel = -1
    private var lastOvernightReminderDay = -1

    private var alarmDismissedForSession = false
    private var alarmSnoozedUntilMs = 0L
    private var lastLimitAlarmFiredMs = 0L

    fun resetSessionFlags() {
        firedChargingTargets.clear()
        alarmDismissedForSession = false
        alarmSnoozedUntilMs = 0L
        lastLimitAlarmFiredMs = 0L
    }

    fun dismissChargeLimitAlarm() {
        alarmDismissedForSession = true
    }

    fun snoozeChargeLimitAlarm(minutes: Int) {
        alarmSnoozedUntilMs = System.currentTimeMillis() + minutes * 60_000L
    }

    fun evaluate(snapshot: BatterySnapshot, prefs: UserPreferences) {
        if (!prefs.notificationsEnabled) return
        val now = snapshot.timestampMs

        val isCharging = snapshot.status == BatteryChargeStatus.CHARGING ||
            snapshot.status == BatteryChargeStatus.FULL

        if (isCharging) {
            // 1. Standard one-shot charging alerts
            for (target in prefs.enabledChargingAlerts) {
                if (snapshot.levelPercent >= target && firedChargingTargets.add(target)) {
                    notificationHelper.showChargingAlert(
                        notificationId = 1000 + target,
                        title = "Battery reached $target%",
                        message = "You can unplug the charger if you wish to reduce high-voltage stress. BatteryPilot cannot physically stop charging."
                    )
                }
            }

            // 2. Repeating charge-limit alarm (event-driven reminder while plugged in)
            if (prefs.repeatingLimitAlarmEnabled &&
                snapshot.levelPercent >= prefs.chargeLimitAlarmPercent &&
                !alarmDismissedForSession &&
                now >= alarmSnoozedUntilMs
            ) {
                val repeatIntervalMs = BatteryConstants.DEFAULT_ALARM_REPEAT_MINUTES * 60_000L
                if (lastLimitAlarmFiredMs == 0L || (now - lastLimitAlarmFiredMs) >= repeatIntervalMs) {
                    lastLimitAlarmFiredMs = now
                    notificationHelper.showRepeatingLimitAlarm(
                        limitPercent = prefs.chargeLimitAlarmPercent,
                        currentPercent = snapshot.levelPercent
                    )
                }
            }

            // 3. Overnight charging reminder (22:00 - 05:59)
            if (prefs.overnightReminderEnabled && snapshot.levelPercent >= 90) {
                val cal = Calendar.getInstance()
                val hour = cal.get(Calendar.HOUR_OF_DAY)
                val day = cal.get(Calendar.DAY_OF_YEAR)
                if ((hour >= 22 || hour < 6) && lastOvernightReminderDay != day) {
                    lastOvernightReminderDay = day
                    notificationHelper.showChargingAlert(
                        notificationId = 2001,
                        title = "Overnight charging reminder",
                        message = "Battery is at ${snapshot.levelPercent}% late at night. Unplugging avoids prolonged time at full charge."
                    )
                }
            }
        } else {
            resetSessionFlags()
        }

        // 4. Temperature warnings (30-minute cooldown)
        val tempC = snapshot.temperatureC
        if (tempC != null && (now - lastTempWarningTimeMs) > 30 * 60_000L) {
            val threshold = if (isCharging) prefs.chargingTempWarningC else prefs.highTempAlertC
            if (tempC >= threshold) {
                lastTempWarningTimeMs = now
                val formatted = BatteryFormatters.formatTemperature(tempC, prefs.temperatureUnit)
                notificationHelper.showSafetyWarning(
                    notificationId = 3001,
                    title = if (isCharging) "High charging temperature ($formatted)" else "High battery temperature ($formatted)",
                    message = "Your battery temperature is elevated. Stop intensive activities and allow your phone to cool down."
                )
            }
        }

        // 5. Low battery warning
        if (!isCharging && snapshot.levelPercent <= prefs.lowBatteryAlertPercent) {
            if (lastLowBatteryAlertLevel != snapshot.levelPercent) {
                lastLowBatteryAlertLevel = snapshot.levelPercent
                notificationHelper.showSafetyWarning(
                    notificationId = 4001,
                    title = "Low battery (${snapshot.levelPercent}%)",
                    message = "Connect your charger soon to avoid deep discharge stress on your lithium-ion battery."
                )
            }
        } else if (snapshot.levelPercent > prefs.lowBatteryAlertPercent + 5) {
            lastLowBatteryAlertLevel = -1
        }
    }
}
