package com.digitalsea.ninebotprobe.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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

/** 设置页：服务器地址 / 自动刷新间隔 / 重同步 / 退出登录。 */
@Composable
fun SettingsScreen(
    onClose: () -> Unit,
    onLogout: () -> Unit,
    viewModel: SettingsViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                SettingsViewModel(
                    (this[APPLICATION_KEY] as com.digitalsea.ninebotprobe.App).container,
                    onLogout,
                )
            }
        },
    ),
) {
    val state by viewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        // 顶部栏（垫出状态栏）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "设置",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onClose) { Text("返回") }
        }

        // 内容区（可滚动，底部垫出导航栏）
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
        ) {
            SectionTitle("服务器")
            OutlinedTextField(
                value = state.serverUrl,
                onValueChange = viewModel::onServerUrlChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("服务器地址") },
                placeholder = { Text("http://192.168.1.5:8000") },
                singleLine = true,
            )
            if (state.serverUrl.startsWith("http://")) {
                Text(
                    "⚠ 当前为明文 http 连接，数据未加密",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFB08900),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            state.error?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            state.info?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { viewModel.saveServer() },
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("保存并重新同步") }
            Spacer(Modifier.height(8.dp))

            SectionTitle("自动刷新")
            Text(
                "App 在前台时每隔指定时间自动拉取新增数据",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 1, 5, 15, 30).forEach { min ->
                    FilterChip(
                        selected = state.refreshInterval == min,
                        onClick = { viewModel.setRefreshInterval(min) },
                        label = { Text(if (min == 0) "关闭" else "${min}分钟") },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))

            SectionTitle("数据")
            OutlinedButton(
                onClick = { viewModel.resyncAll() },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("重新同步全部数据（全量）") }
            Spacer(Modifier.height(16.dp))

            SectionTitle("账户")
            OutlinedButton(
                onClick = { viewModel.requestLogout() },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("退出登录", color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (state.showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissLogout() },
            title = { Text("退出登录？") },
            text = {
                Column {
                    Text("将清除本地登录凭据。")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = state.clearDataToggle,
                            onCheckedChange = { viewModel.toggleClearData() },
                        )
                        Text("同时清空本地数据（记录/车辆缓存）")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmLogout() }) { Text("退出") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissLogout() }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}