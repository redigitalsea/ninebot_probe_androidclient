package com.digitalsea.ninebotprobe.data.model.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.digitalsea.ninebotprobe.data.model.dto.VehicleDto

/** 车辆缓存。镜像 /api/vehicles 响应。 */
@Entity(tableName = "vehicles")
data class VehicleEntity(
    @PrimaryKey @ColumnInfo(name = "vehicle_id") val vehicleId: String,
    val name: String = "",
    val model: String = "",
    @ColumnInfo(name = "is_online") val isOnline: Boolean = false,
    @ColumnInfo(name = "last_seen") val lastSeen: String? = null,
    @ColumnInfo(name = "account_id") val accountId: Int? = null,
    val source: String? = null,
    val collected: Boolean = false,
    @ColumnInfo(name = "poll_on_interval") val pollOnInterval: Int = 30,
    @ColumnInfo(name = "poll_off_interval") val pollOffInterval: Int = 300,
    @ColumnInfo(name = "next_poll_at") val nextPollAt: String? = null,
    @ColumnInfo(name = "total_mileage") val totalMileage: Double? = null,
    val started: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: String? = null,
)

fun VehicleDto.toEntity() = VehicleEntity(
    vehicleId = vehicleId,
    name = name,
    model = model,
    isOnline = isOnline,
    lastSeen = lastSeen,
    accountId = accountId,
    source = source,
    collected = collected,
    pollOnInterval = pollOnInterval,
    pollOffInterval = pollOffInterval,
    nextPollAt = nextPollAt,
    totalMileage = totalMileage,
    started = started,
    createdAt = createdAt,
)