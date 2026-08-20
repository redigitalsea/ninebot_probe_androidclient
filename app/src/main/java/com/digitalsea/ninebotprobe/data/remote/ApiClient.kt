package com.digitalsea.ninebotprobe.data.remote

import com.digitalsea.ninebotprobe.data.model.dto.ApiErrorBody
import com.digitalsea.ninebotprobe.data.model.dto.AuthDto
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** 可变的 Bearer token 持有者（登录/刷新/登出时更新，拦截器实时读取）。 */
class TokenHolder {
    @Volatile
    var token: String? = null

    @Volatile
    var refreshToken: String? = null
}

/** 401 全局登出事件（原子防重入，避免并行请求同时触发多次登出）。 */
class UnauthorizedListener {
    private val fired = AtomicBoolean(false)

    @Volatile
    var listener: (() -> Unit)? = null

    fun reset() {
        fired.set(false)
    }

    fun fire() {
        if (fired.compareAndSet(false, true)) {
            try {
                listener?.invoke()
            } catch (_: Exception) {
                // 回调不应抛出
            }
        }
    }
}

object ApiClient {
    /** 解析错误响应/刷新响应用的 Json（区别于 Retrofit 主 converter 配置）。 */
    val errorJson = Json { ignoreUnknownKeys = true }

    private val jsonConverter by lazy {
        Json {
            ignoreUnknownKeys = true
            // 请求体省略 null 字段：PUT 车辆时只发送实际修改的字段
            explicitNulls = false
        }.asConverterFactory("application/json".toMediaType())
    }

    /**
     * 构建 ApiService。baseUrl 需已归一化（以 http:// 或 https:// 开头，以 / 结尾）。
     * 业务端点 401 时自动用 refresh token 无感续期并重试；续期失败才触发 [onUnauthorized]。
     */
    @OptIn(ExperimentalSerializationApi::class)
    fun build(
        baseUrl: String,
        tokenHolder: TokenHolder,
        onUnauthorized: () -> Unit,
        onTokenRefreshed: (token: String, refreshToken: String) -> Unit = { _, _ -> },
    ): ApiService {
        val authenticator = TokenRefreshAuthenticator(
            baseUrl = baseUrl,
            tokenHolder = tokenHolder,
            onRefreshAuthFailed = onUnauthorized,
            onTokenRefreshed = onTokenRefreshed,
        )
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor(AuthInterceptor(tokenHolder))
            .authenticator(authenticator)
            .build()
        authenticator.bind(client)
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(jsonConverter)
            .build()
            .create(ApiService::class.java)
    }
}

/** 为所有请求附加 Bearer token（auth 端点除外）。 */
private class AuthInterceptor(private val tokenHolder: TokenHolder) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        if (original.url.encodedPath.startsWith("/api/auth/")) {
            return chain.proceed(original)
        }
        val token = tokenHolder.token
        if (token.isNullOrBlank()) return chain.proceed(original)
        return chain.proceed(
            original.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        )
    }
}

/**
 * 业务端点 401 无感续期：用 refresh token 换新 token 对，成功后带新 token 重试原请求。
 * - 单飞：并发 401 共享同一次刷新（等待结果后统一重试）
 * - refresh token 缺失或 refresh 接口返回错误（401/422 等）→ 触发登出
 * - 网络异常 → 不登出，本次请求原样返回 401
 * - 刷新后仍 401（responseCount ≥ 2）→ 触发登出，避免无限循环
 */
private class TokenRefreshAuthenticator(
    private val baseUrl: String,
    private val tokenHolder: TokenHolder,
    private val onRefreshAuthFailed: () -> Unit,
    private val onTokenRefreshed: (token: String, refreshToken: String) -> Unit,
) : Authenticator {

    @Volatile
    private var client: OkHttpClient? = null

    private val lock = Any()
    private var refreshing = false
    private var refreshOk = false

    fun bind(client: OkHttpClient) {
        this.client = client
    }

    override fun authenticate(route: Route?, response: Response): Request? {
        // 认证端点自身的 401（登录失败 / refresh 失效）不触发续期与登出
        if (response.request.url.encodedPath.startsWith("/api/auth/")) return null
        // 已带新 token 重试后仍 401 → 彻底失败，登出
        if (responseCount(response) >= 2) {
            onRefreshAuthFailed()
            return null
        }
        val refreshToken = tokenHolder.refreshToken
        if (refreshToken.isNullOrBlank()) {
            onRefreshAuthFailed()
            return null
        }

        val ok: Boolean
        synchronized(lock) {
            if (refreshing) {
                // 他人刷新中：等待结果后统一处理
                while (refreshing) {
                    (lock as java.lang.Object).wait(100)
                }
                ok = refreshOk
            } else {
                refreshing = true
                refreshOk = false
                try {
                    refreshOk = doRefresh(refreshToken)
                } finally {
                    refreshing = false
                    (lock as java.lang.Object).notifyAll()
                }
                ok = refreshOk
            }
        }
        if (!ok) return null

        val token = tokenHolder.token
        if (token.isNullOrBlank()) {
            onRefreshAuthFailed()
            return null
        }
        return response.request.newBuilder()
            .header("Authorization", "Bearer $token")
            .build()
    }

    private fun doRefresh(refreshToken: String): Boolean {
        val c = client ?: return false
        val req = Request.Builder()
            .url("${baseUrl}api/auth/refresh")
            .post("""{"refresh_token":"$refreshToken"}""".toRequestBody("application/json".toMediaType()))
            .build()
        return try {
            c.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    // refresh token 失效（改密/过期）→ 登出
                    onRefreshAuthFailed()
                    return false
                }
                val body = resp.body?.string() ?: return false
                val dto = try {
                    ApiClient.errorJson.decodeFromString<AuthDto>(body)
                } catch (_: Exception) {
                    return false
                }
                tokenHolder.token = dto.token
                dto.refreshToken.takeIf { it.isNotBlank() }?.let {
                    tokenHolder.refreshToken = it
                    onTokenRefreshed(dto.token, it)
                }
                true
            }
        } catch (_: IOException) {
            // 网络抖动：保持登录态，本次请求返回 401
            false
        }
    }

    private fun responseCount(response: Response): Int {
        var result = 1
        var prior = response.priorResponse
        while (prior != null) {
            result++
            prior = prior.priorResponse
        }
        return result
    }
}

/** 从错误响应 body 提取 detail。 */
internal fun parseErrorDetail(body: String?): String = try {
    body?.let { ApiClient.errorJson.decodeFromString<ApiErrorBody>(it).detail } ?: ""
} catch (_: Exception) {
    ""
}

/** 校验并归一化用户输入的服务器地址 → http(s)://host:port/；非法输入返回 null。 */
fun normalizeServerUrl(raw: String): String? {
    var s = raw.trim()
    if (s.isEmpty()) return null
    if (!s.startsWith("http://") && !s.startsWith("https://")) s = "http://$s"
    if (s.contains(' ')) return null
    val schemeEnd = s.indexOf("://") + 3
    var hostEnd = s.indexOf('/', schemeEnd)
    if (hostEnd < 0) hostEnd = s.length
    val host = s.substring(schemeEnd, hostEnd).trimEnd('/')
    if (host.isEmpty()) return null
    return s.substring(0, schemeEnd) + host + "/"
}