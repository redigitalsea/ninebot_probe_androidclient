package com.digitalsea.ninebotprobe.data.model.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** GET /api/vehicles 车辆响应 */
@Serializable
data class VehicleDto(
    @SerialName("vehicle_id") val vehicleId: String,
    val name: String,
    val model: String,
    @SerialName("is_online") val isOnline: Boolean,
    @SerialName("last_seen") val lastSeen: String? = null,
    @SerialName("account_id") val accountId: Int? = null,
    val source: String? = null,          // 'auto' | 'manual'
    val collected: Boolean = false,
    @SerialName("poll_on_interval") val pollOnInterval: Int = 30,
    @SerialName("poll_off_interval") val pollOffInterval: Int = 300,
    @SerialName("next_poll_at") val nextPollAt: String? = null,
    @SerialName("total_mileage") val totalMileage: Double? = null,
    val started: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
)

/** PUT /api/vehicles/{vehicle_id} 请求。全部可选，null 表示不改动该字段（序列化时自动省略）。 */
@Serializable
data class VehicleUpdateRequest(
    val name: String? = null,
    val model: String? = null,
    @SerialName("account_id") val accountId: Int? = null,
    val collected: Boolean? = null,
    @SerialName("poll_on_interval") val pollOnInterval: Int? = null,
    @SerialName("poll_off_interval") val pollOffInterval: Int? = null,
    @SerialName("total_mileage") val totalMileage: Double? = null,
)