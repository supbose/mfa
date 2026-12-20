package com.qingshu.securitycenter.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.qingshu.securitycenter.R

/**
 * 备份仓库导入 JSON 解析（RepoImport）：P0-2 点名的「宽容性设计」全用例——
 * 导入文件多为手工或第三方工具导出，格式不必严格；单条失败必须可跳过且给出原因。
 * android.util.Log 由 Robolectric 提供。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RepoImportTest {

    @Test
    fun `完整字段解析`() {
        val r = RepoImport.parse(
            """[{"name":"青数官方仓库","type":"github","repo":"qingshu/backup",
                "token":"ghp_xxx","branch":"dev","dir":"/sub"}]"""
        )
        val repo = r.repos.single()
        assertEquals("github", repo.provider)
        assertEquals("青数官方仓库", repo.name)
        assertEquals("qingshu/backup", repo.repo)
        assertEquals("ghp_xxx", repo.token)
        assertEquals("dev", repo.branch)
        assertEquals("/sub", repo.dir)
        assertTrue(r.problems.isEmpty())
    }

    @Test
    fun `缺省字段使用默认值`() {
        val r = RepoImport.parse("""[{"type":"gitee","repo":"a/b","token":"t"}]""")
        val repo = r.repos.single()
        assertEquals("gitee", repo.provider)
        assertEquals("", repo.name)
        assertEquals("main", repo.branch)
        assertEquals("/qingshu-backup", repo.dir)
    }

    @Test
    fun `服务商别名与大小写`() {
        val r = RepoImport.parse(
            """[{"type":"gh","repo":"a/b","token":"t1"},
                {"provider":"Gitee","repo":"a/c","token":"t2"},
                {"type":"OSChina","repo":"a/d","token":"t3"}]"""
        )
        assertEquals(
            listOf("github", "gitee", "gitee"),
            r.repos.map { it.provider },
        )
        assertTrue(r.problems.isEmpty())
    }

    @Test
    fun `行注释与块注释被剥离且字符串内的斜杠不受影响`() {
        val r = RepoImport.parse(
            """
            // 顶部说明注释
            [
              /* 块注释 {"type":"junk","repo":"x/y"} */
              {"type":"github","repo":"a/b","token":"ghp_a//b"}
            ]
            """.trimIndent()
        )
        val repo = r.repos.single()
        assertEquals("ghp_a//b", repo.token) // 令牌里的 // 不能被当注释剥掉
        assertTrue(r.problems.isEmpty())
    }

    @Test
    fun `单条问题跳过并逐条给原因`() {
        val r = RepoImport.parse(
            """[
                "不是对象",
                {"type":"gitlab","repo":"a/b","token":"t"},
                {"type":"github","repo":"owner-repo","token":"t"},
                {"type":"github","repo":"a/b"},
                {"type":"github","repo":"a/b","token":"ok"}
            ]"""
        )
        assertEquals(1, r.repos.size)
        assertEquals("ok", r.repos[0].token)
        assertEquals(4, r.problems.size)
        // problems 已词条化（i18n）：断言 resId 与参数，而非明文文案
        assertEquals(R.string.backup_import_item_not_obj_fmt, r.problems[0].resId)
        assertEquals(R.string.backup_import_bad_provider_fmt, r.problems[1].resId)
        assertEquals("gitlab", r.problems[1].args[1])
        assertEquals(R.string.backup_import_bad_repo_fmt, r.problems[2].resId)
        assertEquals(R.string.backup_import_no_token_fmt, r.problems[3].resId)
    }

    @Test(expected = RepoImport.ParseException::class)
    fun `空白文本抛ParseException`() {
        RepoImport.parse("   \n  ")
    }

    @Test(expected = RepoImport.ParseException::class)
    fun `非数组JSON抛ParseException`() {
        RepoImport.parse("""{"type":"github"}""")
    }
}
