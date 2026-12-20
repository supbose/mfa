package com.qingshu.securitycenter.data.remote.dto

import com.qingshu.securitycenter.data.remote.ApiEnvelope
import com.squareup.moshi.Json

/**
 * 扫码登录（移动端作为扫码方）：
 * 扫描二维码得到 qrid → /auth/qr/scan → /auth/qr/confirm。
 * PC 出码侧（create/events）由 Web 调用，移动端不发起。
 */

data class QrScanRequest(val qrid: String)
data class QrScanResponse(
    val status: String? = null,      // pending / scanned / confirmed / expired
    val expiresIn: Int? = null
)

data class QrConfirmRequest(
    val qrid: String,
    @param:Json(name = "device_info") val deviceInfo: Any? = null
)
data class QrConfirmResponse(
    val status: String? = null,
    val expiresIn: Int? = null
)

typealias QrScanEnvelope = ApiEnvelope<QrScanResponse>
typealias QrConfirmEnvelope = ApiEnvelope<QrConfirmResponse>
