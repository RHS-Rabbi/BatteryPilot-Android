package com.batterypilot.app

import com.batterypilot.app.domain.model.BatteryPlugType
import com.batterypilot.app.domain.model.ChargeSpeedCategory
import com.batterypilot.app.domain.model.ConfidenceLevel
import com.batterypilot.app.domain.model.CurrentPolarityMode
import com.batterypilot.app.domain.model.CurrentUnitMode
import com.batterypilot.app.util.calculator.BatteryCalculators
import com.batterypilot.app.util.calculator.CurrentPolarityResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BatteryCalculatorsTest {

    @Test
    fun healthPercentFormulaMatchesSpec() {
        val result = BatteryCalculators.estimateHealthPercent(3480.0, 4000.0)
        assertNotNull(result)
        assertEquals(87.0, result!!, 0.01)
    }

    @Test
    fun confidenceLevelsScaleWithSessionsAndDelta() {
        assertEquals(ConfidenceLevel.INSUFFICIENT_DATA, BatteryCalculators.resolveConfidence(0, 0))
        assertEquals(ConfidenceLevel.LOW, BatteryCalculators.resolveConfidence(1, 25))
        assertEquals(ConfidenceLevel.MEDIUM, BatteryCalculators.resolveConfidence(2, 70))
        assertEquals(ConfidenceLevel.HIGH, BatteryCalculators.resolveConfidence(5, 210))
    }

    @Test
    fun equivalentCyclesAccumulateProportionally() {
        assertEquals(0.5, BatteryCalculators.calculateEquivalentCycles(50.0), 0.001)
        assertEquals(2.35, BatteryCalculators.calculateEquivalentCycles(235.0), 0.001)
    }

    @Test
    fun currentPolarityHandlesAutoAndManualCalibration() {
        val autoCharging = CurrentPolarityResolver.resolveSignedCurrentMa(
            rawCurrent = -2500,
            isCharging = true,
            unitMode = CurrentUnitMode.AUTO,
            polarityMode = CurrentPolarityMode.AUTO
        )
        assertEquals(2500.0, autoCharging!!, 0.1)

        val invertedManual = CurrentPolarityResolver.resolveSignedCurrentMa(
            rawCurrent = -2_500_000,
            isCharging = false,
            unitMode = CurrentUnitMode.MICRO_AMPS,
            polarityMode = CurrentPolarityMode.INVERTED
        )
        assertEquals(2500.0, invertedManual!!, 0.1)
    }

    @Test
    fun deepSleepPercentageCalculatesFromKernelTimers() {
        // 8 hours elapsed (28,800,000 ms), 24 min awake (1,440,000 ms) => 95% deep sleep
        val pct = BatteryCalculators.calculateDeepSleepPercent(
            startElapsedRealtimeMs = 0L,
            endElapsedRealtimeMs = 28_800_000L,
            startUptimeMs = 0L,
            endUptimeMs = 1_440_000L
        )
        assertNotNull(pct)
        assertEquals(95.0, pct!!, 0.01)
    }

    @Test
    fun overnightHourlyDrainMatchesExample() {
        val rate = BatteryCalculators.calculateHourlyDrainRate(percentLost = 6, durationMs = 7 * 3_600_000L)
        assertNotNull(rate)
        assertEquals(0.857, rate!!, 0.01)
    }

    @Test
    fun powerAndChargingSpeedClassificationWork() {
        val watts = BatteryCalculators.calculatePowerWatts(currentMa = 4500.0, voltageMv = 4200)
        assertEquals(18.9, watts!!, 0.05)
        assertEquals(ChargeSpeedCategory.FAST, BatteryCalculators.classifyChargingSpeed(watts, BatteryPlugType.AC))
        assertEquals(ChargeSpeedCategory.SLOW, BatteryCalculators.classifyChargingSpeed(4.5, BatteryPlugType.USB))
    }

    @Test
    fun invalidInputsReturnNullSafely() {
        assertNull(BatteryCalculators.estimateHealthPercent(3000.0, 0.0))
        assertNull(BatteryCalculators.estimateSessionFullCapacityMah(1000.0, 0))
        assertNull(CurrentPolarityResolver.resolveSignedCurrentMa(Int.MIN_VALUE, true))
    }
}
