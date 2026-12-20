package com.qingshu.securitycenter.data.local.db

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.qingshu.securitycenter.data.local.DbPassphraseProvider
import com.qingshu.securitycenter.data.local.KeystoreManager
import com.qingshu.securitycenter.totp.TotpEntry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileInputStream

/**
 * 真实存储栈的设备侧验证：**AndroidKeyStore → SQLCipher → Room → 迁移链**。
 *
 * 为什么必须跑在设备上（这是本类存在的唯一理由）：
 * - **SQLCipher 是 native 库**：Robolectric 沙盒加载不了 `libsqlcipher.so`，
 *   `RoomMigrationTest` / `TotpRepositoryDbTest` 因此都只能接**明文 SQLite**，
 *   「页级加密到底有没有生效」在 JVM 上永远测不到；
 * - **口令由 Keystore 包裹**：`DbPassphraseProvider` 依赖 AndroidKeyStore，JVM 无此 Provider；
 * - 两者叠加才是线上真实形态，任缺其一，测的都是另一套东西。
 *
 * 本类用 [TotpDatabase.create] 的 `name` 参数开**独立测试库**，绝不触碰真实 `totp.db`；
 * 装配路径（SQLCipher 工厂 / 三条迁移 / 显式 WAL）仍取线上同一份代码，
 * 所以验证的是线上配置在真机加密栈下能否成立。
 */
@RunWith(AndroidJUnit4::class)
class TotpDatabaseDeviceTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val dbName = "device_androidtest.db"
    private var db: TotpDatabase? = null

    @Before
    fun setUp() {
        deleteTestDb()
    }

    @After
    fun tearDown() {
        db?.close()
        db = null
        deleteTestDb()
    }

    /** 删掉测试库（含 WAL / SHM 边车文件），确保每个用例都从「全新库」开始。 */
    private fun deleteTestDb() {
        context.deleteDatabase(dbName)
        val base = context.getDatabasePath(dbName)
        File(base.path + "-wal").delete()
        File(base.path + "-shm").delete()
    }

    private fun open(): TotpDatabase = TotpDatabase.create(context, dbName).also { db = it }

    /** 读 `PRAGMA cipher_version`：返回非空即说明当前连接确实是 SQLCipher（而非系统 sqlite3）。 */
    private fun cipherVersion(database: TotpDatabase): String? =
        database.openHelper.writableDatabase.query("PRAGMA cipher_version").use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }

    /** 前 16 字节是否为明文 SQLite 魔数（`SQLite format 3\0`）。 */
    private fun hasPlainSqliteHeader(file: File): Boolean {
        val magic = ByteArray(16)
        FileInputStream(file).use { input ->
            if (input.read(magic) != magic.size) return false
        }
        return String(magic, Charsets.ISO_8859_1).startsWith("SQLite format 3")
    }

    @Test
    fun databaseIsEncryptedAtRestBySqlcipher() = runBlocking {
        val database = open()
        val dao = database.totpDao()
        assertNotEquals(-1L, dao.insert(TotpEntry(label = "设备测试", issuer = null, secret = "DEV_SECRET_A")))

        // ① 连接层：确实是 SQLCipher 引擎在跑
        val version = cipherVersion(database)
        assertNotNull("PRAGMA cipher_version 为空 ⇒ 当前连接不是 SQLCipher", version)
        assertTrue("cipher_version 不应为空串（拿到：'$version'）", !version.isNullOrBlank())

        // ② 文件层：落盘文件头不是明文 SQLite 魔数 —— 这才是「加密落盘」的直接证据
        val file = context.getDatabasePath(dbName)
        assertTrue("数据库文件应已创建：${file.path}", file.exists() && file.length() > 0)
        assertFalse(
            "落盘文件带明文 SQLite 头 'SQLite format 3' ⇒ 加密未生效（库被当成明文 SQLite 打开了）",
            hasPlainSqliteHeader(file),
        )
    }

    @Test
    fun passphraseIsKeystoreWrappedOnDiskAndStableAcrossReads() {
        val first = DbPassphraseProvider.getPassphrase(context)
        val second = DbPassphraseProvider.getPassphrase(context)
        assertEquals("同一设备上口令必须稳定（否则每次启动都打不开同一个库）", first, second)
        // 32 字节随机数的 Base64（NO_WRAP）＝ 44 字符
        assertEquals("口令应为 32 字节随机数的 Base64 形态", 44, first.length)

        // 落盘的是「Keystore 加密后的口令」，不是口令本身
        val stored = context
            .getSharedPreferences("validator_secure", Context.MODE_PRIVATE)
            .getString("db_passphrase", null)
        assertNotNull("口令应已加密落盘到 validator_secure", stored)
        assertNotEquals("SharedPreferences 里不得直接存明文口令", first, stored)
        assertEquals(
            "落盘密文必须能用设备 Keystore 还原为同一口令",
            first,
            String(KeystoreManager.decrypt(stored!!), Charsets.UTF_8),
        )
    }

    @Test
    fun dataSurvivesCloseAndReopenWithSamePassphrase() = runBlocking {
        val first = open()
        assertNotEquals(
            -1L,
            first.totpDao().insert(TotpEntry(label = "跨连接", issuer = "Iss", secret = "DEV_SECRET_B", digits = 8)),
        )
        first.close()

        // 重开：口令必须能从 Keystore 稳定还原，否则 SQLCipher 会报
        // "file is not a database"（拿错密钥解页头）。这正是「换机/清数据即丢库」之外的日常路径。
        val second = open()
        val all = second.totpDao().getAll()
        assertEquals("重开后数据应完整保留", 1, all.size)
        assertEquals("DEV_SECRET_B", all.single().secret)
        assertEquals(8, all.single().digits)
    }

    @Test
    fun orderingAndUniqueIndexHoldOnRealEncryptedDatabase() = runBlocking {
        val dao = open().totpDao()
        val a = dao.insert(TotpEntry(label = "A", issuer = null, secret = "DEV_A"))
        val b = dao.insert(TotpEntry(label = "B", issuer = null, secret = "DEV_B"))
        val c = dao.insert(TotpEntry(label = "C", issuer = null, secret = "DEV_C"))
        assertEquals("默认按添加顺序（id ASC）", listOf(a, b, c), dao.getAll().map { it.id })

        // 置顶语义：pinned 提到最前，置顶组内仍按 id（不打乱「后加的在下」的直觉）
        assertEquals(1, dao.updatePinned(b, true))
        assertEquals(listOf(b, a, c), dao.getAll().map { it.id })
        assertEquals(1, dao.updatePinned(b, false))
        assertEquals(listOf(a, b, c), dao.getAll().map { it.id })

        // secret 唯一索引在 SQLCipher 库上同样生效（冲突静默忽略返回 -1）
        assertEquals(-1L, dao.insert(TotpEntry(label = "重复", issuer = null, secret = "DEV_A")))

        // 标签与 HOTP 计数器（SQL 表达式原子自增）在加密库上同样可用
        assertEquals(1, dao.updateTag(a, "工作"))
        assertEquals("工作", dao.getById(a)?.tag)
        assertEquals(1, dao.incrementCounter(c))
        assertEquals(1L, dao.getById(c)?.counter)
    }
}
