package com.qingshu.securitycenter.ui.scan

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qingshu.securitycenter.QLog
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.data.remote.ApiException
import com.qingshu.securitycenter.data.remote.ErrorCode
import com.qingshu.securitycenter.data.repository.AuthRepository
import com.qingshu.securitycenter.data.repository.QrRepository
import com.qingshu.securitycenter.network.NetworkGate
import com.qingshu.securitycenter.network.OfflineBlockedException
import com.qingshu.securitycenter.ui.common.UiError
import kotlinx.coroutines.launch

enum class ScanStatus {
    IDLE,        // 等待扫码
    SCANNING,    // 已识别，正在请求 scan
    AWAIT_CONFIRM, // 已 scan，等待用户在确认页二次确认（防钓鱼 M3）
    CONFIRMING,  // 用户点确认，正在请求 confirm
    SUCCESS,     // 确认登录成功
    ADDED,       // otpauth 绑定码已本地入库（TOTP 绑定场景）
    REJECTED,    // 来源不在白名单，已拒绝（防钓鱼 M2）
    NEED_LOGIN,  // 未登录：扫码确认登录需要账号会话，引导去登录
    ERROR        // 其他错误
}

data class ScanUiState(
    val status: ScanStatus = ScanStatus.IDLE,
    val message: UiError? = null,
    val qrid: String? = null,
    val origin: String? = null  // 展示 PC 来源，防钓鱼核心信号
)

class ScanViewModel(
    private val repo: QrRepository,
    private val totpRepo: com.qingshu.securitycenter.data.repository.TotpRepository,
    private val authRepo: AuthRepository
) : ViewModel() {
    var uiState by mutableStateOf(ScanUiState())
        private set
    private var pendingQrid: String? = null
    private var busy = false

    /**
     * 扫描到二维码原始串：先解析 + 域名白名单校验（防钓鱼 M2），再请求 scan，
     * 之后进入 AWAIT_CONFIRM 等待用户二次确认，绝不再自动 confirm。
     */
    fun onQrDetected(raw: String) {
        // 已处于待确认/确认中/成功/已添加态时忽略重复扫描（相机回调在页面切换前仍会触发多次）。
        if (busy || uiState.status in setOf(
                ScanStatus.AWAIT_CONFIRM,
                ScanStatus.CONFIRMING,
                ScanStatus.SUCCESS,
                ScanStatus.ADDED
            )
        ) return

        // 1) otpauth:// 二维码（PC 端 TOTP 绑定码）：本地入库即可，
        //    不走登录接口（否则 POST /auth/qr/scan 找不到会话必 404）。
        //    正确链路：App 保存密钥出码 → 用户在 PC 端输入动态码完成 enable。
        val trimmed = raw.trim()
        if (trimmed.startsWith("otpauth://", ignoreCase = true)) {
            if (busy) return
            busy = true
            viewModelScope.launch {
                try {
                    when (totpRepo.addFromUri(trimmed)) {
                        com.qingshu.securitycenter.data.repository.TotpRepository.AddUriResult.ADDED ->
                            uiState = uiState.copy(
                                status = ScanStatus.ADDED,
                                message = UiError.Res(R.string.scan_added_totp)
                            )
                        com.qingshu.securitycenter.data.repository.TotpRepository.AddUriResult.DUPLICATE ->
                            uiState = uiState.copy(
                                status = ScanStatus.ADDED,
                                message = UiError.Res(R.string.scan_added_duplicate)
                            )
                        com.qingshu.securitycenter.data.repository.TotpRepository.AddUriResult.INVALID ->
                            uiState = uiState.copy(
                                status = ScanStatus.ERROR,
                                message = UiError.Res(R.string.scan_invalid_uri)
                            )
                    }
                } catch (e: Exception) {
                    uiState = uiState.copy(
                        status = ScanStatus.ERROR,
                        message = e.message?.takeIf { it.isNotBlank() }?.let { UiError.Text(it) }
                            ?: UiError.Res(R.string.scan_add_failed)
                    )
                } finally {
                    busy = false
                }
            }
            return
        }

        // 2) 解析二维码，提取真实 qrid 与 PC 来源（防钓鱼 M2 前置）。
        QLog.d("[ScanQr]", "onQrDetected raw=${raw.take(200)}")
        val parsed = parseQr(raw)
        if (parsed == null) {
            QLog.w("[ScanQr]", "parseQr 返回 null，raw=${raw.take(200)}")
            uiState = uiState.copy(
                status = ScanStatus.ERROR,
                message = UiError.Res(R.string.scan_invalid_qr, raw.take(60))
            )
            return
        }
        // 2) 域名白名单校验：未知来源直接拒绝，杜绝中继攻击。
        if (!QrLoginConfig.isTrusted(parsed.origin)) {
            uiState = uiState.copy(
                status = ScanStatus.REJECTED,
                origin = null,
                message = UiError.Res(R.string.scan_untrusted_origin)
            )
            return
        }

        // 3) 登录态前置校验：扫码确认登录以当前账号身份操作，未登录直接引导去登录，
        //    不打 /auth/qr/scan（后端只会 401「没有登录」，前端无法继续）。
        if (!authRepo.isLoggedIn) {
            uiState = uiState.copy(
                status = ScanStatus.NEED_LOGIN,
                qrid = parsed.qrid,
                origin = parsed.origin,
                message = null
            )
            return
        }

        busy = true
        viewModelScope.launch {
            uiState = uiState.copy(
                status = ScanStatus.SCANNING,
                qrid = parsed.qrid,
                origin = parsed.origin,
                message = null
            )
            try {
                repo.scan(parsed.qrid)
                pendingQrid = parsed.qrid
                // 进入等待确认态，由用户在确认页显式确认（防钓鱼 M3）。
                uiState = uiState.copy(status = ScanStatus.AWAIT_CONFIRM)
            } catch (e: ApiException) {
                if (e.code == ErrorCode.TOKEN_EXPIRED || e.code == ErrorCode.REFRESH_REPLAY) {
                    uiState = uiState.copy(status = ScanStatus.NEED_LOGIN)
                } else {
                    uiState = uiState.copy(status = ScanStatus.ERROR, message = e.toUiError())
                }
            } catch (e: OfflineBlockedException) {
                uiState = uiState.copy(
                    status = ScanStatus.ERROR,
                    message = UiError.Res(NetworkGate.blockMessageRes(e.feature))
                )
            } catch (e: Exception) {
                uiState = uiState.copy(
                    status = ScanStatus.ERROR,
                    message = e.message?.takeIf { it.isNotBlank() }?.let { UiError.Text(it) }
                        ?: UiError.Res(R.string.scan_login_failed)
                )
            } finally {
                busy = false
            }
        }
    }

    /** 用户在确认页点「确认登录」：执行 confirm。 */
    fun confirm() {
        val qrid = pendingQrid ?: uiState.qrid ?: return
        if (busy) return
        busy = true
        viewModelScope.launch {
            uiState = uiState.copy(status = ScanStatus.CONFIRMING)
            try {
                repo.confirm(qrid)
                uiState = uiState.copy(status = ScanStatus.SUCCESS)
            } catch (e: ApiException) {
                uiState = uiState.copy(status = ScanStatus.ERROR, message = e.toUiError())
            } catch (e: OfflineBlockedException) {
                uiState = uiState.copy(
                    status = ScanStatus.ERROR,
                    message = UiError.Res(NetworkGate.blockMessageRes(e.feature))
                )
            } catch (e: Exception) {
                uiState = uiState.copy(
                    status = ScanStatus.ERROR,
                    message = e.message?.takeIf { it.isNotBlank() }?.let { UiError.Text(it) }
                        ?: UiError.Res(R.string.scan_confirm_failed)
                )
            } finally {
                busy = false
            }
        }
    }

    /** 用户在确认页点「取消」：上报 rejected 让 PC 端立即提示，随后本地复位。 */
    fun cancel() {
        val qrid = pendingQrid ?: uiState.qrid
        pendingQrid = null
        uiState = ScanUiState()
        if (qrid != null) {
            // 上报失败静默：会话仍会按 TTL 过期，PC 端届时走 expired 提示
            viewModelScope.launch {
                try {
                    repo.reject(qrid)
                } catch (_: Exception) {
                }
            }
        }
    }

    fun reset() {
        pendingQrid = null
        uiState = ScanUiState()
    }

    /** 服务端原文优先（无法本地化），否则按错误码查本地词条。 */
    private fun ApiException.toUiError(): UiError =
        message?.takeIf { it.isNotBlank() }?.let { UiError.Text(it) }
            ?: UiError.Res(ErrorCode.messageRes(code))
}
