package com.digitalsea.ninebotprobe.ui.home.vehicles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.digitalsea.ninebotprobe.AppContainer
import com.digitalsea.ninebotprobe.data.model.dto.DebugSnapshotRequest
import com.digitalsea.ninebotprobe.data.model.dto.VehicleUpdateRequest
import com.digitalsea.ninebotprobe.data.model.entity.SocEstimateEntity
import com.digitalsea.ninebotprobe.data.model.entity.StatusEntity
import com.digitalsea.ninebotprobe.data.model.entity.VehicleEntity
import com.digitalsea.ninebotprobe.data.model.entity.toEntity
import com.digitalsea.ninebotprobe.util.formatTimeOnly
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class VehicleRow(
    val vehicle: VehicleEntity,
    val latest: StatusEntity? = null,
    val soc: SocEstimateEntity? = null,
)

/** 车辆编辑弹窗的表单状态。vehicle=null 表示弹窗关闭。 */
data class VehicleEditState(
    val vehicle: VehicleEntity? = null,
    val name: String = "",
    val model: String = "",
    val collected: Boolean = true,
    val pollOn: String = "",
    val pollOff: String = "",
    val totalMileage: String = "",
    val busy: Boolean = false,
    val error: String? = null,
)

/** 手动抓取车辆状态的结果（按车保留，展示在展开详情里）。 */
data class VehiclePollState(
    val vehicleId: String,
    val busy: Boolean = false,
    val message: String? = null,   // 成功提示 / 失败原因
)

/** 调试抓包的结果（按车保留，展示在展开详情里）。 */
data class VehicleDebugState(
    val vehicleId: String,
    val busy: Boolean = false,
    val summary: String? = null,   // 各命令结果摘要
    val error: String? = null,     // 整体失败原因
)

data class VehiclesUiState(
    val rows: List<VehicleRow> = emptyList(),
    val syncing: Boolean = false,
    val expandedId: String? = null,
    val edit: VehicleEditState = VehicleEditState(),
    val poll: VehiclePollState? = null,
    val debug: VehicleDebugState? = null,
)

class VehiclesViewModel(private val container: AppContainer) : ViewModel() {

    private val dao = container.database
    private val _packed = MutableStateFlow<List<VehicleRow>>(emptyList())
    private val _expandedId = MutableStateFlow<String?>(null)
    private val _edit = MutableStateFlow(VehicleEditState())
    private val _poll = MutableStateFlow<VehiclePollState?>(null)
    private val _debug = MutableStateFlow<VehicleDebugState?>(null)

    private val overlay = combine(_edit, _poll, _debug) { edit, poll, debug ->
        Triple(edit, poll, debug)
    }

    val uiState: StateFlow<VehiclesUiState> = combine(
        _packed,
        container.syncManager.state,
        _expandedId,
        overlay,
    ) { rows, sync, expandedId, (edit, poll, debug) ->
        VehiclesUiState(
            rows = rows,
            syncing = sync.running,
            expandedId = expandedId,
            edit = edit,
            poll = poll,
            debug = debug,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VehiclesUiState())

    init {
        // 车辆列表变化时补全每车的最近记录与 SOC 预估（挂起查询，数据量小）
        viewModelScope.launch {
            dao.vehicleDao().observeAll().collect { vehicles ->
                _packed.value = vehicles.map { v ->
                    VehicleRow(
                        vehicle = v,
                        latest = dao.statusDao().getLatest(v.vehicleId),
                        soc = dao.socEstimateDao().get(v.vehicleId),
                    )
                }
            }
        }
    }

    fun toggle(vehicleId: String) {
        _expandedId.value = if (_expandedId.value == vehicleId) null else vehicleId
    }

    /** 下拉刷新。 */
    fun refresh() {
        container.syncManager.startSync()
    }

    /** 手动触发服务端采集（POST /poll），成功后增量同步拉取新记录。 */
    fun poll(vehicleId: String) {
        if (_poll.value?.busy == true) return
        viewModelScope.launch {
            _poll.value = VehiclePollState(vehicleId = vehicleId, busy = true, message = null)
            try {
                val res = container.requireApi().poll(vehicleId)
                _poll.value = VehiclePollState(
                    vehicleId = vehicleId,
                    busy = false,
                    message = "已采集 · ${formatTimeOnly(res.recordedAt)}",
                )
                container.syncManager.startSync()
            } catch (e: Exception) {
                _poll.value = VehiclePollState(
                    vehicleId = vehicleId,
                    busy = false,
                    message = "抓取失败：${e.message ?: "未知错误"}",
                )
            }
        }
    }

    /** 调试抓包（POST /debug/snapshot）：依次执行 dynamic/status/vehicle-state 三组抓取。 */
    fun debug(vehicleId: String) {
        if (_debug.value?.busy == true) return
        viewModelScope.launch {
            _debug.value = VehicleDebugState(vehicleId = vehicleId, busy = true)
            try {
                val res = container.requireApi()
                    .debugSnapshot(DebugSnapshotRequest(vehicleId = vehicleId))
                val summary = res.results.joinToString("  ") { r ->
                    "${r.command} ${if (r.ok) "✓" else "✗"} ${r.elapsedMs}ms"
                }
                val err = res.results.firstOrNull { !it.ok }?.error
                _debug.value = VehicleDebugState(
                    vehicleId = vehicleId,
                    busy = false,
                    summary = summary,
                    error = err,
                )
            } catch (e: Exception) {
                _debug.value = VehicleDebugState(
                    vehicleId = vehicleId,
                    busy = false,
                    error = "抓包失败：${e.message ?: "未知错误"}",
                )
            }
        }
    }

    // ---- 车辆信息编辑 ----

    fun openEdit(vehicleId: String) {
        viewModelScope.launch {
            val v = dao.vehicleDao().get(vehicleId) ?: return@launch
            _edit.value = VehicleEditState(
                vehicle = v,
                name = v.name,
                model = v.model,
                collected = v.collected,
                pollOn = v.pollOnInterval.toString(),
                pollOff = v.pollOffInterval.toString(),
                totalMileage = v.totalMileage?.trimTrailingZeros() ?: "",
            )
        }
    }

    fun dismissEdit() {
        _edit.value = VehicleEditState()
    }

    fun onEditNameChange(value: String) = onEditChange { it.copy(name = value) }
    fun onEditModelChange(value: String) = onEditChange { it.copy(model = value) }
    fun onEditCollectedChange(value: Boolean) = onEditChange { it.copy(collected = value) }
    fun onEditPollOnChange(value: String) =
        onEditChange { it.copy(pollOn = value.filter(Char::isDigit)) }

    fun onEditPollOffChange(value: String) =
        onEditChange { it.copy(pollOff = value.filter(Char::isDigit)) }

    fun onEditMileageChange(value: String) =
        onEditChange { it.copy(totalMileage = value.filter { c -> c.isDigit() || c == '.' }) }

    private fun onEditChange(transform: (VehicleEditState) -> VehicleEditState) {
        _edit.value = transform(_edit.value.copy(error = null))
    }

    /** 保存修改：只发送实际变更的字段，成功后写回本地并触发同步。 */
    fun saveEdit() {
        val veh = _edit.value.vehicle ?: return
        viewModelScope.launch {
            val e = _edit.value
            val pollOn = e.pollOn.toIntOrNull()
            if (pollOn == null || pollOn <= 0) {
                _edit.value = e.copy(error = "骑行采集间隔需为正整数（秒）")
                return@launch
            }
            val pollOff = e.pollOff.toIntOrNull()
            if (pollOff == null || pollOff <= 0) {
                _edit.value = e.copy(error = "停放采集间隔需为正整数（秒）")
                return@launch
            }
            var mileage: Double? = null
            val mileageText = e.totalMileage.trim()
            if (mileageText.isNotEmpty()) {
                val d = mileageText.toDoubleOrNull()
                if (d == null || d < 0) {
                    _edit.value = e.copy(error = "总里程需为非负数字")
                    return@launch
                }
                mileage = d
            }

            val request = VehicleUpdateRequest(
                name = e.name.takeIf { it != veh.name },
                model = e.model.takeIf { it != veh.model },
                collected = e.collected.takeIf { it != veh.collected },
                pollOnInterval = pollOn.takeIf { it != veh.pollOnInterval },
                pollOffInterval = pollOff.takeIf { it != veh.pollOffInterval },
                totalMileage = mileage.takeIf { it != veh.totalMileage },
            )

            _edit.value = e.copy(busy = true, error = null)
            try {
                val updated = container.requireVehicle().update(veh.vehicleId, request)
                dao.vehicleDao().upsert(updated.toEntity())
                _edit.value = VehicleEditState()
                container.syncManager.startSync()
            } catch (e2: Exception) {
                _edit.value = _edit.value.copy(busy = false, error = e2.message ?: "保存失败")
            }
        }
    }
}

private fun Double.trimTrailingZeros(): String =
    if (this % 1.0 == 0.0) toLong().toString() else toString()