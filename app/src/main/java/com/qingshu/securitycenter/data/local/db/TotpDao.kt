package com.qingshu.securitycenter.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.qingshu.securitycenter.totp.TotpEntry

/**
 * TOTP 条目的本地 CRUD（Room + SQLCipher，§4.6）。
 * 原裸 SQLiteOpenHelper 实现已由 [TotpDatabase] 取代；方法签名与 [TotpRepository] 调用保持一致。
 */
@Dao
interface TotpDao {

    /**
     * 插入条目。secret 唯一索引冲突（重复密钥）时静默忽略并返回 **-1**，
     * 由调用方据此区分「新增成功 / 已存在」；正常插入返回新行 id。
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entry: TotpEntry): Long

    /**
     * 批量插入（单事务）。secret 唯一索引冲突的条目静默忽略、对应位置返回 **-1**，
     * 其余返回新行 id。用于备份恢复：避免逐条 insert 触发 N 次独立事务与 fsync。
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(entries: List<TotpEntry>): List<Long>

    @Query("DELETE FROM totp WHERE id = :id")
    suspend fun delete(id: Long): Int

    /**
     * 全部条目，置顶优先（pinned DESC），同组内按添加顺序（id ASC）。
     * 置顶组内不打乱顺序是有意的：用户对「后添加的在下面」有稳定直觉。
     */
    @Query("SELECT * FROM totp ORDER BY pinned DESC, id ASC")
    suspend fun getAll(): List<TotpEntry>

    @Query("SELECT * FROM totp WHERE id = :id")
    suspend fun getById(id: Long): TotpEntry?

    /**
     * 原子将指定条目的 HOTP 计数器 +1 并持久化。
     * 用 SQL 表达式 counter = counter + 1 在单条 UPDATE 内完成，避免先读后写竞态。
     */
    @Query("UPDATE totp SET counter = counter + 1 WHERE id = :id")
    suspend fun incrementCounter(id: Long): Int

    /**
     * 更新令牌的自定义标签（空串 = 未定义标签）。
     *
     * WHERE 里带上「值确实不同」的条件：值与库中相同时**不写库**并返回 0，
     * 调用方据此跳过列表刷新与云备份触发（避免「打开编辑页什么都没改」也产出一份备份）。
     * tag 列是 NOT NULL，`!=` 比较不存在 NULL 语义问题。
     */
    @Query("UPDATE totp SET tag = :tag WHERE id = :id AND tag != :tag")
    suspend fun updateTag(id: Long, tag: String): Int

    /**
     * 设置 / 取消令牌置顶。pinned 由 Room 绑定为 INTEGER（true=1 / false=0）。
     *
     * 同 [updateTag]：值未变化则不写库、返回 0。pinned 为 NOT NULL 列，比较安全。
     */
    @Query("UPDATE totp SET pinned = :pinned WHERE id = :id AND pinned != :pinned")
    suspend fun updatePinned(id: Long, pinned: Boolean): Int

    /** 更新令牌自定义显示名（空串 = 未改名，回退到 issuer / label）。同 [updateTag]：值未变则不写。 */
    @Query("UPDATE totp SET alias = :alias WHERE id = :id AND alias != :alias")
    suspend fun updateAlias(id: Long, alias: String): Int

    /** 更新令牌头像图标 key（空串 = 自动匹配模式，按 issuer 匹配品牌图标）。同 [updateTag]：值未变则不写。 */
    @Query("UPDATE totp SET icon = :icon WHERE id = :id AND icon != :icon")
    suspend fun updateIcon(id: Long, icon: String): Int
}
