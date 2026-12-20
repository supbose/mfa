package com.qingshu.securitycenter.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.qingshu.securitycenter.data.local.db.TotpDatabase
import com.qingshu.securitycenter.totp.HashAlgorithm
import com.qingshu.securitycenter.totp.TotpEntry
import com.qingshu.securitycenter.totp.TotpType
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Room 迁移链全量验证（v1 → v2 → v3 → v4 → v5 → v6）。
 *
 * 项目未导出 schema JSON（exportSchema=false），无法用 MigrationTestHelper；
 * 这里按考古确认的 v1 实体定义（引入 Room 时点的 [TotpEntry]，不含 tag 列）手工建库，
 * 再经真实的 Room.databaseBuilder + addMigrations 打开——迁移产物若与当前实体 schema
 * 不符，Room 打开时即抛「Migration didn't properly handle totp」，天然强校验。
 * 不接 SQLCipher（native 库），加密与迁移语义无关，与 TotpRepositoryDbTest 同口径。
 *
 * 覆盖：
 * 1. v1 → v6 全链路：补 tag / alias / icon 列（默认空串）+ 补 pinned 列（默认 0）
 *    + 清重复 secret（保留 MIN(id)）+ 唯一索引生效；
 * 2. v2 → v6 直达：tag 既有值不丢失，pinned 默认未置顶，alias / icon 默认空串；
 * 3. v3 → v6 直达：pinned 可写，且立即改变列表排序（置顶最前，组内按 id）；
 * 4. v4 → v6 直达：alias 默认空串、可直接写入改名，tag / pinned 既有值不丢失；
 * 5. v5 → v6 直达：icon 默认空串、可直接写入图标 key，既有值全保留。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomMigrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var dbName: String
    private lateinit var db: TotpDatabase

    @Before
    fun setUp() {
        dbName = "migration_test.db"
        context.deleteDatabase(dbName)
    }

    @After
    fun tearDown() {
        if (::db.isInitialized) db.close()
        context.deleteDatabase(dbName)
    }

    /** v1 时点（git a4676d4）Room 生成的建表语句：当前实体列集去掉 tag，无任何索引。 */
    private fun createV1Table(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `totp` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`type` TEXT NOT NULL, " +
                "`label` TEXT NOT NULL, " +
                "`issuer` TEXT, " +
                "`secret` TEXT NOT NULL, " +
                "`algorithm` TEXT NOT NULL, " +
                "`digits` INTEGER NOT NULL, " +
                "`period` INTEGER NOT NULL, " +
                "`counter` INTEGER NOT NULL, " +
                "`created_at` INTEGER NOT NULL)"
        )
    }

    private fun SQLiteDatabase.insertV1(
        id: Long, label: String, issuer: String?, secret: String,
        algorithm: String, digits: Int, period: Int, counter: Long, createdAt: Long,
    ) {
        execSQL(
            "INSERT INTO totp (id, type, label, issuer, secret, algorithm, digits, period, counter, created_at) " +
                "VALUES (?, 'TOTP', ?, ?, ?, ?, ?, ?, ?, ?)",
            arrayOf<Any?>(id, label, issuer, secret, algorithm, digits, period, counter, createdAt)
        )
    }

    /** 构造 v1 库：4 行数据，其中 id=2 与 id=4 的 secret 重复（历史遗留场景）。 */
    private fun buildV1(name: String) {
        val raw = context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null)
        createV1Table(raw)
        raw.insertV1(1, "Alpha", null, "SECRET_A", "SHA1", 6, 30, 0, 100)
        raw.insertV1(2, "Beta", null, "SECRET_B", "SHA1", 6, 30, 0, 200)
        raw.insertV1(3, "Gamma", "IssG", "SECRET_C", "SHA256", 8, 60, 5, 300)
        raw.insertV1(4, "Delta", null, "SECRET_B", "SHA1", 6, 30, 0, 400)
        raw.version = 1
        raw.close()
    }

    /** 构造 v2 库：v1 + tag 列（迁移 1→2 同款 ALTER），tag 已有用户数据。 */
    private fun buildV2(name: String) {
        val raw = context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null)
        createV1Table(raw)
        raw.execSQL("ALTER TABLE totp ADD COLUMN tag TEXT NOT NULL DEFAULT ''")
        listOf(
            arrayOf<Any?>(1, "Alpha", null, "SECRET_A", "SHA1", 6, 30, 0, 100, ""),
            arrayOf<Any?>(2, "Beta", null, "SECRET_B", "SHA1", 6, 30, 0, 200, "工作"),
            arrayOf<Any?>(3, "Gamma", "IssG", "SECRET_C", "SHA256", 8, 60, 5, 300, ""),
            arrayOf<Any?>(4, "Delta", null, "SECRET_B", "SHA1", 6, 30, 0, 400, "生活"),
        ).forEach { row ->
            raw.execSQL(
                "INSERT INTO totp (id, type, label, issuer, secret, algorithm, digits, period, counter, created_at, tag) " +
                    "VALUES (?, 'TOTP', ?, ?, ?, ?, ?, ?, ?, ?, ?)", row
            )
        }
        raw.version = 2
        raw.close()
    }

    /** 构造 v3 库：v1 表 + tag 列 + secret 唯一索引（= 迁移 2→3 的产物），version=3。 */
    private fun buildV3(name: String) {
        val raw = context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null)
        createV1Table(raw)
        raw.execSQL("ALTER TABLE totp ADD COLUMN tag TEXT NOT NULL DEFAULT ''")
        raw.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_totp_secret ON totp(secret)")
        listOf(
            arrayOf<Any?>(1, "Alpha", null, "SECRET_A", "SHA1", 6, 30, 0, 100, ""),
            arrayOf<Any?>(2, "Beta", null, "SECRET_B", "SHA1", 6, 30, 0, 200, "工作"),
            arrayOf<Any?>(3, "Gamma", "IssG", "SECRET_C", "SHA256", 8, 60, 5, 300, ""),
        ).forEach { row ->
            raw.execSQL(
                "INSERT INTO totp (id, type, label, issuer, secret, algorithm, digits, period, counter, created_at, tag) " +
                    "VALUES (?, 'TOTP', ?, ?, ?, ?, ?, ?, ?, ?, ?)", row
            )
        }
        raw.version = 3
        raw.close()
    }

    /** 构造 v4 库：v3 表 + pinned 列（= 迁移 3→4 的产物），version=4。 */
    private fun buildV4(name: String) {
        val raw = context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null)
        createV1Table(raw)
        raw.execSQL("ALTER TABLE totp ADD COLUMN tag TEXT NOT NULL DEFAULT ''")
        raw.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_totp_secret ON totp(secret)")
        raw.execSQL("ALTER TABLE totp ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0")
        listOf(
            arrayOf<Any?>(1, "Alpha", null, "SECRET_A", "SHA1", 6, 30, 0, 100, "工作", 1),
            arrayOf<Any?>(2, "Beta", "IssB", "SECRET_B", "SHA1", 6, 30, 0, 200, "", 0),
        ).forEach { row ->
            raw.execSQL(
                "INSERT INTO totp (id, type, label, issuer, secret, algorithm, digits, period, counter, created_at, tag, pinned) " +
                    "VALUES (?, 'TOTP', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", row
            )
        }
        raw.version = 4
        raw.close()
    }

    /** 构造 v5 库：v4 表 + alias 列（= 迁移 4→5 的产物），version=5。 */
    private fun buildV5(name: String) {
        val raw = context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null)
        createV1Table(raw)
        raw.execSQL("ALTER TABLE totp ADD COLUMN tag TEXT NOT NULL DEFAULT ''")
        raw.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_totp_secret ON totp(secret)")
        raw.execSQL("ALTER TABLE totp ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0")
        raw.execSQL("ALTER TABLE totp ADD COLUMN alias TEXT NOT NULL DEFAULT ''")
        listOf(
            arrayOf<Any?>(1, "Alpha", null, "SECRET_A", "SHA1", 6, 30, 0, 100, "工作", 1, "别名甲"),
            arrayOf<Any?>(2, "Beta", "IssB", "SECRET_B", "SHA1", 6, 30, 0, 200, "", 0, ""),
        ).forEach { row ->
            raw.execSQL(
                "INSERT INTO totp (id, type, label, issuer, secret, algorithm, digits, period, counter, created_at, tag, pinned, alias) " +
                    "VALUES (?, 'TOTP', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", row
            )
        }
        raw.version = 5
        raw.close()
    }

    private fun openRoom(): TotpDatabase =
        Room.databaseBuilder(context, TotpDatabase::class.java, dbName)
            .addMigrations(
                TotpDatabase.MIGRATION_1_2,
                TotpDatabase.MIGRATION_2_3,
                TotpDatabase.MIGRATION_3_4,
                TotpDatabase.MIGRATION_4_5,
                TotpDatabase.MIGRATION_5_6,
            )
            .allowMainThreadQueries()
            .build()

    @Test
    fun `v1迁移到v4补tag与pinned清重复并保留最早一条`() = runTest {
        buildV1(dbName)
        db = openRoom()
        val all = db.totpDao().getAll()
        // 重复的 SECRET_B 只剩最早入库的 id=2（Beta），id=4（Delta）被清
        assertEquals(listOf(1L, 2L, 3L), all.map { it.id })
        assertEquals(listOf("SECRET_A", "SECRET_B", "SECRET_C"), all.map { it.secret })
        // 迁移 1→2 补的 tag 列默认空串；迁移 3→4 补的 pinned 列默认未置顶
        assertEquals(listOf("", "", ""), all.map { it.tag })
        assertEquals(listOf(false, false, false), all.map { it.pinned })
        // 迁移 4→5 补的 alias 列默认空串（未改名）
        assertEquals(listOf("", "", ""), all.map { it.alias })
        // 迁移 5→6 补的 icon 列默认空串（自动匹配模式）
        assertEquals(listOf("", "", ""), all.map { it.icon })
        // 枚举与既有字段经迁移后仍正确解析
        val gamma = all.first { it.id == 3L }
        assertEquals(TotpType.TOTP, gamma.type)
        assertEquals(HashAlgorithm.SHA256, gamma.algorithm)
        assertEquals(8, gamma.digits)
        assertEquals(60, gamma.period)
        assertEquals(5L, gamma.counter)
        assertEquals("IssG", gamma.issuer)
    }

    @Test
    fun `v1迁移后唯一索引兜底生效`() = runTest {
        buildV1(dbName)
        db = openRoom()
        // v3 的 secret 唯一索引：迁移产物被重复插入拒绝，返回 -1
        assertEquals(-1L, db.totpDao().insert(TotpEntry(label = "重复", issuer = null, secret = "SECRET_A")))
        // tag 列真实可用
        assertEquals(1, db.totpDao().updateTag(1L, "新标签"))
        assertEquals("新标签", db.totpDao().getById(1L)?.tag)
    }

    @Test
    fun `v2迁移到v4既有tag值不丢失`() = runTest {
        buildV2(dbName)
        db = openRoom()
        val all = db.totpDao().getAll()
        assertEquals(listOf(1L, 2L, 3L), all.map { it.id })
        // v2 数据的 tag 原样保留（Delta 连同其「生活」标签一起被清）
        assertEquals("", all.first { it.id == 1L }.tag)
        assertEquals("工作", all.first { it.id == 2L }.tag)
        // 补的 pinned 列在旧数据上默认未置顶
        assertEquals(listOf(false, false, false), all.map { it.pinned })
    }

    @Test
    fun `v3迁移到v4补pinned列可直接写入并改变排序`() = runTest {
        buildV3(dbName)
        db = openRoom()
        val before = db.totpDao().getAll()
        // 老库原有的三条一条不丢，pinned 默认未置顶，tag 原样保留
        assertEquals(listOf(1L, 2L, 3L), before.map { it.id })
        assertEquals(listOf(false, false, false), before.map { it.pinned })
        assertEquals("工作", before.first { it.id == 2L }.tag)

        // pinned 列真实可写，且立即改变 getAll 的排序：置顶项提到最前，组内仍按 id
        assertEquals(1, db.totpDao().updatePinned(2L, true))
        assertEquals(listOf(2L, 1L, 3L), db.totpDao().getAll().map { it.id })
        // 取消置顶后回到纯添加顺序
        assertEquals(1, db.totpDao().updatePinned(2L, false))
        assertEquals(listOf(1L, 2L, 3L), db.totpDao().getAll().map { it.id })
    }

    @Test
    fun `v4迁移到v5补alias列可直接写入改名且既有值不丢失`() = runTest {
        buildV4(dbName)
        db = openRoom()
        val before = db.totpDao().getAll()
        // 老库两条一条不丢：tag / pinned 既有值原样保留，alias 默认空串
        assertEquals(listOf(1L, 2L), before.map { it.id })
        assertEquals("工作", before.first { it.id == 1L }.tag)
        assertEquals(true, before.first { it.id == 1L }.pinned)
        assertEquals(listOf("", ""), before.map { it.alias })

        // alias 列真实可写，改名后各行独立、不影响其它字段
        assertEquals(1, db.totpDao().updateAlias(2L, "supbose账号"))
        val after = db.totpDao().getAll()
        assertEquals("", after.first { it.id == 1L }.alias)
        assertEquals("supbose账号", after.first { it.id == 2L }.alias)
        assertEquals("IssB", after.first { it.id == 2L }.issuer)
        assertEquals("工作", after.first { it.id == 1L }.tag)
    }

    @Test
    fun `v5迁移到v6补icon列可直接写入图标且既有值不丢失`() = runTest {
        buildV5(dbName)
        db = openRoom()
        val before = db.totpDao().getAll()
        // 老库两条一条不丢：tag / pinned / alias 既有值原样保留，icon 默认空串（自动匹配）
        assertEquals(listOf(1L, 2L), before.map { it.id })
        assertEquals("工作", before.first { it.id == 1L }.tag)
        assertEquals(true, before.first { it.id == 1L }.pinned)
        assertEquals("别名甲", before.first { it.id == 1L }.alias)
        assertEquals(listOf("", ""), before.map { it.icon })

        // icon 列真实可写，各行独立、不影响其它字段
        assertEquals(1, db.totpDao().updateIcon(2L, "github"))
        val after = db.totpDao().getAll()
        assertEquals("", after.first { it.id == 1L }.icon)
        assertEquals("github", after.first { it.id == 2L }.icon)
        assertEquals("IssB", after.first { it.id == 2L }.issuer)
        assertEquals("工作", after.first { it.id == 1L }.tag)
        assertEquals("别名甲", after.first { it.id == 1L }.alias)
    }

    @Test
    fun `v4全新建库走默认路径不走迁移`() = runTest {
        // 无任何旧库：Room 直接按 version=6 建表（覆盖 create() 的常规路径不踩迁移）
        db = openRoom()
        assertNotEquals(-1L, db.totpDao().insert(TotpEntry(label = "全新", issuer = null, secret = "SECRET_X")))
        val all = db.totpDao().getAll()
        assertEquals(1, all.size)
        // 新建库的 pinned 列按实体默认值落 0（未置顶），alias / icon 列默认空串
        assertEquals(false, all.single().pinned)
        assertEquals("", all.single().alias)
        assertEquals("", all.single().icon)
    }
}
