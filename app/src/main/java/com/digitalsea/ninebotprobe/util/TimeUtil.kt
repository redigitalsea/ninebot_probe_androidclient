package com.digitalsea.ninebotprobe.util

import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * 时间工具。服务端 timestamp 均为 naive 本地墙钟（无时区），
 * 一律用 LocalDateTime 解析/格式化，严禁转 UTC/Instant（会错 8 小时）。
 */

private val MMddHHmm: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")
private val yyyyMMdd: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
private val HHmm: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/** "MM-dd HH:mm"，解析失败原样返回。 */
fun formatRecordedAt(iso: String): String =
    runCatching { LocalDateTime.parse(iso).format(MMddHHmm) }.getOrDefault(iso)

/** 仅时间 "HH:mm"。 */
fun formatTimeOnly(iso: String): String =
    runCatching { LocalDateTime.parse(iso).format(HHmm) }.getOrDefault(iso)

/** 距现在的相对时间："刚刚 / N 分钟前 / N 小时前 / 昨天 / MM-dd"。 */
fun relativeTime(iso: String): String {
    val time = runCatching { LocalDateTime.parse(iso) }.getOrNull() ?: return iso
    val now = LocalDateTime.now()
    val seconds = Duration.between(time, now).seconds
    return when {
        seconds < 60 -> "刚刚"
        seconds < 3600 -> "${seconds / 60} 分钟前"
        seconds < 86400 -> "${seconds / 3600} 小时前"
        seconds < 172800 -> "昨天"
        else -> time.format(MMddHHmm)
    }
}

/** 今天 00:00:00 的 ISO（筛选用）。 */
fun todayStartIso(): String = LocalDateTime.now().withHour(0).withMinute(0).withSecond(0).withNano(0).toString()

/** N 小时前（含 24*7 天）的 ISO（筛选用）。 */
fun hoursAgoIso(hours: Long): String = LocalDateTime.now().minusHours(hours).toString()

/** N 天前 00:00 的 ISO（筛选用）。 */
fun daysAgoStartIso(days: Long): String =
    LocalDateTime.now().minusDays(days).withHour(0).withMinute(0).withSecond(0).withNano(0).toString()

/** 年月日字符串。 */
fun formatDate(iso: String): String =
    runCatching { LocalDateTime.parse(iso).format(yyyyMMdd) }.getOrDefault(iso)