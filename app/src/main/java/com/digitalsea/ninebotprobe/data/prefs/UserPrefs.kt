package com.digitalsea.ninebotprobe.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "user_prefs")

/** 轻量偏好：登录 token / 服务器地址 / 自动刷新间隔。 */
class UserPrefs(private val context: Context) {

    private object Keys {
        val TOKEN = stringPreferencesKey("token")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        val SERVER_URL = stringPreferencesKey("server_url")
        val REFRESH_INTERVAL_MIN = intPreferencesKey("refresh_interval_min")
    }

    val token: Flow<String?> = context.dataStore.data.map { it[Keys.TOKEN] }
    val serverUrl: Flow<String?> = context.dataStore.data.map { it[Keys.SERVER_URL] }
    val refreshIntervalMinutes: Flow<Int> =
        context.dataStore.data.map { it[Keys.REFRESH_INTERVAL_MIN] ?: DEFAULT_REFRESH_INTERVAL_MIN }

    suspend fun readTokenOnce(): String? =
        context.dataStore.data.first()[Keys.TOKEN]

    suspend fun readRefreshTokenOnce(): String? =
        context.dataStore.data.first()[Keys.REFRESH_TOKEN]

    suspend fun saveToken(value: String) {
        context.dataStore.edit { it[Keys.TOKEN] = value }
    }

    suspend fun saveRefreshToken(value: String) {
        context.dataStore.edit { it[Keys.REFRESH_TOKEN] = value }
    }

    suspend fun clearToken() {
        context.dataStore.edit { it.remove(Keys.TOKEN) }
    }

    suspend fun clearRefreshToken() {
        context.dataStore.edit { it.remove(Keys.REFRESH_TOKEN) }
    }

    suspend fun saveServerUrl(value: String) {
        context.dataStore.edit { it[Keys.SERVER_URL] = value }
    }

    suspend fun saveRefreshInterval(minutes: Int) {
        context.dataStore.edit { it[Keys.REFRESH_INTERVAL_MIN] = minutes }
    }

    companion object {
        const val DEFAULT_REFRESH_INTERVAL_MIN = 5
    }
}