package com.qingshu.securitycenter.data.local

import android.util.Base64
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.charset.StandardCharsets

/**
 * [KeystoreManager] 的设备侧验证——**JVM 单测无法覆盖这一层**。
 *
 * 为什么必须跑在设备上：`KeyStore.getInstance("AndroidKeyStore")` 是 Android 的
 * Keystore 守护进程（keystore2）提供的 JCA Provider，Robolectric 没有它，
 * 纯 JVM 下 `KeyStore.getInstance("AndroidKeyStore")` 直接抛
 * `NoSuchProviderException`。因此依赖它的类（[DbPassphraseProvider]、局域网口令包裹）
 * 此前只能靠「留可注入接缝 + 单测替身」间接覆盖，**真实密钥的加解密路径一直是空白的**。
 *
 * 本测试补上这条空白，并刻意验证「错误方向」：AES-GCM 的认证标签必须让**被篡改的密文
 * 解密失败**，而不是安静地返回一段错误明文——后者会让数据库口令从「解不开」退化为
 * 「拿错口令去开库」，症状是 SQLCipher 报 `file is not a database`，极难定位。
 *
 * 注意：本测试**不删除、不重建** Keystore 条目（`validator_db_key` 与真实应用共用），
 * 只做加解密往返，因此不会破坏设备上已加密的 `totp.db` 口令。
 */
@RunWith(AndroidJUnit4::class)
class KeystoreManagerDeviceTest {

    private val plain = "青数-security-center-口令-🔐-${System.currentTimeMillis()}"
        .toByteArray(StandardCharsets.UTF_8)

    @Test
    fun encryptThenDecrypt_returnsOriginalBytes() {
        val cipherText = KeystoreManager.encrypt(plain)
        val restored = KeystoreManager.decrypt(cipherText)
        assertEquals(
            "UTF-8 多字节内容（含中文与 emoji）经 Keystore AES/GCM 往返必须逐字节一致",
            plain.toList(),
            restored.toList(),
        )
    }

    @Test
    fun encryptingTwice_producesDifferentCipherTextBothDecryptable() {
        val first = KeystoreManager.encrypt(plain)
        val second = KeystoreManager.encrypt(plain)
        // GCM 每次 init(ENCRYPT_MODE) 都会生成随机 IV 并前置在密文里 ⇒ 同一明文两次密文必不同。
        // 这条断言守的是「IV 真的随机」——若退化成固定 IV，GCM 会丧失语义安全性。
        assertNotEquals("两次加密同一明文不应得到相同密文（IV 必须随机）", first, second)
        assertEquals(plain.toList(), KeystoreManager.decrypt(first).toList())
        assertEquals(plain.toList(), KeystoreManager.decrypt(second).toList())
    }

    @Test
    fun tamperedCipherText_failsInsteadOfReturningWrongPlainText() {
        val combined = Base64.decode(KeystoreManager.encrypt(plain), Base64.NO_WRAP)
        // 翻转最后一个字节（落在 GCM tag 区间内），重编码后交给解密
        combined[combined.size - 1] = (combined[combined.size - 1].toInt() xor 0x01).toByte()
        val tampered = Base64.encodeToString(combined, Base64.NO_WRAP)
        try {
            val wrong = KeystoreManager.decrypt(tampered)
            fail(
                "被篡改的密文必须解密失败（GCM 认证标签校验），" +
                    "实际却返回了 ${wrong.size} 字节——空调包会掩盖数据损坏"
            )
        } catch (expected: Exception) {
            // 期望路径：AEADBadTagException / GeneralSecurityException
        }
    }

    @Test
    fun cipherTextDoesNotLeakPlainText() {
        val text = "LEAK_CANARY_青数"
        val b64 = KeystoreManager.encrypt(text.toByteArray(StandardCharsets.UTF_8))
        val decoded = String(Base64.decode(b64, Base64.NO_WRAP), StandardCharsets.ISO_8859_1)
        assertFalse("密文（含 IV 段）不得包含明文片段", decoded.contains("LEAK_CANARY"))
        assertFalse("密文不得包含明文的 UTF-8 中文片段", decoded.contains("青数"))
    }
}
