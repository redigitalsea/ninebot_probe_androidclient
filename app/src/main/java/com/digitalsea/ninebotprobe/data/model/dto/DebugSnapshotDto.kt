package com.digitalsea.ninebotprobe.data.model.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** POST /api/debug/snapshot 调试抓包请求 */
@Serializable
data class DebugSnapshotRequest(
    @SerialName("vehicle_id") val vehicleId: String,
)

/** POST /api/debug/snapshot 响应：一组抓包结果(dynamic/status/vehicle-state) */
@Serializable
data class DebugSnapshotDto(
    @SerialName("group_id") val groupId: String = "",
    @SerialName("vehicle_id") val vehicleId: String = "",
    val results: List<DebugSnapshotResult> = emptyList(),
)

@Serializable
data class DebugSnapshotResult(
    val command: String = "",
    val ok: Boolean = false,
    @SerialName("elapsed_ms") val elapsedMs: Long = 0,
    val error: String? = null,
)