package com.qingshu.securitycenter.data.repository

import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.data.local.db.TotpDao
import com.qingshu.securitycenter.totp.HashAlgorithm
import com.qingshu.securitycenter.totp.OtpAuthUri
import com.qingshu.securitycenter.totp.SteamTotp
import com.qingshu.securitycenter.totp.Totp
import com.qingshu.securitycenter.totp.TotpEntry
import com.qingshu.securitycenter.totp.TotpGenerator
import com.qingshu.securitycenter.totp.TotpType
import com.qingshu.securitycenter.ui.common.UiError
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** 本地 TOTP 条目业务层（纯离线）。 */
class TotpRepository(private val dao: TotpDao) {

    private val _entries = MutableStateFlow<List<TotpEntry>>(emptyList())
    val entries: StateFlow<List<TotpEntry>> = _entries

    private val _fatalError = MutableStateFlow<UiError?>(null)

    /**
     * 数据库打开失败提示（非 null 时 UI 应弹窗告知，并视为数据不可用）。
     * [TotpDatabase] 已移除静默清库兜底，缺迁移（典型：本机数据版本比当前 App 新）
     * 时 Room 抛 [IllegalStateException]，在此转为可操作文案，绝不静默清空令牌。
     */
    val fatalError: StateFlow<UiError?> = _fatalError

    suspend fun refresh() {
        try {
            val list = dao.getAll()
            // 内容相同时不重新赋值：StateFlow 对引用不等的新 List 仍会发射，
            // 下游（主页整列表）就会为一批完全没变的数据重组一次。
            // TotpEntry 是 data class，List.equals 按内容比较，这里是精确去重而非引用去重。
            if (list != _entries.value) _entries.value = list
        } catch (e: IllegalStateException) {
            if (_fatalError.value == null) {
                _fatalError.value = UiError.Res(
                    R.string.repo_fatal_error_fmt,
                    e.message ?: e.javaClass.simpleName,
                )
            }
        }
    }

    /** 关闭失败提示。后续数据操作若仍失败会重新触发提示。 */
    fun dismissFatalError() {
        _fatalError.value = null
    }

    /**
     * 令牌数据变更通知（云备份防抖同步挂钩）：**任一**数据库写操作真正改变了数据后触发。
     *
     * 覆盖范围（全部会影响云端快照内容的写路径）：
     * - 添加：手动入库 / 扫码粘贴 / 批量恢复（[addEntry] / [addFromUri] / [importEntries]）
     * - 删除：[removeEntry]
     * - 编辑：[updateTag] / [updatePinned] / [updateAlias] / [updateIcon]
     * - 取用：HOTP 计数器 +1（[consumeHotp]，counter 进备份载荷，跨机恢复需保持一致）
     *
     * 「值未变化则不触发」：各 update 方法只在 DAO 真的改动了行（返回值 > 0）时才通知，
     * 避免「打开编辑页什么都没改」也产出一份云端备份。
     *
     * 由 AppContainer 组装时挂接到 [com.qingshu.securitycenter.backup.BackupDirtySync]；
     * 未挂接时为 null，无任何副作用。Repository 不感知云备份细节（分层边界）。
     */
    var onDataChanged: (() -> Unit)? = null

    /**
     * 手动入库。返回新行 id；secret 唯一索引冲突（已存在同密钥令牌）时返回 **-1**。
     * 去重由数据库唯一索引保证（v3 起），应用层不再预判。
     */
    suspend fun addEntry(entry: TotpEntry): Long {
        val id = dao.insert(entry.copy(createdAt = System.currentTimeMillis()))
        refresh()
        if (id != -1L) onDataChanged?.invoke()
        return id
    }

    suspend fun removeEntry(id: Long) {
        val deleted = dao.delete(id)
        // 必须清缓存：否则该 id 若被后续新增条目复用（Room 自增不保证不复用删除行 id），
        // 会命中已删除条目的旧码。
        codeCache.remove(id)
        refresh()
        // 删除行数为 0 说明该 id 本就不存在，数据未变 → 不触发云备份。
        if (deleted > 0) onDataChanged?.invoke()
    }

    /** 更新令牌自定义标签；传空串视为「未定义标签」。 */
    suspend fun updateTag(id: Long, tag: String) {
        val changed = dao.updateTag(id, tag.trim())
        if (changed > 0) {
            refresh()
            onDataChanged?.invoke()
        }
    }

    /**
     * 设置 / 取消令牌置顶。排序由 [TotpDao.getAll] 的 ORDER BY 承担，
     * 写入后 refresh() 让列表以新顺序重新发射。
     */
    suspend fun updatePinned(id: Long, pinned: Boolean) {
        val changed = dao.updatePinned(id, pinned)
        if (changed > 0) {
            refresh()
            onDataChanged?.invoke()
        }
    }

    /** 更新令牌自定义显示名；传空串视为「未改名」，卡片回退到 issuer / label。 */
    suspend fun updateAlias(id: Long, alias: String) {
        val changed = dao.updateAlias(id, alias.trim())
        if (changed > 0) {
            refresh()
            onDataChanged?.invoke()
        }
    }

    /** 更新令牌头像图标 key；传空串视为「自动匹配」，按 issuer 匹配品牌图标。 */
    suspend fun updateIcon(id: Long, icon: String) {
        val changed = dao.updateIcon(id, icon.trim())
        if (changed > 0) {
            refresh()
            onDataChanged?.invoke()
        }
    }

    /** otpauth URI 入库结果。 */
    enum class AddUriResult { ADDED, DUPLICATE, INVALID }

    /**
     * 解析 otpauth URI 并入库。
     * 双重去重：应用层预判（快速路径，省一次无谓写）+ 数据库 secret 唯一索引兜底——
     * 预判是「先读后写」非原子，扫码 / 粘贴 / 手动三条路径并发竞争时，
     * 后插入者由 IGNORE 返回 -1，据此报 DUPLICATE，保证库中永远只有一条。
     */
    suspend fun addFromUri(uri: String): AddUriResult {
        val e = OtpAuthUri.parse(uri) ?: return AddUriResult.INVALID
        if (_entries.value.isEmpty()) refresh()
        if (_entries.value.any { it.secret == e.secret }) return AddUriResult.DUPLICATE
        val id = dao.insert(e.copy(createdAt = System.currentTimeMillis()))
        refresh()
        return if (id == -1L) AddUriResult.DUPLICATE else {
            onDataChanged?.invoke()
            AddUriResult.ADDED
        }
    }

    /**
     * 出码缓存：key = 条目 id，value = 该条目「当前时间步」生成的码。
     *
     * 存在的理由：主页每秒 tick 触发列表重组，每条令牌都要调一次 [currentCode]，
     * 而 TOTP 码每 [TotpEntry.period] 秒才变一次——原本 30 秒内做了 30 次完全相同的
     * HMAC 计算。缓存后每条目每个时间步只算 1 次（约 1/30 的计算量），[currentCode]
     * 退化为 O(1) 查表，主线程不再做加密运算。
     *
     * 安全权衡：码会在内存里驻留最多一个时间步（≤30s）。原本它同样存在于 Compose
     * 状态中直到下次重组，未引入新的暴露面；且能读到本进程内存的前提成立时，
     * 数据库里的密钥本身也早已暴露，故风险等价。
     */
    private data class CachedCode(
        val step: Long,
        val secret: String,
        val period: Int,
        val digits: Int,
        val algorithm: HashAlgorithm,
        val code: String,
    )

    private val codeCache = ConcurrentHashMap<Long, CachedCode>()

    /**
     * 仅用于「展示」当前码。对 HOTP 不会使计数器前进——计数器前进请走 [consumeHotp]，
     * 否则列表每秒重组会不断自增 counter（HOTP 将不可用且与服务端错位）。
     */
    fun currentCode(entry: TotpEntry): String {
        // HOTP 不缓存：码由 counter 决定，而 counter 会被 consumeHotp 推进，
        // 缓存会返回取用前的旧码（HOTP 条目通常很少，实时计算开销可忽略）。
        if (entry.type == TotpType.HOTP) return TotpGenerator.generate(entry)

        val now = System.currentTimeMillis()
        // 时间步必须与出码算法逐字一致：TOTP 走 Totp.counterAt，STEAM 固定 SteamTotp.PERIOD。
        // 此处若自己另算并发生漂移，缓存就会跨过刷新边界仍返回旧码——那是最坏的一类 bug
        //（用户拿着过期码去登录）。故一律复用算法侧的同一份定义。
        val step = if (entry.type == TotpType.STEAM) {
            now / 1000 / SteamTotp.PERIOD
        } else {
            Totp.counterAt(now, entry.period.coerceAtLeast(1))
        }

        val cached = codeCache[entry.id]
        if (cached != null &&
            cached.step == step &&
            cached.secret == entry.secret &&
            cached.period == entry.period &&
            cached.digits == entry.digits &&
            cached.algorithm == entry.algorithm
        ) {
            return cached.code
        }

        val code = TotpGenerator.generate(entry, now)
        codeCache[entry.id] = CachedCode(
            step = step,
            secret = entry.secret,
            period = entry.period,
            digits = entry.digits,
            algorithm = entry.algorithm,
            code = code,
        )
        return code
    }

    fun remainingSeconds(entry: TotpEntry): Int = TotpGenerator.remainingSeconds(entry)

    /**
     * 取用 HOTP 码（符合 RFC4226「一次性密码」语义）。
     * - 仅对 [TotpType.HOTP] 生效：返回当前计数器对应的码，并将计数器 +1 持久化（[TotpDao.incrementCounter]）。
     *   这样每次使用都会前进；若不持久化，重复出码完全相同，且服务端在滑动窗口外的旧码会被拒绝甚至锁死。
     * - [TotpType.TOTP] / [TotpType.STEAM] 无计数器概念，直接返回当前码。
     */
    suspend fun consumeHotp(entry: TotpEntry): String {
        val code = TotpGenerator.generate(entry)
        if (entry.type == TotpType.HOTP) {
            val changed = dao.incrementCounter(entry.id)
            refresh()
            // counter 是备份载荷的一部分（[BackupToken.counter]）：跨机恢复时若计数器回退，
            // 服务端会把「已用过」的码判为重放而拒绝。故计数器前进同样属于数据变更，须同步。
            if (changed > 0) onDataChanged?.invoke()
        }
        return code
    }

    /** 读取全部本地条目（同步快照，供备份导出）。 */
    suspend fun getAllEntries(): List<TotpEntry> {
        refresh()
        return _entries.value
    }

    /**
     * 从云端备份恢复：批量入库，返回实际新增条数。
     *
     * 去重完全交给数据库 secret 唯一索引：[TotpDao.insertAll] 单事务内逐条 INSERT
     * OR IGNORE，与既有令牌冲突、或同批内彼此重复的条目返回 -1，不计入新增。
     * 相比早期「应用层先查 existingSecrets 再逐条 insert」，单事务把 N 次 fsync
     * 降为 1 次，且中途失败整体回滚（不会半入库）。
     */
    suspend fun importEntries(list: List<TotpEntry>): Int {
        if (list.isEmpty()) return 0
        val now = System.currentTimeMillis()
        val ids = dao.insertAll(list.map { it.copy(createdAt = now) })
        val added = ids.count { it != -1L }
        if (added > 0) {
            refresh()
            // 恢复 = 批量「添加令牌」：触发云备份防抖同步，让其它已启用仓库也拿到这批新令牌。
            onDataChanged?.invoke()
        }
        return added
    }
}
