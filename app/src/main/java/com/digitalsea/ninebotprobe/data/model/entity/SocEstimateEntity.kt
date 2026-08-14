package com.digitalsea.ninebotprobe.data.model.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.digitalsea.ninebotprobe.data.model.dto.SocEstimateDto
import kotlinx.serialization.serializer
import kotlinx.serialization.json.Json

/** 每车一份的 SOC 预估缓存。curve 以 JSON 字符串存储 100 个元素。 */
@Entity(tableName = "soc_estimates")
data class SocEstimateEntity(
    @PrimaryKey @ColumnInfo(name = "vehicle_id") val vehicleId: String,
    @ColumnInfo(name = "current_soc") val currentSoc: Int? = null,
    @ColumnInfo(name = "estimate_km") val estimateKm: Double? = null,
    val learned: Boolean = false,
    @ColumnInfo(name = "last_learned_km") val lastLearnedKm: Double? = null,
    @ColumnInfo(name = "curve_json") val curveJson: String = "[]",
    @ColumnInfo(name = "updated_at") val updatedAt: String = "",   // naive 本地墙钟
)

private val json = Json { ignoreUnknownKeys = true }

fun SocEstimateDto.toEntity() = SocEstimateEntity(
    vehicleId = vehicleId,
    currentSoc = currentSoc,
    estimateKm = estimateKm,
    learned = learned,
    lastLearnedKm = lastLearnedKm,
    curveJson = json.encodeToString(serializer<List<Double>>(), curve),
    updatedAt = java.time.LocalDateTime.now().toString(),
)

/** 解析存储的 curve JSON，安全降级为空列表。 */
fun SocEstimateEntity.curve(): List<Double> =
    try {
        json.decodeFromString<List<Double>>(curveJson)
    } catch (_: Exception) {
        emptyList()
    }