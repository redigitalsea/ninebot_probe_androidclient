package com.digitalsea.ninebotprobe.sync

/** 同步阶段。 */
enum class SyncStage { Vehicles, Records, Done }

/** 同步全局状态（供顶部进度条/下拉刷新指示用）。 */
data class SyncState(
    val running: Boolean = false,
    val stage: SyncStage? = null,
    val vehicleName: String? = null,     // 当前正在同步的车辆名
    val syncedCount: Int = 0,            // 本次会话累计写入条数
    val error: String? = null,           // 非致命错误（网络抖动等）
    val finishedMessage: String? = null, // 完成后提示，展示后清除
) {
    companion object {
        val Idle = SyncState()
    }
}