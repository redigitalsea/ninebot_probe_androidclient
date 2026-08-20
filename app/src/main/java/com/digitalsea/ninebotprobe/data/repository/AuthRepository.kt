package com.digitalsea.ninebotprobe.data.repository

import com.digitalsea.ninebotprobe.data.model.dto.DeviceLoginRequest
import com.digitalsea.ninebotprobe.data.prefs.UserPrefs
import com.digitalsea.ninebotprobe.data.remote.ApiService
import com.digitalsea.ninebotprobe.data.remote.TokenHolder
import com.digitalsea.ninebotprobe.data.remote.UnauthorizedListener

/** 登录/注册与会话管理。api 以 lambda 提供，支持服务器地址变更后重建网络层。 */
class AuthRepository(
    private val api: () -> ApiService,
    private val prefs: UserPrefs,
    private val tokenHolder: TokenHolder,
    private val unauthorized: UnauthorizedListener,
) {
    /** 注册（免验证码）→ 自动应用 token。失败抛 ApiException。 */
    suspend fun register(username: String, password: String): String {
        val resp = api().register(
            com.digitalsea.ninebotprobe.data.model.dto.RegisterRequest(username, password),
        )
        applyTokens(resp.token, resp.refreshToken)
        return resp.token
    }

    /** 登录（需验证码）。失败抛 ApiException。 */
    suspend fun login(
        username: String,
        password: String,
        captchaId: String,
        captchaCode: String,
    ): String {
        val resp = api().login(
            com.digitalsea.ninebotprobe.data.model.dto.LoginRequest(
                username = username,
                password = password,
                captchaId = captchaId,
                captchaCode = captchaCode,
            ),
        )
        applyTokens(resp.token, resp.refreshToken)
        return resp.token
    }

    /** 设备码登录（网页端「设备登录」签发的 6 位一次性码）。失败抛 ApiException。 */
    suspend fun deviceLogin(code: String): String {
        val resp = api().deviceLogin(DeviceLoginRequest(code))
        applyTokens(resp.token, resp.refreshToken)
        return resp.token
    }

    /** 应用 access + refresh token 到内存持有者并持久化。 */
    private suspend fun applyTokens(token: String, refreshToken: String) {
        tokenHolder.token = token
        tokenHolder.refreshToken = refreshToken.takeIf { it.isNotBlank() }
        prefs.saveToken(token)
        prefs.saveRefreshToken(refreshToken)
        unauthorized.reset()
    }

    /** 退出登录：清内存与持久化 token，重置 401 事件。 */
    suspend fun logout() {
        tokenHolder.token = null
        tokenHolder.refreshToken = null
        prefs.clearToken()
        prefs.clearRefreshToken()
        unauthorized.reset()
    }

    suspend fun restoreTokenFromStorage() {
        tokenHolder.token = prefs.readTokenOnce()
    }
}