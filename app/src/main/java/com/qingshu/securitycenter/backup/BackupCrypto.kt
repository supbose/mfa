package com.qingshu.securitycenter.backup

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * 备份格式不受支持（信封版本 / KDF 未知，来自更新版本的 App）。
 * 与「密码错误」（[javax.crypto.AEADBadTagException]）区分：该场景应提示升级 App。
 */
class BackupFormatException(message: String) : Exception(message)

/**
 * 备份加密：基于用户「备份密码」派生密钥（PBKDF2-SHA256）后 AES-GCM 加密。
 *
 * 设计要点：密钥由用户记忆的密码推导，**不依赖设备绑定 Keystore**，
 * 因此换机 / 重装后用户凭密码即可解密旧备份（跨设备可恢复）。
 */
object BackupCrypto {
    /**
     * KDF 迭代次数。**全应用唯一事实源**：[com.qingshu.securitycenter.backup.BackupModels]
     * 解析信封与 [RepoConfigExchange] 导出信封都必须引用本常量，不得各写一份字面量 ——
     * 否则调整强度时改一处漏一处，旧备份会用错误的迭代次数解密而失败。
     */
    internal const val ITERATIONS = 210_000
    private const val MIN_ITERATIONS = 10_000
    private const val KEY_BITS = 256
    private const val GCM_IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    /**
     * 加密明文，返回完整信封 JSON（含 salt / iv，可明文存储）。
     *
     * **内部自行切 [Dispatchers.Default]**：PBKDF2 21 万次迭代是纯 CPU 密集，
     * 在主线程跑会冻结 UI 数百毫秒。把调度收敛在本函数内，正确性就不依赖
     * 每个调用方都记得写 withContext——此前四个调用点全部落在主线程正是
     * 因为这个约束缺失（同一文件内甚至出现了「切了 / 没切」两种写法）。
     * 用 Default 而非 IO：这里没有阻塞式 IO，不该占用 IO 线程池。
     */
    suspend fun encrypt(plain: String, password: CharArray): String = withContext(Dispatchers.Default) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(GCM_IV_BYTES).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        }
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        BackupEnvelope(
            iter = ITERATIONS,
            salt = Base64.encodeToString(salt, Base64.NO_WRAP),
            iv = Base64.encodeToString(iv, Base64.NO_WRAP),
            ct = Base64.encodeToString(ct, Base64.NO_WRAP),
        ).toJson()
    }

    /**
     * 解密信封 JSON，返回明文。
     * 密码错误 / 数据被篡改会抛 [javax.crypto.AEADBadTagException]（调用方据此提示「密码错误」）。
     */
    suspend fun decrypt(envelopeJson: String, password: CharArray): String = withContext(Dispatchers.Default) {
        val env = parseBackupEnvelope(envelopeJson)
        // 信封版本 / KDF 显式校验：未知值意味着旧 App 读新格式，继续跑只会静默解出乱码
        if (env.v != 1) throw BackupFormatException("备份信封版本不受支持（v=${env.v}）")
        if (env.kdf != "PBKDF2-SHA256") throw BackupFormatException("备份信封 KDF 不受支持（${env.kdf}）")
        val salt = Base64.decode(env.salt, Base64.NO_WRAP)
        val iv = Base64.decode(env.iv, Base64.NO_WRAP)
        val ct = Base64.decode(env.ct, Base64.NO_WRAP)
        // 迭代次数取自信封：日后调整 ITERATIONS 仍可解密旧备份。
        val key = deriveKey(password, salt, env.iter.coerceAtLeast(MIN_ITERATIONS))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        }
        String(cipher.doFinal(ct), Charsets.UTF_8)
    }

    private fun deriveKey(password: CharArray, salt: ByteArray, iterations: Int = ITERATIONS): ByteArray {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        return factory.generateSecret(spec).encoded
    }
}
