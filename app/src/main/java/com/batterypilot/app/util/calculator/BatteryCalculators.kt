package com.batterypilot.app.util.calculator

import com.batterypilot.app.domain.model.BatteryPlugType
import com.batterypilot.app.domain.model.ChargeSpeedCategory
import com.batterypilot.app.domain.model.ConfidenceLevel
import com.batterypilot.app.domain.model.CurrentPolarityMode
import com.batterypilot.app.domain.model.CurrentUnitMode
import com.batterypilot.app.util.constants.BatteryConstants
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Auto-detects and normalizes battery current units (µA vs mA) and sign polarity
 * across all Android OEMs, with optional manual calibration from Settings.
 */
object CurrentPolarityResolver {
    fun resolveSignedCurrentMa(
        rawCurrent: Int?,
        isCharging: Boolean,
        unitMode: CurrentUnitMode = CurrentUnitMode.AUTO,
        polarityMode: CurrentPolarityMode = CurrentPolarityMode.AUTO
    ): Double? {
        if (rawCurrent == null || rawCurrent == 0 || rawCurrent == Int.MIN_VALUE) return null
        val microAmps = normalizeRawToMicroAmps(rawCurrent, unitMode) ?: return null
        val magnitudeMa = abs(microAmps) / 1000.0
        // Filter unrealistic noise spikes from faulty fuel-gauge drivers
        if (magnitudeMa > 25_000.0) return null

        return when (polarityMode) {
            CurrentPolarityMode.AUTO -> if (isCharging) magnitudeMa else -magnitudeMa
            CurrentPolarityMode.NORMAL_POSITIVE_CHARGE -> microAmps / 1000.0
            CurrentPolarityMode.INVERTED -> -(microAmps / 1000.0)
        }
    }

    /**
     * Converts raw reading into micro-amps (µA).
     * AUTO mode detects OEM ROMs that report mA instead of µA.
     */
    fun normalizeRawToMicroAmps(
        raw: Int,
        unitMode: CurrentUnitMode = CurrentUnitMode.AUTO
    ): Int? {
        if (raw == 0 || raw == Int.MIN_VALUE) return null
        return when (unitMode) {
            CurrentUnitMode.MICRO_AMPS -> raw
            CurrentUnitMode.MILLI_AMPS -> raw * 1000
            CurrentUnitMode.AUTO -> if (abs(raw) < 12_000) raw * 1000 else raw
        }
    }
}

object BatteryCalculators {

    fun celsiusToFahrenheit(celsius: Float): Float = (celsius * 9f / 5f) + 32f

    fun calculatePowerWatts(currentMa: Double?, voltageMv: Int?): Double? {
        if (currentMa == null || voltageMv == null || voltageMv <= 0) return null
        val absAmps = abs(currentMa) / 1000.0
        val volts = voltageMv / 1000.0
        return absAmps * volts
    }

    fun estimateHealthPercent(estimatedCapacityMah: Double?, designCapacityMah: Double?): Double? {
        if (estimatedCapacityMah == null || designCapacityMah == null || designCapacityMah <= 0.0) {
            return null
        }
        return ((estimatedCapacityMah / designCapacityMah) * 100.0).coerceIn(0.0, 120.0)
    }

    fun estimateSessionFullCapacityMah(accumulatedChargeMah: Double, deltaPercent: Int): Double? {
        if (accumulatedChargeMah <= 0.0 || deltaPercent <= 0) return null
        return accumulatedChargeMah / (deltaPercent / 100.0)
    }

    fun resolveConfidence(validSessionCount: Int, totalDeltaPercent: Int): ConfidenceLevel {
        return when {
            validSessionCount >= BatteryConstants.HIGH_CONFIDENCE_SESSION_COUNT &&
                totalDeltaPercent >= BatteryConstants.HIGH_CONFIDENCE_TOTAL_DELTA_PERCENT -> ConfidenceLevel.HIGH
            validSessionCount >= BatteryConstants.MEDIUM_CONFIDENCE_SESSION_COUNT &&
                totalDeltaPercent >= BatteryConstants.MEDIUM_CONFIDENCE_TOTAL_DELTA_PERCENT -> ConfidenceLevel.MEDIUM
            validSessionCount >= 1 && totalDeltaPercent >= BatteryConstants.MIN_SESSION_DELTA_PERCENT_FOR_HEALTH -> ConfidenceLevel.LOW
            else -> ConfidenceLevel.INSUFFICIENT_DATA
        }
    }

    fun estimateRemainingCapacityMah(
        levelPercent: Int,
        estimatedFullCapacityMah: Double?,
        designCapacityMah: Double?
    ): Double? {
        val baseline = estimatedFullCapacityMah ?: designCapacityMah ?: return null
        return baseline * (levelPercent.coerceIn(0, 100) / 100.0)
    }

    fun estimateTimeToFullMinutes(
        currentPercent: Int,
        targetPercent: Int = 100,
        fullCapacityMah: Double?,
        chargingCurrentMa: Double?
    ): Int? {
        if (fullCapacityMah == null || fullCapacityMah <= 0.0) return null
        if (chargingCurrentMa == null || chargingCurrentMa <= 50.0) return null
        val missingPercent = (targetPercent - currentPercent).coerceAtLeast(0)
        if (missingPercent == 0) return 0
        val missingMah = fullCapacityMah * (missingPercent / 100.0)
        val taperFactor = if (currentPercent >= 80) 1.35 else 1.12
        return ((missingMah / chargingCurrentMa) * 60.0 * taperFactor).roundToInt().coerceIn(1, 1440)
    }

    fun classifyChargingSpeed(powerWatts: Double?, plugType: BatteryPlugType): ChargeSpeedCategory {
        if (powerWatts == null) {
            return when (plugType) {
                BatteryPlugType.USB -> ChargeSpeedCategory.SLOW
                BatteryPlugType.AC, BatteryPlugType.WIRELESS -> ChargeSpeedCategory.NORMAL
                else -> ChargeSpeedCategory.UNKNOWN
            }
        }
        return when {
            powerWatts < 7.5 -> ChargeSpeedCategory.SLOW
            powerWatts < 18.0 -> ChargeSpeedCategory.NORMAL
            powerWatts < 35.0 -> ChargeSpeedCategory.FAST
            else -> ChargeSpeedCategory.ULTRA_FAST
        }
    }

    fun calculateEquivalentCycles(cumulativeChargedPercent: Double): Double {
        return max(0.0, cumulativeChargedPercent) / 100.0
    }

    fun calculateHourlyDrainRate(percentLost: Int, durationMs: Long): Double? {
        if (durationMs <= 0L) return null
        val hours = durationMs / 3_600_000.0
        if (hours < 0.05) return null
        return max(0.0, percentLost.toDouble()) / hours
    }

    /**
     * Deep sleep percentage computed from real kernel timers:
     * deepSleep = (elapsedRealtimeDelta - uptimeDelta) / elapsedRealtimeDelta * 100.
     */
    fun calculateDeepSleepPercent(
        startElapsedRealtimeMs: Long,
        endElapsedRealtimeMs: Long,
        startUptimeMs: Long,
        endUptimeMs: Long
    ): Double? {
        val elapsedDelta = endElapsedRealtimeMs - startElapsedRealtimeMs
        val uptimeDelta = endUptimeMs - startUptimeMs
        if (elapsedDelta <= 60_000L || uptimeDelta < 0L) return null
        val deepSleepMs = (elapsedDelta - uptimeDelta).coerceIn(0L, elapsedDelta)
        return (deepSleepMs.toDouble() / elapsedDelta.toDouble()) * 100.0
    }
}
