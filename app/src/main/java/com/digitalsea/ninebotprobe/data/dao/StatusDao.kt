package com.digitalsea.ninebotprobe.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.digitalsea.ninebotprobe.data.model.entity.StatusEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StatusDao {

    @Upsert
    suspend fun upsertAll(rows: List<StatusEntity>)

    @Upsert
    suspend fun upsert(row: StatusEntity)

    @Query("SELECT * FROM status_records WHERE vehicle_id = :vehicleId AND id < :beforeId ORDER BY recorded_at DESC, id DESC LIMIT :limit")
    suspend fun getPage(vehicleId: String, beforeId: Long, limit: Int): List<StatusEntity>

    @Query(
        """SELECT * FROM status_records
        WHERE vehicle_id = :vehicleId
          AND (:start IS NULL OR recorded_at >= :start)
          AND (:end IS NULL OR recorded_at <= :end)
          AND (:charging IS NULL OR charging = :charging)
          AND (:started IS NULL OR started = :started)
          AND (:powered IS NULL OR powered = :powered)
          AND (:beforeId IS NULL OR id < :beforeId)
        ORDER BY recorded_at DESC, id DESC
        LIMIT :limit"""
    )
    suspend fun getFiltered(
        vehicleId: String,
        start: String?,
        end: String?,
        charging: Boolean?,
        started: Boolean?,
        powered: Boolean?,
        beforeId: Long?,
        limit: Int,
    ): List<StatusEntity>

    /** 数据集内最新一条按时间倒序（用于首页快讯）。 */
    @Query("SELECT * FROM status_records WHERE vehicle_id = :vehicleId ORDER BY recorded_at DESC, id DESC LIMIT 1")
    suspend fun getLatest(vehicleId: String): StatusEntity?

    @Query("SELECT COUNT(*) FROM status_records WHERE vehicle_id = :vehicleId")
    suspend fun count(vehicleId: String): Int

    @Query("SELECT * FROM status_records WHERE vehicle_id = :vehicleId ORDER BY recorded_at DESC, id DESC LIMIT :limit")
    fun observeLatest(vehicleId: String, limit: Int): Flow<List<StatusEntity>>
}