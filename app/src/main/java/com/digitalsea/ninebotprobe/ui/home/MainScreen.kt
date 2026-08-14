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
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

import com.digitalsea.ninebotprobe.ui.home.estimate.EstimateScreen
import com.digitalsea.ninebotprobe.ui.home.records.RecordsScreen

/** 主界面：底部导航（里程预估 / 数据记录 / 车辆信息）。 */
@Composable
fun MainScreen(container: com.digitalsea.ninebotprobe.AppContainer) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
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
                2 -> PlaceholderText("车辆信息（开发中）")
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

@Composable
internal fun PlaceholderText(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = Color(0xFF999999),
            modifier = Modifier.padding(24.dp),
        )
    }
}