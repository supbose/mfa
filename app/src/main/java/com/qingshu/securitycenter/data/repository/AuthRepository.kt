package com.qingshu.securitycenter.data.repository

import com.qingshu.securitycenter.data.local.TokenStore
import com.qingshu.securitycenter.data.remote.ApiException
import com.qingshu.securitycenter.data.remote.AuthService
import com.qingshu.securitycenter.data.remote.ErrorCode
import com.qingshu.securitycenter.data.remote.dto.*
import com.qingshu.securitycenter.data.remote.unwrap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * 认证业务层：注册、两段式登录、令牌刷新轮换、登出。
 * 访问令牌过期（4001）由 withRefresh 触发一次刷新并重试；refresh 重放（4005）抛异常由上层登出。
 */
class AuthRepository(
    private val service: AuthService,
    private val tokenStore: TokenStore
) {
    private val _loginState = MutableStateFlow(tokenStore.isLoggedIn)
    val loginState: StateFlow<Boolean> = _loginState

    suspend fun sendRegisterCode(channel: String, target: String): SendCodeResponse =
        service.registerSendCode(SendCodeRequest(channel, target)).unwrap()

    suspend fun register(req: RegisterRequest): LoginResult {
        val r = service.register(req).unwrap()
        tokenStore.saveLogin(r)
        _loginState.value = true
        return r
    }

    suspend fun loginConfig(): LoginConfig = service.loginConfig().unwrap()

    suspend fun loginStep1(
        account: String,
        password: String,
        fingerprint: String? = null,
        deviceInfo: Any? = null
    ): LoginStep1Response = service.login(LoginRequest(account, password, fingerprint, deviceInfo)).unwrap()

    suspend fun loginSendCode(pendingToken: String, channel: String): SendCodeResponse =
        service.loginSendCode(PendingCodeRequest(pendingToken, channel)).unwrap()

    suspend fun loginVerify(
        pendingToken: String,
        method: String,
        code: String,
        fingerprint: String? = null,
        deviceInfo: Any? = null
    ): LoginResult {
        val r = service.loginVerify(LoginVerifyRequest(pendingToken, method, code, fingerprint, deviceInfo)).unwrap()
        tokenStore.saveLogin(r)
        _loginState.value = true
        return r
    }

    /** 用 refresh token 换新令牌（一次性轮换，覆盖旧值）。 */
    suspend fun refresh(): LoginResult {
        val rt = tokenStore.refreshToken ?: throw ApiException(ErrorCode.REFRESH_REPLAY, null)
        val r = service.refresh(RefreshRequest(rt)).unwrap()
        tokenStore.saveLogin(r)
        return r
    }

    fun logout() {
        tokenStore.clear()
        _loginState.value = false
    }

    /** 令牌被底层（OkHttp Authenticator 刷新失败）清空时，同步 UI 登录态回登录页。 */
    fun notifyTokensCleared() {
        _loginState.value = false
    }

    /** 包裹需鉴权的调用：遇 4001 自动刷新并重试一次。 */
    suspend fun <T> withRefresh(block: suspend () -> T): T = try {
        block()
    } catch (e: ApiException) {
        if (e.code == ErrorCode.TOKEN_EXPIRED) {
            refresh()
            block()
        } else throw e
    }

    val isLoggedIn: Boolean get() = tokenStore.isLoggedIn
}
