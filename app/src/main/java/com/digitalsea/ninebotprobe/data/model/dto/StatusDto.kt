package com.digitalsea.ninebotprobe.data.model.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** GET /api/vehicles/{id}/status 单条采集记录 */
@Serializable
data class StatusDto(
    val id: Long,
    val battery: Int? = null,            // SOC %
    val mileage: Double? = null,         // estimate_mileage 基础续航估算
    @SerialName("precise_mileage") val preciseMileage: Double? = null, // 官方剩余里程(展示)
    @SerialName("total_mileage") val totalMileage: Double? = null,     // 总里程快照
    val latitude: Double? = null,
    val longitude: Double? = null,
    val speed: Double? = null,
    val locked: Boolean = false,
    val charging: Boolean = false,
    val started: Boolean = false,        // 启动状态(骑行中)
    val powered: Boolean = false,        // 开机状态(pwr: 电源通电)
    val source: String = "polling",
    @SerialName("recorded_at") val recordedAt: String,  // naive 本地墙钟 ISO
)