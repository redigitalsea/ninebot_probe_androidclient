package com.digitalsea.ninebotprobe.ui.home.records

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.digitalsea.ninebotprobe.App
import com.digitalsea.ninebotprobe.AppContainer
import com.digitalsea.ninebotprobe.data.model.entity.StatusEntity
import com.digitalsea.ninebotprobe.ui.components.EmptyBox
import com.digitalsea.ninebotprobe.util.formatRecordedAt
import java.util.Locale

/** 数据记录页：时间范围 + 状态筛选 + 无限滚动分页。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordsScreen(
    container: AppContainer,
    viewModel: RecordsViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                RecordsViewModel((this[APPLICATION_KEY] as App).container)
            }
        },
    ),
) {
    val state by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()

    // 触底加载更早记录
    val shouldLoadMore by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            last >= listState.layoutInfo.totalItemsCount - 3
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) viewModel.loadMore()
    }

    PullToRefreshBox(
        isRefreshing = state.syncing,
        onRefresh = { container.syncManager.startSync() },
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(Modifier.fillMaxSize()) {
            // 筛选条
            FilterBar(state, viewModel)

            if (state.records.isEmpty()) {
                Box(Modifier.fillMaxSize()) {
                    EmptyBox(
                        text = when {
                            state.syncing -> "正在同步数据…"
                            else -> "没有符合条件的记录"
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 12.dp, end = 12.dp, bottom = 12.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(state.records, key = { _, r -> r.id }) { _, record ->
                        RecordRow(record)
                    }
                    if (state.loadingMore) {
                        item {
                            Box(
                                Modifier.fillMaxWidth().padding(12.dp),
                                contentAlignment = Alignment.Center,
                            ) { Text("加载中…", style = MaterialTheme.typography.labelMedium) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterBar(state: RecordsUiState, viewModel: RecordsViewModel) {
    Column(Modifier.fillMaxWidth()) {
        // 车辆选择（多车时显示）
        if (state.vehicles.size > 1) {
            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(state.vehicles, key = { _, v -> v.vehicleId }) { _, v ->
                    FilterChip(
                        selected = state.selectedVehicleId == v.vehicleId,
                        onClick = { viewModel.selectVehicle(v.vehicleId) },
                        label = { Text(v.name.ifBlank { v.vehicleId }) },
                    )
                }
            }
        }

        // 时间范围
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(TimeRange.entries, key = { _, r -> r.name }) { _, range ->
                FilterChip(
                    selected = state.filter.timeRange == range,
                    onClick = { viewModel.setTimeRange(range) },
                    label = { Text(range.label) },
                )
            }
        }

        // 状态筛选
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FilterChip(
                    selected = state.filter.charging == null && state.filter.started == null && state.filter.locked == null,
                    onClick = { viewModel.resetFilter() },
                    label = { Text("全部") },
                )
            }
            item {
                FilterChip(
                    selected = state.filter.charging == true,
                    onClick = { viewModel.toggleCharging() },
                    label = { Text("🔌 充电中") },
                )
            }
            item {
                FilterChip(
                    selected = state.filter.started == true,
                    onClick = { viewModel.toggleStarted() },
                    label = { Text("🛴 骑行中") },
                )
            }
            item {
                FilterChip(
                    selected = state.filter.locked == true,
                    onClick = { viewModel.toggleLocked() },
                    label = { Text("🔒 已锁定") },
                )
            }
        }
    }
}

@Composable
private fun RecordRow(record: StatusEntity) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    formatRecordedAt(record.recordedAt),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.outline,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "电量 ${record.battery ?: "--"}%",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.width(6.dp))
                    BatteryBar(record.battery)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Stat(label = "官方续航", value = record.preciseMileage.km())
                Stat(label = "总里程", value = record.totalMileage.km())
                Stat(label = "推算里程", value = record.mileage.km())
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Flag(text = if (record.charging) "充电中" else "未充电", active = record.charging)
                Flag(text = if (record.powered) "⚡ 已开机" else "⚡ 关机", active = record.powered)
                Flag(text = if (record.started) "骑行中" else "未启动", active = record.started)
                Flag(text = if (record.locked) "已上锁" else "未上锁", active = record.locked)
            }
        }
    }
}

@Composable
private fun BatteryBar(battery: Int?) {
    val pct = (battery ?: 0).coerceIn(0, 100)
    Box(
        Modifier
            .width(56.dp)
            .height(8.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp)),
    ) {
        Box(
            Modifier
                .width((56 * pct / 100f).dp)
                .height(8.dp)
                .background(
                    if (pct <= 20) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    RoundedCornerShape(4.dp),
                ),
        )
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
    }
}

@Composable
private fun Flag(text: String, active: Boolean) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
    )
}

private fun Double?.km(): String =
    this?.let { String.format(Locale.US, "%.1f km", it) } ?: "--"