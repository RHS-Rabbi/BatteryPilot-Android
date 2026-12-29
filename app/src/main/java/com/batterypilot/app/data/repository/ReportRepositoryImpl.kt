package com.batterypilot.app.data.repository

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Build
import com.batterypilot.app.domain.model.BatteryChargeStatus
import com.batterypilot.app.domain.model.BatteryPlugType
import com.batterypilot.app.domain.model.BatterySnapshot
import com.batterypilot.app.domain.repository.BatteryRepository
import com.batterypilot.app.domain.repository.PreferencesRepository
import com.batterypilot.app.domain.repository.ReportRepository
import com.batterypilot.app.domain.usecase.AnalyzeDrainUseCase
import com.batterypilot.app.domain.usecase.CalculateBatteryHealthUseCase
import com.batterypilot.app.domain.usecase.ComputeTemperatureStatsUseCase
import com.batterypilot.app.domain.usecase.RunDiagnosisUseCase
import com.batterypilot.app.util.calculator.BatteryCalculators
import com.batterypilot.app.util.formatter.BatteryFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

class ReportRepositoryImpl(
    private val context: Context,
    private val batteryRepository: BatteryRepository,
    private val preferencesRepository: PreferencesRepository,
    private val calculateHealthUseCase: CalculateBatteryHealthUseCase,
    private val analyzeDrainUseCase: AnalyzeDrainUseCase,
    private val tempStatsUseCase: ComputeTemperatureStatsUseCase,
    private val diagnosisUseCase: RunDiagnosisUseCase
) : ReportRepository {

    private fun reportsDir(): File = File(context.filesDir, "reports").apply { mkdirs() }
    private fun backupsDir(): File = File(context.filesDir, "backups").apply { mkdirs() }

    override suspend fun exportCsvReport(): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val prefs = preferencesRepository.preferences.first()
            val snapshots = batteryRepository.getAllSnapshots()
            val sessions = batteryRepository.getAllSessions()
            val tests = batteryRepository.getAllOvernightTests()
            val file = File(reportsDir(), "BatteryPilot_Report_${System.currentTimeMillis()}.csv")
            val sb = StringBuilder()

            sb.appendLine("# BatteryPilot – Smart Battery Health Monitor Report")
            sb.appendLine("# Device,${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT})")
            sb.appendLine("# Generated,${BatteryFormatters.formatTimestamp(System.currentTimeMillis())}")
            sb.appendLine("# Note,Capacity health and cycle counts are software estimates unless explicitly marked MEASURED.")
            sb.appendLine()
            sb.appendLine("[CHARGING SESSIONS]")
            sb.appendLine("Start,End,Start %,End %,Delta %,Duration Min,Avg Current mA,Avg Voltage mV,Avg Power W,Max Temp C,Accumulated mAh,Estimated Full mAh,Speed,Used ChargeCounter")
            sessions.forEach { s ->
                sb.appendLine(
                    listOf(
                        BatteryFormatters.formatTimestamp(s.startTimeMs),
                        s.endTimeMs?.let { BatteryFormatters.formatTimestamp(it) } ?: "Active",
                        s.startLevelPercent,
                        s.endLevelPercent,
                        s.deltaPercent,
                        s.durationMs / 60_000L,
                        s.averageCurrentMa?.let { String.format("%.0f", it) } ?: "",
                        s.averageVoltageMv ?: "",
                        s.averagePowerWatts?.let { String.format("%.2f", it) } ?: "",
                        s.maxTemperatureC?.let { String.format("%.1f", it) } ?: "",
                        String.format("%.1f", s.accumulatedChargeMah),
                        s.estimatedFullCapacityMah?.let { String.format("%.0f", it) } ?: "",
                        s.speedCategory.name,
                        s.usedHardwareChargeCounter
                    ).joinToString(",")
                )
            }
            sb.appendLine()
            sb.appendLine("[OVERNIGHT DRAIN TESTS]")
            sb.appendLine("Start,End,Start %,End %,Total Drain %,Duration Min,Avg %/hr")
            tests.forEach { t ->
                sb.appendLine(
                    listOf(
                        BatteryFormatters.formatTimestamp(t.startTimeMs),
                        t.endTimeMs?.let { BatteryFormatters.formatTimestamp(it) } ?: "Active",
                        t.startLevelPercent,
                        t.endLevelPercent ?: "",
                        t.totalDrainPercent ?: "",
                        t.durationMs / 60_000L,
                        t.avgDrainPerHour?.let { String.format("%.2f", it) } ?: ""
                    ).joinToString(",")
                )
            }
            sb.appendLine()
            sb.appendLine("[SNAPSHOTS]")
            sb.appendLine("Timestamp,Level %,Status,Plug,Temp C,Voltage mV,Current mA,ChargeCounter mAh,Screen On")
            snapshots.forEach { sn ->
                sb.appendLine(
                    listOf(
                        BatteryFormatters.formatTimestamp(sn.timestampMs),
                        sn.levelPercent,
                        sn.status.name,
                        sn.plugType.name,
                        sn.temperatureC?.let { String.format("%.1f", it) } ?: "",
                        sn.voltageMv ?: "",
                        sn.currentMa?.let { String.format("%.0f", it) } ?: "",
                        sn.chargeCounterMah?.let { String.format("%.0f", it) } ?: "",
                        sn.isScreenOn
                    ).joinToString(",")
                )
            }
            file.writeText(sb.toString())
            file
        }
    }

    override suspend fun exportPdfReport(): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val prefs = preferencesRepository.preferences.first()
            val snapshots = batteryRepository.getAllSnapshots()
            val sessions = batteryRepository.getAllSessions()
            val tests = batteryRepository.getAllOvernightTests()
            val latest = snapshots.lastOrNull()
            val cumulativePct = batteryRepository.observeCumulativeChargedPercent().first()
            val health = calculateHealthUseCase(
                currentLevelPercent = latest?.levelPercent ?: 0,
                manualDesignCapacityMah = prefs.manualDesignCapacityMah,
                detectedDesignCapacityMah = null,
                completedSessions = sessions.filter { !it.isActive },
                hardwareCycleCount = latest?.hardwareCycleCount,
                replacementDateEpochMs = prefs.batteryReplacementDateMs
            )
            val drain = analyzeDrainUseCase(snapshots, sessions, tests)
            val tempStats = tempStatsUseCase(snapshots)
            val diagnosis = diagnosisUseCase(latest, health, drain, tempStats, sessions, prefs)

            val pdf = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas: Canvas = page.canvas

            val titlePaint = Paint().apply {
                color = Color.parseColor("#0F172A")
                textSize = 20f
                isFakeBoldText = true
            }
            val headingPaint = Paint().apply {
                color = Color.parseColor("#0F766E")
                textSize = 13f
                isFakeBoldText = true
            }
            val bodyPaint = Paint().apply {
                color = Color.parseColor("#1E293B")
                textSize = 10.5f
            }
            val mutedPaint = Paint().apply {
                color = Color.parseColor("#64748B")
                textSize = 9f
            }

            var y = 46f
            canvas.drawText("BatteryPilot – Battery Health Report", 40f, y, titlePaint)
            y += 18f
            canvas.drawText(
                "Device: ${Build.MANUFACTURER} ${Build.MODEL}  |  Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                40f, y, mutedPaint
            )
            y += 14f
            canvas.drawText("Generated: ${BatteryFormatters.formatTimestamp(System.currentTimeMillis())}", 40f, y, mutedPaint)
            y += 24f

            canvas.drawText("Battery Health Summary (Estimates & Measured Data)", 40f, y, headingPaint)
            y += 16f
            val healthLines = listOf(
                "Design Capacity: ${BatteryFormatters.formatCapacityMah(health.designCapacityMah)} (${health.designCapacitySource.name})",
                "Estimated Full Charge Capacity: ${BatteryFormatters.formatCapacityMah(health.estimatedFullCapacityMah)} (${health.estimatedCapacitySource.name})",
                "Estimated Battery Health: ${BatteryFormatters.formatPercent(health.healthPercent)} (Confidence: ${health.confidence.name})",
                "Estimated Equivalent Cycles: ${String.format("%.2f", BatteryCalculators.calculateEquivalentCycles(cumulativePct))}",
                "Hardware Cycle Count: ${health.hardwareCycleCount?.toString() ?: "Unavailable on this device/API"}"
            )
            healthLines.forEach {
                canvas.drawText(it, 48f, y, bodyPaint)
                y += 14f
            }

            y += 12f
            canvas.drawText("Temperature & Drain Statistics", 40f, y, headingPaint)
            y += 16f
            val statLines = listOf(
                "Current / Avg / Min / Max Temp: ${BatteryFormatters.formatTemperature(tempStats.currentC, prefs.temperatureUnit)} / ${BatteryFormatters.formatTemperature(tempStats.avgC, prefs.temperatureUnit)} / ${BatteryFormatters.formatTemperature(tempStats.minC, prefs.temperatureUnit)} / ${BatteryFormatters.formatTemperature(tempStats.maxC, prefs.temperatureUnit)}",
                "Avg Hourly Drain: ${drain.hourlyDrainPercent?.let { String.format("%.2f%%/hr", it) } ?: "Insufficient data"}",
                "Overnight Drain Avg: ${drain.overnightDrainAvgPerHour?.let { String.format("%.2f%%/hr", it) } ?: "No completed test yet"}",
                "Recorded Charging Sessions: ${sessions.size}  |  Overnight Tests: ${tests.size}  |  Snapshots: ${snapshots.size}"
            )
            statLines.forEach {
                canvas.drawText(it, 48f, y, bodyPaint)
                y += 14f
            }

            y += 12f
            canvas.drawText("Rule-Based Diagnosis & Recommendations", 40f, y, headingPaint)
            y += 16f
            diagnosis.take(6).forEach { item ->
                canvas.drawText("• [${item.severity.name}] ${item.summary.take(92)}", 48f, y, bodyPaint)
                y += 13f
                canvas.drawText("  ${item.recommendation.take(96)}", 48f, y, mutedPaint)
                y += 16f
            }

            y += 12f
            canvas.drawText("Recent Charging Sessions", 40f, y, headingPaint)
            y += 16f
            sessions.takeLast(8).reversed().forEach { s ->
                val line = "${BatteryFormatters.formatTimestamp(s.startTimeMs, "dd MMM HH:mm")}  ${s.startLevelPercent}%→${s.endLevelPercent}%  ${BatteryFormatters.formatDuration(s.durationMs)}  ${BatteryFormatters.formatPowerWatts(s.averagePowerWatts)}  Max ${BatteryFormatters.formatTemperature(s.maxTemperatureC, prefs.temperatureUnit)}"
                canvas.drawText(line, 48f, y, bodyPaint)
                y += 13f
            }

            y = 795f
            canvas.drawText(
                "Disclosure: Battery health, remaining capacity, and cycle counts are calculated estimates unless marked MEASURED.",
                40f, y, mutedPaint
            )
            y += 12f
            canvas.drawText(
                "Android restricts direct access to full-charge capacity and background polling on most devices.",
                40f, y, mutedPaint
            )

            pdf.finishPage(page)
            val file = File(reportsDir(), "BatteryPilot_Report_${System.currentTimeMillis()}.pdf")
            FileOutputStream(file).use { pdf.writeTo(it) }
            pdf.close()
            file
        }
    }

    override suspend fun exportJsonBackup(): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val snapshots = batteryRepository.getAllSnapshots()
            val root = JSONObject()
            root.put("schemaVersion", 1)
            root.put("exportedAt", System.currentTimeMillis())
            val snapArr = JSONArray()
            snapshots.forEach { sn ->
                snapArr.put(
                    JSONObject().apply {
                        put("timestampMs", sn.timestampMs)
                        put("levelPercent", sn.levelPercent)
                        put("status", sn.status.name)
                        put("plugType", sn.plugType.name)
                        sn.temperatureC?.let { put("temperatureC", it.toDouble()) }
                        sn.voltageMv?.let { put("voltageMv", it) }
                        sn.currentMa?.let { put("currentMa", it) }
                        sn.chargeCounterMah?.let { put("chargeCounterMah", it) }
                        put("isScreenOn", sn.isScreenOn)
                    }
                )
            }
            root.put("snapshots", snapArr)
            val file = File(backupsDir(), "BatteryPilot_Backup_${System.currentTimeMillis()}.json")
            file.writeText(root.toString(2))
            file
        }
    }

    override suspend fun restoreJsonBackup(jsonContent: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject(jsonContent)
            val snapArr = root.optJSONArray("snapshots") ?: JSONArray()
            var imported = 0
            for (i in 0 until snapArr.length()) {
                val obj = snapArr.getJSONObject(i)
                val snapshot = BatterySnapshot(
                    timestampMs = obj.getLong("timestampMs"),
                    levelPercent = obj.getInt("levelPercent"),
                    status = runCatching { BatteryChargeStatus.valueOf(obj.getString("status")) }
                        .getOrDefault(BatteryChargeStatus.UNKNOWN),
                    plugType = runCatching { BatteryPlugType.valueOf(obj.getString("plugType")) }
                        .getOrDefault(BatteryPlugType.UNKNOWN),
                    temperatureC = if (obj.has("temperatureC")) obj.getDouble("temperatureC").toFloat() else null,
                    voltageMv = if (obj.has("voltageMv")) obj.getInt("voltageMv") else null,
                    currentMa = if (obj.has("currentMa")) obj.getDouble("currentMa") else null,
                    chargeCounterMah = if (obj.has("chargeCounterMah")) obj.getDouble("chargeCounterMah") else null,
                    powerWatts = null,
                    technology = null,
                    isScreenOn = obj.optBoolean("isScreenOn", false)
                )
                if (batteryRepository.recordSnapshotIfUseful(snapshot, force = true)) {
                    imported++
                }
            }
            imported
        }
    }
}
