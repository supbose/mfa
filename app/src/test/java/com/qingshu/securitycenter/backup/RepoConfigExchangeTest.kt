package com.qingshu.securitycenter.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.GeneralSecurityException
import org.json.JSONObject

/**
 * 备份仓库配置导出/信封编解码（RepoConfigExchange）往返测试：
 * - 明文导出是裸数组，能被现有 RepoImport 直接还原（兼容导入格式）；
 * - 加密导出是信封，正确口令可还原，错误口令抛 GeneralSecurityException；
 * - toInner 对裸数组原样返回，对明文信封取 payload。
 * 仅用 javax.crypto 标准 JCE，无需 Android Keystore，可在 JVM（Robolectric）下跑。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RepoConfigExchangeTest {

    private val entries = listOf(
        ExportEntry("github", "青数官方仓库", "qingshu/backup", "ghp_xxx", "main", "/qingshu-backup"),
        ExportEntry("gitee", "工作令牌", "me/work", "gitee_t", "dev", "/sub"),
    )

    private fun assertSameRepos(inner: String) {
        val r = RepoImport.parse(inner)
        assertEquals(2, r.repos.size)
        assertEquals("github", r.repos[0].provider)
        assertEquals("ghp_xxx", r.repos[0].token)
        assertEquals("gitee", r.repos[1].provider)
        assertEquals("dev", r.repos[1].branch)
        assertTrue(r.problems.isEmpty())
    }

    @Test
    fun `明文导出是裸数组且可被 RepoImport 还原`() {
        val text = RepoConfigExchange.export(entries, null)
        assertFalse(RepoConfigExchange.isEncryptedEnvelope(text))
        assertSameRepos(text)
    }

    @Test
    fun `加密导出为信封且正确口令可还原`() {
        val env = RepoConfigExchange.export(entries, "s3cret")
        assertTrue(RepoConfigExchange.isEncryptedEnvelope(env))
        val inner = RepoConfigExchange.decrypt(env, "s3cret")
        assertSameRepos(inner)
    }

    @Test
    fun `加密导出错误口令解密失败`() {
        val env = RepoConfigExchange.export(entries, "s3cret")
        assertThrows(GeneralSecurityException::class.java) {
            RepoConfigExchange.decrypt(env, "wrong")
        }
    }

    @Test
    fun `toInner 对裸数组原样返回`() {
        val raw = RepoConfigExchange.innerJson(entries)
        assertEquals(raw, RepoConfigExchange.toInner(raw))
    }

    @Test
    fun `toInner 对明文信封取 payload`() {
        val payload = RepoConfigExchange.innerJson(entries)
        val env = JSONObject().apply {
            put("format", REPO_EXPORT_FORMAT)
            put("encrypted", false)
            put("payload", payload)
        }.toString()
        assertEquals(payload, RepoConfigExchange.toInner(env))
    }
}
