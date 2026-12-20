package com.qingshu.securitycenter.backup

import android.content.Context
import com.qingshu.securitycenter.QLog
import com.qingshu.securitycenter.data.local.KeystoreManager
import java.io.File
import java.nio.charset.StandardCharsets

/** Logcat 过滤标签：`adb logcat -s [Backup]`。 */
private const val TAG = "[Backup]"

/**
 * 本机备份密码存储（按仓库配置 id 隔离）。
 *
 * 备份密码用于派生 AES 密钥（见 [BackupCrypto]），**不在远端保存**。为了让用户
 * 「添加仓库时输入一次、之后不再输入」，这里把密码加密存在本机：密码经
 * [KeystoreManager]（AndroidKeyStore + AES/GCM）加密后落盘到普通 SharedPreferences，
 * 其它应用无法读取；密码本身也不写入日志。
 *
 * 换机 / 重装后本机没有这份记录，恢复时会再问一次密码——这正是跨设备恢复的安全前提。
 *
 * ## 关于 security-crypto 迁移
 *
 * 早期实现用 `EncryptedSharedPreferences`（androidx.security:security-crypto 1.1.0，
 * 已废弃）。该库连 key 名都用独立的 AES256_SIV 密钥加密，与 [KeystoreManager] 不是
 * 同一套 Keystore 条目，新 key 无法解开旧密文。因此本版把数据写到新文件 [PREFS_NAME]，
 * 旧文件 [LEGACY_PREFS_NAME] 一律不读——升级后由备份页 banner 一次性提示用户重新输入
 * 密码 / 重新授权（见 `ui/backup/BackupSettingsScreen.kt`）。[hasLegacyData] 只查旧文件
 * 是否存在、不打开不解密，供 banner 判定。
 *
 * [encrypt] / [decrypt] 是可测性接缝：默认值以 lambda 形式持有 [KeystoreManager]，
 * 构造本类时**不会**触碰 Keystore（AndroidKeyStore 是设备 provider，JVM 拿不到）。
 */
class BackupSecrets(
    context: Context,
    private val encrypt: (ByteArray) -> String = { KeystoreManager.encrypt(it) },
    private val decrypt: (String) -> ByteArray = { KeystoreManager.decrypt(it) },
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    // 只存路径、不持有 Context（本类由 AppContainer 长期持有），避免隐式的 Activity 泄漏风险。
    // 注意用 dataDir 而非 filesDir：SharedPreferences 的 XML 落在 dataDir/shared_prefs/ 下。
    private val legacyFile = File(context.dataDir, "shared_prefs/$LEGACY_PREFS_NAME.xml")

    /** 旧格式文件是否存在（只查文件、不打开不解密）——供升级 banner 判定。 */
    fun hasLegacyData(): Boolean = legacyFile.exists()

    /**
     * 清除旧格式文件，供 banner 在用户确认后调用。
     *
     * 只删这一个具体文件，不碰新文件；删除失败不抛（旧文件留着也只是几 KB 垃圾）。
     */
    fun clearLegacyData() {
        runCatching { legacyFile.delete() }
    }

    /**
     * 是否已在本机保存该仓库的密码（只查键存在性，不触发解密）。
     *
     * 早期实现为 [getPassword]` != null`，仅为判断存在就要完整解密一次（Keystore
     * AES-GCM 运算 + 磁盘读），且在 ViewModel 构造路径同步执行。改用 `contains` 后
     * 零解密开销。注意语义差异：键在但密文损坏时本方法返回 true、[getPassword] 返回
     * null——调用方本就处理 null，无行为回归。
     */
    fun contains(configId: String): Boolean = prefs.contains(configId)

    /** 是否已在本机保存该仓库的密码（会触发一次解密，仅需存在性判断时用 [contains]）。 */
    fun hasPassword(configId: String): Boolean = getPassword(configId) != null

    /** 读取本机保存的密码，未保存返回 `null`（调用方用完请 `fill('\u0000')`）。 */
    fun getPassword(configId: String): CharArray? =
        prefs.getString(configId, null)
            ?.takeIf { it.isNotEmpty() }
            ?.let { String(decrypt(it), StandardCharsets.UTF_8).toCharArray() }

    /** 保存密码（覆盖旧值）。 */
    fun savePassword(configId: String, password: CharArray) {
        if (password.isEmpty()) return
        val cipher = encrypt(String(password).toByteArray(StandardCharsets.UTF_8))
        // apply() 而非 commit()：本方法由配置页/备份页在主线程调用，commit 的磁盘同步
        // 会阻塞主线程。密码写入频率极低（加仓库/改密码时），异步落盘的中断窗口可忽略。
        prefs.edit().putString(configId, cipher).apply()
        QLog.d(TAG, "本机密码已加密保存 config=$configId 长度=${password.size}")
    }

    /** 清除本机保存的密码。 */
    fun clearPassword(configId: String) {
        prefs.edit().remove(configId).apply()
        QLog.d(TAG, "本机密码已清除 config=$configId")
    }

    private companion object {
        /** 新格式专用文件，与旧库隔离，避免拿新密钥解旧密文。 */
        const val PREFS_NAME = "qingshu_backup_secrets_v2"

        /** 旧版 EncryptedSharedPreferences 文件名，仅用于 banner 检测与清理。 */
        const val LEGACY_PREFS_NAME = "qingshu_backup_secrets"
    }
}
