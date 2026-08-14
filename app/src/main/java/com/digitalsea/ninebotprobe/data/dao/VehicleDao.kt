package com.digitalsea.ninebotprobe.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.digitalsea.ninebotprobe.data.model.entity.VehicleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VehicleDao {

    @Upsert
    suspend fun upsertAll(rows: List<VehicleEntity>)

    @Upsert
    suspend fun upsert(row: VehicleEntity)

    @Query("SELECT * FROM vehicles ORDER BY is_online DESC, name COLLATE NOCASE")
    fun observeAll(): Flow<List<VehicleEntity>>

    @Query("SELECT * FROM vehicles WHERE vehicle_id = :vehicleId LIMIT 1")
    suspend fun get(vehicleId: String): VehicleEntity?
}