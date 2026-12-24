package com.qingshu.securitycenter.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.qingshu.securitycenter.data.local.db.TotpDatabase
import com.qingshu.securitycenter.data.repository.TotpRepository
import com.qingshu.securitycenter.totp.TotpEntry
import com.qingshu.securitycenter.totp.TotpType
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 「动了数据库就通知」的行为契约（云备份自动同步的触发源）。
 *
 * 云备份的防抖同步由 [TotpRepository.onDataChanged] 驱动：只要令牌数据真正发生变化，
 * 就必须通知上层去排一次备份任务，否则换机恢复会拿到旧数据。
 *
 * 本测试锁住两件事：
 * 1. **覆盖面**：增 / 删 / 改标签 / 改名 / 换图标 / 置顶 / HOTP 计数器前进，全部要通知；
 * 2. **不打扰**：值没真变（重复赋同值）不通知——否则「打开编辑页什么都没改」
 *    也会产出一份云端备份，浪费流量还污染备份历史。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TotpRepositoryChangeNotifyTest {

    private lateinit var db: TotpDatabase
    private lateinit var repo: TotpRepository
    private var notifyCount = 0

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            TotpDatabase::class.java
        ).allowMainThreadQueries().build()
        repo = TotpRepository(db.totpDao())
        notifyCount = 0
        repo.onDataChanged = { notifyCount++ }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun entry(secret: String = "SECRETAAA1", label: String = "条目") =
        TotpEntry(label = label, issuer = null, secret = secret)

    @Test
    fun `添加令牌触发一次通知`() = runTest {
        repo.addEntry(entry())
        assertEquals(1, notifyCount)
    }

    @Test
    fun `删除令牌触发一次通知`() = runTest {
        val id = repo.addEntry(entry())
        val before = notifyCount
        repo.removeEntry(id)
        assertEquals(before + 1, notifyCount)
    }

    @Test
    fun `删除不存在的令牌不触发通知`() = runTest {
        repo.removeEntry(999L)
        assertEquals(0, notifyCount)
    }

    @Test
    fun `改名触发通知且值相同时不触发`() = runTest {
        val id = repo.addEntry(entry())
        val before = notifyCount

        repo.updateAlias(id, "我的银行")
        assertEquals(before + 1, notifyCount)
        assertEquals("我的银行", repo.entries.value.first { it.id == id }.alias)

        // 重复赋同一个别名：数据未变 → 不通知
        repo.updateAlias(id, "我的银行")
        assertEquals(before + 1, notifyCount)
    }

    @Test
    fun `改图标触发通知且值相同时不触发`() = runTest {
        val id = repo.addEntry(entry())
        val before = notifyCount

        repo.updateIcon(id, "github")
        assertEquals(before + 1, notifyCount)
        assertEquals("github", repo.entries.value.first { it.id == id }.icon)

        repo.updateIcon(id, "github")
        assertEquals(before + 1, notifyCount)
    }

    @Test
    fun `改标签触发通知且值相同时不触发`() = runTest {
        val id = repo.addEntry(entry())
        val before = notifyCount

        repo.updateTag(id, "工作")
        assertEquals(before + 1, notifyCount)
        assertEquals("工作", repo.entries.value.first { it.id == id }.tag)

        repo.updateTag(id, "工作")
        assertEquals(before + 1, notifyCount)
    }

    @Test
    fun `置顶触发通知且值相同时不触发`() = runTest {
        val id = repo.addEntry(entry())
        val before = notifyCount

        repo.updatePinned(id, true)
        assertEquals(before + 1, notifyCount)
        assertEquals(true, repo.entries.value.first { it.id == id }.pinned)

        repo.updatePinned(id, true)
        assertEquals(before + 1, notifyCount)
    }

    @Test
    fun `HOTP计数器前进触发通知因为计数器进备份载荷`() = runTest {
        val hotp = TotpEntry(
            type = TotpType.HOTP, label = "事件码", issuer = null,
            secret = "SECRETHOTP", period = 0,
        )
        val id = repo.addEntry(hotp)
        val before = notifyCount

        // counter 是 BackupToken 的字段：跨机恢复时若计数器回退，
        // 服务端会把「已用过」的码判为重放而拒绝，故计数器前进必须同步。
        repo.consumeHotp(repo.entries.value.first { it.id == id })
        assertEquals(before + 1, notifyCount)
        assertEquals(1L, repo.entries.value.first { it.id == id }.counter)
    }

    @Test
    fun `普通TOTP出码不触发通知因为不改数据库`() = runTest {
        val id = repo.addEntry(entry())
        val before = notifyCount

        repo.consumeHotp(repo.entries.value.first { it.id == id })
        assertEquals(before, notifyCount)
    }

    @Test
    fun `批量恢复导入触发通知`() = runTest {
        val added = repo.importEntries(listOf(entry("SECRETB001"), entry("SECRETB002")))
        assertEquals(2, added)
        assertEquals(1, notifyCount)
    }

    @Test
    fun `批量恢复无新增时不触发通知`() = runTest {
        repo.importEntries(listOf(entry("SECRETC001")))
        val before = notifyCount

        // 全部与库中重复（secret 唯一索引拦截）→ 库中数据未变
        val added = repo.importEntries(listOf(entry("SECRETC001")))
        assertEquals(0, added)
        assertEquals(before, notifyCount)
    }
}
