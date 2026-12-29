package com.batterypilot.app.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.batterypilot.app.data.database.entity.BatterySnapshotEntity
import com.batterypilot.app.data.database.entity.ChargerCableTestEntity
import com.batterypilot.app.data.database.entity.ChargingSessionEntity
import com.batterypilot.app.data.database.entity.CycleRecordEntity
import com.batterypilot.app.data.database.entity.OvernightDrainTestEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BatterySnapshotDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(snapshot: BatterySnapshotEntity): Long

    @Query("SELECT * FROM battery_snapshots ORDER BY timestampMs DESC LIMIT 1")
    suspend fun getLatest(): BatterySnapshotEntity?

    @Query("SELECT * FROM battery_snapshots WHERE timestampMs >= :sinceMs ORDER BY timestampMs ASC")
    fun observeSince(sinceMs: Long): Flow<List<BatterySnapshotEntity>>

    @Query("SELECT * FROM battery_snapshots WHERE timestampMs >= :sinceMs ORDER BY timestampMs ASC")
    suspend fun getSince(sinceMs: Long): List<BatterySnapshotEntity>

    @Query("SELECT * FROM battery_snapshots ORDER BY timestampMs ASC")
    suspend fun getAll(): List<BatterySnapshotEntity>

    @Query("DELETE FROM battery_snapshots WHERE timestampMs < :olderThanMs")
    suspend fun pruneOlderThan(olderThanMs: Long): Int

    @Query("DELETE FROM battery_snapshots")
    suspend fun clearAll()
}

@Dao
interface ChargingSessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: ChargingSessionEntity): Long

    @Update
    suspend fun update(session: ChargingSessionEntity)

    @Query("SELECT * FROM charging_sessions WHERE isActive = 1 ORDER BY startTimeMs DESC LIMIT 1")
    suspend fun getActiveSession(): ChargingSessionEntity?

    @Query("SELECT * FROM charging_sessions WHERE isActive = 1 ORDER BY startTimeMs DESC LIMIT 1")
    fun observeActiveSession(): Flow<ChargingSessionEntity?>

    @Query("SELECT * FROM charging_sessions ORDER BY startTimeMs DESC")
    fun observeAll(): Flow<List<ChargingSessionEntity>>

    @Query("SELECT * FROM charging_sessions WHERE startTimeMs >= :sinceMs ORDER BY startTimeMs DESC")
    fun observeSince(sinceMs: Long): Flow<List<ChargingSessionEntity>>

    @Query("SELECT * FROM charging_sessions WHERE isActive = 0 AND estimatedFullCapacityMah IS NOT NULL ORDER BY startTimeMs ASC")
    fun observeCompletedWithCapacity(): Flow<List<ChargingSessionEntity>>

    @Query("SELECT * FROM charging_sessions ORDER BY startTimeMs ASC")
    suspend fun getAll(): List<ChargingSessionEntity>

    @Query("DELETE FROM charging_sessions WHERE startTimeMs < :olderThanMs AND isActive = 0")
    suspend fun pruneOlderThan(olderThanMs: Long): Int

    @Query("DELETE FROM charging_sessions")
    suspend fun clearAll()
}

@Dao
interface OvernightDrainTestDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(test: OvernightDrainTestEntity): Long

    @Update
    suspend fun update(test: OvernightDrainTestEntity)

    @Query("SELECT * FROM overnight_drain_tests WHERE isActive = 1 ORDER BY startTimeMs DESC LIMIT 1")
    suspend fun getActiveTest(): OvernightDrainTestEntity?

    @Query("SELECT * FROM overnight_drain_tests WHERE isActive = 1 ORDER BY startTimeMs DESC LIMIT 1")
    fun observeActiveTest(): Flow<OvernightDrainTestEntity?>

    @Query("SELECT * FROM overnight_drain_tests ORDER BY startTimeMs DESC")
    fun observeAll(): Flow<List<OvernightDrainTestEntity>>

    @Query("SELECT * FROM overnight_drain_tests ORDER BY startTimeMs ASC")
    suspend fun getAll(): List<OvernightDrainTestEntity>

    @Query("DELETE FROM overnight_drain_tests")
    suspend fun clearAll()
}

@Dao
interface ChargerCableTestDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(test: ChargerCableTestEntity): Long

    @Update
    suspend fun update(test: ChargerCableTestEntity)

    @Query("SELECT * FROM charger_cable_tests WHERE isActive = 1 ORDER BY startTimeMs DESC LIMIT 1")
    suspend fun getActiveTest(): ChargerCableTestEntity?

    @Query("SELECT * FROM charger_cable_tests WHERE isActive = 1 ORDER BY startTimeMs DESC LIMIT 1")
    fun observeActiveTest(): Flow<ChargerCableTestEntity?>

    @Query("SELECT * FROM charger_cable_tests ORDER BY startTimeMs DESC")
    fun observeAll(): Flow<List<ChargerCableTestEntity>>

    @Query("DELETE FROM charger_cable_tests WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM charger_cable_tests")
    suspend fun clearAll()
}

@Dao
interface CycleRecordDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: CycleRecordEntity): Long

    @Query("SELECT * FROM cycle_records WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getByDateKey(dateKey: String): CycleRecordEntity?

    @Query("SELECT * FROM cycle_records ORDER BY timestampMs ASC")
    fun observeAll(): Flow<List<CycleRecordEntity>>

    @Query("SELECT * FROM cycle_records ORDER BY timestampMs ASC")
    suspend fun getAll(): List<CycleRecordEntity>

    @Query("DELETE FROM cycle_records")
    suspend fun clearAll()
}
