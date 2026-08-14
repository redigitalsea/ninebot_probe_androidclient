package com.digitalsea.ninebotprobe.data.model.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** GET /api/stats 车辆统计 */
@Serializable
data class StatsDto(
    @SerialName("total_vehicles") val totalVehicles: Int,
    @SerialName("online_vehicles") val onlineVehicles: Int,
    @SerialName("offline_vehicles") val offlineVehicles: Int,
)