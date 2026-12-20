package com.qingshu.securitycenter.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.qingshu.securitycenter.data.local.db.TotpDatabase
import com.qingshu.securitycenter.data.repository.TotpRepository
import com.qingshu.securitycenter.totp.TotpEntry
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * secret 唯一索引 + OnConflictStrategy.IGNORE 的行为验证（v3 数据契约）。
 *
 * 用 in-memory Room（不含 SQLCipher——加密由 [com.qingshu.securitycenter.data.local.db.DbPassphraseProvider]
 * 在生产装配时接入，与 schema / 索引语义无关），聚焦验证：
 * 1. 重复插入同一 secret：只有第一次成功，其后返回 -1，库中始终 1 条；
 * 2. 备份恢复：应用层预判 + 数据库兜底双重去重，计数与库内行数一致；
 * 3. 不同 secret 互不影响。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TotpRepositoryDbTest {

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

    private fun entry(secret: String, label: String = "条目-$secret") =
        TotpEntry(label = label, issuer = null, secret = secret)

    @Test
    fun `重复插入同一secret只有第一次成功`() = runTest {
        val first = repo.addEntry(entry("JBSWY3DPEHPK3PXP"))
        assertNotEquals(-1L, first)
        // 手动添加此前无去重（P0-5 问题 2），现由唯一索引兜底
        assertEquals(-1L, repo.addEntry(entry("JBSWY3DPEHPK3PXP", "手动重复")))
        assertEquals(1, db.totpDao().getAll().size)
    }

    @Test
    fun `恢复导入同批重复与库内重复均不新增`() = runTest {
        repo.addEntry(entry("SECRET0001"))
        val added = repo.importEntries(
            listOf(
                entry("SECRET0001", "库内已存在"),
                entry("SECRET0002", "新增"),
                entry("SECRET0002", "同批重复")
            )
        )
        assertEquals(1, added)
        assertEquals(2, db.totpDao().getAll().size)
    }

    @Test
    fun `不同secret互不影响`() = runTest {
        assertNotEquals(-1L, repo.addEntry(entry("SECRETAAAAAA")))
        assertNotEquals(-1L, repo.addEntry(entry("SECRETBBBBBB")))
        assertEquals(2, db.totpDao().getAll().size)
    }

    @Test
    fun `重复插入返回负id`() = runTest {
        repo.addEntry(entry("SECRETCCCCC1"))
        assertTrue(repo.addEntry(entry("SECRETCCCCC1")) < 0)
    }
}
