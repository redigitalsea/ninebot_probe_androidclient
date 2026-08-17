package com.digitalsea.ninebotprobe.data.model.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.digitalsea.ninebotprobe.data.model.dto.SocRangeDto
import kotlinx.serialization.serializer
import kotlinx.serialization.json.Json

/** 每车一份的 SOC 里程表缓存。列表以 JSON 字符串存储。 */
@Entity(tableName = "soc_estimates")
data class SocEstimateEntity(
    @PrimaryKey @ColumnInfo(name = "vehicle_id") val vehicleId: String,
    @ColumnInfo(name = "current_soc") val currentSoc: Int? = null,
    @ColumnInfo(name = "estimate_km") val estimateKm: Double? = null,
    val learned: Boolean = false,
    @ColumnInfo(name = "last_learned_km") val lastLearnedKm: Double? = null,
    @ColumnInfo(name = "curve_json") val curveJson: String = "[]",          // interval_km
    @ColumnInfo(name = "remaining_json") val remainingJson: String = "[]",  // remaining_km
    @ColumnInfo(name = "learn_counts_json") val learnCountsJson: String = "[]", // 区间学习次数
    @ColumnInfo(name = "learn_count") val learnCount: Int = 0,              // 总学习次数
    @ColumnInfo(name = "updated_at") val updatedAt: String = "",            // naive 本地墙钟
)

private val json = Json { ignoreUnknownKeys = true }

fun SocRangeDto.toEntity() = SocEstimateEntity(
    vehicleId = vehicleId,
    currentSoc = currentSoc,
    estimateKm = remainingKm.getOrNull(currentSoc ?: -1),
    learned = learned,
    lastLearnedKm = lastLearnedKm,
    curveJson = json.encodeToString(serializer<List<Double>>(), intervalKm),
    remainingJson = json.encodeToString(serializer<List<Double>>(), remainingKm),
    learnCountsJson = json.encodeToString(serializer<List<Int>>(), learnCounts),
    learnCount = learnCount,
    updatedAt = java.time.LocalDateTime.now().toString(),
)

/** 解析存储的 interval_km JSON，安全降级为空列表。 */
fun SocEstimateEntity.curve(): List<Double> =
    try {
        json.decodeFromString<List<Double>>(curveJson)
    } catch (_: Exception) {
        emptyList()
    }

/** 解析存储的 remaining_km JSON（下标=电量 0..100），安全降级为空列表。 */
fun SocEstimateEntity.remaining(): List<Double> =
    try {
        json.decodeFromString<List<Double>>(remainingJson)
    } catch (_: Exception) {
        emptyList()
    }

/** 解析存储的区间学习次数 JSON（下标=soc-1），安全降级为空列表。 */
fun SocEstimateEntity.intervalCounts(): List<Int> =
    try {
        json.decodeFromString<List<Int>>(learnCountsJson)
    } catch (_: Exception) {
        emptyList()
    }
