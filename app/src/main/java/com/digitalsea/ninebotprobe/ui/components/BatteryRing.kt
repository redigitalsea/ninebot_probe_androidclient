package com.digitalsea.ninebotprobe.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * 电量环：外圈进度弧 = soc/100，内圈浅色背景环。
 * 中心文案由调用方用 Box 叠层放置。
 */
@Composable
fun BatteryRing(
    soc: Int,
    modifier: Modifier = Modifier,
    progressColor: Color,
    backgroundColor: Color,
    trackColor: Color,
) {
    val strokeWidth = 14.dp
    Canvas(modifier) {
        val r = (size.minDimension - strokeWidth.toPx()) / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        // 背景环
        drawArc(
            color = trackColor,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(center.x - r, center.y - r),
            size = Size(r * 2, r * 2),
            style = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round),
        )
        // 前景弧（从顶部开始顺时针）
        val sweep = 360f * soc.coerceIn(0, 100) / 100f
        if (sweep > 0f) {
            drawArc(
                color = progressColor,
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(center.x - r, center.y - r),
                size = Size(r * 2, r * 2),
                style = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round),
            )
        }
        // 电量不足时红点提示（soc <= 20）
        if (soc in 1..20) {
            drawCircle(
                color = backgroundColor,
                radius = strokeWidth.toPx() * 0.9f,
                center = Offset(center.x, center.y - r),
            )
        }
    }
}