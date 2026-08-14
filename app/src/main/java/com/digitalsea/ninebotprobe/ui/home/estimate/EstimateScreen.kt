package com.digitalsea.ninebotprobe.ui.home.estimate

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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.digitalsea.ninebotprobe.data.model.entity.StatusEntity
import com.digitalsea.ninebotprobe.data.model.entity.VehicleEntity
import com.digitalsea.ninebotprobe.sync.SyncStage
import com.digitalsea.ninebotprobe.ui.components.BatteryRing
import com.digitalsea.ninebotprobe.ui.components.EmptyBox
import com.digitalsea.ninebotprobe.ui.components.SocBarChart
import com.digitalsea.ninebotprobe.util.formatTimeOnly
import com.digitalsea.ninebotprobe.util.relativeTime
import java.util.Locale

private fun Double?.km(unit: String = "km"): String =
    this?.let { String.format(Locale.US, "%.1f $unit", it) } ?: "--"

private fun Boolean?.text(yes: String, no: String): String = if (this == true) yes else no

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
                    Text(
                        "SOC 预估可跑里程",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.align(Alignment.Start),
                    )
                    Spacer(Modifier.height(20.dp))
                    Box(contentAlignment = Alignment.Center) {
                        BatteryRing(
                            soc = state.soc?.currentSoc ?: 0,
                            modifier = Modifier.size(190.dp),
                            progressColor = MaterialTheme.colorScheme.primary,
                            backgroundColor = MaterialTheme.colorScheme.background,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = state.soc?.estimateKm?.let {
                                    String.format(Locale.US, "%.1f", it)
                                } ?: "--",
                                style = MaterialTheme.typography.displayMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "预计剩余里程 km",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.outline,
                            )
                            Spacer(Modifier.height(4.dp))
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

            // curve 柱状图
            if (state.curve.isNotEmpty()) {
                Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(
                            "每 1% 电量的里程（学习曲线）",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(12.dp))
                        SocBarChart(
                            curve = state.curve,
                            highlightSoc = state.soc?.currentSoc,
                            modifier = Modifier.fillMaxWidth().height(110.dp),
                            highlightColor = MaterialTheme.colorScheme.primary,
                            spentColor = MaterialTheme.colorScheme.surfaceVariant,
                            futureColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            TabLabel("0", "0%")
                            TabLabel("25", "25%")
                            TabLabel("50", "50%")
                            TabLabel("75", "75%")
                            TabLabel("100", "100%")
                        }
                        Spacer(Modifier.height(6.dp))
                        Row {
                            LegendDot(MaterialTheme.colorScheme.primary, "当前电量区间")
                            Spacer(Modifier.width(12.dp))
                            LegendDot(MaterialTheme.colorScheme.surfaceVariant, "已消耗")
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
private fun TabLabel(value: String, caption: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.labelSmall)
        Text(caption, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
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