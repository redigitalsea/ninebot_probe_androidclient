package com.digitalsea.ninebotprobe.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.caverock.androidsvg.SVG

/**
 * 渲染服务端返回的内联 SVG 验证码（androidsvg → Bitmap）。
 * 布局尺寸固定 120x42dp（服务端 SVG 的设计尺寸），
 * Bitmap 按屏幕密度生成保证清晰。点击区域可刷新。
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

    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = "验证码",
            modifier = modifier
                .width(120.dp)
                .height(42.dp)
                .let { if (onClick != null) it.clickable(onClick = onClick) else it },
            contentScale = ContentScale.Fit,
        )
    } else {
        Box(
            modifier = modifier
                .width(120.dp)
                .height(42.dp)
                .background(Color(0xFFEEEEEE))
                .clickable(enabled = onClick != null, onClick = { onClick?.invoke() }),
        ) {
            Text(
                text = "验证码加载失败\n点此重试",
                modifier = Modifier.align(androidx.compose.ui.Alignment.Center),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF666666),
            )
        }
    }
}