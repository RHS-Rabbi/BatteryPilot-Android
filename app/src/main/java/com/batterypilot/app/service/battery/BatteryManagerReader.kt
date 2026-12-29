package com.batterypilot.app.service.battery

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import com.batterypilot.app.domain.model.BatteryChargeStatus
import com.batterypilot.app.domain.model.BatteryPlugType
import com.batterypilot.app.domain.model.BatterySnapshot
import com.batterypilot.app.domain.model.CurrentPolarityMode
import com.batterypilot.app.domain.model.CurrentUnitMode
import com.batterypilot.app.domain.model.UserPreferences
import com.batterypilot.app.util.calculator.BatteryCalculators
import com.batterypilot.app.util.calculator.CurrentPolarityResolver

/**
 * Reads authentic device battery metrics from Android BatteryManager & sticky ACTION_BATTERY_CHANGED.
 * Auto-detects current unit and sign, with manual calibration overrides from Settings.
 */
class BatteryManagerReader(private val context: Context) {

    private val batteryManager: BatteryManager? =
        context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    private val powerManager: PowerManager? =
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager

    fun readSnapshot(
        stickyIntent: Intent? = null,
        prefs: UserPreferences? = null
    ): BatterySnapshot {
        val intent = stickyIntent ?: context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )

        val levelRaw = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scaleRaw = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val levelPercent = if (levelRaw >= 0 && scaleRaw > 0) {
            ((levelRaw * 100f) / scaleRaw).toInt().coerceIn(0, 100)
        } else {
            batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 } ?: 0
        }

        val status = when (intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)) {
            BatteryManager.BATTERY_STATUS_CHARGING -> BatteryChargeStatus.CHARGING
            BatteryManager.BATTERY_STATUS_DISCHARGING -> BatteryChargeStatus.DISCHARGING
            BatteryManager.BATTERY_STATUS_FULL -> BatteryChargeStatus.FULL
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> BatteryChargeStatus.NOT_CHARGING
            else -> BatteryChargeStatus.UNKNOWN
        }

        val plugType = when (intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)) {
            BatteryManager.BATTERY_PLUGGED_AC -> BatteryPlugType.AC
            BatteryManager.BATTERY_PLUGGED_USB -> BatteryPlugType.USB
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> BatteryPlugType.WIRELESS
            else -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) == BatteryManager.BATTERY_PLUGGED_DOCK
            ) {
                BatteryPlugType.DOCK
            } else if (intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) == 0) {
                BatteryPlugType.NONE
            } else {
                BatteryPlugType.UNKNOWN
            }
        }

        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val temperatureC = if (tempTenths != Int.MIN_VALUE && tempTenths in -400..1200) {
            tempTenths / 10f
        } else null

        val voltageRaw = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1) ?: -1
        val voltageMv = when {
            voltageRaw in 1..20 -> voltageRaw * 1000
            voltageRaw in 2000..12000 -> voltageRaw
            else -> null
        }

        val isCharging = status == BatteryChargeStatus.CHARGING || status == BatteryChargeStatus.FULL
        val rawCurrentNow = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            ?.takeIf { it != 0 && it != Int.MIN_VALUE }
        val rawCurrentAvg = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)
            ?.takeIf { it != 0 && it != Int.MIN_VALUE }

        val unitMode = prefs?.currentUnitMode ?: CurrentUnitMode.AUTO
        val polarityMode = prefs?.currentPolarityMode ?: CurrentPolarityMode.AUTO
        val signedCurrentMa = CurrentPolarityResolver.resolveSignedCurrentMa(
            rawCurrent = rawCurrentNow ?: rawCurrentAvg,
            isCharging = isCharging,
            unitMode = unitMode,
            polarityMode = polarityMode
        )

        val chargeCounterMicroAh = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
        val chargeCounterMah = chargeCounterMicroAh
            ?.takeIf { it > 0 && it != Int.MIN_VALUE }
            ?.let { it / 1000.0 }

        val systemHealthLabel = when (intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure"
            else -> "Not available"
        }

        val technology = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)?.takeIf { it.isNotBlank() }

        // Cycle count ONLY where Android OS provides it (Android 14+ / API 34+)
        val hardwareCycleCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            intent?.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1)?.takeIf { it >= 0 }
        } else null

        val powerWatts = BatteryCalculators.calculatePowerWatts(signedCurrentMa, voltageMv)

        val chargingTechLabel = when (plugType) {
            BatteryPlugType.AC -> if (powerWatts != null && powerWatts >= 18.0) "Fast AC" else "AC Adapter"
            BatteryPlugType.USB -> "USB"
            BatteryPlugType.WIRELESS -> "Wireless"
            BatteryPlugType.DOCK -> "Dock"
            BatteryPlugType.NONE -> null
            BatteryPlugType.UNKNOWN -> null
        }

        return BatterySnapshot(
            timestampMs = System.currentTimeMillis(),
            levelPercent = levelPercent,
            status = status,
            plugType = plugType,
            temperatureC = temperatureC,
            voltageMv = voltageMv,
            currentMa = signedCurrentMa,
            chargeCounterMah = chargeCounterMah,
            powerWatts = powerWatts,
            technology = technology,
            isScreenOn = powerManager?.isInteractive ?: true,
            hardwareCycleCount = hardwareCycleCount,
            systemHealthLabel = systemHealthLabel,
            chargingTechLabel = chargingTechLabel
        )
    }

    @Suppress("PrivateApi")
    fun readSystemDesignCapacityMah(): Double? {
        return runCatching {
            val powerProfileClass = Class.forName("com.android.internal.os.PowerProfile")
            val constructor = powerProfileClass.getConstructor(Context::class.java)
            val powerProfile = constructor.newInstance(context)
            val method = powerProfileClass.getMethod("getBatteryCapacity")
            val value = method.invoke(powerProfile) as? Double
            value?.takeIf { it in 500.0..20_000.0 }
        }.getOrNull()
    }
}
