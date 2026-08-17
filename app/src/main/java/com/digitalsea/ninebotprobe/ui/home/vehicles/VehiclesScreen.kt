package com.digitalsea.ninebotprobe.ui.home.vehicles

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.digitalsea.ninebotprobe.App
import com.digitalsea.ninebotprobe.AppContainer
import com.digitalsea.ninebotprobe.ui.components.EmptyBox
import com.digitalsea.ninebotprobe.util.relativeTime
import java.util.Locale

/** 车辆信息页：车辆卡片列表 + 点击展开详情。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VehiclesScreen(
    container: AppContainer,
    viewModel: VehiclesViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                VehiclesViewModel((this[APPLICATION_KEY] as App).container)
            }
        },
    ),
) {
    val state by viewModel.uiState.collectAsState()

    PullToRefreshBox(
        isRefreshing = state.syncing,
        onRefresh = { viewModel.refresh() },
        modifier = Modifier.fillMaxSize(),
    ) {
        if (state.rows.isEmpty()) {
            Box(Modifier.fillMaxSize()) {
                EmptyBox(
                    text = if (state.syncing) "正在同步车辆…" else "暂无车辆，请下拉刷新",
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 12.dp, end = 12.dp, top = 8.dp, bottom = 12.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.rows, key = { it.vehicle.vehicleId }) { row ->
                    VehicleCard(
                        row = row,
                        expanded = state.expandedId == row.vehicle.vehicleId,
                        onClick = { viewModel.toggle(row.vehicle.vehicleId) },
                        onEdit = { viewModel.openEdit(row.vehicle.vehicleId) },
                        onPoll = { viewModel.poll(row.vehicle.vehicleId) },
                        poll = state.poll?.takeIf { it.vehicleId == row.vehicle.vehicleId },
                        onDebug = { viewModel.debug(row.vehicle.vehicleId) },
                        debug = state.debug?.takeIf { it.vehicleId == row.vehicle.vehicleId },
                    )
                }
            }
        }
    }

    state.edit.vehicle?.let { veh ->
        VehicleEditDialog(
            state = state.edit,
            onNameChange = viewModel::onEditNameChange,
            onModelChange = viewModel::onEditModelChange,
            onCollectedChange = viewModel::onEditCollectedChange,
            onPollOnChange = viewModel::onEditPollOnChange,
            onPollOffChange = viewModel::onEditPollOffChange,
            onMileageChange = viewModel::onEditMileageChange,
            onDismiss = viewModel::dismissEdit,
            onSave = viewModel::saveEdit,
            riding = veh.started,
        )
    }
}

@Composable
private fun VehicleEditDialog(
    state: VehicleEditState,
    onNameChange: (String) -> Unit,
    onModelChange: (String) -> Unit,
    onCollectedChange: (Boolean) -> Unit,
    onPollOnChange: (String) -> Unit,
    onPollOffChange: (String) -> Unit,
    onMileageChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    riding: Boolean,
) {
    AlertDialog(
        onDismissRequest = { if (!state.busy) onDismiss() },
        title = { Text("编辑车辆") },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = state.name,
                    onValueChange = onNameChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("名称") },
                    singleLine = true,
                    enabled = !state.busy,
                )
                OutlinedTextField(
                    value = state.model,
                    onValueChange = onModelChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("车型") },
                    singleLine = true,
                    enabled = !state.busy,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "采集开关",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        if (state.collected) "开启" else "关闭",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                    Switch(
                        checked = state.collected,
                        onCheckedChange = onCollectedChange,
                        enabled = !state.busy,
                    )
                }
                OutlinedTextField(
                    value = state.pollOn,
                    onValueChange = onPollOnChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("骑行采集间隔（秒）") },
                    singleLine = true,
                    enabled = !state.busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(
                    value = state.pollOff,
                    onValueChange = onPollOffChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("停放采集间隔（秒）") },
                    singleLine = true,
                    enabled = !state.busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(
                    value = state.totalMileage,
                    onValueChange = onMileageChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("总里程校准（km）") },
                    placeholder = { Text("留空不修改") },
                    singleLine = true,
                    enabled = !state.busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                if (riding) {
                    Text(
                        "⚠ 车辆正在骑行中，服务端将拒绝总里程校准，请停放/充电后再校准",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFB08900),
                    )
                }
                state.error?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSave, enabled = !state.busy) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !state.busy) { Text("取消") }
        },
    )
}

@Composable
private fun VehicleCard(
    row: VehicleRow,
    expanded: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onPoll: () -> Unit,
    poll: VehiclePollState?,
    onDebug: () -> Unit,
    debug: VehicleDebugState?,
) {
    val v = row.vehicle
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OnlineDot(isOnline = v.isOnline)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        v.name.ifBlank { v.vehicleId },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (v.model.isNotBlank()) {
                        Text(
                            v.model,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    v.totalMileage?.let {
                        Text(
                            String.format(Locale.US, "%.1f km", it),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Text(
                        "总里程",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    if (expanded) "▾" else "▸",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }

            Spacer(Modifier.height(8.dp))

            // 最新状态徽标行
            if (row.latest != null) {
                val latest = row.latest
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Badge(icon = "🔋", text = "电量 ${latest.battery ?: "--"}%")
                    Badge(icon = "🛴", text = if (latest.started) "骑行中" else "未启动", active = latest.started)
                    Badge(icon = "🔌", text = if (latest.charging) "充电中" else "未充电", active = latest.charging)
                    Badge(icon = "⚡", text = if (latest.powered) "已开机" else "关机", active = latest.powered)
                    Badge(icon = "🔒", text = if (latest.locked) "已上锁" else "未上锁", active = latest.locked)
                }
            } else {
                Text(
                    "暂无采集记录",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    HorizontalDivider()
                    Spacer(Modifier.height(8.dp))
                    DetailRow("序列号", v.vehicleId)
                    DetailRow("车型", v.model.ifBlank { "--" })
                    DetailRow("数据源", v.source?.let { if (it == "auto") "自动导入" else "手动" } ?: "--")
                    DetailRow("采集开关", v.collected.text("开启", "关闭"))
                    DetailRow("采集间隔", "骑行 ${v.pollOnInterval}s / 停放 ${v.pollOffInterval}s")
                    v.nextPollAt?.let { DetailRow("下次采集", relativeTime(it)) }
                    v.lastSeen?.let { DetailRow("最后活跃", relativeTime(it)) }
                    row.soc?.let { soc ->
                        DetailRow(
                            "SOC 预估",
                            buildString {
                                soc.estimateKm?.let { append(String.format(Locale.US, "%.1f km", it)) }
                                soc.currentSoc?.let { append("（电量 $it%）") }
                            },
                        )
                    }
                    row.latest?.let { latest ->
                        if (latest.latitude != null && latest.longitude != null) {
                            DetailRow(
                                "位置",
                                String.format(Locale.US, "%.5f, %.5f", latest.latitude, latest.longitude),
                            )
                        }
                        DetailRow("最近记录", relativeTime(latest.recordedAt))
                    }
                    Spacer(Modifier.height(6.dp))
                    poll?.message?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (it.startsWith("抓取失败"))
                                MaterialTheme.colorScheme.error
                            else
                                MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onPoll,
                            enabled = poll?.busy != true,
                            modifier = Modifier.weight(1f),
                        ) { Text(if (poll?.busy == true) "采集中…" else "抓取车辆状态") }
                        OutlinedButton(
                            onClick = onEdit,
                            modifier = Modifier.weight(1f),
                        ) { Text("编辑车辆信息") }
                    }
                    Spacer(Modifier.height(8.dp))
                    debug?.let {
                        if (it.summary != null || it.error != null) {
                            Text(
                                it.error ?: it.summary ?: "",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (it.error != null)
                                    MaterialTheme.colorScheme.error
                                else
                                    MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onDebug,
                        enabled = debug?.busy != true,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (debug?.busy == true) "抓包中…" else "调试抓包") }
                }
            }
        }
    }
}

@Composable
private fun OnlineDot(isOnline: Boolean) {
    Box(
        Modifier
            .size(10.dp)
            .background(
                if (isOnline) Color(0xFF2EAD4F) else Color(0xFF999999),
                CircleShape,
            ),
    )
}

@Composable
private fun Badge(icon: String, text: String, active: Boolean = true) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(icon, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.width(2.dp))
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outline,
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
    }
}

private fun Boolean.text(yes: String, no: String): String = if (this) yes else no