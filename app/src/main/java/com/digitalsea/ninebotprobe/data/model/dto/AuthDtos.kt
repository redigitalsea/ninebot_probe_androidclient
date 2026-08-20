package com.digitalsea.ninebotprobe.data.model.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** GET /api/auth/captcha */
@Serializable
data class CaptchaDto(
    @SerialName("captcha_id") val captchaId: String,
    val svg: String,
)

/** POST /api/auth/register、/api/auth/login、/api/auth/device-login、/api/auth/refresh 响应 */
@Serializable
data class AuthDto(
    val token: String,
    @SerialName("refresh_token") val refreshToken: String = "",
    val username: String,
)

/** POST /api/auth/register 请求（免验证码） */
@Serializable
data class RegisterRequest(
    val username: String,
    val password: String,
)

/** POST /api/auth/login 请求（需验证码） */
@Serializable
data class LoginRequest(
    val username: String,
    val password: String,
    @SerialName("captcha_id") val captchaId: String,
    @SerialName("captcha_code") val captchaCode: String,
)

/** POST /api/auth/device-login 请求（设备码登录，6 位数字） */
@Serializable
data class DeviceLoginRequest(
    val code: String,
)

/** POST /api/auth/refresh 请求（用 refresh token 无感续期） */
@Serializable
data class RefreshRequest(
    @SerialName("refresh_token") val refreshToken: String,
)

/** 服务端 FastAPI 错误 body: {"detail": "..."} */
@Serializable
data class ApiErrorBody(
    val detail: String = "",
)