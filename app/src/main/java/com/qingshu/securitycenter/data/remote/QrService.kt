package com.qingshu.securitycenter.data.remote

import com.qingshu.securitycenter.data.remote.dto.*
import retrofit2.http.Body
import retrofit2.http.POST

/** 扫码登录接口（移动端作为扫码方）。 */
interface QrService {
    /** POST /auth/qr/scan */
    @POST("auth/qr/scan")
    suspend fun scan(@Body req: QrScanRequest): QrScanEnvelope

    /** POST /auth/qr/confirm */
    @POST("auth/qr/confirm")
    suspend fun confirm(@Body req: QrConfirmRequest): QrConfirmEnvelope

    /** POST /auth/qr/reject：扫码后主动取消，PC 端经 SSE 收到 rejected 终态 */
    @POST("auth/qr/reject")
    suspend fun reject(@Body req: QrScanRequest): QrScanEnvelope
}
