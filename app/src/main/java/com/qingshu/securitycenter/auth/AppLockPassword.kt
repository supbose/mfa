package com.qingshu.securitycenter.auth

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 应用锁密码的派生与校验（纯计算，零 Android 依赖 → 可直接单测）。
 *
 * 定位差异（与备份密码对比）：
 * - 应用锁密码只做**本地校验**，不作为任何密钥的加密材料 → 只需要「不可逆派生值」，
 *   密码原文永不落盘。故这里用 PBKDF2 加盐哈希，而不是 Keystore 加密包裹。
 * - 备份密码是解密钥匙（必须可还原），走 `backup/BackupSecrets.kt` 的 Keystore 包裹存储。
 *
 * 算法：PBKDF2-HMAC-SHA256 / 16 字节随机盐 / [ITERATIONS] 次迭代 / 256 bit 派生值。
 * 存储形态：`salt`、`iterations`、`hash` 三段 Base64 写入 `applock_prefs`
 * （见 [AppLockPrefs]）；校验走常量时间比较，避免逐字节短路泄露时序信息。
 */
internal object AppLockPassword {

    /**
     * 密码最小长度 6 位。
     *
     * 应用锁是「界面锁」而非数据加密锁，长度下限用于挡住「111111」这类秒破口令；
     * 真正抗离线爆破靠 [ITERATIONS]（12 万次迭代下 6 位字母数字口令的穷举成本已达年量级）。
     */
    const val MIN_LENGTH = 6

    /** 迭代次数：移动端单次派生约百毫秒量级，兼顾解锁手感与离线爆破成本。 */
    const val ITERATIONS = 120_000

    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"

    private val random = SecureRandom()

    /** 每次设置 / 修改密码都重新生成盐，避免「同密码同哈希」被比对出来。 */
    fun newSalt(): ByteArray = ByteArray(SALT_BYTES).also { random.nextBytes(it) }

    /**
     * 派生密码校验值。入参用 CharArray 以便及时擦除，字符串不会长期驻留堆。
     *
     * **[ITERATIONS] 次 PBKDF2 属 CPU 密集，因此在内部自行切 [Dispatchers.Default]**，
     * 而不是指望每个调用方记得切——此前正是四个入口（解锁框「确定」、设置页的设置 /
     * 修改 / 关闭密码）全部同步直调，导致单次数百毫秒的派生活生生卡在主线程。
     *
     * 签名改为 `suspend` 是有意的：让"必须在协程里调用"由**编译期**保证，
     * 与 `BackupCrypto`（同为主线程 PBKDF2 问题的修复）保持同一成例。
     */
    suspend fun derive(password: CharArray, salt: ByteArray, iterations: Int = ITERATIONS): ByteArray =
        withContext(Dispatchers.Default) {
            val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
            try {
                SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        }

    /** 常量时间比较：长度不等直接 false（长度本身不是秘密），等长时用异或累积后再判零。 */
    fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        if (a.size != b.size) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].toInt() xor b[i].toInt())
        return diff == 0
    }

    fun encode(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    fun decode(text: String): ByteArray? =
        runCatching { Base64.getDecoder().decode(text) }.getOrNull()
}
