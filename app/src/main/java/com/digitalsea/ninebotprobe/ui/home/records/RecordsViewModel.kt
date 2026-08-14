package com.digitalsea.ninebotprobe.ui.home.records

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.digitalsea.ninebotprobe.AppContainer
import com.digitalsea.ninebotprobe.data.model.entity.StatusEntity
import com.digitalsea.ninebotprobe.data.model.entity.VehicleEntity
import com.digitalsea.ninebotprobe.sync.SyncStage
import com.digitalsea.ninebotprobe.util.daysAgoStartIso
import com.digitalsea.ninebotprobe.util.hoursAgoIso
import com.digitalsea.ninebotprobe.util.todayStartIso
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 时间范围筛选。 */
enum class TimeRange(val label: String) {
    ALL("全部"),
    TODAY("今日"),
    LAST_24H("近24小时"),
    LAST_7D("近7天"),
}

data class RecordsFilter(
    val timeRange: TimeRange = TimeRange.ALL,
    val charging: Boolean? = null,   // null=全部
    val started: Boolean? = null,
    val locked: Boolean? = null,
) {
    /** 同样筛选条件下的开始时间 ISO。 */
    fun startIso(): String? = when (timeRange) {
        TimeRange.ALL -> null
        TimeRange.TODAY -> todayStartIso()
        TimeRange.LAST_24H -> hoursAgoIso(24)
        TimeRange.LAST_7D -> daysAgoStartIso(7)
    }
}

data class RecordsUiState(
    val vehicles: List<VehicleEntity> = emptyList(),
    val selectedVehicleId: String? = null,
    val selectedVehicleName: String = "",
    val filter: RecordsFilter = RecordsFilter(),
    val records: List<StatusEntity> = emptyList(),
    val loadingMore: Boolean = false,
    val hasMore: Boolean = true,
    val syncing: Boolean = false,
)

class RecordsViewModel(private val container: AppContainer) : ViewModel() {

    private val dao = container.database
    private val vehiclesFlow = dao.vehicleDao().observeAll()

    private val _selectedVehicleId = MutableStateFlow<String?>(null)
    private val _filter = MutableStateFlow(RecordsFilter())
    private val _records = MutableStateFlow<List<StatusEntity>>(emptyList())
    private val _loadingMore = MutableStateFlow(false)
    private val _hasMore = MutableStateFlow(false)

    private var beforeId: Long? = null
    private val loadMutex = Mutex()

    // combine 固定元数最多 5 个，拆两层
    private val baseFlow = combine(vehiclesFlow, _selectedVehicleId, _filter) { vehicles, id, f ->
        Triple(vehicles, id, f)
    }
    private val dataFlow = combine(_records, _loadingMore, _hasMore) { r, l, h ->
        Triple(r, l, h)
    }

    val uiState: StateFlow<RecordsUiState> = combine(baseFlow, dataFlow, container.syncManager.state) {
            (vehicles, selectedId, filter), (records, loadingMore, hasMore), sync ->
        RecordsUiState(
            vehicles = vehicles,
            selectedVehicleId = selectedId,
            selectedVehicleName = vehicles.firstOrNull { it.vehicleId == selectedId }?.name
                ?: vehicles.firstOrNull { it.vehicleId == selectedId }?.vehicleId ?: "",
            filter = filter,
            records = records,
            loadingMore = loadingMore,
            hasMore = hasMore,
            syncing = sync.running,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecordsUiState(hasMore = true))

    init {
        // 自动选择第一辆车
        viewModelScope.launch {
            vehiclesFlow.collect { list ->
                val cur = _selectedVehicleId.value
                if (cur == null || list.none { it.vehicleId == cur }) {
                    _selectedVehicleId.value = list.firstOrNull()?.vehicleId
                }
            }
        }

        // 筛选/车辆变化 → 重新加载第一页
        viewModelScope.launch {
            combine(_filter, _selectedVehicleId) { f, vid -> f to vid }
                .distinctUntilChanged()
                .collect {
                    beforeId = null
                    reloadFirstPage()
                }
        }

        // 同步完成后重载（顶部新数据）
        viewModelScope.launch {
            container.syncManager.state
                .filter { !it.running && it.stage == SyncStage.Done }
                .collect {
                    beforeId = null
                    reloadFirstPage()
                }
        }
    }

    fun setTimeRange(range: TimeRange) {
        _filter.value = _filter.value.copy(timeRange = range)
    }

    fun toggleCharging() {
        val f = _filter.value
        _filter.value = f.copy(charging = if (f.charging == null) true else null)
    }

    fun toggleStarted() {
        val f = _filter.value
        _filter.value = f.copy(started = if (f.started == null) true else null)
    }

    fun toggleLocked() {
        val f = _filter.value
        _filter.value = f.copy(locked = if (f.locked == null) true else null)
    }

    /** 重置全部筛选。 */
    fun resetFilter() {
        _filter.value = RecordsFilter()
    }

    fun selectVehicle(vehicleId: String) {
        _selectedVehicleId.value = vehicleId
    }

    /** 加载更早的一页（滚动触底调用）。 */
    fun loadMore() {
        viewModelScope.launch {
            loadMutex.withLock {
                if (_loadingMore.value || !_hasMore.value || _records.value.isEmpty()) return@withLock
                val vid = _selectedVehicleId.value ?: return@withLock
                _loadingMore.value = true
                try {
                    val f = _filter.value
                    val page = dao.statusDao().getFiltered(
                        vehicleId = vid,
                        start = f.startIso(),
                        end = null,
                        charging = f.charging,
                        started = f.started,
                        locked = f.locked,
                        beforeId = beforeId,
                        limit = PAGE_SIZE,
                    )
                    if (page.isEmpty()) {
                        _hasMore.value = false
                    } else {
                        beforeId = page.last().id
                        _records.update { it + page }
                        _hasMore.value = page.size >= PAGE_SIZE
                    }
                } finally {
                    _loadingMore.value = false
                }
            }
        }
    }

    private suspend fun reloadFirstPage() {
        loadMutex.withLock {
            val vid = _selectedVehicleId.value ?: return@withLock
            val f = _filter.value
            val first = dao.statusDao().getFiltered(
                vehicleId = vid,
                start = f.startIso(),
                end = null,
                charging = f.charging,
                started = f.started,
                locked = f.locked,
                beforeId = null,
                limit = PAGE_SIZE,
            )
            beforeId = first.lastOrNull()?.id
            _records.value = first
            _hasMore.value = first.size >= PAGE_SIZE
        }
    }

    companion object {
        private const val PAGE_SIZE = 50
    }
}