package com.batterypilot.app.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.batterypilot.app.data.database.dao.BatterySnapshotDao
import com.batterypilot.app.data.database.dao.ChargerCableTestDao
import com.batterypilot.app.data.database.dao.ChargingSessionDao
import com.batterypilot.app.data.database.dao.CycleRecordDao
import com.batterypilot.app.data.database.dao.OvernightDrainTestDao
import com.batterypilot.app.data.database.entity.BatterySnapshotEntity
import com.batterypilot.app.data.database.entity.ChargerCableTestEntity
import com.batterypilot.app.data.database.entity.ChargingSessionEntity
import com.batterypilot.app.data.database.entity.CycleRecordEntity
import com.batterypilot.app.data.database.entity.OvernightDrainTestEntity
import com.batterypilot.app.util.constants.BatteryConstants

@Database(
    entities = [
        BatterySnapshotEntity::class,
        ChargingSessionEntity::class,
        OvernightDrainTestEntity::class,
        ChargerCableTestEntity::class,
        CycleRecordEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class BatteryPilotDatabase : RoomDatabase() {
    abstract fun snapshotDao(): BatterySnapshotDao
    abstract fun chargingSessionDao(): ChargingSessionDao
    abstract fun overnightDrainTestDao(): OvernightDrainTestDao
    abstract fun chargerCableTestDao(): ChargerCableTestDao
    abstract fun cycleRecordDao(): CycleRecordDao

    companion object {
        @Volatile
        private var INSTANCE: BatteryPilotDatabase? = null

        fun getInstance(context: Context): BatteryPilotDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BatteryPilotDatabase::class.java,
                    BatteryConstants.DATABASE_NAME
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
