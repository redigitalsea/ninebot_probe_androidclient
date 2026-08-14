package com.digitalsea.ninebotprobe.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.digitalsea.ninebotprobe.data.model.entity.SyncCursorEntity

@Dao
interface SyncCursorDao {

    @Upsert
    suspend fun upsert(row: SyncCursorEntity)

    @Query("SELECT * FROM sync_cursors WHERE vehicle_id = :vehicleId LIMIT 1")
    suspend fun get(vehicleId: String): SyncCursorEntity?
}