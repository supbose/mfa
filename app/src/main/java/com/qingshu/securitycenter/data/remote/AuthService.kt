package com.qingshu.securitycenter.data.remote

import com.qingshu.securitycenter.data.remote.dto.*
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

/** 认证相关接口（移动端端点前缀 /api/v1）。 */
interface AuthService {

    /** POST /app/auth/register/send-code */
    @POST("app/auth/register/send-code")
    suspend fun registerSendCode(@Body req: SendCodeRequest): SendCodeEnvelope

    /** POST /app/auth/register —— 注册即登录 */
    @POST("app/auth/register")
    suspend fun register(@Body req: RegisterRequest): RegisterEnvelope

    /** GET /auth/public/login-config */
    @GET("auth/public/login-config")
    suspend fun loginConfig(): LoginConfigEnvelope

    /** POST /app/auth/login —— 第一步，返回登录成功体或 pending_token */
    @POST("app/auth/login")
    suspend fun login(@Body req: LoginRequest): LoginStep1Envelope

    /** POST /app/auth/login/send-code */
    @POST("app/auth/login/send-code")
    suspend fun loginSendCode(@Body req: PendingCodeRequest): PendingCodeEnvelope

    /** POST /app/auth/login/verify —— method 仅 email/phone */
    @POST("app/auth/login/verify")
    suspend fun loginVerify(@Body req: LoginVerifyRequest): LoginVerifyEnvelope

    /** POST /auth/refresh */
    @POST("auth/refresh")
    suspend fun refresh(@Body req: RefreshRequest): RefreshEnvelope
}
