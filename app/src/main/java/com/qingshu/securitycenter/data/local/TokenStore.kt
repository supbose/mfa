package com.qingshu.securitycenter.data.local

import android.content.Context
import android.util.Base64
import com.qingshu.securitycenter.data.remote.dto.LoginResult

/**
 * 访问/刷新令牌的安全存储：经 KeystoreManager 加密后落盘。
 * 注意：refresh token 一次性轮换，每次刷新后必须覆盖保存新值。
 *
 * [encrypt] / [decrypt] 两个函数参数是**可测性接缝**，生产调用方一律用默认值（即
 * [KeystoreManager]）。存在的理由：AndroidKeyStore 是 Android 运行时才有的 provider，
 * JVM 单测环境拿不到，若写死成静态调用，则「一次登录只提交一次事务」这类落盘语义
 * 在本机永远无法验证。默认值以 lambda 形式持有，构造本类时**不会**触碰 Keystore——
 * 只有真正读写时才初始化。
 */
class TokenStore(
    context: Context,
    private val encrypt: (ByteArray) -> String = { KeystoreManager.encrypt(it) },
    private val decrypt: (String) -> ByteArray = { KeystoreManager.decrypt(it) },
) {

    private val prefs = context.getSharedPreferences("validator_tokens", Context.MODE_PRIVATE)

    private fun encKey(k: String) = "k_$k"

    /**
     * 批量写入并**同步落盘**。
     *
     * 用 `commit()` 而非 `apply()`：`apply()` 只保证内存态立即更新，落盘排到后台队列。
     * 本类的读是同步的 `prefs.getString`，而写常常发生在 OkHttp 的后台线程
     * （令牌刷新）；若进程在落盘前被杀，读到的就是过期令牌，表现为「莫名其妙被登出」。
     * 令牌写入频率极低（登录 / 刷新），一次同步磁盘写的开销完全可接受。
     *
     * 批量而非逐条：一次登录要写四个字段，逐条提交会出现「access 写了、refresh 没写」
     * 的中间态，那比整体失败更糟——用一个新 access 配一个旧 refresh 必然重放失败。
     */
    private fun putAll(values: Map<String, String?>) {
        val editor = prefs.edit()
        values.forEach { (key, value) ->
            if (value == null) {
                editor.remove(encKey(key))
            } else {
                editor.putString(encKey(key), encrypt(value.toByteArray(Charsets.UTF_8)))
            }
        }
        editor.commit()
    }

    private fun put(key: String, value: String?) = putAll(mapOf(key to value))

    private fun get(key: String): String? {
        val e = prefs.getString(encKey(key), null) ?: return null
        return String(decrypt(e), Charsets.UTF_8)
    }

    var accessToken: String?
        get() = get("access")
        set(v) = put("access", v)

    var refreshToken: String?
        get() = get("refresh")
        set(v) = put("refresh", v)

    var deviceUid: String?
        get() = get("device")
        set(v) = put("device", v)

    var expiresAt: Long
        get() = get("exp")?.toLongOrNull() ?: 0
        set(v) = put("exp", v.toString())

    /**
     * 保存一次登录/刷新返回的整组令牌。
     *
     * **必须一次事务写完四个字段**（见 [putAll] 的注释）：逐条赋值会退化成 4 次独立
     * `commit()`，进程若在两次 commit 之间被杀，落盘的就是「新 access + 旧 refresh」——
     * refresh 已轮换作废，配旧值必然重放失败，用户表现为「莫名其妙被登出」。
     * 原实现正是逐条赋值，与 [putAll] 里写明的意图相反（清单 P2-5 曾据注释误记为
     * 「已是单次事务」，实测为 4 次）。
     */
    fun saveLogin(result: LoginResult) {
        putAll(
            mapOf(
                "access" to result.accessToken,
                "refresh" to result.refreshToken,
                "device" to result.deviceUid,
                "exp" to (result.expiresAt ?: 0).toString(),
            )
        )
    }

    /** 令牌被非 UI 层（如 OkHttp Authenticator 刷新失败）清空时的回调，用于同步登录态 UI。 */
    var onCleared: (() -> Unit)? = null

    fun clear() {
        // 同样同步落盘：clear() 后马上重启动的场景下，异步 apply 可能让旧令牌「复活」。
        prefs.edit().clear().commit()
        onCleared?.invoke()
    }

    val isLoggedIn: Boolean
        get() = !accessToken.isNullOrBlank() && !refreshToken.isNullOrBlank()
}
