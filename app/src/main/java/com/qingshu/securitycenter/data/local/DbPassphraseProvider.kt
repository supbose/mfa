package com.qingshu.securitycenter.data.local

import android.content.Context
import android.util.Base64
import java.security.SecureRandom

/**
 * 提供 SQLCipher 数据库口令：首次随机生成，经 Keystore 加密后存于 SharedPreferences。
 * 明文口令不落盘，仅运行时驻留内存。
 */
object DbPassphraseProvider {
    private const val PREFS = "validator_secure"
    private const val KEY_PASSPHRASE = "db_passphrase"

    fun getPassphrase(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_PASSPHRASE, null)
        if (saved != null) {
            return String(KeystoreManager.decrypt(saved), Charsets.UTF_8)
        }
        val random = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val token = Base64.encodeToString(random, Base64.NO_WRAP)
        prefs.edit().putString(KEY_PASSPHRASE, KeystoreManager.encrypt(token.toByteArray(Charsets.UTF_8))).apply()
        return token
    }
}
