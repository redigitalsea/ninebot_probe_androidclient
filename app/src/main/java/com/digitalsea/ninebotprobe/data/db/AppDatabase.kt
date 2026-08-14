package com.digitalsea.ninebotprobe.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.digitalsea.ninebotprobe.data.dao.SocEstimateDao
import com.digitalsea.ninebotprobe.data.dao.StatusDao
import com.digitalsea.ninebotprobe.data.dao.SyncCursorDao
import com.digitalsea.ninebotprobe.data.dao.VehicleDao
import com.digitalsea.ninebotprobe.data.model.entity.SocEstimateEntity
import com.digitalsea.ninebotprobe.data.model.entity.StatusEntity
import com.digitalsea.ninebotprobe.data.model.entity.SyncCursorEntity
import com.digitalsea.ninebotprobe.data.model.entity.VehicleEntity

@Database(
    entities = [
        StatusEntity::class,
        VehicleEntity::class,
        SocEstimateEntity::class,
        SyncCursorEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun statusDao(): StatusDao
    abstract fun vehicleDao(): VehicleDao
    abstract fun socEstimateDao(): SocEstimateDao
    abstract fun syncCursorDao(): SyncCursorDao
}