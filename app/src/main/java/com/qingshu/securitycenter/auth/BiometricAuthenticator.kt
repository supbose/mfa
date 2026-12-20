package com.qingshu.securitycenter.auth

import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.qingshu.securitycenter.R

/**
 * BiometricPrompt 应用锁封装：App 切回前台 / 进入出码页时校验
 * **生物识别（指纹/人脸）或设备凭据（PIN / 图案 / 锁屏密码）**。
 * 仅控制「进入」，不保护密钥本身（密钥已在 AndroidKeyStore 中）。
 *
 * 实现要点：
 * - **API 30+ 使用「生物识别 + 设备凭据」组合**：有生物识别时优先走指纹/人脸，
 *   指纹不可用/连续失败时用户仍可在同一个系统弹窗里切换设备 PIN / 图案 / 锁屏密码，
 *   设备能力不被浪费（有 PIN 无指纹的设备同样可开应用锁）。
 *   组合模式下**不能**调 setNegativeButtonText（系统抛 IllegalArgumentException），
 *   取消出口由系统弹窗自身提供。
 * - API 28/29 不支持该组合（弹窗直接不显示），降级为「仅生物识别 + 取消按钮」。
 * - 设备凭据是**系统**通道：其内容 App 读不到、也校验不了，只有成功/失败回调。
 *   用户额外设置的「应用锁密码」是 App 本地 PBKDF2 校验的第二条通道
 *   （见 [AppLock.submitPassword]），两者并存、任一通过即解锁。
 * - 每次调用新建 BiometricPrompt 实例（androidx 官方推荐用法），实例生命周期
 *   即单次验证，无需实例级防重入标志（并发防重入由上层 AppLock.prompting 负责）。
 */
class BiometricAuthenticator(private val activity: FragmentActivity) {

    private val executor = ContextCompat.getMainExecutor(activity)

    fun authenticate(
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onFailed: () -> Unit,
        onError: (Int, CharSequence) -> Unit
    ) {
        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
        if (Build.VERSION.SDK_INT >= 30) {
            builder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
        } else {
            // 仅生物识别时 setNegativeButtonText 为必填（否则 build() 抛
            // IllegalArgumentException）：给用户一个「取消」出口，取消后保持锁定。
            builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                .setNegativeButtonText(activity.getString(R.string.common_cancel))
        }

        val prompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                onSuccess()
            }

            override fun onAuthenticationFailed() = onFailed()

            override fun onAuthenticationError(code: Int, err: CharSequence) {
                onError(code, err)
            }
        })
        // Activity 尚未进入 resumed 态时发起验证，底层会抛 IllegalStateException——
        // 必须转成 onError 回调，否则上层（AppLock.prompting）防重入标志会卡死、
        // 点按重试永远无响应。
        try {
            prompt.authenticate(builder.build())
        } catch (e: Exception) {
            onError(BiometricPrompt.ERROR_VENDOR, e.message ?: activity.getString(R.string.applock_prompt_unavailable))
        }
    }

    companion object {
        /**
         * 设备是否具备「系统验证」能力：有生物识别（指纹/人脸）**或**设备凭据（PIN /
         * 图案 / 锁屏密码）即视为可锁定，与弹窗实际允许的凭据类型严格一致——
         * API 30+ 用组合查询；28/29 不支持组合（一律判否），仅按生物识别判定，
         * 与该版本的弹窗降级能力一致。
         */
        fun canAuthenticate(context: android.content.Context): Boolean {
            val bm = BiometricManager.from(context)
            val authenticators = if (Build.VERSION.SDK_INT >= 30) {
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            } else {
                BiometricManager.Authenticators.BIOMETRIC_WEAK
            }
            return bm.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
        }
    }
}
