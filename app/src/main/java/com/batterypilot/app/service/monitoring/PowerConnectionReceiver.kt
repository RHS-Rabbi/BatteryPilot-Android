package com.batterypilot.app.service.monitoring

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.batterypilot.app.BatteryPilotApp
import com.batterypilot.app.widget.WidgetUpdateHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Fallback static receiver for boot & power hints.
 * NOTE: On Android 8+, ACTION_POWER_CONNECTED cannot be relied upon via manifest receivers.
 * When the user enables background monitoring, BatteryMonitorForegroundService handles events reliably.
 */
class PowerConnectionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val app = context.applicationContext as? BatteryPilotApp ?: return
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val container = app.container
                val prefs = container.preferencesRepository.preferences.first()
                if (!prefs.monitoringEnabled) return@launch

                val snapshot = container.batteryManagerReader.readSnapshot(prefs = prefs)
                when (action) {
                    Intent.ACTION_POWER_CONNECTED -> {
                        container.batteryRepository.recordSnapshotIfUseful(snapshot, force = true)
                        container.batteryRepository.updateChargingSessionWithSnapshot(snapshot)
                        container.alertEvaluator.resetSessionFlags()
                        WidgetUpdateHelper.requestAllUpdates(context)
                    }
                    Intent.ACTION_POWER_DISCONNECTED -> {
                        container.batteryRepository.recordSnapshotIfUseful(snapshot, force = true)
                        container.batteryRepository.finalizeActiveChargingSession(snapshot)
                        container.alertEvaluator.resetSessionFlags()
                        WidgetUpdateHelper.requestAllUpdates(context)
                    }
                    Intent.ACTION_BATTERY_LOW,
                    Intent.ACTION_BATTERY_OKAY -> {
                        container.batteryRepository.recordSnapshotIfUseful(snapshot, force = true)
                        container.alertEvaluator.evaluate(snapshot, prefs)
                    }
                    Intent.ACTION_BOOT_COMPLETED -> {
                        container.scheduleMaintenanceWork()
                        WidgetUpdateHelper.requestAllUpdates(context)
                        if (prefs.backgroundServiceEnabled && container.notificationHelper.canPostNotifications()) {
                            BatteryMonitorForegroundService.start(context)
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
