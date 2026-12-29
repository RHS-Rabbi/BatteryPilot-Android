package com.batterypilot.app.service.battery

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import java.util.Locale

data class MobileInfo(
    val manufacturer: String,
    val brand: String,
    val model: String,
    val device: String,
    val androidVersion: String,
    val apiLevel: String,
    val securityPatch: String,
    val buildDisplay: String,
    val hardware: String,
    val board: String,
    val supportedAbis: String,
    val totalRam: String,
    val availableRam: String,
    val screenResolution: String,
    val screenDensityDpi: String,
    val kernelVersion: String
)

/**
 * Reads genuine device hardware and Android OS metadata locally.
 * Zero extra permissions, zero network calls, returns "Not available" when missing.
 */
class DeviceInfoReader(private val context: Context) {

    fun read(): MobileInfo {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        val hasMem = runCatching { am?.getMemoryInfo(memInfo); am != null }.getOrDefault(false)

        val totalRamStr = if (hasMem && memInfo.totalMem > 0) {
            String.format(Locale.US, "%.2f GB", memInfo.totalMem / (1024.0 * 1024.0 * 1024.0))
        } else "Not available"

        val availRamStr = if (hasMem && memInfo.availMem > 0) {
            String.format(Locale.US, "%.2f GB", memInfo.availMem / (1024.0 * 1024.0 * 1024.0))
        } else "Not available"

        val dm = context.resources.displayMetrics
        val resolution = if (dm.widthPixels > 0 && dm.heightPixels > 0) {
            "${dm.widthPixels} × ${dm.heightPixels} px"
        } else "Not available"
        val density = if (dm.densityDpi > 0) "${dm.densityDpi} dpi" else "Not available"

        val kernel = runCatching { System.getProperty("os.version") }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: "Not available"

        val abis = Build.SUPPORTED_ABIS
            ?.takeIf { it.isNotEmpty() }
            ?.joinToString(", ")
            ?: "Not available"

        return MobileInfo(
            manufacturer = Build.MANUFACTURER?.takeIf { it.isNotBlank() }
                ?.replaceFirstChar { it.uppercase() } ?: "Not available",
            brand = Build.BRAND?.takeIf { it.isNotBlank() }
                ?.replaceFirstChar { it.uppercase() } ?: "Not available",
            model = Build.MODEL?.takeIf { it.isNotBlank() } ?: "Not available",
            device = Build.DEVICE?.takeIf { it.isNotBlank() } ?: "Not available",
            androidVersion = Build.VERSION.RELEASE?.takeIf { it.isNotBlank() } ?: "Not available",
            apiLevel = "API ${Build.VERSION.SDK_INT}",
            securityPatch = Build.VERSION.SECURITY_PATCH?.takeIf { it.isNotBlank() } ?: "Not available",
            buildDisplay = Build.DISPLAY?.takeIf { it.isNotBlank() } ?: "Not available",
            hardware = Build.HARDWARE?.takeIf { it.isNotBlank() } ?: "Not available",
            board = Build.BOARD?.takeIf { it.isNotBlank() } ?: "Not available",
            supportedAbis = abis,
            totalRam = totalRamStr,
            availableRam = availRamStr,
            screenResolution = resolution,
            screenDensityDpi = density,
            kernelVersion = kernel
        )
    }
}
