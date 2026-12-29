package com.batterypilot.app.domain.usecase

import com.batterypilot.app.domain.model.BatteryHealthEstimate
import com.batterypilot.app.domain.model.ChargingSession
import com.batterypilot.app.domain.model.DataSourceTag
import com.batterypilot.app.domain.model.HistoryPoint
import com.batterypilot.app.util.calculator.BatteryCalculators
import com.batterypilot.app.util.constants.BatteryConstants

class CalculateBatteryHealthUseCase {

    operator fun invoke(
        currentLevelPercent: Int,
        manualDesignCapacityMah: Int,
        detectedDesignCapacityMah: Double?,
        completedSessions: List<ChargingSession>,
        hardwareCycleCount: Int?,
        replacementDateEpochMs: Long?
    ): BatteryHealthEstimate {
        val (designMah, designSource) = when {
            manualDesignCapacityMah > 0 -> manualDesignCapacityMah.toDouble() to DataSourceTag.MANUAL
            detectedDesignCapacityMah != null && detectedDesignCapacityMah > 0 ->
                detectedDesignCapacityMah to DataSourceTag.MEASURED
            else -> null to DataSourceTag.UNAVAILABLE
        }

        // Only consider sessions long enough and with sufficient delta% to avoid noise
        val validSessions = completedSessions.filter { session ->
            !session.isActive &&
                session.estimatedFullCapacityMah != null &&
                session.estimatedFullCapacityMah in 500.0..15_000.0 &&
                session.deltaPercent >= BatteryConstants.MIN_SESSION_DELTA_PERCENT_FOR_HEALTH &&
                session.durationMs >= BatteryConstants.MIN_SESSION_DURATION_MS_FOR_HEALTH
        }

        val totalDeltaPercent = validSessions.sumOf { it.deltaPercent }
        val confidence = BatteryCalculators.resolveConfidence(validSessions.size, totalDeltaPercent)

        // Weighted average by deltaPercent so longer charges contribute more reliably
        val weightedCapacityMah = if (validSessions.isNotEmpty() && totalDeltaPercent > 0) {
            val sumWeighted = validSessions.sumOf { (it.estimatedFullCapacityMah ?: 0.0) * it.deltaPercent }
            sumWeighted / totalDeltaPercent.toDouble()
        } else {
            null
        }

        val estimatedSource = when {
            weightedCapacityMah == null -> DataSourceTag.UNAVAILABLE
            validSessions.all { it.usedHardwareChargeCounter } -> DataSourceTag.MEASURED
            else -> DataSourceTag.ESTIMATED
        }

        val healthPercent = BatteryCalculators.estimateHealthPercent(weightedCapacityMah, designMah)
        val degradationPercent = healthPercent?.let { (100.0 - it).coerceAtLeast(0.0) }
        val remainingMah = BatteryCalculators.estimateRemainingCapacityMah(
            levelPercent = currentLevelPercent,
            estimatedFullCapacityMah = weightedCapacityMah,
            designCapacityMah = designMah
        )

        val historyPoints = validSessions.map { session ->
            HistoryPoint(
                timestampMs = session.endTimeMs ?: session.startTimeMs,
                value = session.estimatedFullCapacityMah ?: 0.0,
                label = "${session.startLevelPercent}%→${session.endLevelPercent}%"
            )
        }

        return BatteryHealthEstimate(
            designCapacityMah = designMah,
            designCapacitySource = designSource,
            estimatedFullCapacityMah = weightedCapacityMah,
            estimatedCapacitySource = estimatedSource,
            healthPercent = healthPercent,
            remainingCapacityMah = remainingMah,
            confidence = confidence,
            validSessionCount = validSessions.size,
            totalAnalyzedDeltaPercent = totalDeltaPercent,
            degradationPercent = degradationPercent,
            capacityHistoryPoints = historyPoints,
            hardwareCycleCount = hardwareCycleCount,
            replacementDateEpochMs = replacementDateEpochMs
        )
    }
}
