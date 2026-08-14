package com.digitalsea.ninebotprobe.data.model.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** GET /api/dashboard 车辆最新快照卡片 */
@Serializable
data class DashboardDto(
    @SerialName("vehicle_id") val vehicleId: String,
    val name: String,
    @SerialName("account_id") val accountId: Int? = null,
    @SerialName("account_name") val accountName: String? = null,
    @SerialName("is_online") val isOnline: Boolean,
    val started: Boolean,
    val battery: Int? = null,
    val remaining: Double? = null,           // = precise_mileage
    @SerialName("total_mileage") val totalMileage: Double? = null,
    @SerialName("last_seen") val lastSeen: String? = null,
    val collected: Boolean,
    @SerialName("next_poll_at") val nextPollAt: String? = null,
)