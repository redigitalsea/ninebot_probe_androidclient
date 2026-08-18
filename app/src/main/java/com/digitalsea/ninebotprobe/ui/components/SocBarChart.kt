package com.digitalsea.ninebotprobe.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * SOC 里程柱状图：每 1% SOC 一个区间（intervalKm 100 根）。
 * 柱色按该区间学习次数灰→绿渐变（本车最高学习次数 = 最绿，0 次 = 灰）；
 * 当前电量区间以 highlightColor 描边高亮。
 * 支持左右拖动选择百分比：选中区间以高亮带 + 描边框标示，实时回调
 * onSocSelected(1..100)，松手回调 onDragEnd（由调用方复位选择）。
 * 自带左侧纵轴（km/1% 刻度 + 网格线）与底部单行百分比刻度。
 */
@Composable
fun SocBarChart(
    curve: List<Double>,
    learnCounts: List<Int>,  // 区间学习次数（下标=soc-1），与本车最大次数归一化着色
    highlightSoc: Int?,      // 1..100；null 不高亮
    modifier: Modifier = Modifier,
    unlearnedColor: Color,   // 学习次数 0 的灰
    learnedColor: Color,     // 学习次数最高的绿
    highlightColor: Color,   // 当前电量柱描边 / 选中框
    selectedSoc: Int? = null,          // 拖动中选择中的百分比（1..100）
    onSocSelected: (Int) -> Unit = {}, // 拖动位置变化时回调
    onDragEnd: () -> Unit = {},        // 松手（调用方复位选择）
    axisLabelColor: Color = MaterialTheme.colorScheme.outline,
    gridColor: Color = MaterialTheme.colorScheme.outlineVariant,
) {
    val chartHeight = 110.dp
    val axisWidth = 34.dp
    val maxV = (curve.maxOrNull() ?: 1.0).coerceAtLeast(0.01)
    val ticks = listOf(maxV, maxV / 2, 0.0)
    val maxCount = learnCounts.maxOrNull() ?: 0
    var chartWidth by remember { mutableStateOf(0f) }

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
                    .height(chartHeight)
                    .onSizeChanged { chartWidth = it.width.toFloat() }
                    .pointerInput(curve.size) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                onSocSelected(socAt(offset.x, chartWidth, curve.size))
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                onSocSelected(socAt(change.position.x, chartWidth, curve.size))
                            },
                            onDragEnd = onDragEnd,
                            onDragCancel = onDragEnd,
                        )
                    },
            ) {
                if (curve.isEmpty()) return@Canvas
                val maxF = maxV.toFloat()
                val n = curve.size
                val slot = size.width / n.toFloat()
                val barWidth = (slot - 1.dp.toPx()).coerceAtLeast(0.5f)
                val soc = highlightSoc?.coerceIn(1, n)
                val sel = selectedSoc?.coerceIn(1, n)

                // 网格线
                ticks.forEach { v ->
                    val y = size.height * (1f - v.toFloat() / maxF)
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                }

                // 选中区间背景高亮带
                if (sel != null) {
                    drawRect(
                        color = highlightColor.copy(alpha = 0.10f),
                        topLeft = Offset(slot * (sel - 1), 0f),
                        size = Size(slot, size.height),
                    )
                }

                for (i in curve.indices) {
                    val v = curve[i].toFloat()
                    val h = (size.height * (v / maxF)).coerceAtLeast(0.5f)
                    val count = learnCounts.getOrNull(i) ?: 0
                    val ratio = if (maxCount > 0) count.toFloat() / maxCount else 0f
                    val color = lerp(unlearnedColor, learnedColor, ratio)
                    drawRect(
                        color = color,
                        topLeft = Offset(slot * i, size.height - h),
                        size = Size(barWidth, h),
                    )
                    if (soc != null && i + 1 == soc) {
                        drawRect(
                            color = highlightColor,
                            topLeft = Offset(slot * i, size.height - h),
                            size = Size(barWidth, h),
                            style = Stroke(width = 1.5.dp.toPx()),
                        )
                    }
                    if (sel != null && i + 1 == sel) {
                        drawRect(
                            color = highlightColor,
                            topLeft = Offset(slot * i, size.height - h),
                            size = Size(barWidth, h),
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    }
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

/** 把图表内 x 坐标映射为 SOC 百分比（1..100）。 */
private fun socAt(x: Float, width: Float, n: Int): Int {
    if (width <= 0f || n <= 0) return 1
    val slot = width / n
    return ((x / slot).toInt().coerceIn(0, n - 1)) + 1
}

/** 轴刻度格式化：去尾零（1.70 → 1.7）。 */
private fun formatAxis(v: Double): String {
    val s = if (v >= 10) "%.1f".format(v) else "%.2f".format(v)
    return s.trimEnd('0').trimEnd('.')
}