package com.qingshu.securitycenter.totp

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

/**
 * 纯 JVM 单元测试：验证本地 TOTP 引擎的密码学正确性。
 *
 * - HOTP   ：RFC4226 附录 D 官方测试向量（C=0..9，10 组）
 * - TOTP   ：RFC6238 附录 B 官方测试向量（SHA1/SHA256/SHA512 × 5 个时间戳，digits=8, period=30）
 * - Base32 ：RFC4648 向量 + 大小写容忍 + 非法字符拒绝
 * - Steam  ：RFC 无官方向量，故显式断言「mod 26」边界（码长 5、字符全在 26 字母表内）与确定性
 * - 生成器：端到端（Base32 解码 → 生成）验证整链，确保前几项的修复未破坏算法
 *
 * 运行：Android Studio 中 `./gradlew testDebugUnitTest`（或右键此类 Run）。
 * 说明：OtpAuthUri 依赖 android.net.Uri，不在 JVM 单测范畴，留给 instrumented 测试。
 */
class TotpAlgorithmsTest {

    // RFC4226/6238 共享密钥：ASCII "12345678901234567890"（20 字节），用于 HOTP 与 TOTP-SHA1
    private val SECRET = "12345678901234567890".toByteArray(StandardCharsets.US_ASCII)
    // RFC6238 明确要求 SHA256/SHA512 使用更长的密钥（HMAC 接受任意长度，但官方向量据此计算）
    private val SECRET_SHA256 =
        "12345678901234567890123456789012".toByteArray(StandardCharsets.US_ASCII) // 32 字节
    private val SECRET_SHA512 =
        "1234567890123456789012345678901234567890123456789012345678901234"
            .toByteArray(StandardCharsets.US_ASCII) // 64 字节

    // 须与 SteamTotp.ALPHABET 保持一致（26 字符，无 0/1/I/L/O/U/S/V/Z）
    private val STEAM_ALPHABET = "23456789BCDFGHJKMNPQRTVWXY"

    // RFC4226 附录 D：共享密钥 ASCII "12345678901234567890"，digits=6
    private val HOTP_VECTORS = arrayOf(
        0L to "755224", 1L to "287082", 2L to "359152", 3L to "969429",
        4L to "338314", 5L to "254676", 6L to "287922", 7L to "162583",
        8L to "399871", 9L to "520489"
    )

    // RFC6238 附录 B：相同共享密钥，digits=8，period=30（T = 时间戳 / 30）
    // Kotlin 标准库没有 4 元组，用私有 data class 承载（时间戳 + 三种摘要的期望值）
    private data class TotpVector(val t: Long, val sha1: String, val sha256: String, val sha512: String)

    private val TOTP_VECTORS = arrayOf(
        TotpVector(59L, "94287082", "46119246", "90693936"),
        TotpVector(1111111109L, "07081804", "68084774", "25091201"),
        TotpVector(1234567890L, "89005924", "91819424", "93441116"),
        TotpVector(2000000000L, "69279037", "90698825", "38618901"),
        TotpVector(20000000000L, "65353130", "77737706", "47863826")
    )

    @Test
    fun hotp_rfc4226_vectors() {
        for ((counter, expected) in HOTP_VECTORS) {
            assertEquals("HOTP C=$counter", expected, Hotp.hotp(SECRET, counter, 6, HashAlgorithm.SHA1))
        }
    }

    @Test
    fun totp_rfc6238_vectors() {
        for ((t, sha1, sha256, sha512) in TOTP_VECTORS) {
            val millis = t * 1000
            assertEquals("TOTP SHA1 t=$t", sha1, Totp.totp(SECRET, 30, 8, HashAlgorithm.SHA1, millis))
            assertEquals("TOTP SHA256 t=$t", sha256, Totp.totp(SECRET_SHA256, 30, 8, HashAlgorithm.SHA256, millis))
            assertEquals("TOTP SHA512 t=$t", sha512, Totp.totp(SECRET_SHA512, 30, 8, HashAlgorithm.SHA512, millis))
        }
    }

    @Test
    fun base32_known_vector_and_case_insensitive() {
        val bytes = byteArrayOf(
            0x48, 0x65, 0x6C, 0x6C, 0x6F, 0x21,
            0xDE.toByte(), 0xAD.toByte(), 0xBE.toByte(), 0xEF.toByte()
        ) // "Hello!" + 0xDEADBEEF
        assertEquals("JBSWY3DPEHPK3PXP", Base32.encode(bytes))
        assertArrayEquals(bytes, Base32.decode("JBSWY3DPEHPK3PXP"))
        assertArrayEquals(bytes, Base32.decode("jbswy3dpehpk3pxp")) // 大小写容忍
    }

    @Test
    fun base32_round_trip() {
        val data = byteArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15)
        assertArrayEquals(data, Base32.decode(Base32.encode(data)))
    }

    @Test
    fun base32_rejects_illegal_chars() {
        assertThrows(IllegalArgumentException::class.java) { Base32.decode("!!!!") }
    }

    @Test
    fun steam_totp_mod26_and_deterministic() {
        val t = 1_234_567_890_000L
        val code = SteamTotp.generate(SECRET, atTimeMillis = t)
        assertEquals(5, code.length)
        assertTrue("所有字符须在 26 字母表内（mod 26 不越界）", code.all { it in STEAM_ALPHABET })
        // 确定性：相同输入 → 相同输出
        assertEquals(code, SteamTotp.generate(SECRET, atTimeMillis = t))
        // 另一时间窗：仍是合法 5 位码（不强断言不同，避免边界碰撞假阴性）
        val other = SteamTotp.generate(SECRET, atTimeMillis = t + 30_000L)
        assertEquals(5, other.length)
        assertTrue(other.all { it in STEAM_ALPHABET })
    }

    // ---- period 边界：入库 period 不可信，绝不能让它拖垮整个列表 ----------

    @Test
    fun `HOTP 条目 period 为 0 时 remainingSeconds 不崩`() {
        // 手工添加 HOTP 时 period 被固定为 0（CodesViewModel.addManual）。
        // 主页对**每个**条目每秒调用一次 remainingSeconds，这里一旦抛异常就是整页崩溃。
        val hotp = TotpEntry(
            label = "h", issuer = null, secret = Base32.encode(SECRET),
            type = TotpType.HOTP, counter = 0, digits = 6, period = 0
        )
        assertEquals(0, TotpGenerator.remainingSeconds(hotp, atTimeMillis = 1_234_567_890_000L))
    }

    @Test
    fun `period 为 0 或负数时底层取模与取商均不崩`() {
        val t = 1_234_567_890_000L
        // 修复前：% 0 抛 ArithmeticException
        assertTrue(Totp.remainingSeconds(0, t) >= 1)
        assertTrue(Totp.remainingSeconds(-30, t) >= 1)
        // 修复前：/ 0 抛 ArithmeticException（备份导入带回非法 period 时同样会走到这里）
        Totp.counterAt(t, 0)
        Totp.counterAt(t, -30)
    }

    @Test
    fun `period 合法时 remainingSeconds 取值仍在 1 到 period 之间`() {
        val t = 1_234_567_890_000L
        val remain = Totp.remainingSeconds(30, t)
        assertTrue("期望 1..30，实际 $remain", remain in 1..30)
        // 与 RFC6238 的窗口切分一致：t=59s 落在 T=1 的窗口 [30,60) 内，距整窗结束还有 1 秒
        assertEquals(1, Totp.remainingSeconds(30, 59_000L))
        // t=30s 恰好是窗口起点，剩满窗 30 秒
        assertEquals(30, Totp.remainingSeconds(30, 30_000L))
    }

    @Test
    fun generator_end_to_end_base32_chain() {
        val b32 = Base32.encode(SECRET)

        val totp = TotpEntry(
            label = "t", issuer = null, secret = b32, type = TotpType.TOTP,
            algorithm = HashAlgorithm.SHA1, digits = 8, period = 30
        )
        assertEquals("94287082", TotpGenerator.generate(totp, atTimeMillis = 59_000L))

        val hotp = TotpEntry(label = "h", issuer = null, secret = b32, type = TotpType.HOTP, counter = 0, digits = 6)
        assertEquals("755224", TotpGenerator.generate(hotp)) // HOTP 与 atTimeMillis 无关

        val steam = TotpEntry(label = "s", issuer = null, secret = b32, type = TotpType.STEAM)
        val sc = TotpGenerator.generate(steam, atTimeMillis = 1_234_567_890_000L)
        assertEquals(5, sc.length)
        assertTrue(sc.all { it in STEAM_ALPHABET })
    }
}
