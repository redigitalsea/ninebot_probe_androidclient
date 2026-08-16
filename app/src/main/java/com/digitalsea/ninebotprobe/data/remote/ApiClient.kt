package com.digitalsea.ninebotprobe.data.remote

import com.digitalsea.ninebotprobe.data.model.dto.ApiErrorBody
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaType
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** 可变的 Bearer token 持有者（登录/登出时更新，拦截器实时读取）。 */
class TokenHolder {
    @Volatile
    var token: String? = null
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
    /** 解析错误响应用的 Json（区别于 Retrofit 主 converter 配置）。 */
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
     */
    @OptIn(ExperimentalSerializationApi::class)
    fun build(
        baseUrl: String,
        tokenHolder: TokenHolder,
        onUnauthorized: () -> Unit,
    ): ApiService {
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor(AuthInterceptor(tokenHolder))
            .addInterceptor(UnauthorizedInterceptor(onUnauthorized))
            .build()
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

/** 监听业务端点的 401 响应触发全局登出（auth 端点自身的 401 如密码错不触发）。 */
private class UnauthorizedInterceptor(private val onUnauthorized: () -> Unit) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())
        if (response.code == 401 && !response.request.url.encodedPath.startsWith("/api/auth/")) {
            onUnauthorized()
        }
        return response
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