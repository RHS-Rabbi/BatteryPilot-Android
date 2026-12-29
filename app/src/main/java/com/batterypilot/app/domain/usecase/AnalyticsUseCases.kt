package com.batterypilot.app.domain.usecase

import com.batterypilot.app.domain.model.BatteryChargeStatus
import com.batterypilot.app.domain.model.BatterySnapshot
import com.batterypilot.app.domain.model.ChargingSession
import com.batterypilot.app.domain.model.DrainAnalysis
import com.batterypilot.app.domain.model.HistoryPoint
import com.batterypilot.app.domain.model.OvernightDrainTest
import com.batterypilot.app.domain.model.TemperatureStats
import kotlin.math.abs

class AnalyzeDrainUseCase {

    operator fun invoke(
        snapshots: List<BatterySnapshot>,
        chargingSessions: List<ChargingSession>,
        overnightTests: List<OvernightDrainTest>
    ): DrainAnalysis {
        val avgDeepSleep = overnightTests.mapNotNull { it.deepSleepPercent }
            .takeIf { it.isNotEmpty() }?.average()
        val completedTests = overnightTests.filter { !it.isActive && it.avgDrainPerHour != null }
        val overnightAvg = completedTests.mapNotNull { it.avgDrainPerHour }
            .takeIf { it.isNotEmpty() }?.average()

        if (snapshots.size < 2) {
            val avgChargeMs = chargingSessions.filter { !it.isActive }.map { it.durationMs }
                .takeIf { it.isNotEmpty() }?.average()?.toLong() ?: 0L
            return DrainAnalysis(
                hourlyDrainPercent = null,
                dailyDrainPercent = null,
                screenOnDrainPerHour = null,
                screenOffDrainPerHour = null,
                idleDrainPerHour = overnightAvg,
                overnightDrainAvgPerHour = overnightAvg,
                avgDeepSleepPercent = avgDeepSleep,
                dischargeRateMa = null,
                screenOnDurationMs = 0L,
                screenOffDurationMs = 0L,
                avgChargingDurationMs = avgChargeMs,
                avgDischargingDurationMs = 0L
            )
        }

        val sorted = snapshots.sortedBy { it.timestampMs }
        var screenOnMs = 0L
        var screenOnLoss = 0.0
        var screenOffMs = 0L
        var screenOffLoss = 0.0
        var totalDischargeMs = 0L
        var totalDischargeLoss = 0.0
        val dischargingCurrents = mutableListOf<Double>()

        for (i in 1 until sorted.size) {
            val prev = sorted[i - 1]
            val curr = sorted[i]
            val dt = curr.timestampMs - prev.timestampMs
            if (dt <= 0L || dt > 6 * 3_600_000L) continue

            val isDischargingInterval = prev.status != BatteryChargeStatus.CHARGING &&
                curr.status != BatteryChargeStatus.CHARGING

            if (isDischargingInterval) {
                val loss = (prev.levelPercent - curr.levelPercent).coerceAtLeast(0).toDouble()
                totalDischargeMs += dt
                totalDischargeLoss += loss
                if (prev.isScreenOn && curr.isScreenOn) {
                    screenOnMs += dt
                    screenOnLoss += loss
                } else if (!prev.isScreenOn && !curr.isScreenOn) {
                    screenOffMs += dt
                    screenOffLoss += loss
                }
                curr.currentMa?.let { dischargingCurrents.add(abs(it)) }
            }
        }

        val hourlyDrain = if (totalDischargeMs >= 15 * 60_000L) {
            totalDischargeLoss / (totalDischargeMs / 3_600_000.0)
        } else null
        val screenOnRate = if (screenOnMs >= 10 * 60_000L) {
            screenOnLoss / (screenOnMs / 3_600_000.0)
        } else null
        val screenOffRate = if (screenOffMs >= 15 * 60_000L) {
            screenOffLoss / (screenOffMs / 3_600_000.0)
        } else null

        val avgChargingDurationMs = chargingSessions
            .filter { !it.isActive && it.durationMs > 0L }
            .map { it.durationMs }
            .takeIf { it.isNotEmpty() }?.average()?.toLong() ?: 0L

        val dischargeSessions = (totalDischargeMs / (chargingSessions.size.coerceAtLeast(1)))

        return DrainAnalysis(
            hourlyDrainPercent = hourlyDrain,
            dailyDrainPercent = hourlyDrain?.times(24.0),
            screenOnDrainPerHour = screenOnRate,
            screenOffDrainPerHour = screenOffRate,
            idleDrainPerHour = screenOffRate ?: overnightAvg,
            overnightDrainAvgPerHour = overnightAvg,
            avgDeepSleepPercent = avgDeepSleep,
            dischargeRateMa = dischargingCurrents.takeIf { it.isNotEmpty() }?.average(),
            screenOnDurationMs = screenOnMs,
            screenOffDurationMs = screenOffMs,
            avgChargingDurationMs = avgChargingDurationMs,
            avgDischargingDurationMs = dischargeSessions
        )
    }
}

class ComputeTemperatureStatsUseCase {

    operator fun invoke(snapshots: List<BatterySnapshot>): TemperatureStats {
        val withTemp = snapshots.filter { it.temperatureC != null }
        if (withTemp.isEmpty()) {
            return TemperatureStats(null, null, null, null, null, null, emptyList())
        }
        val temps = withTemp.mapNotNull { it.temperatureC }
        val chargingTemps = withTemp
            .filter { it.status == BatteryChargeStatus.CHARGING }
            .mapNotNull { it.temperatureC }
        val dischargingTemps = withTemp
            .filter { it.status != BatteryChargeStatus.CHARGING }
            .mapNotNull { it.temperatureC }

        return TemperatureStats(
            currentC = withTemp.lastOrNull()?.temperatureC,
            minC = temps.minOrNull(),
            maxC = temps.maxOrNull(),
            avgC = temps.average().toFloat(),
            avgChargingC = chargingTemps.takeIf { it.isNotEmpty() }?.average()?.toFloat(),
            avgDischargingC = dischargingTemps.takeIf { it.isNotEmpty() }?.average()?.toFloat(),
            history = withTemp.takeLast(60).map {
                HistoryPoint(timestampMs = it.timestampMs, value = it.temperatureC!!.toDouble())
            }
        )
    }
}
