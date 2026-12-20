package com.qingshu.securitycenter.backup

import com.qingshu.securitycenter.totp.HashAlgorithm
import com.qingshu.securitycenter.totp.TotpEntry
import com.qingshu.securitycenter.totp.TotpType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 备份载荷模型（BackupModels）：可移植快照的字段映射与 JSON 宽容解析——
 * P0-2：解析端「容忍缺字段，向前兼容旧备份」是恢复链路的关键契约。
 *
 * org.json 属 android.jar，由 Robolectric 提供真实现。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupModelsTest {

    private fun entry(
        type: TotpType = TotpType.TOTP,
        secret: String = "JBSWY3DPEHPK3PXP",
        issuer: String? = "青数",
        tag: String = "工作",
        counter: Long = 7,
        alias: String = "",
        icon: String = "",
    ) = TotpEntry(
        type = type, label = "entry", issuer = issuer, secret = secret,
        algorithm = HashAlgorithm.SHA256, digits = 8, period = 60,
        counter = counter, tag = tag, alias = alias, icon = icon,
    )

    @Test
    fun `实体与备份令牌互转字段完整`() {
        val roundTrip = entry().toBackupToken().toTotpEntry()!!
        val origin = entry()
        assertEquals(origin, roundTrip)
        // 设备私有字段由恢复侧重建，不进快照
        assertEquals(0L, roundTrip.id)
        assertEquals(0L, roundTrip.createdAt)
    }

    @Test
    fun `未知type或algorithm的令牌还原为null`() {
        // 未来版本 App 写入的新枚举值：跳过该条而非毁掉整份恢复（P2-8 容忍策略）
        assertNull(entry().toBackupToken().copy(type = "TOTP-NEW").toTotpEntry())
        assertNull(entry().toBackupToken().copy(algorithm = "SHAKE256").toTotpEntry())
    }

    @Test
    fun `载荷序列化再解析保持一致`() {
        val payload = BackupPayload(
            tokens = listOf(entry().toBackupToken(), entry(counter = 0).toBackupToken())
        )
        val parsed = parseBackupPayload(payload.toJson())
        assertEquals(payload, parsed)
    }

    @Test
    fun `解析容忍缺字段并使用默认值`() {
        // 模拟旧版本备份：仅 type/label/secret 三个字段
        val json = """{"format":1,"tokens":[{"type":"TOTP","label":"legacy","secret":"ABC"}]}"""
        val payload = parseBackupPayload(json)
        val token = payload.tokens.single()
        assertEquals("legacy", token.label)
        assertEquals("ABC", token.secret)
        assertNull(token.issuer)
        assertEquals("SHA1", token.algorithm)
        assertEquals(6, token.digits)
        assertEquals(30, token.period)
        assertEquals(0L, token.counter)
        assertEquals("", token.tag)
        // 旧备份无 pinned 字段 → 缺省未置顶
        assertEquals(false, token.pinned)
        // 旧备份无 alias 字段 → 缺省未改名
        assertEquals("", token.alias)
        // 旧备份无 icon 字段 → 缺省自动匹配
        assertEquals("", token.icon)
    }

    @Test
    fun `issuer与tag空白时缺省`() {
        val json = """{"tokens":[{"label":"x","secret":"ABC","issuer":" ","tag":""}]}"""
        val token = parseBackupPayload(json).tokens.single()
        assertNull(token.issuer)
        assertEquals("", token.tag)
    }

    @Test
    fun `空tokens与缺tokens不抛异常`() {
        assertEquals(0, parseBackupPayload("""{"format":1}""").tokens.size)
        assertEquals(0, parseBackupPayload("""{"tokens":[]}""").tokens.size)
        assertEquals(BACKUP_FORMAT_VERSION, parseBackupPayload("""{"tokens":[]}""").format)
    }

    @Test
    fun `issuer与tag空白不写入JSON`() {
        // 空白可选项不应出现在快照里（保持信封最小化，兼容旧解析端）；
        // BackupToken.toJson 为文件级私有，经 public 的 BackupPayload.toJson 间接断言
        val json = BackupPayload(tokens = listOf(entry(issuer = "", tag = "").toBackupToken())).toJson()
        assertTrue(!json.contains("issuer"))
        assertTrue(!json.contains("tag"))
    }

    @Test
    fun `非对象项被跳过`() {
        val json = """{"tokens":["oops",{"label":"x","secret":"ABC"}]}"""
        val tokens = parseBackupPayload(json).tokens
        assertEquals(1, tokens.size)
        assertEquals("x", tokens[0].label)
    }

    @Test
    fun `置顶标记经对象映射与JSON往返均保留`() {
        val pinnedEntry = entry().copy(pinned = true)
        // 对象映射：TotpEntry ↔ BackupToken
        assertEquals(true, pinnedEntry.toBackupToken().toTotpEntry()!!.pinned)
        // JSON 往返：置顶才写出该字段
        val payload = BackupPayload(tokens = listOf(pinnedEntry.toBackupToken()))
        assertTrue(payload.toJson().contains("\"pinned\":true"))
        assertEquals(true, parseBackupPayload(payload.toJson()).tokens.single().pinned)
    }

    @Test
    fun `未置顶不写入JSON`() {
        // 未置顶是绝大多数情况，省略字段可让旧解析端自然回退到 false
        val json = BackupPayload(tokens = listOf(entry().toBackupToken())).toJson()
        assertTrue(!json.contains("pinned"))
    }

    @Test
    fun `自定义显示名经对象映射与JSON往返均保留`() {
        val renamed = entry(alias = "supbose账号")
        // 对象映射：TotpEntry ↔ BackupToken
        assertEquals("supbose账号", renamed.toBackupToken().toTotpEntry()!!.alias)
        // JSON 往返：改名才写出该字段
        val payload = BackupPayload(tokens = listOf(renamed.toBackupToken()))
        assertTrue(payload.toJson().contains("\"alias\":\"supbose账号\""))
        assertEquals("supbose账号", parseBackupPayload(payload.toJson()).tokens.single().alias)
    }

    @Test
    fun `未改名不写入JSON`() {
        // 未改名是绝大多数情况，省略字段可让旧解析端自然回退到空串
        val json = BackupPayload(tokens = listOf(entry().toBackupToken())).toJson()
        assertTrue(!json.contains("alias"))
    }

    @Test
    fun `头像图标key经对象映射与JSON往返均保留`() {
        val withIcon = entry(icon = "github")
        // 对象映射：TotpEntry ↔ BackupToken
        assertEquals("github", withIcon.toBackupToken().toTotpEntry()!!.icon)
        // JSON 往返：设了图标才写出该字段
        val payload = BackupPayload(tokens = listOf(withIcon.toBackupToken()))
        assertTrue(payload.toJson().contains("\"icon\":\"github\""))
        assertEquals("github", parseBackupPayload(payload.toJson()).tokens.single().icon)
    }

    @Test
    fun `自动匹配模式不写入icon字段`() {
        // 自动匹配是绝大多数情况，省略字段可让旧解析端自然回退到空串
        val json = BackupPayload(tokens = listOf(entry().toBackupToken())).toJson()
        assertTrue(!json.contains("icon"))
    }
}
