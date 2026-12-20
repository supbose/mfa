package com.qingshu.securitycenter.data.remote.dto

import com.qingshu.securitycenter.data.remote.ApiEnvelope
import com.squareup.moshi.Json

// ---------------- 注册 ----------------

data class SendCodeRequest(val channel: String, val target: String)
data class SendCodeResponse(val deliveredVia: String? = null)

data class RegisterRequest(
    val username: String,
    val password: String,
    val channel: String,
    val target: String,
    val code: String,
    val extraContact: String? = null
)

// ---------------- 登录公共配置 ----------------

data class LoginConfig(
    @param:Json(name = "enableSliderCaptcha") val enableSliderCaptcha: Boolean = false,
    @param:Json(name = "sliderMode") val sliderMode: String? = null
)

// ---------------- 登录第一步 ----------------

data class LoginRequest(
    val account: String,
    val password: String,
    @param:Json(name = "device_fingerprint") val deviceFingerprint: String? = null,
    @param:Json(name = "device_info") val deviceInfo: Any? = null
)

data class VerifyMethod(
    val method: String,
    val available: Boolean,
    val to: String? = null
)

data class LoginStep1Response(
    @param:Json(name = "require_verify") val requireVerify: Boolean,
    @param:Json(name = "pending_token") val pendingToken: String? = null,
    @param:Json(name = "expires_in") val expiresIn: Int? = null,
    val methods: List<VerifyMethod>? = null
)

// ---------------- 登录二验 ----------------

data class PendingCodeRequest(
    @param:Json(name = "pending_token") val pendingToken: String,
    val channel: String
)

data class LoginVerifyRequest(
    @param:Json(name = "pending_token") val pendingToken: String,
    val method: String, // 仅 email / phone，传 totp 直接 400
    val code: String,
    @param:Json(name = "device_fingerprint") val deviceFingerprint: String? = null,
    @param:Json(name = "device_info") val deviceInfo: Any? = null
)

// ---------------- 刷新 ----------------

data class RefreshRequest(@param:Json(name = "refresh_token") val refreshToken: String)

// ---------------- 登录成功体（§3.8） ----------------

data class UserInfo(
    val id: String? = null,
    val username: String? = null,
    val email: String? = null,
    val phone: String? = null
)

/**
 * 后端 `MenuNode`（auth crate types.rs）的客户端映射。
 * 与 Rust 结构一一对应；字段全部可空以容忍后端演进。
 */
data class MenuNode(
    val qid: String? = null,
    @param:Json(name = "parent_qid") val parentQid: String? = null,
    val title: String? = null,
    val path: String? = null,
    val component: String? = null,
    val type: String? = null,
    val icon: String? = null,
    val sort: Int = 0,
    val visible: Int = 1,
    val fixed: Int = 0,
    val operations: List<String>? = null,
    val children: List<MenuNode>? = null
)

data class LoginResult(
    @param:Json(name = "require_verify") val requireVerify: Boolean = false,
    @param:Json(name = "access_token") val accessToken: String? = null,
    @param:Json(name = "refresh_token") val refreshToken: String? = null,
    @param:Json(name = "token_type") val tokenType: String? = null,
    @param:Json(name = "expires_at") val expiresAt: Long? = null,
    @param:Json(name = "device_uid") val deviceUid: String? = null,
    val user: UserInfo? = null,
    val roles: List<String>? = null,
    val permissions: List<String>? = null,
    @param:Json(name = "is_admin") val isAdmin: Boolean = false,
    val menus: List<MenuNode>? = null,
    @param:Json(name = "must_change_password") val mustChangePassword: Boolean = false,
    @param:Json(name = "verify_required_perms") val verifyRequiredPerms: List<String>? = null
)

// ---------------- 服务响应别名 ----------------

typealias SendCodeEnvelope = ApiEnvelope<SendCodeResponse>
typealias RegisterEnvelope = ApiEnvelope<LoginResult>
typealias LoginConfigEnvelope = ApiEnvelope<LoginConfig>
typealias LoginStep1Envelope = ApiEnvelope<LoginStep1Response>
typealias PendingCodeEnvelope = ApiEnvelope<SendCodeResponse>
typealias LoginVerifyEnvelope = ApiEnvelope<LoginResult>
typealias RefreshEnvelope = ApiEnvelope<LoginResult>
