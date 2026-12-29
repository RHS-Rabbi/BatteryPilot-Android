package com.batterypilot.app.service.monitoring

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.batterypilot.app.domain.model.BatteryChargeStatus
import com.batterypilot.app.domain.model.BatterySnapshot
import com.batterypilot.app.domain.repository.BatteryRepository
import com.batterypilot.app.domain.repository.PreferencesRepository
import com.batterypilot.app.service.battery.BatteryManagerReader
import com.batterypilot.app.service.notification.BatteryAlertEvaluator
import com.batterypilot.app.widget.WidgetUpdateHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Lifecycle-aware, strictly event-based battery monitor for active UI sessions.
 * Uses Android system broadcasts rather than polling loops or wake locks.
 */
class BatteryEventMonitor(
    private val context: Context,
    private val reader: BatteryManagerReader,
    private val batteryRepository: BatteryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val alertEvaluator: BatteryAlertEvaluator
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _latestSnapshot = MutableStateFlow(reader.readSnapshot())
    val latestSnapshot: StateFlow<BatterySnapshot> = _latestSnapshot.asStateFlow()

    private var isRegistered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent == null) return
            scope.launch {
                val prefs = preferencesRepository.preferences.first()
                val snapshot = reader.readSnapshot(
                    stickyIntent = if (intent.action == Intent.ACTION_BATTERY_CHANGED) intent else null,
                    prefs = prefs
                )
                _latestSnapshot.value = snapshot
                if (!prefs.monitoringEnabled) return@launch

                when (intent.action) {
                    Intent.ACTION_POWER_CONNECTED -> {
                        batteryRepository.recordSnapshotIfUseful(snapshot, force = true)
                        batteryRepository.updateChargingSessionWithSnapshot(snapshot)
                        alertEvaluator.resetSessionFlags()
                    }
                    Intent.ACTION_POWER_DISCONNECTED -> {
                        batteryRepository.recordSnapshotIfUseful(snapshot, force = true)
                        batteryRepository.finalizeActiveChargingSession(snapshot)
                        alertEvaluator.resetSessionFlags()
                    }
                    Intent.ACTION_BATTERY_CHANGED -> {
                        val saved = batteryRepository.recordSnapshotIfUseful(snapshot)
                        if (snapshot.status == BatteryChargeStatus.CHARGING) {
                            batteryRepository.updateChargingSessionWithSnapshot(snapshot)
                        } else {
                            batteryRepository.finalizeActiveChargingSession(snapshot)
                        }
                        if (saved) {
                            WidgetUpdateHelper.requestAllUpdates(context)
                        }
                    }
                }
                alertEvaluator.evaluate(snapshot, prefs)
            }
        }
    }

    fun publishExternalSnapshot(snapshot: BatterySnapshot) {
        _latestSnapshot.value = snapshot
    }

    @Synchronized
    fun startObserving() {
        if (isRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_LOW)
            addAction(Intent.ACTION_BATTERY_OKAY)
        }
        val sticky = ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        _latestSnapshot.value = reader.readSnapshot(sticky)
        isRegistered = true
    }

    @Synchronized
    fun stopObserving() {
        if (!isRegistered) return
        runCatching { context.unregisterReceiver(receiver) }
        isRegistered = false
    }

    fun refreshNow() {
        scope.launch {
            val prefs = preferencesRepository.preferences.first()
            val snap = reader.readSnapshot(prefs = prefs)
            _latestSnapshot.value = snap
            if (prefs.monitoringEnabled) {
                batteryRepository.recordSnapshotIfUseful(snap)
                alertEvaluator.evaluate(snap, prefs)
            }
        }
    }
}
