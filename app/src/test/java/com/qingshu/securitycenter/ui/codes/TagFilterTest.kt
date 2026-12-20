package com.qingshu.securitycenter.ui.codes

import com.qingshu.securitycenter.totp.TotpEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 标签筛选的三条派生规则（见 [aggregateTags] / [resolveActiveTag] / [filterEntries]）。
 *
 * 之所以要这层测试：筛选行是纯 UI，模拟器上受软键盘顶起影响很难自动化走查
 * （点击坐标会失效），逻辑抽成纯函数后就能在 JVM 上直接锁住行为。
 * 只测规则本身，不测 Compose 渲染。
 */
class TagFilterTest {

    private val defaultTag = "未定义标签"

    private fun entry(
        id: Long, label: String, tag: String = "", issuer: String? = null, alias: String = ""
    ) = TotpEntry(id = id, label = label, issuer = issuer, secret = "SECRET_$id", tag = tag, alias = alias)

    private val entries = listOf(
        entry(1, "GitHub", tag = "工作"),
        entry(2, "Gitee", tag = "工作"),
        entry(3, "Steam", tag = "生活"),
        entry(4, "Backup"),                       // 未设置标签
        entry(5, "Blank", tag = "   "),           // 全空白也视为未设置
        entry(6, "Mail", tag = " 工作 ")          // 首尾空格应被 trim 后归一
    )

    // ---------- 聚合 ----------

    @Test
    fun `聚合按标签计数且未设置标签归入默认分组`() {
        // 比成 Map：只锁分组与计数，顺序由「排序稳定」那条用例单独覆盖
        assertEquals(
            mapOf("工作" to 3, "生活" to 1, defaultTag to 2),
            aggregateTags(entries, defaultTag).toMap()
        )
    }

    @Test
    fun `聚合结果按标签名排序与输入顺序无关`() {
        val reversed = entries.reversed()
        assertEquals(
            aggregateTags(entries, defaultTag),
            aggregateTags(reversed, defaultTag)
        )
    }

    @Test
    fun `空列表聚合结果为空`() {
        assertEquals(emptyList<Pair<String, Int>>(), aggregateTags(emptyList(), defaultTag))
    }

    @Test
    fun `只有一种标签时聚合结果只有一个条目`() {
        // 对应 UI 上的判断：种类 < 2 时不显示筛选行
        assertEquals(1, aggregateTags(listOf(entry(1, "a"), entry(2, "b")), defaultTag).size)
    }

    // ---------- 选中标签回落 ----------

    @Test
    fun `选中的标签仍存在则保留`() {
        val tags = aggregateTags(entries, defaultTag)
        assertEquals("生活", resolveActiveTag("生活", tags))
    }

    @Test
    fun `选中的标签已不存在则回落到全部`() {
        val tags = aggregateTags(entries, defaultTag)
        assertNull(resolveActiveTag("已删除的标签", tags))
    }

    @Test
    fun `未选中任何标签时保持全部`() {
        val tags = aggregateTags(entries, defaultTag)
        assertNull(resolveActiveTag(null, tags))
    }

    @Test
    fun `标签清单为空时选中值必然回落`() {
        assertNull(resolveActiveTag("任何", emptyList()))
    }

    // ---------- 过滤 ----------

    @Test
    fun `不限制标签且无搜索词时返回全部`() {
        assertEquals(entries.size, filterEntries(entries, "", null, defaultTag).size)
    }

    @Test
    fun `指定标签只保留该标签的条目`() {
        val result = filterEntries(entries, "", "生活", defaultTag)
        assertEquals(listOf(3L), result.map { it.id })
    }

    @Test
    fun `选中默认标签分组时只保留未设置标签的条目`() {
        val result = filterEntries(entries, "", defaultTag, defaultTag)
        assertEquals(listOf(4L, 5L), result.map { it.id })
    }

    @Test
    fun `搜索与标签是与关系`() {
        // 用 "Hub" 而非 "Git"：Gitee 也含 "Git" 子串（G-i-t-e-e），会掩盖「与」关系的断言
        val result = filterEntries(entries, "Hub", "工作", defaultTag)
        assertEquals(listOf(1L), result.map { it.id })
        // 同样的搜索词在「生活」标签下应无命中
        assertEquals(emptyList<Long>(), filterEntries(entries, "Hub", "生活", defaultTag).map { it.id })
    }

    @Test
    fun `搜索命中label与issuer且忽略大小写`() {
        val withIssuer = listOf(entry(1, "account", issuer = "Example"))
        assertEquals(listOf(1L), filterEntries(withIssuer, "example", null, defaultTag).map { it.id })
        assertEquals(listOf(1L), filterEntries(withIssuer, "ACCOUNT", null, defaultTag).map { it.id })
    }

    @Test
    fun `搜索命中别名且忽略大小写`() {
        // 改名后凭新名字也能找到：label/issuer 都与搜索词无关，只有 alias 命中
        val renamed = listOf(
            entry(1, "github", issuer = "github", alias = "supbose账号"),
            entry(2, "gitee", issuer = "gitee")
        )
        assertEquals(listOf(1L), filterEntries(renamed, "supbose", null, defaultTag).map { it.id })
        assertEquals(listOf(1L), filterEntries(renamed, "SUPBOSE", null, defaultTag).map { it.id })
        assertEquals(listOf(2L), filterEntries(renamed, "gitee", null, defaultTag).map { it.id })
    }

    @Test
    fun `未设置标签的条目可用默认标签名被搜到`() {
        // 卡片上显示的是「未定义标签」，搜索它应该能找到这些条目
        val result = filterEntries(entries, defaultTag, null, defaultTag)
        assertEquals(listOf(4L, 5L), result.map { it.id })
    }

    @Test
    fun `筛选保持原有顺序不影响置顶排序`() {
        // 排序由 DAO 的 ORDER BY 承担，筛选只做 filter —— 这里锁住「顺序不被篡改」
        val result = filterEntries(entries, "", "工作", defaultTag)
        assertEquals(listOf(1L, 2L, 6L), result.map { it.id })
    }
}
