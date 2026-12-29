package com.batterypilot.app.service.battery

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import com.batterypilot.app.domain.model.AppScreenTimeEntry
import com.batterypilot.app.domain.model.AppScreenTimeResult

/**
 * Optional Screen-Time reader using UsageStatsManager.
 * Strictly displays foreground screen time ONLY—never per-app battery consumption.
 */
class AppUsageReader(private val context: Context) {

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun readScreenTimeLast24h(): AppScreenTimeResult {
        if (!hasUsageStatsPermission()) {
            return AppScreenTimeResult.PermissionRequired(
                explanation = "Optional Usage Access permission is required to view foreground app screen time. BatteryPilot does not display or estimate per-app battery consumption."
            )
        }

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return AppScreenTimeResult.Unavailable("UsageStatsManager is not available on this device.")

        val end = System.currentTimeMillis()
        val start = end - 24 * 3_600_000L
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
            ?.filter { it.totalTimeInForeground >= 60_000L }
            ?.groupBy { it.packageName }
            ?.map { (pkg, list) ->
                val label = runCatching {
                    val info = context.packageManager.getApplicationInfo(pkg, 0)
                    context.packageManager.getApplicationLabel(info).toString()
                }.getOrDefault(pkg)
                AppScreenTimeEntry(
                    packageName = pkg,
                    appLabel = label,
                    foregroundTimeMs = list.sumOf { it.totalTimeInForeground }
                )
            }
            ?.sortedByDescending { it.foregroundTimeMs }
            ?.take(20)
            .orEmpty()

        return if (stats.isEmpty()) {
            AppScreenTimeResult.Unavailable("No foreground screen-time records are available for the past 24 hours.")
        } else {
            AppScreenTimeResult.Available(
                entries = stats,
                notice = "Foreground screen time only (from Usage Access). BatteryPilot does not show per-app battery consumption."
            )
        }
    }
}
