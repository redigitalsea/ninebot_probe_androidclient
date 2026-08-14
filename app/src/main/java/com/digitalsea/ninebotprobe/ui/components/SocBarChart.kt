package com.digitalsea.ninebotprobe.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * SOC 里程柱状图：每 1% SOC 一个区间（curve 默认 100 根），
 * 当前电量位置高亮；低于当前电量的区间（已消耗）淡色显示。
 */
@Composable
fun SocBarChart(
    curve: List<Double>,
    highlightSoc: Int?,      // 1..100；null 不高亮
    modifier: Modifier = Modifier,
    highlightColor: Color,
    spentColor: Color,
    futureColor: Color,
) {
    Canvas(modifier) {
        if (curve.isEmpty()) return@Canvas
        val n = curve.size
        val maxV = (curve.maxOrNull() ?: 1.0).toFloat().coerceAtLeast(0.01f)
        val slot = size.width / n.toFloat()
        val barWidth = (slot - 1.dp.toPx()).coerceAtLeast(0.5f)
        val soc = highlightSoc?.coerceIn(1, n)

        for (i in curve.indices) {
            val v = curve[i].toFloat()
            val h = (size.height * (v / maxV)).coerceAtLeast(0.5f)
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