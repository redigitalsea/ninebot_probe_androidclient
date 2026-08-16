package com.digitalsea.ninebotprobe.util

import android.net.Uri

/** 扫码/深链得到的设备登录目标；baseUrl=null 表示旧版 scheme（无服务器地址，需手动确认）。 */
data class DeviceLoginTarget(
    val baseUrl: String?,
    val code: String,
)

/**
 * 解析设备登录二维码文本（见 APP_DEVICE_LOGIN.md §3/§5.2）：
 * - 新版：`https://<host>[:port]/api/auth/device-login?code=XXXXXX` → (baseUrl, code)
 * - 旧版兼容：`ninebotprobe://login?code=XXXXXX` → (null, code)，服务器地址取本地配置
 * - 非法内容返回 null
 */
fun parseDeviceLoginText(text: String): DeviceLoginTarget? {
    return try {
        val uri = Uri.parse(text.trim())
        if (uri.scheme == "ninebotprobe") {
            val code = uri.getQueryParameter("code") ?: return null
            DeviceLoginTarget(null, code)
        } else {
            if (uri.scheme != "http" && uri.scheme != "https") return null
            if (uri.host.isNullOrBlank()) return null
            if (uri.path?.endsWith("/api/auth/device-login") != true) return null
            val code = uri.getQueryParameter("code") ?: return null
            val base = "${uri.scheme}://${uri.host}" + (if (uri.port > 0) ":${uri.port}" else "")
            DeviceLoginTarget(base, code)
        }
    } catch (_: Exception) {
        null
    }
}