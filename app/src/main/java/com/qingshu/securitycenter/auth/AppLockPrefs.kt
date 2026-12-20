package com.qingshu.securitycenter.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf

/**
 * 应用锁用户开关 + 应用锁密码凭据：内存态 Compose 状态 + SharedPreferences 持久化
 * （与 ui/theme/ThemePrefs 同款模式）。进程内单例，[AppLock.init] 里调 [init] 一次即可。
 *
 * 最终是否锁定 = 用户开关 && 至少一种可用验证手段（生物识别 或 已设应用锁密码），
 * 语义合并逻辑在 [AppLock] 中；本对象只存「用户意愿」与密码派生凭据。
 *
 * 密码只落**派生值**（salt + iterations + hash，见 [AppLockPassword]），原文不落盘；
 * SharedPreferences 是明文文件，但 PBKDF2 派生值不可逆，泄露后仍需逐条爆破。
 */
object AppLockPrefs {
    private const val FILE = "applock_prefs"
    private const val KEY_USER_ENABLED = "user_enabled"
    private const val KEY_PWD_SALT = "pwd_salt"
    private const val KEY_PWD_ITERATIONS = "pwd_iterations"
    private const val KEY_PWD_HASH = "pwd_hash"

    private val _userEnabled = mutableStateOf(true)

    /** 用户开关（Compose 可订阅）：设置页 Switch 与 AppLock.enabled 派生均读此值。 */
    val userEnabled: Boolean get() = _userEnabled.value

    private val _passwordSet = mutableStateOf(false)

    /** 是否已设置应用锁密码（Compose 可订阅）：锁定覆盖层据此决定是否渲染密码输入区。 */
    val passwordSet: Boolean get() = _passwordSet.value

    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        _userEnabled.value = prefs!!.getBoolean(KEY_USER_ENABLED, true)
        _passwordSet.value = readSalt() != null
    }

    fun setUserEnabled(v: Boolean) {
        _userEnabled.value = v
        prefs?.edit()?.putBoolean(KEY_USER_ENABLED, v)?.apply()
    }

    /**
     * 设置 / 修改应用锁密码：每次重新生成盐并派生后覆盖落库。
     *
     * 注意 prefs 为 null（未 init）时静默忽略——正常时序下 [AppLock.init] 在 Application /
     * Activity 创建早期完成，设置页必然已 init。
     */
    suspend fun setPassword(password: CharArray) {
        val p = prefs ?: return
        val salt = AppLockPassword.newSalt()
        val hash = AppLockPassword.derive(password, salt)
        p.edit()
            .putString(KEY_PWD_SALT, AppLockPassword.encode(salt))
            .putInt(KEY_PWD_ITERATIONS, AppLockPassword.ITERATIONS)
            .putString(KEY_PWD_HASH, AppLockPassword.encode(hash))
            .apply()
        _passwordSet.value = true
    }

    /** 校验应用锁密码。未设置密码、或存储被破坏时恒为 false（fail-closed）。 */
    suspend fun verifyPassword(password: CharArray): Boolean {
        val salt = readSalt() ?: return false
        val iterations = prefs?.getInt(KEY_PWD_ITERATIONS, AppLockPassword.ITERATIONS) ?: return false
        val expected = prefs?.getString(KEY_PWD_HASH, null)?.let(AppLockPassword::decode) ?: return false
        return AppLockPassword.constantTimeEquals(
            AppLockPassword.derive(password, salt, iterations),
            expected
        )
    }

    /** 清除应用锁密码（是否连带关闭应用锁开关由调用方决定，见 [AppLock.clearPassword]）。 */
    fun clearPassword() {
        prefs?.edit()
            ?.remove(KEY_PWD_SALT)
            ?.remove(KEY_PWD_ITERATIONS)
            ?.remove(KEY_PWD_HASH)
            ?.apply()
        _passwordSet.value = false
    }

    private fun readSalt(): ByteArray? =
        prefs?.getString(KEY_PWD_SALT, null)?.let(AppLockPassword::decode)
}
