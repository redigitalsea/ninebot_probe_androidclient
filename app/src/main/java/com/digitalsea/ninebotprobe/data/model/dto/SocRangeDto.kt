package com.digitalsea.ninebotprobe.data.model.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** GET /api/vehicles/{id}/soc-range 完整 SOC 里程表(服务端学习/计算, 客户端直接查表) */
@Serializable
data class SocRangeDto(
    @SerialName("vehicle_id") val vehicleId: String,
    @SerialName("current_soc") val currentSoc: Int? = null,
    val learned: Boolean = false,                       // 是否已有学习状态
    @SerialName("last_learned_km") val lastLearnedKm: Double? = null, // 满电(100%->0%)融合里程
    @SerialName("base_km_per_percent") val baseKmPerPercent: Double = 1.7, // 未学习默认每 1% 里程
    @SerialName("interval_km") val intervalKm: List<Double> = emptyList(),  // 每 1% 区间里程 P[1..100]
    @SerialName("remaining_km") val remainingKm: List<Double> = emptyList(), // 电量 0..100 剩余里程
    @SerialName("learn_count") val learnCount: Int = 0, // 总学习次数
    @SerialName("learn_counts") val learnCounts: List<Int> = emptyList(), // 每区间学习次数(下标=soc-1)
)
