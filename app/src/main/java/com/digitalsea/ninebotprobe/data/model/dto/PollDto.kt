package com.digitalsea.ninebotprobe.data.model.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** POST /api/vehicles/{id}/poll 手动触发采集 */
@Serializable
data class PollDto(
    val message: String = "",
    @SerialName("recorded_at") val recordedAt: String = "",
)