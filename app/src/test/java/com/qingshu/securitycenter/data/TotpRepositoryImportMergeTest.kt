package com.qingshu.securitycenter.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.qingshu.securitycenter.data.local.db.TotpDatabase
import com.qingshu.securitycenter.data.repository.TotpRepository
import com.qingshu.securitycenter.totp.TotpEntry
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 恢复（导入）路径的合并语义边界。
 *
 * 与 [TotpRepositoryChangeNotifyTest]（触发侧）互补，这里锁定**消费侧**的行为：
 * 恢复是**只增不改**的合并——secret 与本机既有令牌相同的条目被唯一索引拦下、
 * 整条跳过，本机该条目的元数据（alias / icon / tag / pinned）保持本机值不变。
 *
 * 这与「删除不跨机传播」是同一套设计取向（云端是增量备份，不是权威副本）：
 * 本机令牌的身份（secret）与元数据归属本机，恢复不覆盖，避免用一份可能更旧的
 * 备份盖掉本机刚做的编辑。
 *
 * ⚠️ 由此带来的已知限制：**改名 / 换图标 / 改标签 / 置顶不会跨机传播**。
 * A 机改名后云端备份确实含新 alias，但 B 机若已有同一 secret 的令牌，
 * 恢复时该条目被跳过，B 机的旧 alias 保持不变——这是设计取舍，不是缺陷，
 * 若将来要改成「以云端为准覆盖元数据」，必须同时定义版本新旧判定并更新本测试。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TotpRepositoryImportMergeTest {

    private lateinit var db: TotpDatabase
    private lateinit var repo: TotpRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            TotpDatabase::class.java
        ).allowMainThreadQueries().build()
        repo = TotpRepository(db.totpDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `恢复同secret条目不覆盖本机元数据`() = runTest {
        // 本机条目：有自定义名与图标
        val id = repo.addEntry(
            TotpEntry(label = "本机", issuer = null, secret = "SAMEKEY01", alias = "本机别名", icon = "github")
        )

        // 备份内容：同 secret，但携带另一台设备的元数据
        val added = repo.importEntries(
            listOf(
                TotpEntry(label = "本机", issuer = null, secret = "SAMEKEY01", alias = "云端别名", icon = "gitee")
            )
        )

        // 未新增（secret 唯一索引拦下）
        assertEquals(0, added)
        // 本机元数据保持不变：恢复不覆盖
        val local = repo.entries.value.first { it.id == id }
        assertEquals("本机别名", local.alias)
        assertEquals("github", local.icon)
    }

    @Test
    fun `恢复新secret条目完整带上元数据`() = runTest {
        // 新机首次恢复：条目本机不存在 → 正常新增，且 alias/icon/tag/pinned 全部还原
        val added = repo.importEntries(
            listOf(
                TotpEntry(
                    label = "条目", issuer = null, secret = "NEWKEY001",
                    alias = "云端别名", icon = "github", tag = "工作", pinned = true,
                )
            )
        )
        assertEquals(1, added)
        val restored = repo.entries.value.single()
        assertEquals("云端别名", restored.alias)
        assertEquals("github", restored.icon)
        assertEquals("工作", restored.tag)
        assertEquals(true, restored.pinned)
    }
}
