package com.batterypilot.app.service.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.batterypilot.app.MainActivity
import com.batterypilot.app.R
import com.batterypilot.app.domain.model.BatteryChargeStatus
import com.batterypilot.app.domain.model.BatterySnapshot
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.service.monitoring.BatteryMonitorForegroundService
import com.batterypilot.app.util.constants.BatteryConstants
import com.batterypilot.app.util.formatter.BatteryFormatters

class BatteryNotificationHelper(private val context: Context) {

    fun ensureChannels() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val liveMonitorChannel = NotificationChannel(
            BatteryConstants.CHANNEL_LIVE_MONITOR,
            "Live Monitoring Notification",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Quiet persistent notification showing live mA, W, and temperature while background monitoring is enabled."
            setShowBadge(false)
        }

        val chargingChannel = NotificationChannel(
            BatteryConstants.CHANNEL_CHARGING_ALERTS,
            context.getString(R.string.notif_channel_charging_title),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notif_channel_charging_desc)
        }

        val safetyChannel = NotificationChannel(
            BatteryConstants.CHANNEL_SAFETY_WARNINGS,
            context.getString(R.string.notif_channel_safety_title),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notif_channel_safety_desc)
        }

        val alarmChannel = NotificationChannel(
            BatteryConstants.CHANNEL_LIMIT_ALARM,
            "Charge-Limit Repeating Alarm",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Repeating alert when charging reaches your configured limit."
            enableVibration(true)
        }

        manager.createNotificationChannels(
            listOf(liveMonitorChannel, chargingChannel, safetyChannel, alarmChannel)
        )
    }

    fun canPostNotifications(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun buildLiveMonitorNotification(snapshot: BatterySnapshot, prefs: UserPreferences): Notification {
        ensureChannels()
        val openIntent = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            context, 1,
            Intent(context, BatteryMonitorForegroundService::class.java).apply {
                action = BatteryMonitorForegroundService.ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusLabel = when (snapshot.status) {
            BatteryChargeStatus.CHARGING -> "Charging"
            BatteryChargeStatus.FULL -> "Full"
            else -> "On battery"
        }
        val currentText = BatteryFormatters.formatCurrentMa(snapshot.currentMa)
        val powerText = BatteryFormatters.formatPowerWatts(snapshot.powerWatts)
        val tempText = BatteryFormatters.formatTemperature(snapshot.temperatureC, prefs.temperatureUnit)

        return NotificationCompat.Builder(context, BatteryConstants.CHANNEL_LIVE_MONITOR)
            .setSmallIcon(R.drawable.ic_battery_notification)
            .setContentTitle("${snapshot.levelPercent}% · $statusLabel")
            .setContentText("$currentText · $powerText · $tempText")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    fun updateLiveMonitorNotification(snapshot: BatterySnapshot, prefs: UserPreferences) {
        if (!canPostNotifications()) return
        runCatching {
            NotificationManagerCompat.from(context).notify(
                BatteryConstants.NOTIFICATION_ID_FOREGROUND_SERVICE,
                buildLiveMonitorNotification(snapshot, prefs)
            )
        }
    }

    fun showChargingAlert(notificationId: Int, title: String, message: String) {
        postNotification(
            channelId = BatteryConstants.CHANNEL_CHARGING_ALERTS,
            notificationId = notificationId,
            title = title,
            message = message,
            priority = NotificationCompat.PRIORITY_DEFAULT
        )
    }

    fun showSafetyWarning(notificationId: Int, title: String, message: String) {
        postNotification(
            channelId = BatteryConstants.CHANNEL_SAFETY_WARNINGS,
            notificationId = notificationId,
            title = title,
            message = message,
            priority = NotificationCompat.PRIORITY_HIGH
        )
    }

    fun showRepeatingLimitAlarm(limitPercent: Int, currentPercent: Int) {
        if (!canPostNotifications()) return
        ensureChannels()

        val openPi = PendingIntent.getActivity(
            context, 10,
            Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val snoozePi = PendingIntent.getBroadcast(
            context, 11,
            Intent(context, AlarmActionReceiver::class.java).apply {
                action = AlarmActionReceiver.ACTION_SNOOZE_LIMIT_ALARM
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val dismissPi = PendingIntent.getBroadcast(
            context, 12,
            Intent(context, AlarmActionReceiver::class.java).apply {
                action = AlarmActionReceiver.ACTION_DISMISS_LIMIT_ALARM
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, BatteryConstants.CHANNEL_LIMIT_ALARM)
            .setSmallIcon(R.drawable.ic_battery_notification)
            .setContentTitle("Charge limit reached ($currentPercent% / $limitPercent%)")
            .setContentText("Unplug the charger if desired. Repeating reminder is active until dismissed or unplugged.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(openPi)
            .addAction(0, "Snooze 10m", snoozePi)
            .addAction(0, "Dismiss", dismissPi)
            .setAutoCancel(false)
            .build()

        runCatching {
            NotificationManagerCompat.from(context)
                .notify(BatteryConstants.NOTIFICATION_ID_CHARGE_LIMIT_ALARM, notification)
        }
    }

    private fun postNotification(
        channelId: String,
        notificationId: Int,
        title: String,
        message: String,
        priority: Int
    ) {
        if (!canPostNotifications()) return
        ensureChannels()

        val intent = Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP }
        val pendingIntent = PendingIntent.getActivity(
            context, notificationId, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_battery_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(priority)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}
