package com.digitalsea.ninebotprobe.sync

import com.digitalsea.ninebotprobe.AppContainer
import com.digitalsea.ninebotprobe.data.model.dto.VehicleDto
import com.digitalsea.ninebotprobe.data.model.entity.SyncCursorEntity
import com.digitalsea.ninebotprobe.data.model.entity.toEntity
import com.digitalsea.ninebotprobe.data.remote.ApiException
import com.digitalsea.ninebotprobe.util.RequestLimiter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 同步引擎：
 * - 启动/下拉/定时均调用 [startSync]；有同步游标的车辆走增量（start_time），
 *   首次（或 [forceFull]）走全量（before_id 翻页到空，单页 ≤500）。
 * - 多车可轮询并行但经全局 [RequestLimiter] 限速（≤ 2 req/s）；单车辆实行串行，
 *   防止 before_id/游标竞态。
 * - 401 由网络层统一触发全局登出，这里静默收尾。
 */
class SyncManager(
    private val container: AppContainer,
    private val limiter: RequestLimiter,
    private val scope: CoroutineScope,
) {

    private val _state = MutableStateFlow(SyncState.Idle)
    val state = _state.asStateFlow()

    private val vehicleMutex = Mutex()
    private var job: Job? = null

    /** 启动一次同步；已在同步中则忽略。forceFull=true 强制全量（设置页「重新同步」用）。 */
    fun startSync(forceFull: Boolean = false) {
        if (job?.isActive == true) return
        job = scope.launch { run(forceFull) }
    }

    private suspend fun run(forceFull: Boolean) {
        _state.value = SyncState(running = true, stage = SyncStage.Vehicles, syncedCount = 0)
        try {
            val api = container.requireApi()
            val dao = container.database

            // 1. 车辆列表（含车型/采集间隔等明细）
            val vehicles = withRetry { limiter.let { it.acquire(); api.vehicles() } }
            dao.vehicleDao().upsertAll(vehicles.map { it.toEntity() })
            _state.update { it.copy(stage = SyncStage.Records) }

            // 2. 逐车 status：全量 / 增量
            var total = 0
            for (v in vehicles) {
                val added = vehicleMutex.withLock {
                    if (forceFull || dao.syncCursorDao().get(v.vehicleId) == null) {
                        fullSync(v)
                    } else {
                        incrementalSync(v)
                    }
                }
                total += added
                _state.update { it.copy(syncedCount = total, vehicleName = v.name) }
            }

            // 3. SOC 里程表（首页展示用；每车一次，全由服务端学习/计算）
            for (v in vehicles) {
                runCatching {
                    limiter.acquire()
                    val soc = api.socRange(v.vehicleId)
                    dao.socEstimateDao().upsert(soc.toEntity())
                }
            }

            _state.update {
                it.copy(
                    stage = SyncStage.Done,
                    vehicleName = null,
                    finishedMessage = if (vehicles.isEmpty()) "服务器上没有车辆" else "同步完成，共 $total 条新记录",
                )
            }
        } catch (e: ApiException.Unauthorized) {
            // 网络层已触发全局登出，这里静默
            _state.update { it.copy(error = "登录已失效，请重新登录") }
        } catch (e: Exception) {
            _state.update { it.copy(error = e.message ?: "同步失败") }
        } finally {
            _state.update { it.copy(running = false) }
        }
    }

    /** 首次全量：before_id 循环翻页到空（单页 ≤500 + 页间节流）。 */
    private suspend fun fullSync(v: VehicleDto): Int {
        var beforeId: Long? = null
        var total = 0
        while (true) {
            limiter.acquire()
            val page = withRetry {
                container.requireApi().status(v.vehicleId, limit = 500, beforeId = beforeId)
            }
            if (page.isEmpty()) break
            container.database.statusDao().upsertAll(page.map { it.toEntity(v.vehicleId) })
            total += page.size
            if (page.size < 500) break
            beforeId = page.last().id
            delay(300)
        }
        updateCursor(v.vehicleId)
        return total
    }

    /** 增量：从游标时间起拉新增，连续翻页直到遇到已同步区间。 */
    private suspend fun incrementalSync(v: VehicleDto): Int {
        val cursor = container.database.syncCursorDao().get(v.vehicleId) ?: return fullSync(v)
        if (cursor.lastSyncAt.isBlank()) return fullSync(v)

        var beforeId: Long? = null
        var total = 0
        while (true) {
            limiter.acquire()
            val page = withRetry {
                container.requireApi().status(
                    vehicleId = v.vehicleId,
                    startTime = cursor.lastSyncAt,
                    limit = 200,
                    beforeId = beforeId,
                )
            }
            if (page.isEmpty()) break
            container.database.statusDao().upsertAll(page.map { it.toEntity(v.vehicleId) })
            total += page.size
            val oldest = page.last()
            if (page.size < 200 || oldest.id <= cursor.maxRecordId) break
            beforeId = oldest.id
            delay(300)
        }
        if (total > 0) updateCursor(v.vehicleId)
        return total
    }

    /** 游标前移到本地最新记录（recorded_at 倒序第一条即最新）。 */
    private suspend fun updateCursor(vehicleId: String) {
        val latest = container.database.statusDao().getLatest(vehicleId) ?: return
        container.database.syncCursorDao().upsert(
            SyncCursorEntity(vehicleId = vehicleId, lastSyncAt = latest.recordedAt, maxRecordId = latest.id),
        )
    }

    /** 网络抖动指数退避重试（2/4/8s，最多 3 次）。 */
    private suspend fun <T> withRetry(block: suspend () -> T): T {
        var attempt = 0
        var lastError: Exception? = null
        while (attempt < 3) {
            try {
                return block()
            } catch (e: ApiException.Network) {
                lastError = e
                attempt++
                if (attempt < 3) delay(2_000L * (1L shl (attempt - 1)))
            }
        }
        throw lastError ?: ApiException.Network
    }
}