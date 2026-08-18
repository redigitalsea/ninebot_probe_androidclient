package com.digitalsea.ninebotprobe.data.model.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.digitalsea.ninebotprobe.data.model.dto.StatusDto

/** 采集状态记录。主键用服务端 id，@Upsert 幂等可重复同步。recorded_at 原样存 naive 本地墙钟。 */
@Entity(
    tableName = "status_records",
    indices = [
        Index("recorded_at"),
        Index("vehicle_id"),
        Index(value = ["vehicle_id", "recorded_at"]),
        Index("battery"),
    ],
)
data class StatusEntity(
    @PrimaryKey val id: Long,
    @ColumnInfo(name = "vehicle_id") val vehicleId: String,
    @ColumnInfo(name = "recorded_at") val recordedAt: String,   // naive 本地墙钟 ISO，禁止转换时区
    val battery: Int?,
    val mileage: Double?,                                       // estimate_mileage 基础续航估算
    @ColumnInfo(name = "precise_mileage") val preciseMileage: Double?, // 官方剩余里程
    @ColumnInfo(name = "total_mileage") val totalMileage: Double?,     // 该次采集总里程快照
    val latitude: Double?,
    val longitude: Double?,
    val speed: Double?,
    val locked: Boolean,
    val charging: Boolean,
    val started: Boolean,               // 上电状态(loc.acc): true=上电, false=未上电
    val powered: Boolean = false,       // 开机状态(loc.lock): true=开机(lock=0), false=关机(lock=1)
    val source: String,
)

/** 服务端 status 响应不带 vehicle_id，转换时由调用方注入。 */
fun StatusDto.toEntity(vehicleId: String): StatusEntity = StatusEntity(
    id = id,
    vehicleId = vehicleId,
    recordedAt = recordedAt,
    battery = battery,
    mileage = mileage,
    preciseMileage = preciseMileage,
    totalMileage = totalMileage,
    latitude = latitude,
    longitude = longitude,
    speed = speed,
    locked = locked,
    charging = charging,
    started = started,
    powered = powered,
    source = source,
)