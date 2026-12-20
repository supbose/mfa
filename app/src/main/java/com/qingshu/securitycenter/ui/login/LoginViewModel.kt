package com.qingshu.securitycenter.ui.login

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.data.remote.ApiException
import com.qingshu.securitycenter.data.remote.ErrorCode
import com.qingshu.securitycenter.data.remote.dto.VerifyMethod
import com.qingshu.securitycenter.data.repository.AuthRepository
import com.qingshu.securitycenter.network.NetFeature
import com.qingshu.securitycenter.network.NetworkGate
import com.qingshu.securitycenter.network.OfflineBlockedException
import com.qingshu.securitycenter.ui.common.UiError
import kotlinx.coroutines.launch

data class LoginUiState(
    val account: String = "",
    val password: String = "",
    val loading: Boolean = false,
    val error: UiError? = null,
    val needVerify: Boolean = false,
    val pendingToken: String? = null,
    val methods: List<VerifyMethod> = emptyList(),
    val selectedChannel: String = "phone",
    val code: String = "",
    val success: Boolean = false
)

class LoginViewModel(private val repo: AuthRepository) : ViewModel() {
    var uiState by mutableStateOf(LoginUiState())
        private set

    fun update(block: LoginUiState.() -> LoginUiState) {
        uiState = uiState.block()
    }

    fun login(onSuccess: () -> Unit) {
        viewModelScope.launch {
            uiState = uiState.copy(loading = true, error = null)
            try {
                val r = repo.loginStep1(uiState.account, uiState.password)
                if (!r.requireVerify) {
                    uiState = uiState.copy(loading = false, success = true)
                    onSuccess()
                } else {
                    val firstAvailable = r.methods?.firstOrNull { it.available }?.method ?: "phone"
                    uiState = uiState.copy(
                        loading = false,
                        needVerify = true,
                        pendingToken = r.pendingToken,
                        methods = r.methods ?: emptyList(),
                        selectedChannel = firstAvailable
                    )
                }
            } catch (e: ApiException) {
                uiState = uiState.copy(loading = false, error = e.toUiError())
            } catch (e: OfflineBlockedException) {
                uiState = uiState.copy(loading = false, error = UiError.Res(NetworkGate.blockMessageRes(e.feature)))
            } catch (e: Exception) {
                uiState = uiState.copy(loading = false, error = UiError.Res(R.string.auth_login_failed))
            }
        }
    }

    fun sendVerifyCode() {
        val token = uiState.pendingToken ?: return
        viewModelScope.launch {
            uiState = uiState.copy(loading = true, error = null)
            try {
                repo.loginSendCode(token, uiState.selectedChannel)
                uiState = uiState.copy(loading = false)
            } catch (e: ApiException) {
                uiState = uiState.copy(loading = false, error = e.toUiError())
            } catch (e: OfflineBlockedException) {
                uiState = uiState.copy(loading = false, error = UiError.Res(NetworkGate.blockMessageRes(e.feature)))
            } catch (e: Exception) {
                uiState = uiState.copy(loading = false, error = UiError.Res(R.string.auth_send_failed))
            }
        }
    }

    fun verify(onSuccess: () -> Unit) {
        val token = uiState.pendingToken ?: return
        viewModelScope.launch {
            uiState = uiState.copy(loading = true, error = null)
            try {
                repo.loginVerify(token, uiState.selectedChannel, uiState.code)
                uiState = uiState.copy(loading = false, success = true)
                onSuccess()
            } catch (e: ApiException) {
                uiState = uiState.copy(loading = false, error = e.toUiError())
            } catch (e: OfflineBlockedException) {
                uiState = uiState.copy(loading = false, error = UiError.Res(NetworkGate.blockMessageRes(e.feature)))
            } catch (e: Exception) {
                uiState = uiState.copy(loading = false, error = UiError.Res(R.string.auth_verify_failed))
            }
        }
    }

    /** 服务端原文优先（无法本地化），否则按错误码查本地词条。 */
    private fun ApiException.toUiError(): UiError =
        message?.takeIf { it.isNotBlank() }?.let { UiError.Text(it) }
            ?: UiError.Res(ErrorCode.messageRes(code))
}
