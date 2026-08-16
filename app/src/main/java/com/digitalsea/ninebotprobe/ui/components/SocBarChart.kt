package com.digitalsea.ninebotprobe.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * SOC 里程柱状图：每 1% SOC 一个区间（curve 默认 100 根），
 * 当前电量位置高亮；低于当前电量的区间（已消耗）淡色显示。
 * 自带左侧纵轴（km/1% 刻度 + 网格线）与底部单行百分比刻度。
 */
@Composable
fun SocBarChart(
    curve: List<Double>,
    highlightSoc: Int?,      // 1..100；null 不高亮
    modifier: Modifier = Modifier,
    highlightColor: Color,
    spentColor: Color,
    futureColor: Color,
    axisLabelColor: Color = MaterialTheme.colorScheme.outline,
    gridColor: Color = MaterialTheme.colorScheme.outlineVariant,
) {
    val chartHeight = 110.dp
    val axisWidth = 34.dp
    val maxV = (curve.maxOrNull() ?: 1.0).coerceAtLeast(0.01)
    val ticks = listOf(maxV, maxV / 2, 0.0)

    Column(modifier) {
        Row {
            // 纵轴刻度（max / 中间 / 0）
            Column(
                modifier = Modifier
                    .width(axisWidth)
                    .height(chartHeight),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                ticks.forEach { v ->
                    Text(
                        formatAxis(v),
                        fontSize = 10.sp,
                        color = axisLabelColor,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                    )
                }
            }
            Canvas(
                Modifier
                    .weight(1f)
                    .height(chartHeight),
            ) {
                if (curve.isEmpty()) return@Canvas
                val maxF = maxV.toFloat()
                val n = curve.size
                val slot = size.width / n.toFloat()
                val barWidth = (slot - 1.dp.toPx()).coerceAtLeast(0.5f)
                val soc = highlightSoc?.coerceIn(1, n)

                // 网格线
                ticks.forEach { v ->
                    val y = size.height * (1f - v.toFloat() / maxF)
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                }

                for (i in curve.indices) {
                    val v = curve[i].toFloat()
                    val h = (size.height * (v / maxF)).coerceAtLeast(0.5f)
                    val color = when {
                        soc != null && i + 1 == soc -> highlightColor
                        soc != null && i + 1 < soc -> spentColor
                        else -> futureColor
                    }
                    drawRect(
                        color = color,
                        topLeft = Offset(slot * i, size.height - h),
                        size = Size(barWidth, h),
                    )
                }
            }
        }
        // 横轴刻度（单行，与柱状图区域对齐）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = axisWidth, top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            listOf("0%", "25%", "50%", "75%", "100%").forEach {
                Text(it, fontSize = 10.sp, color = axisLabelColor)
            }
        }
    }
}

/** 轴刻度格式化：去尾零（1.70 → 1.7）。 */
private fun formatAxis(v: Double): String {
    val s = if (v >= 10) "%.1f".format(v) else "%.2f".format(v)
    return s.trimEnd('0').trimEnd('.')
}