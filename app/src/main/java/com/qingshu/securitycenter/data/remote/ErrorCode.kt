package com.qingshu.securitycenter.data.remote

import androidx.annotation.StringRes
import com.qingshu.securitycenter.R

/** 后端错误码映射（依据《移动端接口文档》基础版相关码）。 */
object ErrorCode {
    const val ACCOUNT_OR_PWD_WRONG = 4001 // 401，账号/口令错 或 访问令牌过期需刷新
    const val TOKEN_EXPIRED = 4001
    const val REFRESH_REPLAY = 4005       // refresh 重放，整链注销
    const val ACCOUNT_DISABLED = 4006     // 403
    const val NO_2FA_CHANNEL = 4046       // 403，未绑定可用二验通道
    const val RATE_LIMIT = 4029           // 429
    const val CHANNEL_INVALID = 4000
    const val PHONE_CHANNEL_UNAVAILABLE = 4037
    const val SMS_DAILY_LIMIT = 4038      // 400
    const val USERNAME_TAKEN = 4016       // 400
    const val CONTACT_MISSING = 4045      // 400
    const val CODE_WRONG = 4011           // 403
    const val PENDING_INVALID = 4011      // 403
    const val GATEWAY_FAIL = 4035         // 503

    // ---- 扫码登录会话相关（基础版 §5 / §6 错误码表）----
    const val QR_SESSION_NOT_FOUND = 4040  // 404，会话不存在
    const val QR_SESSION_EXPIRED = 4043    // 410，会话已过期（120s）
    const val QR_SESSION_CONFIRMED = 4044  // 409，会话已被确认

    private val messages = mapOf(
        ACCOUNT_OR_PWD_WRONG to R.string.error_account_or_pwd_wrong,
        REFRESH_REPLAY to R.string.error_session_expired,
        ACCOUNT_DISABLED to R.string.error_account_disabled,
        NO_2FA_CHANNEL to R.string.error_no_2fa_channel,
        RATE_LIMIT to R.string.error_rate_limit,
        CHANNEL_INVALID to R.string.error_invalid_params,
        PHONE_CHANNEL_UNAVAILABLE to R.string.error_phone_channel_unavailable,
        SMS_DAILY_LIMIT to R.string.error_sms_daily_limit,
        USERNAME_TAKEN to R.string.error_username_taken,
        CONTACT_MISSING to R.string.error_contact_missing,
        CODE_WRONG to R.string.error_code_wrong,
        GATEWAY_FAIL to R.string.error_gateway_fail,
        QR_SESSION_NOT_FOUND to R.string.error_qr_not_found,
        QR_SESSION_EXPIRED to R.string.error_qr_expired,
        QR_SESSION_CONFIRMED to R.string.error_qr_confirmed
    )

    /** 错误码 → 本地化词条资源；未知码回落 [R.string.error_unknown]（携带码参数）。 */
    @StringRes
    fun messageRes(code: Int): Int = messages[code] ?: R.string.error_unknown
}
