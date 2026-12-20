package com.qingshu.securitycenter.data.remote

import com.squareup.moshi.Json

/** 统一信封：{ ok, data, error }。 */
data class ApiEnvelope<T>(
    val ok: Boolean,
    val data: T?,
    val error: ApiError?
)

data class ApiError(
    val code: Int,
    val message: String?
)

/** 业务异常：由 envelope.ok=false 转换而来。 */
class ApiException(val code: Int, override val message: String?) : Exception(message)

/** 解包信封，失败抛 ApiException。 */
fun <T> ApiEnvelope<T>.unwrap(): T {
    if (ok && data != null) return data
    throw ApiException(error?.code ?: -1, error?.message)
}

/** 设备指纹信息（后端 device_info 内部 camelCase）。 */
data class DeviceInfo(
    @param:Json(name = "fpVersion") val fpVersion: Int? = null,
    val platform: String? = "app",
    val browser: String? = null,
    val os: String? = "Android",
    val userAgent: String? = null,
    val enhaAvailable: Boolean? = null,
    val enhaFingerprint: String? = null
)
