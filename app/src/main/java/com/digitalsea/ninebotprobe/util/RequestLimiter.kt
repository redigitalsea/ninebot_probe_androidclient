package com.digitalsea.ninebotprobe.util

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 全局请求限速器（令牌桶简化版）：保证任意两次 API 请求间隔 >= minIntervalMs，
 * 避免集中拉取打爆服务端（服务端自身每 5s tick 采集车辆）。
 */
class RequestLimiter(private val minIntervalMs: Long = 500L) {

    private val mutex = Mutex()
    private var nextAllowedAt = 0L

    suspend fun acquire() {
        mutex.withLock {
            val now = System.currentTimeMillis()
            val wait = (nextAllowedAt - now).coerceAtLeast(0L)
            if (wait > 0) delay(wait)
            nextAllowedAt = System.currentTimeMillis() + minIntervalMs
        }
    }
}