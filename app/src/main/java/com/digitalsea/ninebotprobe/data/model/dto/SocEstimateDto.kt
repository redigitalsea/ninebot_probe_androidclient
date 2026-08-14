package com.digitalsea.ninebotprobe.data.model.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** GET /api/vehicles/{id}/soc-estimate SOC 剩余里程预估 */
@Serializable
data class SocEstimateDto(
    @SerialName("vehicle_id") val vehicleId: String,
    @SerialName("current_soc") val currentSoc: Int? = null,
    @SerialName("latest_total_mileage") val latestTotalMileage: Double? = null,
    @SerialName("estimate_km") val estimateKm: Double? = null,     // 当前电量下预估剩余里程
    val learned: Boolean = false,           // 是否已有学习状态
    @SerialName("last_learned_km") val lastLearnedKm: Double? = null, // 曲线全长 100%->0%
    val curve: List<Double> = emptyList(),  // 每 1% SOC 区间融合里程 P[1..100]
)