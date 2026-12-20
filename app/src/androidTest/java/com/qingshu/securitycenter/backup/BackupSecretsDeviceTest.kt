package com.qingshu.securitycenter.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * [BackupSecrets] 的设备侧验证——**JVM 单测无法覆盖这一层**。
 *
 * 为什么必须跑在设备上：密码经 [com.qingshu.securitycenter.data.local.KeystoreManager]
 * 走 Android Keystore（keystore2）派生/获取 AES 主密钥，JVM 与 Robolectric 没有该 Provider，
 * 「备份密码是否真的加密落盘」只能真机验证。
 *
 * 本测试同时锁定 security-crypto 迁移后的新格式性质：明文不落盘、按 configId 隔离、
 * 跨实例可解、篡改必失败、旧格式文件检测/清理。底层 AES-GCM 的往返与 IV 随机性由
 * `KeystoreManagerDeviceTest` 单独覆盖，这里聚焦 BackupSecrets 这一层的存储语义。
 */
@RunWith(AndroidJUnit4::class)
class BackupSecretsDeviceTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private companion object {
        const val PREFS_NAME = "qingshu_backup_secrets_v2"
        const val LEGACY_PREFS_NAME = "qingshu_backup_secrets"
        const val CONFIG_A = "cfg-github-1"
        const val CONFIG_B = "cfg-gitee-1"
    }

    private fun prefsFile(): File = File(context.dataDir, "shared_prefs/$PREFS_NAME.xml")

    private fun deleteAll() {
        context.deleteSharedPreferences(PREFS_NAME)
        context.deleteSharedPreferences(LEGACY_PREFS_NAME)
        prefsFile().delete()
        File(context.dataDir, "shared_prefs/$LEGACY_PREFS_NAME.xml").delete()
    }

    /** apply() 是异步落盘；等待文件真正写出，避免断言时序抖动。 */
    private fun awaitPrefsFile() {
        val file = prefsFile()
        val deadline = System.currentTimeMillis() + 3000
        while (!file.exists() && System.currentTimeMillis() < deadline) {
            Thread.sleep(20)
        }
        assertTrue("密码写入后存储文件应落盘：${file.path}", file.exists())
    }

    @Before
    fun setUp() = deleteAll()

    @After
    fun tearDown() = deleteAll()

    @Test
    fun saveThenGet_returnsSamePassword() {
        val secrets = BackupSecrets(context)
        val password = "青数-备份口令-🔐-0123456789".toCharArray()
        secrets.savePassword(CONFIG_A, password)
        val restored = secrets.getPassword(CONFIG_A)
        assertEquals("UTF-8 多字节密码经 AES/GCM 往返必须逐字符一致", password.toList(), restored?.toList())
    }

    @Test
    fun configsAreIsolated() {
        val secrets = BackupSecrets(context)
        secrets.savePassword(CONFIG_A, "pwd-a".toCharArray())
        secrets.savePassword(CONFIG_B, "pwd-b".toCharArray())
        assertEquals("pwd-a".toList(), secrets.getPassword(CONFIG_A)?.toList())
        assertEquals("pwd-b".toList(), secrets.getPassword(CONFIG_B)?.toList())
        assertNull("未保存过的 configId 应返回 null", secrets.getPassword("cfg-none"))
    }

    @Test
    fun valuePersistsAcrossInstances() {
        BackupSecrets(context).savePassword(CONFIG_A, "persisted".toCharArray())
        // 新实例（等价于进程重启）：必须能经 Keystore 解出同一密码
        assertEquals("persisted".toList(), BackupSecrets(context).getPassword(CONFIG_A)?.toList())
    }

    @Test
    fun clearPasswordRemovesOnlyThatConfig() {
        val secrets = BackupSecrets(context)
        secrets.savePassword(CONFIG_A, "keep-a".toCharArray())
        secrets.savePassword(CONFIG_B, "drop-b".toCharArray())
        secrets.clearPassword(CONFIG_B)
        assertNull(secrets.getPassword(CONFIG_B))
        assertEquals("keep-a".toList(), secrets.getPassword(CONFIG_A)?.toList())
    }

    @Test
    fun storedPasswordIsEncryptedOnDiskAndPlainTextNeverLandsThere() {
        val canary = "CANARY_青数_backup_0123456789"
        BackupSecrets(context).savePassword(CONFIG_A, canary.toCharArray())
        awaitPrefsFile()

        val raw = prefsFile().readText()
        assertFalse("落盘文件不得包含密码明文", raw.contains(canary))
        assertFalse("落盘文件不得包含明文片段", raw.contains("CANARY_青数"))
        assertTrue("落盘文件应含 configId 键（新格式）", raw.contains(CONFIG_A))
    }

    @Test
    fun containsDoesNotRequireDecryption() {
        val secrets = BackupSecrets(context)
        assertFalse(secrets.contains(CONFIG_A))
        secrets.savePassword(CONFIG_A, "pwd".toCharArray())
        assertTrue(secrets.contains(CONFIG_A))
    }

    @Test(expected = javax.crypto.AEADBadTagException::class)
    fun tamperedCiphertextFailsDecryption() {
        val secrets = BackupSecrets(context)
        secrets.savePassword(CONFIG_A, "will-be-tampered".toCharArray())
        awaitPrefsFile()
        // 直接改落盘密文末字节（GCM tag 区间），认证必须失败，而非返回错误明文
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cipher = prefs.getString(CONFIG_A, null)!!
        val raw = android.util.Base64.decode(cipher, android.util.Base64.NO_WRAP)
        raw[raw.lastIndex] = (raw[raw.lastIndex].toInt() xor 0x01).toByte()
        val tampered = android.util.Base64.encodeToString(raw, android.util.Base64.NO_WRAP)
        prefs.edit().putString(CONFIG_A, tampered).commit()
        secrets.getPassword(CONFIG_A) // 必须抛 AEADBadTagException
    }

    @Test
    fun legacyFileDetectionAndClear() {
        val secrets = BackupSecrets(context)
        assertFalse("无旧文件时 hasLegacyData 应为 false", secrets.hasLegacyData())
        // 造一个旧格式文件（只放一个哨兵条目，模拟旧库存在；不打开不解密）
        val legacy = File(context.dataDir, "shared_prefs/$LEGACY_PREFS_NAME.xml")
        legacy.writeText("<map><string name=\"__androidx_security_canary__\">old</string></map>")
        assertTrue("旧文件存在时 hasLegacyData 应为 true", secrets.hasLegacyData())
        secrets.clearLegacyData()
        assertFalse("清理后 hasLegacyData 应回到 false", secrets.hasLegacyData())
    }
}
