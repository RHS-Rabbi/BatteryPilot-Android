package com.batterypilot.app.domain.usecase

import com.batterypilot.app.domain.model.BatteryChargeStatus
import com.batterypilot.app.domain.model.BatteryHealthEstimate
import com.batterypilot.app.domain.model.BatterySnapshot
import com.batterypilot.app.domain.model.ChargeSpeedCategory
import com.batterypilot.app.domain.model.ChargingSession
import com.batterypilot.app.domain.model.ConfidenceLevel
import com.batterypilot.app.domain.model.DiagnosisItem
import com.batterypilot.app.domain.model.DiagnosisSeverity
import com.batterypilot.app.domain.model.DrainAnalysis
import com.batterypilot.app.domain.model.TemperatureStats
import com.batterypilot.app.domain.model.UserPreferences

/**
 * Transparent rule-based battery diagnosis engine.
 * Never claims certainty about physical hardware defects; always cites the data basis.
 */
class RunDiagnosisUseCase {

    operator fun invoke(
        latestSnapshot: BatterySnapshot?,
        health: BatteryHealthEstimate,
        drain: DrainAnalysis,
        temperatureStats: TemperatureStats,
        recentSessions: List<ChargingSession>,
        preferences: UserPreferences
    ): List<DiagnosisItem> {
        val findings = mutableListOf<DiagnosisItem>()

        // 1. Elevated temperature rule
        val currentTemp = latestSnapshot?.temperatureC
        val isCharging = latestSnapshot?.status == BatteryChargeStatus.CHARGING
        if (currentTemp != null) {
            val threshold = if (isCharging) preferences.chargingTempWarningC else preferences.highTempAlertC
            if (currentTemp >= threshold) {
                findings.add(
                    DiagnosisItem(
                        id = "high_temp",
                        severity = DiagnosisSeverity.WARNING,
                        titleResKey = "diag_high_temp_title",
                        summary = "Current battery temperature is ${String.format("%.1f", currentTemp)} °C (above your ${String.format("%.1f", threshold)} °C alert threshold).",
                        recommendation = "Your battery temperature is elevated. Stop intensive activities, move away from direct heat, and allow your phone to cool down.",
                        basis = "Live BatteryManager temperature reading"
                    )
                )
            }
        }

        // 2. High historical max charging temperature
        val maxTemp = temperatureStats.maxC
        if (maxTemp != null && maxTemp >= 44.0f && findings.none { it.id == "high_temp" }) {
            findings.add(
                DiagnosisItem(
                    id = "peak_temp_history",
                    severity = DiagnosisSeverity.ADVISORY,
                    titleResKey = "diag_peak_temp_title",
                    summary = "Recorded peak battery temperature reached ${String.format("%.1f", maxTemp)} °C.",
                    recommendation = "Avoid heavy gaming or thick insulating cases while fast charging to reduce thermal stress over time.",
                    basis = "Historical temperature snapshots"
                )
            )
        }

        // 3. Excessive overnight / idle drain
        val overnightDrain = drain.overnightDrainAvgPerHour
        if (overnightDrain != null && overnightDrain >= preferences.idleDrainAlertThresholdPerHour) {
            findings.add(
                DiagnosisItem(
                    id = "overnight_drain",
                    severity = DiagnosisSeverity.ADVISORY,
                    titleResKey = "diag_overnight_drain_title",
                    summary = "Average overnight standby drain is ${String.format("%.2f", overnightDrain)}%/hr.",
                    recommendation = "Check background applications, mobile network signal strength, and automatic sync activity. Android background limits can also vary readings.",
                    basis = "Completed overnight drain tests"
                )
            )
        }

        // 4. Slow charging detection
        val lastSession = recentSessions.firstOrNull()
        if (lastSession != null && lastSession.speedCategory == ChargeSpeedCategory.SLOW && lastSession.durationMs > 10 * 60_000L) {
            findings.add(
                DiagnosisItem(
                    id = "slow_charging",
                    severity = DiagnosisSeverity.ADVISORY,
                    titleResKey = "diag_slow_charge_title",
                    summary = "Recent charging session averaged slow power delivery (${lastSession.averagePowerWatts?.let { String.format("%.1f W", it) } ?: "low current"}).",
                    recommendation = "Check your charging cable, adapter, and charging port for debris or wear. Note that charging naturally slows down above 80%.",
                    basis = "Most recent charging session log"
                )
            )
        }

        // 5. Reduced estimated capacity (only reported when confidence is Medium or High)
        val healthPct = health.healthPercent
        if (healthPct != null && healthPct < 80.0 &&
            (health.confidence == ConfidenceLevel.MEDIUM || health.confidence == ConfidenceLevel.HIGH)
        ) {
            findings.add(
                DiagnosisItem(
                    id = "reduced_capacity",
                    severity = DiagnosisSeverity.WARNING,
                    titleResKey = "diag_reduced_capacity_title",
                    summary = "Estimated full-charge capacity is ${String.format("%.1f", healthPct)}% of design capacity across ${health.validSessionCount} valid sessions.",
                    recommendation = "Continue monitoring across multiple full or partial charging sessions. If short battery life affects daily use, consider professional battery inspection.",
                    basis = "Weighted charging-session capacity estimate (${health.confidence.name})"
                )
            )
        } else if (health.confidence == ConfidenceLevel.INSUFFICIENT_DATA || health.confidence == ConfidenceLevel.LOW) {
            findings.add(
                DiagnosisItem(
                    id = "insufficient_health_data",
                    severity = DiagnosisSeverity.INFO,
                    titleResKey = "diag_more_data_title",
                    summary = "Health estimate confidence is currently ${health.confidence.name.replace("_", " ").lowercase()}.",
                    recommendation = "Complete at least 2 charging sessions of 15%+ gain and set your exact design capacity to improve estimation reliability.",
                    basis = "${health.validSessionCount} qualifying session(s) analyzed"
                )
            )
        }

        // 6. Unusual discharge rate
        val hourlyDrain = drain.hourlyDrainPercent
        if (hourlyDrain != null && hourlyDrain >= 12.0) {
            findings.add(
                DiagnosisItem(
                    id = "rapid_drain",
                    severity = DiagnosisSeverity.ADVISORY,
                    titleResKey = "diag_rapid_drain_title",
                    summary = "Recent discharge rate averaged ${String.format("%.1f", hourlyDrain)}%/hr.",
                    recommendation = "Observe battery discharge trends and check recently installed applications or high screen brightness. If sudden percentage drops persist, consider a battery inspection.",
                    basis = "Recent discharging snapshot interval"
                )
            )
        }

        if (findings.isEmpty()) {
            findings.add(
                DiagnosisItem(
                    id = "nominal",
                    severity = DiagnosisSeverity.INFO,
                    titleResKey = "diag_nominal_title",
                    summary = "No concerning patterns were detected in your available local battery records.",
                    recommendation = "Keep monitoring normally. BatteryPilot uses event-based sampling and runs offline with minimal overhead.",
                    basis = "Rule-based check of local Room history"
                )
            )
        }

        return findings
    }
}
