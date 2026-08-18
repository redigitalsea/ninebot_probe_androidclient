package com.digitalsea.ninebotprobe.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 电量环：外圈进度弧 = soc/100，内圈浅色背景环。
 * 100%→当前电量的空余段以淡色弧标识；末端带可拖动滑块（含沿切线方向的 <> 抓手）：
 * 沿圆环拖动 0-100，[displaySoc] 变化时回调 [onDisplaySocChange]。
 * - 常态：当前电量弧为主题色，滑块同色
 * - 拖动态（displaySoc != soc）：当前电量弧淡色参考，拖动弧用 [draggedColor]，滑块同色
 * 中心文案由调用方用 Box 叠层放置。
 */
@Composable
fun BatteryRing(
    soc: Int,                          // 当前电量（原始值）
    displaySoc: Int,                   // 当前显示的电量（= soc 或拖动值）
    onDisplaySocChange: (Int) -> Unit, // 拖动回调
    modifier: Modifier = Modifier,
    progressColor: Color,
    draggedColor: Color,
    backgroundColor: Color,
    trackColor: Color,
) {
    val strokeWidth = 14.dp
    val density = LocalDensity.current
    val latestDisplaySoc by rememberUpdatedState(displaySoc)

    Canvas(
        modifier
            .pointerInput(Unit) {
                val stroke = with(density) { strokeWidth.toPx() }
                fun update(pos: Offset, size: IntSize) {
                    val s = socAtTouch(pos, size, stroke, latestDisplaySoc)
                    if (s != latestDisplaySoc) onDisplaySocChange(s)
                }
                detectDragGestures(
                    onDragStart = { pos -> update(pos, size) },
                    onDrag = { change, _ ->
                        change.consume()
                        update(change.position, size)
                    },
                )
            },
    ) {
        val strokePx = strokeWidth.toPx()
        val r = (size.minDimension - strokePx) / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        val rect = Offset(center.x - r, center.y - r)
        val arcSize = Size(r * 2, r * 2)
        val dragged = displaySoc != soc

        // 背景环
        drawArc(
            color = trackColor,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = rect,
            size = arcSize,
            style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
        // 100%→当前电量的空余段：淡色弧标识
        val curSweep = 360f * soc.coerceIn(0, 100) / 100f
        val emptySweep = 360f - curSweep
        if (emptySweep > 0.5f) {
            drawArc(
                color = progressColor.copy(alpha = 0.12f),
                startAngle = -90f + curSweep,
                sweepAngle = emptySweep,
                useCenter = false,
                topLeft = rect,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }
        // 当前电量弧（拖动态淡色作参考）
        if (curSweep > 0f) {
            drawArc(
                color = if (dragged) progressColor.copy(alpha = 0.35f) else progressColor,
                startAngle = -90f,
                sweepAngle = curSweep,
                useCenter = false,
                topLeft = rect,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }
        // 拖动弧
        val dispSweep = 360f * displaySoc.coerceIn(0, 100) / 100f
        if (dragged && dispSweep > 0f) {
            drawArc(
                color = draggedColor,
                startAngle = -90f,
                sweepAngle = dispSweep,
                useCenter = false,
                topLeft = rect,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }
        // 末端滑块（弧终点，含沿切线方向的 <> 抓手）
        val thumbColor = if (dragged) draggedColor else progressColor
        val thumbCenter = pointOnRing(center, r, dispSweep)
        drawCircle(
            color = thumbColor,
            radius = strokePx * 1.15f,
            center = thumbCenter,
        )
        drawCircle(
            color = backgroundColor,
            radius = strokePx * 0.55f,
            center = thumbCenter,
        )
        // <> 抓手：沿该点圆周切线方向，始终相切于圆
        val rad = Math.toRadians((dispSweep - 90).toDouble())
        val tangX = -sin(rad).toFloat()   // 切线方向（逆时针旋转 90°）
        val tangY = cos(rad).toFloat()
        val t = Offset(tangX, tangY)
        val chevExt = strokePx * 0.42f      // <> 尖端到滑块中心距离
        val chevInn = strokePx * 0.16f      // <> 根部到滑块中心距离
        val chevHalf = strokePx * 0.20f     // 每条斜线张开半高
        val chevStroke = (strokePx * 0.15f).coerceAtLeast(1.4f)
        fun chevron(sign: Float) {
            val tip = thumbCenter + t * (chevExt * sign)
            val root = thumbCenter + t * (chevInn * sign)
            drawLine(
                color = thumbColor,
                start = tip,
                end = root + Offset(-tangY * chevHalf * sign, tangX * chevHalf * sign),
                strokeWidth = chevStroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = thumbColor,
                start = tip,
                end = root + Offset(tangY * chevHalf * sign, -tangX * chevHalf * sign),
                strokeWidth = chevStroke,
                cap = StrokeCap.Round,
            )
        }
        chevron(-1f) // 左 <
        chevron(1f)  // 右 >
        // 电量不足时红点提示（soc <= 20）
        if (soc in 1..20) {
            drawCircle(
                color = backgroundColor,
                radius = strokePx * 0.9f,
                center = Offset(center.x, center.y - r),
            )
        }
    }
}

/** 弧上角度对应的圆上坐标（sweep 从顶部 -90° 起顺时针）。 */
private fun pointOnRing(center: Offset, r: Float, sweepDeg: Float): Offset {
    val rad = Math.toRadians((sweepDeg - 90).toDouble())
    return Offset(
        center.x + r * cos(rad).toFloat(),
        center.y + r * sin(rad).toFloat(),
    )
}

/** 触点 → 0..100 电量；不在圆环附近时返回当前值（不跳变）。 */
private fun socAtTouch(pos: Offset, size: IntSize, strokePx: Float, current: Int): Int {
    val center = Offset(size.width / 2f, size.height / 2f)
    val r = (minOf(size.width, size.height) - strokePx) / 2f
    val dx = pos.x - center.x
    val dy = pos.y - center.y
    val dist = sqrt(dx * dx + dy * dy)
    if (dist < r - strokePx * 1.5f || dist > r + strokePx * 1.5f) return current
    // 屏幕坐标 y 向下：atan2 角度即顺时针；弧从顶部(-90°)起
    var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() // -180..180, 0=右侧
    angle = (angle + 360f) % 360f
    val fromTop = (angle + 90f) % 360f
    return (fromTop / 360f * 100f).toInt().coerceIn(0, 100)
}