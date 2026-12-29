package com.batterypilot.app.service.monitoring

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.batterypilot.app.BatteryPilotApp
import com.batterypilot.app.domain.model.BatteryChargeStatus
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.util.constants.BatteryConstants
import com.batterypilot.app.widget.WidgetUpdateHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Optional, user-enabled event-driven foreground service.
 * Solves Android 8+ background restrictions where manifest ACTION_POWER_CONNECTED receivers
 * cannot be relied upon. Displays a quiet persistent live notification (mA, W, temperature).
 * Strictly zero wake locks and zero polling loops.
 */
class BatteryMonitorForegroundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var receiverRegistered = false

    private val systemEventReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            val app = applicationContext as? BatteryPilotApp ?: return
            val container = app.container

            scope.launch {
                val prefs = container.preferencesRepository.preferences.first()
                if (!prefs.backgroundServiceEnabled || !prefs.monitoringEnabled) {
                    stopSelf()
                    return@launch
                }

                val snapshot = container.batteryManagerReader.readSnapshot(
                    stickyIntent = if (action == Intent.ACTION_BATTERY_CHANGED) intent else null,
                    prefs = prefs
                )
                container.batteryEventMonitor.publishExternalSnapshot(snapshot)

                when (action) {
                    Intent.ACTION_POWER_CONNECTED -> {
                        container.batteryRepository.recordSnapshotIfUseful(snapshot, force = true)
                        container.batteryRepository.updateChargingSessionWithSnapshot(snapshot)
                        container.alertEvaluator.resetSessionFlags()
                        WidgetUpdateHelper.requestAllUpdates(this@BatteryMonitorForegroundService)
                    }
                    Intent.ACTION_POWER_DISCONNECTED -> {
                        container.batteryRepository.recordSnapshotIfUseful(snapshot, force = true)
                        container.batteryRepository.finalizeActiveChargingSession(snapshot)
                        container.alertEvaluator.resetSessionFlags()
                        WidgetUpdateHelper.requestAllUpdates(this@BatteryMonitorForegroundService)
                    }
                    Intent.ACTION_SCREEN_ON,
                    Intent.ACTION_SCREEN_OFF -> {
                        container.batteryRepository.recordSnapshotIfUseful(
                            snapshot.copy(isScreenOn = action == Intent.ACTION_SCREEN_ON),
                            force = true
                        )
                    }
                    Intent.ACTION_BATTERY_CHANGED -> {
                        val saved = container.batteryRepository.recordSnapshotIfUseful(snapshot)
                        if (snapshot.status == BatteryChargeStatus.CHARGING) {
                            container.batteryRepository.updateChargingSessionWithSnapshot(snapshot)
                        } else {
                            container.batteryRepository.finalizeActiveChargingSession(snapshot)
                        }
                        if (saved) {
                            WidgetUpdateHelper.requestAllUpdates(this@BatteryMonitorForegroundService)
                        }
                    }
                }

                // Update quiet live notification (mA, W, temperature)
                updateNotification(snapshot, prefs)
                container.alertEvaluator.evaluate(snapshot, prefs)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = applicationContext as? BatteryPilotApp ?: run {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val container = app.container
        container.notificationHelper.ensureChannels()

        val initialSnapshot = container.batteryManagerReader.readSnapshot()
        val initialNotification = container.notificationHelper.buildLiveMonitorNotification(
            snapshot = initialSnapshot,
            prefs = UserPreferences()
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                BatteryConstants.NOTIFICATION_ID_FOREGROUND_SERVICE,
                initialNotification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(BatteryConstants.NOTIFICATION_ID_FOREGROUND_SERVICE, initialNotification)
        }

        registerEventReceiver()

        // Refresh notification with real persisted preferences asynchronously
        scope.launch {
            val prefs = container.preferencesRepository.preferences.first()
            val snap = container.batteryManagerReader.readSnapshot(prefs = prefs)
            updateNotification(snap, prefs)
        }

        return START_STICKY
    }

    private fun updateNotification(
        snapshot: com.batterypilot.app.domain.model.BatterySnapshot,
        prefs: UserPreferences
    ) {
        val app = applicationContext as? BatteryPilotApp ?: return
        app.container.notificationHelper.updateLiveMonitorNotification(snapshot, prefs)
    }

    private fun registerEventReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        ContextCompat.registerReceiver(
            this,
            systemEventReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        receiverRegistered = true
    }

    override fun onDestroy() {
        if (receiverRegistered) {
            runCatching { unregisterReceiver(systemEventReceiver) }
            receiverRegistered = false
        }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "com.batterypilot.app.action.STOP_MONITOR_SERVICE"

        fun start(context: Context) {
            val intent = Intent(context, BatteryMonitorForegroundService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, BatteryMonitorForegroundService::class.java))
        }
    }
}
