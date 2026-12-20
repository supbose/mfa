package com.qingshu.securitycenter.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import com.qingshu.securitycenter.data.local.DbPassphraseProvider
import com.qingshu.securitycenter.totp.TotpEntry

/**
 * 本地 TOTP 数据库（Room + SQLCipher，贴合 §4.6）。
 *
 * - SQLCipher 提供页级加密；DEK（数据库口令）由 [DbPassphraseProvider] 经 Keystore 包裹后落盘，
 *   运行时还原为内存字节，永不离开设备。
 * - 通过 [SupportOpenHelperFactory] 把 SQLCipher 接入 Room 的 openHelperFactory，替换默认 SQLite。
 * - version = 4：v2 新增 totp.tag 列（[MIGRATION_1_2] 原地升级）；
 *   v3 为 secret 建唯一索引（[MIGRATION_2_3] 先清历史重复再建索引），去重口径下沉到数据库；
 *   v4 新增 totp.pinned 列（[MIGRATION_3_4]，令牌置顶），已有数据全部保留、默认未置顶；
 *   v5 新增 totp.alias 列（[MIGRATION_4_5]，令牌自定义显示名），默认空串 = 未改名；
 *   v6 新增 totp.icon 列（[MIGRATION_5_6]，头像图标 key），默认空串 = 自动匹配；
 *   **不配置任何静默清库兜底**（[RoomDatabase.Builder.fallbackToDestructiveMigration] 已移除）：
 *   遇到未声明的版本路径时 Room 抛 [IllegalStateException]，由
 *   [com.qingshu.securitycenter.data.repository.TotpRepository.fatalError] 转为可操作提示。
 *   宁可明确失败，绝不静默清空用户令牌；每升一版必须补显式迁移。
 */
@Database(entities = [TotpEntry::class], version = 6, exportSchema = false)
@TypeConverters(DbConverters::class)
abstract class TotpDatabase : RoomDatabase() {

    abstract fun totpDao(): TotpDao

    companion object {
        private const val DB_NAME = "totp.db"

        // internal：迁移单测需要把同一条迁移链装配到手工构造的旧版本库上验证（RoomMigrationTest）
        /** v1 → v2：新增 tag 列（令牌自定义标签），已有数据全部保留。 */
        internal val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE totp ADD COLUMN tag TEXT NOT NULL DEFAULT ''")
            }
        }

        /**
         * v2 → v3：secret 唯一索引。
         * 先清历史重复（同 secret 精确相等，保留 id 最小即最早入库的一条），
         * 再建唯一索引——顺序不可颠倒，否则索引建立失败。
         * 索引名 index_totp_secret 与 Room 对 [TotpEntry] 声明的唯一索引生成名一致。
         */
        internal val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "DELETE FROM totp WHERE id NOT IN (SELECT MIN(id) FROM totp GROUP BY secret)"
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_totp_secret ON totp(secret)")
            }
        }

        /**
         * v3 → v4：新增 pinned 列（令牌置顶）。
         * SQLite 支持带默认值的 ADD COLUMN，无需重建表、不触碰现有行——已有令牌全部保留，
         * 默认 0（未置顶），与 [TotpEntry.pinned] 的 Boolean 默认 false 一致。
         */
        internal val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE totp ADD COLUMN pinned INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * v4 → v5：新增 alias 列（令牌自定义显示名）。
         * 同 pinned，SQLite 带默认值的 ADD COLUMN 无需重建表、不触碰现有行——已有令牌
         * 默认空串（未改名），卡片展示回退到 issuer / label，行为与升级前完全一致。
         */
        internal val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE totp ADD COLUMN alias TEXT NOT NULL DEFAULT ''")
            }
        }

        /**
         * v5 → v6：新增 icon 列（头像图标 key）。
         * 同 alias，SQLite 带默认值的 ADD COLUMN 无需重建表、不触碰现有行——已有令牌
         * 默认空串（自动匹配模式），头像展示行为与升级前完全一致。
         */
        internal val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE totp ADD COLUMN icon TEXT NOT NULL DEFAULT ''")
            }
        }

        /**
         * 打开（必要时创建）本库。
         *
         * @param name 库文件名。默认 [DB_NAME]（线上唯一调用形态）；**仅设备测试**会传自定义名，
         *   以免 androidTest 污染真实 `totp.db`。SQLCipher 工厂、迁移链、WAL 等配置的
         *   **唯一事实源仍是本方法**——测试与线上走的是同一条装配路径，这正是设备测试的价值：
         *   验证的不是「测试自己拼的库」，而是线上那份配置在真机 Keystore + SQLCipher 下能否成立。
         */
        @JvmOverloads
        fun create(context: Context, name: String = DB_NAME): TotpDatabase {
            val passphrase = DbPassphraseProvider.getPassphrase(context)
                .toByteArray(Charsets.UTF_8)
            val factory = SupportOpenHelperFactory(passphrase)
            return Room.databaseBuilder(context, TotpDatabase::class.java, name)
                .openHelperFactory(factory)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                // 显式启用 WAL：SQLCipher 经 SupportOpenHelperFactory 接入 Room 后，
                // 默认的 journalMode=AUTOMATIC 不一定落到 WAL（依赖底层 helper 实现）。
                // 显式 WAL 让写不阻塞并发读、减少写放大；本库单例、写频率低，纯收益。
                .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                .build()
        }
    }
}
