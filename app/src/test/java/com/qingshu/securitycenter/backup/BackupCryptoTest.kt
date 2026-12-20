package com.qingshu.securitycenter.backup

import javax.crypto.AEADBadTagException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 备份信封加解密（BackupCrypto）行为验证——P0-2：备份链路是「丢数据 = 用户永久失去全部
 * 2FA 令牌」的最高风险路径，必须有回归保障。
 *
 * 依赖 android.util.Base64（信封字段编码），以 Robolectric 提供真实现。
 * PBKDF2 210_000 次迭代在本机 JVM 单次派生数百毫秒，用例按「最少派生次数」设计。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupCryptoTest {

    @Test
    fun `加密后可解密还原`() = runBlocking {
        val plain = """{"format":1,"tokens":[{"label":"青数","secret":"JBSWY3DPEHPK3PXP"}]}"""
        val env = BackupCrypto.encrypt(plain, "correct horse".toCharArray())

        assertEquals(plain, BackupCrypto.decrypt(env, "correct horse".toCharArray()))
    }

    @Test
    fun `空串与多字节字符往返一致`() = runBlocking {
        for (plain in listOf("", "中文标签🎉", "a\nb\tc")) {
            val env = BackupCrypto.encrypt(plain, "pw".toCharArray())
            assertEquals(plain, BackupCrypto.decrypt(env, "pw".toCharArray()))
        }
    }

    @Test
    fun `错误密码抛AEADBadTagException`() = runBlocking {
        val env = BackupCrypto.encrypt("secret", "right".toCharArray())
        val e = runCatching { BackupCrypto.decrypt(env, "wrong".toCharArray()) }
        assertTrue(e.exceptionOrNull() is AEADBadTagException)
    }

    @Test
    fun `篡改密文后解密失败`() = runBlocking {
        val env = BackupCrypto.encrypt("secret", "pw".toCharArray())
        val parsed = parseBackupEnvelope(env)
        // 直接改 base64 尾字符会破坏 padding 结构，须解码后翻转 tag 尾字节再编码，
        // 保证改动落在合法 base64 上，从而精确命中 AEAD 校验失败路径
        val ctBytes = android.util.Base64.decode(parsed.ct, android.util.Base64.NO_WRAP)
        ctBytes[ctBytes.size - 1] = (ctBytes[ctBytes.size - 1].toInt() xor 0x01).toByte()
        val tampered = parsed.copy(
            ct = android.util.Base64.encodeToString(ctBytes, android.util.Base64.NO_WRAP)
        )
        val e = runCatching { BackupCrypto.decrypt(tampered.toJson(), "pw".toCharArray()) }
        assertTrue(e.exceptionOrNull() is AEADBadTagException)
    }

    @Test
    fun `同一明文两次加密得到不同信封`() = runBlocking {
        // salt/iv 随机：确认没有确定性弱化（同密码同明文密文应不同）
        val e1 = BackupCrypto.encrypt("same", "pw".toCharArray())
        val e2 = BackupCrypto.encrypt("same", "pw".toCharArray())
        assertNotEquals(e1, e2)
        assertEquals("same", BackupCrypto.decrypt(e1, "pw".toCharArray()))
        assertEquals("same", BackupCrypto.decrypt(e2, "pw".toCharArray()))
    }

    @Test
    fun `信封版本未知时拒绝解密`() = runBlocking {
        // v > 1 属于更新版本 App 的格式：旧 App 显式报错，绝不静默解出乱码（P2-8）
        val env = BackupCrypto.encrypt("secret", "pw".toCharArray())
        val future = parseBackupEnvelope(env).copy(v = 2).toJson()
        val e = runCatching { BackupCrypto.decrypt(future, "pw".toCharArray()) }
        assertTrue(e.exceptionOrNull() is BackupFormatException)
    }

    @Test
    fun `kdf未知时拒绝解密`() = runBlocking {
        val env = BackupCrypto.encrypt("secret", "pw".toCharArray())
        val tampered = parseBackupEnvelope(env).copy(kdf = "ARGON2ID").toJson()
        val e = runCatching { BackupCrypto.decrypt(tampered, "pw".toCharArray()) }
        assertTrue(e.exceptionOrNull() is BackupFormatException)
    }
}
