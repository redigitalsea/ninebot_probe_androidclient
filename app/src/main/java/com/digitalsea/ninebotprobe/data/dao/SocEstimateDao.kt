package com.digitalsea.ninebotprobe.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.digitalsea.ninebotprobe.data.model.entity.SocEstimateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SocEstimateDao {

    @Upsert
    suspend fun upsert(row: SocEstimateEntity)

    @Query("SELECT * FROM soc_estimates WHERE vehicle_id = :vehicleId LIMIT 1")
    fun observe(vehicleId: String): Flow<SocEstimateEntity?>

    @Query("SELECT * FROM soc_estimates WHERE vehicle_id = :vehicleId LIMIT 1")
    suspend fun get(vehicleId: String): SocEstimateEntity?
}