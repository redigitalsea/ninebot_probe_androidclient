package com.digitalsea.ninebotprobe.data.model.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** 每车同步游标：记录已同步到哪。 */
@Entity(tableName = "sync_cursors")
data class SyncCursorEntity(
    @PrimaryKey @ColumnInfo(name = "vehicle_id") val vehicleId: String,
    @ColumnInfo(name = "last_sync_at") val lastSyncAt: String = "",  // 最新已同步 recorded_at（naive）
    @ColumnInfo(name = "max_record_id") val maxRecordId: Long = 0L,  // 最新已同步 id
)