package com.digitalsea.ninebotprobe.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.caverock.androidsvg.SVG

/**
 * 渲染服务端返回的内联 SVG 验证码（androidsvg → Bitmap）。
 * 点击区域可刷新（配合 onClick 重新拉取）。
 */
@Composable
fun SvgCaptchaImage(
    svg: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val density = LocalDensity.current.density
    val bitmap = remember(svg, density) {
        runCatching {
            val svgDoc = SVG.getFromString(svg)
            val wRaw = svgDoc.documentWidth
            val hRaw = svgDoc.documentHeight
            val dw = if (wRaw > 0f) wRaw else 120f
            val dh = if (hRaw > 0f) hRaw else 42f
            val w = (dw * density).toInt().coerceAtLeast(1)
            val h = (dh * density).toInt().coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            svgDoc.setDocumentWidth(w.toFloat())
            svgDoc.setDocumentHeight(h.toFloat())
            svgDoc.renderToCanvas(android.graphics.Canvas(bmp))
            bmp.asImageBitmap()
        }.getOrNull()
    }

    val width = (120 * density).dp

    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = "验证码",
            modifier = modifier
                .width(width)
                .height(width * 42f / 120f)
                .let { if (onClick != null) it.clickable(onClick = onClick) else it },
            contentScale = ContentScale.Fit,
        )
    } else {
        Box(
            modifier = modifier
                .width(width)
                .height(56.dp)
                .background(Color(0xFFEEEEEE))
                .clickable(enabled = onClick != null, onClick = { onClick?.invoke() }),
        ) {
            Text(
                text = "验证码\n加载失败，轻触刷新",
                modifier = Modifier.align(androidx.compose.ui.Alignment.Center),
                textAlign = TextAlign.Center,
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                color = Color(0xFF666666),
            )
        }
    }
}