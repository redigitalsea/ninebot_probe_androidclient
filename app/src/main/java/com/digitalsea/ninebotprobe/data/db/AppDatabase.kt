package com.digitalsea.ninebotprobe.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    version = 3,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun statusDao(): StatusDao
    abstract fun vehicleDao(): VehicleDao
    abstract fun socEstimateDao(): SocEstimateDao
    abstract fun syncCursorDao(): SyncCursorDao

    companion object {
        /** v1 -> v2: soc_estimates 增加 remaining/learn_counts JSON 列与总学习次数列。 */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE soc_estimates ADD COLUMN remaining_json TEXT NOT NULL DEFAULT '[]'"
                )
                db.execSQL(
                    "ALTER TABLE soc_estimates ADD COLUMN learn_counts_json TEXT NOT NULL DEFAULT '[]'"
                )
                db.execSQL(
                    "ALTER TABLE soc_estimates ADD COLUMN learn_count INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        /** v2 -> v3: status_records 增加 powered 列(开机状态 pwr)。 */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE status_records ADD COLUMN powered INTEGER NOT NULL DEFAULT 0"
                )
            }
        }
    }
}