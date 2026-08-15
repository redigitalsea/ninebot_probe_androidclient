package com.digitalsea.ninebotprobe.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.digitalsea.ninebotprobe.AppContainer
import com.digitalsea.ninebotprobe.ui.home.estimate.EstimateScreen
import com.digitalsea.ninebotprobe.ui.home.records.RecordsScreen
import com.digitalsea.ninebotprobe.ui.home.vehicles.VehiclesScreen
import com.digitalsea.ninebotprobe.ui.settings.SettingsScreen

/** 主界面：顶栏 + 底部导航（里程预估 / 数据记录 / 车辆信息）+ 设置覆盖页。 */
@Composable
fun MainScreen(container: AppContainer, onLogout: () -> Unit) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }

    if (showSettings) {
        SettingsScreen(
            onClose = { showSettings = false },
            onLogout = onLogout,
        )
        return
    }

    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "NinebotProbe",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "SOC 里程预估 · 数据记录 · 车辆信息",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                }
                TextButton(onClick = { showSettings = true }) {
                    Text("⚙️ 设置", style = MaterialTheme.typography.labelLarge)
                }
            }
        },
        bottomBar = {
            BottomTabBar(selectedTab) { selectedTab = it }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (selectedTab) {
                0 -> EstimateScreen(container = container)
                1 -> RecordsScreen(container = container)
                2 -> VehiclesScreen(container = container)
            }
        }
    }
}

private val TAB_ITEMS = listOf(
    Triple("🔋", "里程预估", 0),
    Triple("📋", "数据记录", 1),
    Triple("🚙", "车辆信息", 2),
)

@Composable
private fun BottomTabBar(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .background(MaterialTheme.colorScheme.surface)
            .padding(vertical = 6.dp),
    ) {
        TAB_ITEMS.forEach { (icon, label, index) ->
            val active = selected == index
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onSelect(index) }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = icon,
                    fontSize = MaterialTheme.typography.headlineSmall.fontSize,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}