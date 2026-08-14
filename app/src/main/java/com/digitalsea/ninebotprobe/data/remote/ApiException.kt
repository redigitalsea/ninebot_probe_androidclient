package com.digitalsea.ninebotprobe.data.remote

import retrofit2.HttpException

/** 统一业务错误模型。网络层所有失败都应收敛为这些类型，UI 直接按类型提示。 */
sealed class ApiException(message: String) : Exception(message) {
    /** JWT 失效/未登录 (401) */
    data object Unauthorized : ApiException("登录已失效，请重新登录")

    /** 资源不存在 (404) */
    data object NotFound : ApiException("请求的资源不存在")

    /** 网络不可达/超时 */
    data object Network : ApiException("无法连接服务器，请检查网络或服务器地址")

    /** 服务器返回的业务错误 */
    data class Http(val code: Int, val detail: String) :
        ApiException("HTTP $code: $detail")

    /** 登录防爆破 IP 锁定 (429) */
    data class IpLocked(val minutes: Int) :
        ApiException("登录尝试次数过多，IP 已锁定约 $minutes 分钟")

    /** JSON 解析失败 */
    data object ParseError : ApiException("服务器响应解析失败")
}

/** 从 Retrofit HttpException 提取 ApiException，429 时解析剩余分钟数。 */
internal fun HttpException.toApiException(): ApiException {
    val code = code()
    if (code == 401) return ApiException.Unauthorized
    if (code == 404) return ApiException.NotFound
    val detail = parseErrorDetail(runCatching { response()?.errorBody()?.string() }.getOrNull())
    if (code == 429) {
        val minutes = Regex("""(\d+)""").find(detail)?.groupValues?.get(1)?.toIntOrNull()
        return if (minutes != null) ApiException.IpLocked(minutes) else ApiException.Http(code, detail)
    }
    return ApiException.Http(code, detail.ifBlank { "请求失败 ($code)" })
}

/** 统一调用包装：网络层异常 → ApiException。 */
suspend fun <T> safeApiCall(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (e: HttpException) {
    Result.failure(e.toApiException())
} catch (e: java.io.IOException) {
    Result.failure(ApiException.Network)
} catch (e: kotlinx.serialization.SerializationException) {
    Result.failure(ApiException.ParseError)
} catch (e: ApiException) {
    Result.failure(e)
} catch (e: Exception) {
    Result.failure(ApiException.Http(0, e.message ?: "未知错误"))
}