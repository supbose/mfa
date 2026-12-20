package com.qingshu.securitycenter.totp

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** 验证器条目类型。STEAM 为 Steam 自定义 26 字母表算法。 */
enum class TotpType { TOTP, HOTP, STEAM }

/** 支持的 HMAC 哈希算法（与 RFC6238 一致）。 */
enum class HashAlgorithm { SHA1, SHA256, SHA512 }

/**
 * 本地 TOTP 条目（纯客户端，与后端无关）。同时作为 Room 实体（§4.6：Room 封装于 SQLCipher）。
 * 枚举字段经 [com.qingshu.securitycenter.data.local.db.DbConverters] 以 name 字符串持久化。
 *
 * secret 建唯一索引（v3 起）：把去重口径从应用层下沉到数据库，插入冲突由
 * [androidx.room.OnConflictStrategy.IGNORE] 兜底，杜绝并发路径产生重复令牌。
 *
 * @param secret  Base32 原始密钥字符串（唯一，区分大小写，与应用层历史口径一致）
 * @param period  TOTP 周期（秒），STEAM 固定 30
 * @param counter HOTP 专用计数器
 */
@Entity(
    tableName = "totp",
    indices = [Index(value = ["secret"], unique = true)]
)
data class TotpEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "type") val type: TotpType = TotpType.TOTP,
    @ColumnInfo(name = "label") val label: String,
    @ColumnInfo(name = "issuer") val issuer: String?,
    @ColumnInfo(name = "secret") val secret: String,
    @ColumnInfo(name = "algorithm") val algorithm: HashAlgorithm = HashAlgorithm.SHA1,
    @ColumnInfo(name = "digits") val digits: Int = 6,
    @ColumnInfo(name = "period") val period: Int = 30,
    @ColumnInfo(name = "counter") val counter: Long = 0,
    /** 用户自定义标签（分类用），空串 = 未设置，展示时由 UI 回退到本地化默认标签（codes_tag_default）。 */
    @ColumnInfo(name = "tag") val tag: String = "",
    /**
     * 置顶标记（v4 起）：true 时在列表中排在未置顶项之前。
     * 排序由 [com.qingshu.securitycenter.data.local.db.TotpDao.getAll] 的 ORDER BY 承担，
     * 置顶组内部仍按 id（添加顺序）排列，不打乱用户对「后加的在下」的直觉。
     */
    @ColumnInfo(name = "pinned") val pinned: Boolean = false,
    /**
     * 用户自定义显示名（v5 起）：非空时令牌卡片大字显示本字段，原名称与账号各占一行小字（见 cardText），
     * 每行有值才显示、无值不占位；空串 = 未改名，回退到原展示。
     * 改名不影响 issuer/label 原始数据（出码、去重、备份解析均不依赖本字段）。
     */
    @ColumnInfo(name = "alias") val alias: String = "",
    /**
     * 用户自定义头像图标 key（v6 起）：非空时头像显示该图标（手动选择优先），
     * 空串 = 自动模式，按 issuer 匹配品牌图标，匹配不到回退首字（见 TokenIcons）。
     * 不影响出码、去重、备份解析。
     */
    @ColumnInfo(name = "icon") val icon: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = 0
) {
    /** 卡片主标题：改名后为自定义名，否则为 issuer（无 issuer 则 label）。 */
    val displayName: String
        get() = alias.trim().ifBlank {
            if (!issuer.isNullOrBlank()) "$issuer ($label)" else label
        }
}
