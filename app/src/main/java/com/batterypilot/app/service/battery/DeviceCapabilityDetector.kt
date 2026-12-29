package com.batterypilot.app.service.battery

import android.content.Context
import android.os.BatteryManager
import android.os.Build
import com.batterypilot.app.domain.model.DeviceCapabilities

class DeviceCapabilityDetector(private val context: Context) {

    fun detect(): DeviceCapabilities {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val currentNow = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val currentAvg = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)
        val chargeCounter = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)

        val supportsCurrentNow = currentNow != null && currentNow != Int.MIN_VALUE && currentNow != 0
        val supportsCurrentAvg = currentAvg != null && currentAvg != Int.MIN_VALUE && currentAvg != 0
        val supportsChargeCounter = chargeCounter != null && chargeCounter != Int.MIN_VALUE && chargeCounter > 0
        val supportsCycleCount = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

        val manufacturer = Build.MANUFACTURER.orEmpty()
        val model = Build.MODEL.orEmpty()
        val mfr = manufacturer.lowercase()

        val isDualCellCandidate = mfr in setOf("realme", "oppo", "oneplus", "vivo", "iqoo")

        val notes = mutableListOf<String>()
        when {
            mfr.contains("samsung") -> {
                notes.add("One UI device detected: if background charging alerts are delayed, set BatteryPilot to Unrestricted under App info → Battery.")
            }
            mfr.contains("xiaomi") || mfr.contains("redmi") || mfr.contains("poco") -> {
                notes.add("MIUI / HyperOS device detected: allow BatteryPilot under Autostart / Battery Saver (No restrictions) only if you want background charging alerts.")
            }
            mfr.contains("realme") || mfr.contains("oppo") || mfr.contains("oneplus") -> {
                notes.add("ColorOS / Realme UI / OxygenOS device detected: if alerts are delayed, allow background activity in App Battery Management.")
                notes.add("If your phone uses a dual-cell fast-charging battery, verify the total combined typical capacity (mAh) in Health settings.")
            }
            mfr.contains("vivo") || mfr.contains("iqoo") -> {
                notes.add("Funtouch OS / OriginOS device detected: check Background power consumption settings if charging alerts are delayed.")
            }
            mfr.contains("huawei") || mfr.contains("honor") -> {
                notes.add("EMUI / MagicOS device detected: disable automatic app launch restrictions for reliable charging notifications.")
            }
            else -> {
                notes.add("Works with standard Android BatteryManager APIs. Enter your phone's official typical battery capacity (mAh) in Health settings for accurate estimates.")
            }
        }

        if (supportsCurrentNow) {
            notes.add("BatteryPilot automatically normalizes inverted current signs and mA vs µA units across Android manufacturers.")
        } else {
            notes.add("Real-time battery current is not reported by this device's kernel. Power and capacity estimates may be limited.")
        }
        if (!supportsChargeCounter) {
            notes.add("Hardware charge counter unavailable on this device. Capacity estimates fall back to integrating charging current over time.")
        }
        if (!supportsCycleCount) {
            notes.add("Hardware cycle count API requires Android 14+ (API 34+) and OEM support. Equivalent cycles are estimated locally.")
        }

        return DeviceCapabilities(
            model = model,
            manufacturer = manufacturer,
            androidVersion = Build.VERSION.RELEASE.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT,
            supportsCurrentNow = supportsCurrentNow,
            supportsCurrentAverage = supportsCurrentAvg,
            supportsChargeCounter = supportsChargeCounter,
            supportsCycleCountApi = supportsCycleCount,
            isDualCellFastChargeLikely = isDualCellCandidate,
            notes = notes
        )
    }
}
