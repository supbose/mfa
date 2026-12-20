package com.qingshu.securitycenter.data.repository

import com.qingshu.securitycenter.data.remote.QrService
import com.qingshu.securitycenter.data.remote.dto.QrConfirmRequest
import com.qingshu.securitycenter.data.remote.dto.QrScanRequest
import com.qingshu.securitycenter.data.remote.unwrap

/** 扫码登录业务层（移动端作为扫码方）。 */
class QrRepository(private val service: QrService) {
    suspend fun scan(qrid: String) = service.scan(QrScanRequest(qrid)).unwrap()
    suspend fun confirm(qrid: String, deviceInfo: Any? = null) =
        service.confirm(QrConfirmRequest(qrid, deviceInfo)).unwrap()

    /** 扫码后主动取消：后端置会话 rejected 并经 SSE 通知 PC 端。 */
    suspend fun reject(qrid: String) = service.reject(QrScanRequest(qrid)).unwrap()
}
