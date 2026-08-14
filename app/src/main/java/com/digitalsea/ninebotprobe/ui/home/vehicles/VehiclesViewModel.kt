package com.digitalsea.ninebotprobe.ui.home.vehicles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.digitalsea.ninebotprobe.AppContainer
import com.digitalsea.ninebotprobe.data.model.entity.SocEstimateEntity
import com.digitalsea.ninebotprobe.data.model.entity.StatusEntity
import com.digitalsea.ninebotprobe.data.model.entity.VehicleEntity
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

data class VehiclesUiState(
    val rows: List<VehicleRow> = emptyList(),
    val syncing: Boolean = false,
    val expandedId: String? = null,
)

class VehiclesViewModel(private val container: AppContainer) : ViewModel() {

    private val dao = container.database
    private val _packed = MutableStateFlow<List<VehicleRow>>(emptyList())
    private val _expandedId = MutableStateFlow<String?>(null)

    val uiState: StateFlow<VehiclesUiState> = combine(
        _packed,
        container.syncManager.state,
        _expandedId,
    ) { rows, sync, expandedId ->
        VehiclesUiState(
            rows = rows,
            syncing = sync.running,
            expandedId = expandedId,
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
}