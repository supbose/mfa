package com.qingshu.securitycenter.ui.register

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.data.remote.ApiException
import com.qingshu.securitycenter.data.remote.ErrorCode
import com.qingshu.securitycenter.data.remote.dto.RegisterRequest
import com.qingshu.securitycenter.data.repository.AuthRepository
import com.qingshu.securitycenter.network.NetworkGate
import com.qingshu.securitycenter.network.OfflineBlockedException
import com.qingshu.securitycenter.ui.common.UiError
import kotlinx.coroutines.launch

data class RegisterUiState(
    val username: String = "",
    val password: String = "",
    val channel: String = "phone",   // email / phone
    val target: String = "",
    val extraContact: String = "",
    val code: String = "",
    val loading: Boolean = false,
    val error: UiError? = null,
    val codeSent: Boolean = false,
    val success: Boolean = false
)

class RegisterViewModel(private val repo: AuthRepository) : ViewModel() {
    var uiState by mutableStateOf(RegisterUiState())
        private set

    fun update(block: RegisterUiState.() -> RegisterUiState) {
        uiState = uiState.block()
    }

    fun sendCode() {
        if (uiState.target.isBlank()) {
            uiState = uiState.copy(error = UiError.Res(R.string.auth_target_required))
            return
        }
        viewModelScope.launch {
            uiState = uiState.copy(loading = true, error = null)
            try {
                repo.sendRegisterCode(uiState.channel, uiState.target)
                uiState = uiState.copy(loading = false, codeSent = true)
            } catch (e: ApiException) {
                uiState = uiState.copy(loading = false, error = e.toUiError())
            } catch (e: OfflineBlockedException) {
                uiState = uiState.copy(loading = false, error = UiError.Res(NetworkGate.blockMessageRes(e.feature)))
            } catch (e: Exception) {
                uiState = uiState.copy(loading = false, error = UiError.Res(R.string.auth_send_failed))
            }
        }
    }

    fun register(onSuccess: () -> Unit) {
        viewModelScope.launch {
            uiState = uiState.copy(loading = true, error = null)
            try {
                repo.register(
                    RegisterRequest(
                        username = uiState.username,
                        password = uiState.password,
                        channel = uiState.channel,
                        target = uiState.target,
                        code = uiState.code,
                        extraContact = uiState.extraContact.ifBlank { null }
                    )
                )
                uiState = uiState.copy(loading = false, success = true)
                onSuccess()
            } catch (e: ApiException) {
                uiState = uiState.copy(loading = false, error = e.toUiError())
            } catch (e: OfflineBlockedException) {
                uiState = uiState.copy(loading = false, error = UiError.Res(NetworkGate.blockMessageRes(e.feature)))
            } catch (e: Exception) {
                uiState = uiState.copy(loading = false, error = UiError.Res(R.string.auth_register_failed))
            }
        }
    }

    /** 服务端原文优先（无法本地化），否则按错误码查本地词条。 */
    private fun ApiException.toUiError(): UiError =
        message?.takeIf { it.isNotBlank() }?.let { UiError.Text(it) }
            ?: UiError.Res(ErrorCode.messageRes(code))
}
