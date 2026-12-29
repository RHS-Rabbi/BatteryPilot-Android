package com.batterypilot.app.data.repository

import android.os.SystemClock
import com.batterypilot.app.data.database.BatteryPilotDatabase
import com.batterypilot.app.data.database.entity.BatterySnapshotEntity
import com.batterypilot.app.data.database.entity.ChargerCableTestEntity
import com.batterypilot.app.data.database.entity.ChargingSessionEntity
import com.batterypilot.app.data.database.entity.CycleRecordEntity
import com.batterypilot.app.data.database.entity.OvernightDrainTestEntity
import com.batterypilot.app.domain.model.BatteryChargeStatus
import com.batterypilot.app.domain.model.BatteryPlugType
import com.batterypilot.app.domain.model.BatterySnapshot
import com.batterypilot.app.domain.model.ChargeSpeedCategory
import com.batterypilot.app.domain.model.ChargerCableTest
import com.batterypilot.app.domain.model.ChargingSession
import com.batterypilot.app.domain.model.HistoryPoint
import com.batterypilot.app.domain.model.OvernightDrainTest
import com.batterypilot.app.domain.repository.BatteryRepository
import com.batterypilot.app.util.calculator.BatteryCalculators
import com.batterypilot.app.util.constants.BatteryConstants
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class BatteryRepositoryImpl(
    private val db: BatteryPilotDatabase
) : BatteryRepository {

    private val snapshotDao = db.snapshotDao()
    private val sessionDao = db.chargingSessionDao()
    private val overnightDao = db.overnightDrainTestDao()
    private val chargerTestDao = db.chargerCableTestDao()
    private val cycleDao = db.cycleRecordDao()

    private fun todayKey(epochMs: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(epochMs))

    override fun observeSnapshotsSince(sinceMs: Long): Flow<List<BatterySnapshot>> =
        snapshotDao.observeSince(sinceMs).map { list -> list.map { it.toDomain() } }

    override fun observeChargingSessions(): Flow<List<ChargingSession>> =
        sessionDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeActiveChargingSession(): Flow<ChargingSession?> =
        sessionDao.observeActiveSession().map { it?.toDomain() }

    override fun observeCompletedCapacitySessions(): Flow<List<ChargingSession>> =
        sessionDao.observeCompletedWithCapacity().map { list -> list.map { it.toDomain() } }

    override fun observeOvernightTests(): Flow<List<OvernightDrainTest>> =
        overnightDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeActiveOvernightTest(): Flow<OvernightDrainTest?> =
        overnightDao.observeActiveTest().map { it?.toDomain() }

    override fun observeChargerTests(): Flow<List<ChargerCableTest>> =
        chargerTestDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeActiveChargerTest(): Flow<ChargerCableTest?> =
        chargerTestDao.observeActiveTest().map { it?.toDomain() }

    override fun observeCycleHistory(): Flow<List<HistoryPoint>> =
        cycleDao.observeAll().map { records ->
            records.map {
                HistoryPoint(timestampMs = it.timestampMs, value = it.chargedPercentAdded / 100.0, label = it.dateKey)
            }
        }

    override fun observeCumulativeChargedPercent(): Flow<Double> =
        cycleDao.observeAll().map { list -> list.sumOf { it.chargedPercentAdded } }

    override fun observeTodayChargedPercent(): Flow<Double> =
        cycleDao.observeAll().map { list ->
            val key = todayKey()
            list.firstOrNull { it.dateKey == key }?.chargedPercentAdded ?: 0.0
        }

    override suspend fun recordSnapshotIfUseful(snapshot: BatterySnapshot, force: Boolean): Boolean {
        val latest = snapshotDao.getLatest()
        if (!force && latest != null) {
            val elapsedMs = snapshot.timestampMs - latest.timestampMs
            val isCharging = snapshot.status == BatteryChargeStatus.CHARGING
            val minInterval = when {
                isCharging -> BatteryConstants.MIN_SNAPSHOT_INTERVAL_CHARGING_MS
                snapshot.isScreenOn -> BatteryConstants.MIN_SNAPSHOT_INTERVAL_DISCHARGING_MS
                else -> BatteryConstants.MIN_SNAPSHOT_INTERVAL_IDLE_MS
            }
            val levelChanged = snapshot.levelPercent != latest.levelPercent
            val statusChanged = snapshot.status.name != latest.status
            val plugChanged = snapshot.plugType.name != latest.plugType
            val screenChanged = snapshot.isScreenOn != latest.isScreenOn
            val tempChanged = (snapshot.temperatureC != null && latest.temperatureC != null) &&
                abs(snapshot.temperatureC - latest.temperatureC) >= BatteryConstants.MIN_TEMP_CHANGE_DELTA_C
            val voltChanged = (snapshot.voltageMv != null && latest.voltageMv != null) &&
                abs(snapshot.voltageMv - latest.voltageMv) >= BatteryConstants.MIN_VOLTAGE_CHANGE_DELTA_MV

            if (!levelChanged && !statusChanged && !plugChanged && !screenChanged && !tempChanged && !voltChanged && elapsedMs < minInterval) {
                return false
            }
        }
        snapshotDao.insert(snapshot.toEntity())
        return true
    }

    override suspend fun updateChargingSessionWithSnapshot(snapshot: BatterySnapshot) {
        updateActiveChargerTest(snapshot)
        val active = sessionDao.getActiveSession()
        if (active == null) {
            sessionDao.insert(
                ChargingSessionEntity(
                    startTimeMs = snapshot.timestampMs,
                    endTimeMs = null,
                    startLevelPercent = snapshot.levelPercent,
                    endLevelPercent = snapshot.levelPercent,
                    plugType = snapshot.plugType.name,
                    averageCurrentMa = snapshot.currentMa?.let { abs(it) },
                    peakCurrentMa = snapshot.currentMa?.let { abs(it) },
                    averageVoltageMv = snapshot.voltageMv,
                    averagePowerWatts = snapshot.powerWatts,
                    maxTemperatureC = snapshot.temperatureC,
                    averageTemperatureC = snapshot.temperatureC,
                    accumulatedChargeMah = 0.0,
                    estimatedFullCapacityMah = null,
                    speedCategory = BatteryCalculators.classifyChargingSpeed(snapshot.powerWatts, snapshot.plugType).name,
                    isActive = true,
                    usedHardwareChargeCounter = snapshot.chargeCounterMah != null,
                    sampleCount = 1,
                    lastSampleTimeMs = snapshot.timestampMs,
                    lastChargeCounterMah = snapshot.chargeCounterMah
                )
            )
            return
        }

        val dtHours = ((snapshot.timestampMs - active.lastSampleTimeMs).coerceAtLeast(0L)) / 3_600_000.0
        val sampleCurrentMa = snapshot.currentMa?.let { abs(it) }
        val deltaMahFromCounter = if (snapshot.chargeCounterMah != null && active.lastChargeCounterMah != null) {
            val diff = snapshot.chargeCounterMah - active.lastChargeCounterMah
            if (diff in 0.1..5_000.0) diff else null
        } else null
        val deltaMahFromCurrent = if (sampleCurrentMa != null && dtHours in 0.001..0.5) sampleCurrentMa * dtHours else 0.0

        val newAccumulatedMah = active.accumulatedChargeMah + (deltaMahFromCounter ?: deltaMahFromCurrent)
        val count = active.sampleCount + 1
        val avgCurrent = runningAverage(active.averageCurrentMa, sampleCurrentMa, active.sampleCount)
        val peakCurrent = listOfNotNull(active.peakCurrentMa, sampleCurrentMa).maxOrNull()
        val avgVolt = runningAverage(active.averageVoltageMv?.toDouble(), snapshot.voltageMv?.toDouble(), active.sampleCount)?.toInt()
        val avgPower = runningAverage(active.averagePowerWatts, snapshot.powerWatts, active.sampleCount)
        val avgTemp = runningAverage(active.averageTemperatureC?.toDouble(), snapshot.temperatureC?.toDouble(), active.sampleCount)?.toFloat()
        val maxTemp = listOfNotNull(active.maxTemperatureC, snapshot.temperatureC).maxOrNull()
        val endLevel = maxOf(active.endLevelPercent, snapshot.levelPercent)
        val deltaPercent = endLevel - active.startLevelPercent
        val estCapacity = if (deltaPercent >= BatteryConstants.MIN_SESSION_DELTA_PERCENT_FOR_HEALTH) {
            BatteryCalculators.estimateSessionFullCapacityMah(newAccumulatedMah, deltaPercent)
        } else null

        sessionDao.update(
            active.copy(
                endLevelPercent = endLevel,
                averageCurrentMa = avgCurrent,
                peakCurrentMa = peakCurrent,
                averageVoltageMv = avgVolt,
                averagePowerWatts = avgPower,
                maxTemperatureC = maxTemp,
                averageTemperatureC = avgTemp,
                accumulatedChargeMah = newAccumulatedMah,
                estimatedFullCapacityMah = estCapacity,
                speedCategory = BatteryCalculators.classifyChargingSpeed(avgPower, snapshot.plugType).name,
                usedHardwareChargeCounter = active.usedHardwareChargeCounter || (deltaMahFromCounter != null),
                sampleCount = count,
                lastSampleTimeMs = snapshot.timestampMs,
                lastChargeCounterMah = snapshot.chargeCounterMah ?: active.lastChargeCounterMah
            )
        )
    }

    override suspend fun finalizeActiveChargingSession(finalSnapshot: BatterySnapshot) {
        val active = sessionDao.getActiveSession() ?: return
        val endLevel = maxOf(active.endLevelPercent, finalSnapshot.levelPercent)
        val deltaPercent = (endLevel - active.startLevelPercent).coerceAtLeast(0)
        val durationMs = (finalSnapshot.timestampMs - active.startTimeMs).coerceAtLeast(0L)
        val estCap = if (deltaPercent >= BatteryConstants.MIN_SESSION_DELTA_PERCENT_FOR_HEALTH &&
            durationMs >= BatteryConstants.MIN_SESSION_DURATION_MS_FOR_HEALTH
        ) {
            BatteryCalculators.estimateSessionFullCapacityMah(active.accumulatedChargeMah, deltaPercent)
        } else null

        sessionDao.update(
            active.copy(
                endTimeMs = finalSnapshot.timestampMs,
                endLevelPercent = endLevel,
                estimatedFullCapacityMah = estCap,
                isActive = false
            )
        )

        if (deltaPercent > 0) {
            val dateKey = todayKey(finalSnapshot.timestampMs)
            val existing = cycleDao.getByDateKey(dateKey)
            cycleDao.upsert(
                if (existing != null) {
                    existing.copy(
                        chargedPercentAdded = existing.chargedPercentAdded + deltaPercent,
                        sessionCount = existing.sessionCount + 1,
                        timestampMs = finalSnapshot.timestampMs
                    )
                } else {
                    CycleRecordEntity(
                        dateKey = dateKey,
                        timestampMs = finalSnapshot.timestampMs,
                        chargedPercentAdded = deltaPercent.toDouble(),
                        sessionCount = 1
                    )
                }
            )
        }
    }

    override suspend fun startOvernightTest(snapshot: BatterySnapshot): Long {
        val existing = overnightDao.getActiveTest()
        if (existing != null) return existing.id
        return overnightDao.insert(
            OvernightDrainTestEntity(
                startTimeMs = snapshot.timestampMs,
                endTimeMs = null,
                startLevelPercent = snapshot.levelPercent,
                endLevelPercent = null,
                startTempC = snapshot.temperatureC,
                endTempC = null,
                startElapsedRealtimeMs = SystemClock.elapsedRealtime(),
                startUptimeMs = SystemClock.uptimeMillis(),
                isActive = true
            )
        )
    }

    override suspend fun stopOvernightTest(snapshot: BatterySnapshot): OvernightDrainTest? {
        val active = overnightDao.getActiveTest() ?: return null
        val endElapsed = SystemClock.elapsedRealtime()
        val endUptime = SystemClock.uptimeMillis()
        val deepSleepPct = BatteryCalculators.calculateDeepSleepPercent(
            startElapsedRealtimeMs = active.startElapsedRealtimeMs,
            endElapsedRealtimeMs = endElapsed,
            startUptimeMs = active.startUptimeMs,
            endUptimeMs = endUptime
        )
        val updated = active.copy(
            endTimeMs = snapshot.timestampMs,
            endLevelPercent = snapshot.levelPercent,
            endTempC = snapshot.temperatureC,
            endElapsedRealtimeMs = endElapsed,
            endUptimeMs = endUptime,
            deepSleepPercent = deepSleepPct,
            isActive = false
        )
        overnightDao.update(updated)
        return updated.toDomain()
    }

    override suspend fun startChargerTest(label: String, snapshot: BatterySnapshot): Long {
        val existing = chargerTestDao.getActiveTest()
        if (existing != null) return existing.id
        val absCurrent = snapshot.currentMa?.let { abs(it) }
        return chargerTestDao.insert(
            ChargerCableTestEntity(
                label = label.ifBlank { "Charger Test" },
                startTimeMs = snapshot.timestampMs,
                endTimeMs = null,
                startLevelPercent = snapshot.levelPercent,
                endLevelPercent = snapshot.levelPercent,
                startTempC = snapshot.temperatureC,
                maxTempC = snapshot.temperatureC,
                averageCurrentMa = absCurrent,
                peakCurrentMa = absCurrent,
                averagePowerWatts = snapshot.powerWatts,
                sampleCount = 1,
                isActive = true
            )
        )
    }

    override suspend fun updateActiveChargerTest(snapshot: BatterySnapshot) {
        val active = chargerTestDao.getActiveTest() ?: return
        val absCurrent = snapshot.currentMa?.let { abs(it) }
        val updated = active.copy(
            endLevelPercent = maxOf(active.endLevelPercent, snapshot.levelPercent),
            maxTempC = listOfNotNull(active.maxTempC, snapshot.temperatureC).maxOrNull(),
            averageCurrentMa = runningAverage(active.averageCurrentMa, absCurrent, active.sampleCount),
            peakCurrentMa = listOfNotNull(active.peakCurrentMa, absCurrent).maxOrNull(),
            averagePowerWatts = runningAverage(active.averagePowerWatts, snapshot.powerWatts, active.sampleCount),
            sampleCount = active.sampleCount + 1
        )
        chargerTestDao.update(updated)
    }

    override suspend fun stopChargerTest(snapshot: BatterySnapshot): ChargerCableTest? {
        val active = chargerTestDao.getActiveTest() ?: return null
        val absCurrent = snapshot.currentMa?.let { abs(it) }
        val updated = active.copy(
            endTimeMs = snapshot.timestampMs,
            endLevelPercent = maxOf(active.endLevelPercent, snapshot.levelPercent),
            maxTempC = listOfNotNull(active.maxTempC, snapshot.temperatureC).maxOrNull(),
            averageCurrentMa = runningAverage(active.averageCurrentMa, absCurrent, active.sampleCount),
            peakCurrentMa = listOfNotNull(active.peakCurrentMa, absCurrent).maxOrNull(),
            averagePowerWatts = runningAverage(active.averagePowerWatts, snapshot.powerWatts, active.sampleCount),
            isActive = false
        )
        chargerTestDao.update(updated)
        return updated.toDomain()
    }

    override suspend fun deleteChargerTest(id: Long) {
        chargerTestDao.deleteById(id)
    }

    override suspend fun pruneOldRecords(retentionDays: Int): Int {
        val cutoffMs = System.currentTimeMillis() - retentionDays.toLong() * 24 * 3_600_000L
        return snapshotDao.pruneOlderThan(cutoffMs) + sessionDao.pruneOlderThan(cutoffMs)
    }

    override suspend fun clearAllData() {
        snapshotDao.clearAll()
        sessionDao.clearAll()
        overnightDao.clearAll()
        chargerTestDao.clearAll()
        cycleDao.clearAll()
    }

    override suspend fun getAllSnapshots(): List<BatterySnapshot> = snapshotDao.getAll().map { it.toDomain() }
    override suspend fun getAllSessions(): List<ChargingSession> = sessionDao.getAll().map { it.toDomain() }
    override suspend fun getAllOvernightTests(): List<OvernightDrainTest> = overnightDao.getAll().map { it.toDomain() }

    private fun runningAverage(oldAvg: Double?, newVal: Double?, oldCount: Int): Double? {
        if (newVal == null) return oldAvg
        if (oldAvg == null || oldCount <= 0) return newVal
        return ((oldAvg * oldCount) + newVal) / (oldCount + 1)
    }

    private fun BatterySnapshotEntity.toDomain() = BatterySnapshot(
        id = id, timestampMs = timestampMs, levelPercent = levelPercent,
        status = runCatching { BatteryChargeStatus.valueOf(status) }.getOrDefault(BatteryChargeStatus.UNKNOWN),
        plugType = runCatching { BatteryPlugType.valueOf(plugType) }.getOrDefault(BatteryPlugType.UNKNOWN),
        temperatureC = temperatureC, voltageMv = voltageMv, currentMa = currentMa,
        chargeCounterMah = chargeCounterMah, powerWatts = powerWatts, technology = technology,
        isScreenOn = isScreenOn, hardwareCycleCount = hardwareCycleCount
    )

    private fun BatterySnapshot.toEntity() = BatterySnapshotEntity(
        timestampMs = timestampMs, levelPercent = levelPercent, status = status.name,
        plugType = plugType.name, temperatureC = temperatureC, voltageMv = voltageMv,
        currentMa = currentMa, chargeCounterMah = chargeCounterMah, powerWatts = powerWatts,
        technology = technology, isScreenOn = isScreenOn, hardwareCycleCount = hardwareCycleCount
    )

    private fun ChargingSessionEntity.toDomain() = ChargingSession(
        id = id, startTimeMs = startTimeMs, endTimeMs = endTimeMs,
        startLevelPercent = startLevelPercent, endLevelPercent = endLevelPercent,
        plugType = runCatching { BatteryPlugType.valueOf(plugType) }.getOrDefault(BatteryPlugType.UNKNOWN),
        averageCurrentMa = averageCurrentMa, peakCurrentMa = peakCurrentMa,
        averageVoltageMv = averageVoltageMv, averagePowerWatts = averagePowerWatts,
        maxTemperatureC = maxTemperatureC, averageTemperatureC = averageTemperatureC,
        accumulatedChargeMah = accumulatedChargeMah, estimatedFullCapacityMah = estimatedFullCapacityMah,
        speedCategory = runCatching { ChargeSpeedCategory.valueOf(speedCategory) }.getOrDefault(ChargeSpeedCategory.UNKNOWN),
        isActive = isActive, usedHardwareChargeCounter = usedHardwareChargeCounter
    )

    private fun OvernightDrainTestEntity.toDomain() = OvernightDrainTest(
        id = id, startTimeMs = startTimeMs, endTimeMs = endTimeMs,
        startLevelPercent = startLevelPercent, endLevelPercent = endLevelPercent,
        startTempC = startTempC, endTempC = endTempC,
        startElapsedRealtimeMs = startElapsedRealtimeMs, startUptimeMs = startUptimeMs,
        endElapsedRealtimeMs = endElapsedRealtimeMs, endUptimeMs = endUptimeMs,
        deepSleepPercent = deepSleepPercent, isActive = isActive, notes = notes
    )

    private fun ChargerCableTestEntity.toDomain() = ChargerCableTest(
        id = id, label = label, startTimeMs = startTimeMs, endTimeMs = endTimeMs,
        startLevelPercent = startLevelPercent, endLevelPercent = endLevelPercent,
        startTempC = startTempC, maxTempC = maxTempC,
        averageCurrentMa = averageCurrentMa, peakCurrentMa = peakCurrentMa,
        averagePowerWatts = averagePowerWatts, sampleCount = sampleCount, isActive = isActive
    )
}
