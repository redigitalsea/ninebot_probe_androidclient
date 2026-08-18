package com.digitalsea.ninebotprobe.ui.home.estimate

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.digitalsea.ninebotprobe.App
import com.digitalsea.ninebotprobe.AppContainer
import com.digitalsea.ninebotprobe.data.model.entity.SocEstimateEntity
import com.digitalsea.ninebotprobe.data.model.entity.StatusEntity
import com.digitalsea.ninebotprobe.data.model.entity.VehicleEntity
import com.digitalsea.ninebotprobe.data.model.entity.intervalCounts
import com.digitalsea.ninebotprobe.data.model.entity.remaining
import com.digitalsea.ninebotprobe.sync.SyncStage
import com.digitalsea.ninebotprobe.ui.components.BatteryRing
import com.digitalsea.ninebotprobe.ui.components.SocBarChart
import com.digitalsea.ninebotprobe.util.formatTimeOnly
import com.digitalsea.ninebotprobe.util.relativeTime
import java.util.Locale

private fun Double?.km(unit: String = "km"): String =
    this?.let { String.format(Locale.US, "%.1f $unit", it) } ?: "--"

private fun Boolean?.text(yes: String, no: String): String = if (this == true) yes else no

/**
 * 指定电量对应的预估里程：直接查服务端 remaining_km 表（下标=电量 0..100）。
 */
private fun estimateKmAt(soc: SocEstimateEntity?, socValue: Int): Double? {
    val remaining = soc?.remaining() ?: return null
    if (socValue !in 0..100) return null
    return remaining.getOrNull(socValue)
}

/** SOC 里程预估首页（主界面默认 tab）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EstimateScreen(
    container: AppContainer,
    viewModel: EstimateViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                EstimateViewModel((this[APPLICATION_KEY] as App).container)
            }
        },
    ),
) {
    val state by viewModel.uiState.collectAsState()

    Box(Modifier.fillMaxSize()) {
        if (!state.hasVehicle && state.vehicles.isEmpty() && !state.sync.running) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("暂无车辆数据", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "请确认服务端已采集车辆，或下拉刷新",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            return@Box
        }

        PullToRefreshBox(
            isRefreshing = state.sync.running,
            onRefresh = { viewModel.refresh() },
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
            // 同步状态条
            SyncStatusBar(state.sync)
            if (state.sync.running) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(3.dp),
                )
            }

            // 车辆选择
            if (state.vehicles.size > 1) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.vehicles, key = { it.vehicleId }) { v ->
                        FilterChip(
                            selected = state.selectedVehicle?.vehicleId == v.vehicleId,
                            onClick = { viewModel.selectVehicle(v.vehicleId) },
                            label = { Text(v.name.ifBlank { v.vehicleId }) },
                        )
                    }
                }
            }

            // 电量环 + 预估里程
            Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // 拖动状态：右上角「回到当前电量」
                    var draggedSoc by remember(state.selectedVehicle?.vehicleId) {
                        mutableStateOf<Int?>(null)
                    }
                    val displaySoc = draggedSoc ?: (state.soc?.currentSoc ?: 0)
                    val isDragging = draggedSoc != null

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "SOC 预估可跑里程",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        if (isDragging) {
                            TextButton(onClick = { draggedSoc = null }) { Text("回到当前电量") }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Box(contentAlignment = Alignment.Center) {
                        BatteryRing(
                            soc = state.soc?.currentSoc ?: 0,
                            displaySoc = displaySoc,
                            onDisplaySocChange = { draggedSoc = it },
                            modifier = Modifier.size(190.dp),
                            progressColor = MaterialTheme.colorScheme.primary,
                            draggedColor = MaterialTheme.colorScheme.tertiary,
                            backgroundColor = MaterialTheme.colorScheme.background,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = estimateKmAt(state.soc, displaySoc)?.let {
                                    String.format(Locale.US, "%.1f", it)
                                } ?: "--",
                                style = MaterialTheme.typography.displayMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (isDragging) "$displaySoc% 对应里程 km" else "预计剩余里程 km",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.outline,
                            )
                            Spacer(Modifier.height(4.dp))
                            if (isDragging) {
                                Text(
                                    text = "当前电量 ${state.soc?.currentSoc?.toString() ?: "--"}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.outline,
                                )
                            } else {
                                Text(
                                    text = buildString {
                                        append("电量 ${state.soc?.currentSoc?.toString() ?: "--"}%")
                                        state.soc?.updatedAt?.takeIf { it.isNotBlank() }?.let {
                                            append(" · 更新于 ${formatTimeOnly(it)}")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.outline,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "📈 ${"%.1f".format(state.soc?.lastLearnedKm ?: 0.0)} km（满电全续航）",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline,
                        )
                        if (state.soc?.learned != true) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "· 经验估算（未学习）",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFB08900),
                            )
                        }
                    }
                }
            }

            // 学习曲线柱状图（含纵轴 km/1% + 横轴百分比；柱色=区间学习次数灰→绿渐变；
            // 拖动选择百分比：标题学习次数跟随、选中框高亮、松手回到当前电量）
            if (state.curve.isNotEmpty()) {
                // 图表拖动选择中的百分比（null=未选择，回落到当前电量）
                var chartSoc by remember(state.selectedVehicle?.vehicleId) {
                    mutableStateOf<Int?>(null)
                }
                val intervalCounts = state.soc?.intervalCounts() ?: emptyList()
                val shownPct = chartSoc ?: (state.soc?.currentSoc ?: 0)
                val shownLearn = intervalCounts.getOrNull(shownPct - 1) ?: 0
                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "学习曲线：每 1% 电量可走里程（km/1%）",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = if (shownPct > 0) "$shownPct% · 已学习 $shownLearn 次" else "已学习 0 次",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline,
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        SocBarChart(
                            curve = state.curve,
                            learnCounts = intervalCounts,
                            highlightSoc = state.soc?.currentSoc,
                            selectedSoc = chartSoc,
                            onSocSelected = { chartSoc = it },
                            onDragEnd = { chartSoc = null },
                            modifier = Modifier.fillMaxWidth(),
                            unlearnedColor = Color(0xFF9E9E9E),
                            learnedColor = Color(0xFF2EAD4F),
                            highlightColor = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row {
                            LegendDot(Color(0xFF2EAD4F), "学习次数多")
                            Spacer(Modifier.width(12.dp))
                            LegendDot(Color(0xFF9E9E9E), "学习次数少")
                            Spacer(Modifier.width(12.dp))
                            LegendDotBorder(MaterialTheme.colorScheme.primary, "当前电量区间")
                        }
                        chartSoc?.let { sel ->
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "选择 $sel% · 里程 " +
                                        (estimateKmAt(state.soc, sel)?.let {
                                            String.format(Locale.US, "%.1f", it)
                                        } ?: "--") +
                                        " km · 该区间已学习 ${intervalCounts.getOrNull(sel - 1) ?: 0} 次",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "松手回到当前电量",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.outline,
                                )
                            }
                        }
                    }
                }
            }

            // 最近一次记录快讯
            state.latestStatus?.let { LatestStatusCard(it, state.selectedVehicle) }
            Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun SyncStatusBar(sync: com.digitalsea.ninebotprobe.sync.SyncState) {
    val msg = when {
        sync.error != null -> "⚠ ${sync.error}"
        sync.running && sync.stage == SyncStage.Vehicles -> "正在同步车辆…"
        sync.running -> buildString {
            append("正在同步数据")
            sync.vehicleName?.let { append(" · $it") }
            append(" · 已 ${sync.syncedCount} 条")
        }
        else -> null
    }
    if (msg != null) {
        Text(
            text = msg,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (sync.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LatestStatusCard(status: StatusEntity, vehicle: VehicleEntity?) {
    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "最近一次记录",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    relativeTime(status.recordedAt),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatBlock(label = "官方剩余里程", value = status.preciseMileage.km())
                StatBlock(label = "总里程", value = status.totalMileage.km())
                StatBlock(label = "电量", value = "${status.battery ?: "--"}%")
            }
            Spacer(Modifier.height(10.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatusBadge(icon = "🛴", text = status.started.text("骑行中", "未启动"))
                StatusBadge(icon = "🔌", text = status.charging.text("充电中", "未充电"))
                StatusBadge(icon = "🔒", text = status.locked.text("已上锁", "未上锁"))
                vehicle?.let {
                    StatusBadge(
                        icon = "📡",
                        text = it.isOnline.text("在线", "离线"),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatBlock(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
        )
    }
}

@Composable
private fun StatusBadge(icon: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(icon, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.width(2.dp))
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .width(10.dp)
                .height(10.dp)
                .background(color),
        )
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
    }
}

@Composable
private fun LegendDotBorder(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .width(10.dp)
                .height(10.dp)
                .border(1.dp, color),
        )
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
    }
}