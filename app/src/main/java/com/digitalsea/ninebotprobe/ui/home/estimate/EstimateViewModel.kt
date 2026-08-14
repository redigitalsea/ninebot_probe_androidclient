package com.digitalsea.ninebotprobe.ui.home.estimate

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.digitalsea.ninebotprobe.AppContainer
import com.digitalsea.ninebotprobe.data.model.entity.SocEstimateEntity
import com.digitalsea.ninebotprobe.data.model.entity.StatusEntity
import com.digitalsea.ninebotprobe.data.model.entity.VehicleEntity
import com.digitalsea.ninebotprobe.data.model.entity.curve
import com.digitalsea.ninebotprobe.data.model.entity.toEntity
import com.digitalsea.ninebotprobe.sync.SyncState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class EstimateUiState(
    val vehicles: List<VehicleEntity> = emptyList(),
    val selectedVehicle: VehicleEntity? = null,
    val soc: SocEstimateEntity? = null,
    val latestStatus: StatusEntity? = null,
    val sync: SyncState = SyncState.Idle,
) {
    val hasVehicle: Boolean get() = selectedVehicle != null
    val curve: List<Double> get() = soc?.curve() ?: emptyList()
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class EstimateViewModel(private val container: AppContainer) : ViewModel() {

    private val dao = container.database
    private val _selectedId = MutableStateFlow<String?>(null)

    private val vehiclesFlow = dao.vehicleDao().observeAll()

    private val selectedVehicleFlow = combine(vehiclesFlow, _selectedId) { list, sel ->
        list.firstOrNull { it.vehicleId == sel } ?: list.firstOrNull()
    }

    private val detailFlow = selectedVehicleFlow.map { it?.vehicleId }.flatMapLatest { id ->
        if (id == null) {
            kotlinx.coroutines.flow.flowOf(null to null)
        } else {
            combine(
                dao.socEstimateDao().observe(id),
                dao.statusDao().observeLatest(id, 1).map { it.firstOrNull() },
            ) { soc, status -> soc to status }
        }
    }

    val uiState: StateFlow<EstimateUiState> = combine(
        vehiclesFlow,
        selectedVehicleFlow,
        detailFlow,
        container.syncManager.state,
    ) { vehicles, selected, (soc, status), sync ->
        EstimateUiState(
            vehicles = vehicles,
            selectedVehicle = selected,
            soc = soc,
            latestStatus = status,
            sync = sync,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EstimateUiState())

    init {
        // 自动选择第一辆车
        viewModelScope.launch {
            vehiclesFlow.collect { list ->
                val current = _selectedId.value
                if (current == null || list.none { it.vehicleId == current }) {
                    _selectedId.value = list.firstOrNull()?.vehicleId
                }
            }
        }

        // 启动即同步（增量）+ 刷新当前车 SOC 预估
        refresh()

        // 前台定时刷新（间隔可配置；0 = 关闭定时）
        viewModelScope.launch {
            val prefs = container.prefs
            while (true) {
                val minutes = prefs.refreshIntervalMinutes.first()
                if (minutes > 0) {
                    delay(minutes * 60_000L)
                    refresh()
                } else {
                    delay(60_000L)
                }
            }
        }
    }

    fun selectVehicle(vehicleId: String) {
        _selectedId.value = vehicleId
    }

    /** 下拉刷新/定时：增量同步 + 刷新当前车 SOC 预估（失败静默，下次再试）。 */
    fun refresh() {
        viewModelScope.launch {
            container.syncManager.startSync()
            val id = _selectedId.value ?: return@launch
            runCatching {
                val soc = container.requireApi().socEstimate(id)
                dao.socEstimateDao().upsert(soc.toEntity())
            }
        }
    }
}