package com.qingshu.securitycenter.backup

import android.util.Base64
import com.qingshu.securitycenter.QLog
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Logcat 过滤标签：`adb logcat -s [Backup]`。 */
private const val TAG = "[Backup]"

/** 信封格式标识（导入端据此判断是否加密信封）。 */
const val REPO_EXPORT_FORMAT = "qsc-backup-repo"

/** 信封版本。 */
const val REPO_EXPORT_VERSION = 1

/**
 * 口令派生参数。
 *
 * 用 PBKDF2(Hmac-SHA256) 从用户口令派生 AES-256 密钥，盐与迭代次数写进信封，
 * 解密端按此重放。选择口令派生而非 AndroidKeyStore：导出的文件要「换设备 / 重装后还原」，
 * 而 Keystore 是设备绑定的，换机即解不开（见设计说明）。qsc 的 minSdk=26，
 * `PBKDF2WithHmacSha256` 在该版本起由 Conscrypt 提供，无需额外依赖。
 */
private const val PBKDF2_ALGO = "PBKDF2WithHmacSha256"
// 复用 BackupCrypto.ITERATIONS：与备份信封共用同一 KDF 强度，避免两处漂移。
private const val PBKDF2_ITER = BackupCrypto.ITERATIONS
private const val KEY_LEN = 256
private const val GCM_IV_LEN = 12
private const val GCM_TAG_LEN = 128

/** 一条待导出的仓库（含访问令牌）。字段与 [RepoImport] 解析格式一一对应。 */
data class ExportEntry(
    val provider: String,
    val name: String,
    val repo: String,
    val token: String,
    val branch: String,
    val dir: String,
)

/**
 * 备份仓库配置的「信封感知」编解码。
 *
 * 内层 JSON 始终是一个对象数组 `[{name,type,repo,token,branch,dir}]`，
 * 与现有 [RepoImport.parse] 的导入格式完全一致——这是「导出即可再次导入还原」的基石。
 *
 * - 明文导出：直接写出内层数组（不带信封），老版本导入逻辑零改动即可吃下；
 * - 加密导出：外层套一个信封对象 `{"format":..., "encrypted":true, ...}`，
 *   内层数组经 AES-256-GCM 加密后存进 `ciphertext`；
 * - 导入端 `isEncryptedEnvelope` 识别加密信封后索要口令，再 `decrypt` 还原内层数组。
 */
object RepoConfigExchange {

    /** 是否为「加密信封」（导入时据此决定是否索要口令）。 */
    fun isEncryptedEnvelope(text: String): Boolean {
        val t = text.trim()
        if (!t.startsWith("{")) return false
        return runCatching {
            val o = JSONObject(t)
            o.optString("format", "") == REPO_EXPORT_FORMAT && o.optBoolean("encrypted", false)
        }.getOrDefault(false)
    }

    /**
     * 把任意导入文本归一成「内层数组文本」。
     * - 明文信封（encrypted=false）：取 payload；
     * - 其它（裸数组 / 老格式）：原样返回。
     * 加密信封不应走到这里（调用方应先走 [decrypt]）。
     */
    fun toInner(text: String): String {
        val t = text.trim()
        if (t.startsWith("{")) {
            val o = runCatching { JSONObject(t) }.getOrNull()
            if (o != null && o.optString("format", "") == REPO_EXPORT_FORMAT && !o.optBoolean("encrypted", false)) {
                return o.optString("payload", t)
            }
        }
        return text
    }

    /** 加密信封 → 内层明文；口令错误抛 [IllegalArgumentException]（GCM 校验失败）。 */
    fun decrypt(envelope: String, passphrase: String): String {
        val o = JSONObject(envelope.trim())
        require(o.optString("format", "") == REPO_EXPORT_FORMAT) { "未知格式" }
        require(o.optBoolean("encrypted", false)) { "非加密信封" }
        val kdf = o.optString("kdf", "")
        val iter = o.optInt("iter", 0)
        val salt = Base64.decode(o.getString("salt"), Base64.NO_WRAP)
        val nonce = Base64.decode(o.getString("nonce"), Base64.NO_WRAP)
        val ct = Base64.decode(o.getString("ciphertext"), Base64.NO_WRAP)
        val key = deriveKey(passphrase, salt, kdf, iter)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_LEN, nonce))
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }

    /**
     * 导出：passphrase 非 null/空 → 加密信封；否则 → 裸数组（明文）。
     * 明文开关由调用方决定（传 null 即明文）。
     */
    fun export(entries: List<ExportEntry>, passphrase: String?): String {
        val inner = innerJson(entries)
        if (passphrase.isNullOrBlank()) return inner
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val nonce = ByteArray(GCM_IV_LEN).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(passphrase, salt, PBKDF2_ALGO, PBKDF2_ITER)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_LEN, nonce))
        val ct = cipher.doFinal(inner.toByteArray(Charsets.UTF_8))
        return JSONObject().apply {
            put("format", REPO_EXPORT_FORMAT)
            put("version", REPO_EXPORT_VERSION)
            put("encrypted", true)
            put("kdf", PBKDF2_ALGO)
            put("iter", PBKDF2_ITER)
            put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("nonce", Base64.encodeToString(nonce, Base64.NO_WRAP))
            put("ciphertext", Base64.encodeToString(ct, Base64.NO_WRAP))
        }.toString()
    }

    /** 内层 JSON：与 [RepoImport] 解析格式一致的对象数组（type 字段用 provider 值）。 */
    fun innerJson(entries: List<ExportEntry>): String {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("name", e.name)
                    put("type", e.provider)
                    put("repo", e.repo)
                    put("token", e.token)
                    put("branch", e.branch)
                    put("dir", e.dir)
                }
            )
        }
        return arr.toString()
    }

    private fun deriveKey(passphrase: String, salt: ByteArray, kdf: String, iter: Int): ByteArray {
        val factory = SecretKeyFactory.getInstance(kdf)
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iter, KEY_LEN)
        return factory.generateSecret(spec).encoded
    }
}
