package com.batterypilot.app.service.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.batterypilot.app.BatteryPilotApp
import com.batterypilot.app.util.constants.BatteryConstants

/**
 * Handles Dismiss / Snooze button clicks on repeating charge-limit alarm notifications.
 */
class AlarmActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? BatteryPilotApp ?: return
        when (intent.action) {
            ACTION_DISMISS_LIMIT_ALARM -> {
                app.container.alertEvaluator.dismissChargeLimitAlarm()
                NotificationManagerCompat.from(context)
                    .cancel(BatteryConstants.NOTIFICATION_ID_CHARGE_LIMIT_ALARM)
            }
            ACTION_SNOOZE_LIMIT_ALARM -> {
                app.container.alertEvaluator.snoozeChargeLimitAlarm(minutes = 10)
                NotificationManagerCompat.from(context)
                    .cancel(BatteryConstants.NOTIFICATION_ID_CHARGE_LIMIT_ALARM)
            }
        }
    }

    companion object {
        const val ACTION_DISMISS_LIMIT_ALARM = "com.batterypilot.app.action.DISMISS_LIMIT_ALARM"
        const val ACTION_SNOOZE_LIMIT_ALARM = "com.batterypilot.app.action.SNOOZE_LIMIT_ALARM"
    }
}
