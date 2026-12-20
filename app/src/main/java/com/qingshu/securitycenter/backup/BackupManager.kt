package com.qingshu.securitycenter.backup

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.qingshu.securitycenter.QLog
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.network.NetFeature
import com.qingshu.securitycenter.network.NetworkGate
import com.qingshu.securitycenter.totp.TotpEntry
import com.qingshu.securitycenter.ui.common.UiError
import com.qingshu.securitycenter.ui.common.text
import com.qingshu.udb.StorageDriver
import com.qingshu.udb.Udb
import com.qingshu.udb.UdbError
import com.qingshu.udb.auth.TokenStore as UdbTokenStore
import com.qingshu.udb.config.GiteeOptions
import com.qingshu.udb.config.GithubOptions
import com.qingshu.udb.drivers.CachedDriver
import com.qingshu.udb.drivers.DataStoreDriver
import com.qingshu.udb.drivers.GiteeDriver
import com.qingshu.udb.drivers.GithubDriver
import com.qingshu.udb.drivers.WriteQueueDriver
import com.qingshu.udb.sync.UdbSync
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Logcat 过滤标签：`adb logcat -s [Backup]`。 */
private const val TAG = "[Backup]"

/** 备份文件扩展名：云端仓库与本机导出统一使用 `.qsc`。 */
const val BACKUP_EXT = "qsc"

/** 旧版备份文件名的固定 key（无扩展名），仅在选择不到 `.qsc` 备份时兜底恢复。 */
const val LEGACY_BACKUP_KEY = "qingshu_tokens_v1"

/**
 * 保留策略默认上限：云端只保留最近 N 份备份（P1-3）。
 * 备份文件只增不减，旧密钥长期留在第三方 Git 仓库是「删除不等于销毁」的隐患。
 */
const val DEFAULT_KEEP_BACKUPS = 10

/** 备份文件名的时间格式：`2026-9-13-16-12-4`（年-月-日-时-分-秒，不补零）。 */
private const val NAME_TIME_PATTERN = "yyyy-M-d-H-m-s"

private val NAME_TIME_REGEX = Regex(
    """^(\d{4})-(\d{1,2})-(\d{1,2})-(\d{1,2})-(\d{1,2})-(\d{1,2})\.$BACKUP_EXT$""",
    RegexOption.IGNORE_CASE,
)

/**
 * 文件名字符白名单：非 `[A-Za-z0-9]` 的字符一律替换为 `_`。
 * 提为文件级常量，避免 [cacheFileName] 每次调用（一次 3 回）都重新编译正则。
 */
private val UNSAFE_FILENAME_CHARS = Regex("[^A-Za-z0-9]")

/** 是否为 `.qsc` 备份文件（远端列表过滤与本机文件校验共用）。 */
fun isBackupName(name: String): Boolean = name.endsWith(".$BACKUP_EXT", ignoreCase = true)

/**
 * 生成按时间命名的备份文件名，例如 `2026-9-13-16-12-4.qsc`。
 *
 * 每次备份写一个新文件，因此历史备份都会被保留（可在列表里单条恢复 / 删除）。
 */
fun backupFileName(now: Long = System.currentTimeMillis()): String =
    SimpleDateFormat(NAME_TIME_PATTERN, Locale.US).format(Date(now)) + ".$BACKUP_EXT"

/** 从备份文件名解析时间戳（毫秒）；不是时间命名则返回 `null`。 */
fun backupNameTime(name: String): Long? {
    val m = NAME_TIME_REGEX.find(name) ?: return null
    val (y, mo, d, h, mi, s) = m.destructured
    return runCatching {
        val cal = java.util.Calendar.getInstance()
        cal.clear()
        cal.set(y.toInt(), mo.toInt() - 1, d.toInt(), h.toInt(), mi.toInt(), s.toInt())
        cal.timeInMillis
    }.getOrNull()
}

/** 备份列表排序：时间越新越靠前，无法解析时间的排在最后。 */
fun sortBackupNames(names: List<String>): List<String> =
    names.sortedWith(
        compareByDescending<String> { backupNameTime(it) ?: Long.MIN_VALUE }.thenBy { it }
    )

/**
 * 云备份核心：根据仓库配置 + udb 令牌构造 Udb 实例，并完成令牌的加密导出 / 解密导入 / 列表 / 删除。
 *
 * 驱动组合：`CachedDriver(WriteQueueDriver(LoggedDriver(remote)), cache=DataStoreDriver)`
 * - [WriteQueueDriver] 把写操作防抖合并（一次备份 = 一次 commit），并注册到 [UdbSync] 供后台同步；
 * - [CachedDriver] 读优先本地缓存，避免每次恢复都打远端。
 *
 * ## 实例复用（重要）
 * 驱动实例按 [BackupConfig.cacheKey]（含配置 id）缓存在进程内：
 * 1. `DataStore` 要求**同一文件同一时刻只能有一个实例**，否则写入会抛
 *    `IllegalStateException: There are multiple DataStores active for the same file`，
 *    因此 [dataStores] 按文件名复用，绝不重复 `create`；
 * 2. 同一配置改仓库/分支/目录后，该配置的旧驱动会被摘除（不会误伤同服务商的其它仓库）；
 * 3. 每个已启用的仓库都在 [UdbSync] 里注册了自己的写入队列，后台同步能覆盖全部仓库。
 */
class BackupManager(
    private val context: Context,
    val udbTokenStore: UdbTokenStore,
    val prefs: BackupPrefs,
    val secrets: BackupSecrets,
) {
    /** DataStore 文件级单例：文件名 → 驱动。 */
    private val dataStores = ConcurrentHashMap<String, DataStoreDriver>()

    /** 配置级单例：cacheKey → Udb / 写入队列 / 诊断包装。 */
    private val udbs = ConcurrentHashMap<String, Udb>()
    private val queues = ConcurrentHashMap<String, WriteQueueDriver>()
    private val comms = ConcurrentHashMap<String, LoggedDriver>()

    /**
     * 配置级单例：cacheKey → 本地缓存驱动。
     *
     * 只为一件事存在：注销 [UdbSync] 的双向同步目标。注销按**引用**判等，
     * 拿不到当初注册的那个实例就摘不掉（缓存驱动本身按文件名在 [dataStores] 里复用，
     * 无法从 cacheKey 反推实例）。
     */
    private val caches = ConcurrentHashMap<String, DataStoreDriver>()

    /** 该服务商是否已授权（udb TokenStore 中是否存在令牌）。 */
    fun isAuthorized(provider: String): Boolean = udbTokenStore.getToken(provider) != null

    /**
     * 纯本地模式的云端备份闸门。
     *
     * 云端备份是「纯本地模式」下唯一可被用户单独放行的功能，因此这里不能简单地
     * 「模式开启即拦截」，而要问 [NetworkGate]：放行 = 未开启模式 或 已单独放行云备份。
     * 文案直接透出给用户（含「去哪里放行」的指引）。
     */
    private fun requireCloudAllowed() {
        if (!NetworkGate.allow(NetFeature.CLOUD_BACKUP)) {
            QLog.w(TAG, "云端操作被纯本地模式拦截")
            throw com.qingshu.securitycenter.network.OfflineBlockedException(NetFeature.CLOUD_BACKUP)
        }
    }

    /** 把最近一次远端失败翻译成给用户看的一句话。 */
    private fun describeFailure(config: BackupConfig): UiError {
        val hint = comms[config.cacheKey]?.failureHint()
        if (hint != null) QLog.w(TAG, "远端操作失败原因 config=${config.id} → ${hint.text(context)}")
        return hint ?: UiError.Res(R.string.backup_check_net_perm)
    }

    /** 根据配置 + udbTokenStore 中对应 provider 的令牌构造（或复用）Udb 实例。 */
    fun buildUdb(config: BackupConfig): Udb {
        requireCloudAllowed()
        val key = config.cacheKey
        // 同一配置复用同一实例：重复 new 会撞 DataStore 单文件多实例限制
        udbs[key]?.let { return it }
        return synchronized(lock) {
            udbs[key] ?: run {
                // 同一配置换了仓库/分支/目录（cacheKey 变了）→ 摘除其旧驱动；
                // 只按 id 摘除，同服务商的其它仓库不受影响
                udbs.keys.filter { it.substringBefore('|') == config.id && it != key }
                    .forEach { prune(it) }
                createUdb(config).also {
                    udbs[key] = it
                    QLog.d(TAG, "buildUdb config=${config.id} provider=${config.provider} repo=${config.repo} key=$key")
                }
            }
        }
    }

    private fun createUdb(config: BackupConfig): Udb {
        val token = udbTokenStore.getToken(config.provider)
        if (token == null) {
            QLog.e(TAG, "buildUdb 失败：TokenStore 中没有 ${config.provider} 的授权令牌")
            throw BackupMessageException(
                UiError.Res(R.string.backup_no_token_fmt, providerLabel(config.provider))
            )
        }
        val remote = if (config.provider == "gitee") {
            GiteeDriver(
                GiteeOptions(
                    repo = config.repo,
                    branch = config.branch,
                    dir = config.dir,
                    token = token,
                ),
            )
        } else {
            GithubDriver(
                GithubOptions(
                    repo = config.repo,
                    branch = config.branch,
                    dir = config.dir,
                    token = token,
                ),
            )
        }
        val logged = LoggedDriver(remote)
        val queue = WriteQueueDriver(logged)
        UdbSync.register(queue)
        queues[config.cacheKey] = queue
        comms[config.cacheKey] = logged

        val cacheName = cacheFileName(config)
        val cache = dataStores.getOrPut(cacheName) {
            QLog.d(TAG, "创建本地缓存 DataStore: $cacheName")
            DataStoreDriver.create(context, name = cacheName)
        }
        val cached = CachedDriver(remote = queue, cache = cache, ttlMillis = null)
        // 双向同步的目标对：本地侧必须取**裸缓存驱动**而不是 cached 本身 ——
        // CachedDriver.getKeys() 直接委托远端，两侧 key 集合恒等，同步会退化成只剩冲突比对，
        // 看不出「远端有、缓存没有」的差集。方向由 UdbSyncWorker 固定为 PULL_MISSING
        //（只拉不推）：本地只是缓存，往远端推会把已删除的备份复活，让 pruneBackups 的保留上限失效。
        caches[config.cacheKey] = cache
        UdbSync.registerTarget(cache, queue)
        QLog.d(TAG, "驱动链=${cached.name} 缓存=$cacheName（写入队列 + 拉取目标均已注册到 UdbSync）")
        return Udb.fromDriver(cached)
    }

    /** 摘掉某配置的驱动/队列（配置改了仓库或删除该配置时调用）。 */
    private fun prune(configCacheKey: String) {
        // 先摘同步目标：unregisterTarget 按引用判等，而队列马上就要被 remove 出 map，
        // 必须先把它取出来、趁两个实例都在手里时注销。
        val queue = queues.remove(configCacheKey)
        caches.remove(configCacheKey)?.let { cache ->
            queue?.let { UdbSync.unregisterTarget(cache, it) }
        }
        queue?.let {
            UdbSync.unregister(it)
            // 取消内部作用域与防抖 Job：原先只 unregister，反复改仓库 / 删配置会累积孤儿 scope。
            // 队列是内存态，未提交的写随之丢弃——此刻配置已被换掉或删除，没有可提交的目标。
            it.close()
        }
        comms.remove(configCacheKey)
        if (udbs.remove(configCacheKey) != null) {
            QLog.d(TAG, "已摘除旧配置驱动 key=$configCacheKey")
        }
    }

    /** 该仓库配置当前是否有写操作还没落到远端。 */
    suspend fun hasPendingWrites(config: BackupConfig): Boolean =
        queues[config.cacheKey]?.hasPending() == true

    /**
     * 写前探测：直连远端读一次（优先读已存在的备份文件，没有再拿待写 key 试权限）。
     *
     * 用来区分「令牌根本用不了」和「令牌能读不能写」——两者在 GitHub / Gitee 上返回的
     * 都是 401 / 403，不先探一次就无法给用户有意义的原因。
     */
    private suspend fun probeRead(config: BackupConfig, key: String): Boolean {
        requireCloudAllowed()
        val remote = comms[config.cacheKey] ?: return false
        return try {
            remote.getItem(key)
            QLog.d(TAG, "写前探测：远端读取正常 config=${config.id} probeKey=$key")
            true
        } catch (e: CancellationException) {
            // 取消不是「探测失败」。吞掉它会让 exportTokens 在已被取消的情况下继续往下走：
            // 先算出一个错的 canRead，再拿它去解释错误原因（C-7 同类）。
            throw e
        } catch (e: Exception) {
            QLog.w(TAG, "写前探测：远端读取失败 → ${e.javaClass.simpleName}: ${e.message?.take(120)}")
            false
        }
    }

    /**
     * 直连远端列出仓库目录下的文件名（绕过写入队列）。
     *
     * **只有 404 映射成空列表**：Git 没有空目录，仓库配好但还没备份过时该路径必然不存在，
     * 这是**正常的首次状态**，界面要显示「暂无备份」而不是报错。
     *
     * 其余失败（令牌失效 / 权限不足 / 限流 / 服务端故障）**如实上抛**并带上可读原因。
     * 库层原先把这些一并吞成空列表（C-10），于是「请求被打回」与「真的没有备份」
     * 在界面上完全一样——用户看到的是「暂无备份」，而真相是令牌失效了。
     *
     * 已知局限：GitHub 对无权限的私有仓库也返回 404，与「目录不存在」无法在本层区分，
     * 由 [probeRead] 在导出路径上兜底。
     */
    private suspend fun remoteKeys(config: BackupConfig): List<String> {
        requireCloudAllowed()
        val remote = comms[config.cacheKey] ?: return emptyList()
        return try {
            Udb.fromDriver(remote).getKeys()
        } catch (e: UdbError.Api) {
            if (e.status == 404) emptyList() else throw BackupMessageException(describeFailure(config))
        }
    }

    /**
     * 本地缓存文件名：按配置 id 隔离。
     * 同一服务商下的多个仓库各有一份缓存，换仓库也不会读到旧数据；文件名只保留安全字符。
     */
    private fun cacheFileName(config: BackupConfig): String {
        fun safe(s: String) = s.replace(UNSAFE_FILENAME_CHARS, "_").take(32)
        return "udb_backup_cache_${safe(config.id)}_${safe(config.provider)}_${safe(config.repo)}"
    }

    /**
     * 导出：本地令牌 → 加密信封 → 写入远端仓库。
     * 写经写入队列防抖合并，导出后强制 [WriteQueueDriver.flush] 确保远端提交完成再返回。
     *
     * @param key 远端文件名，默认按当前时间生成（`2026-9-13-16-12-4.qsc`）
     * @throws IllegalStateException 未配置 / 未授权
     */
    suspend fun exportTokens(
        config: BackupConfig,
        tokens: List<TotpEntry>,
        password: CharArray,
        key: String = backupFileName(),
    ) {
        if (!config.isConfigured) {
            QLog.e(TAG, "export 中止：仓库未配置")
            throw BackupMessageException(UiError.Res(R.string.backup_need_config))
        }
        QLog.d(TAG, "export 开始 tokens=${tokens.size} key=$key config=${config.id} provider=${config.provider} repo=${config.repo}")
        val payload = BackupPayload(tokens = tokens.map { it.toBackupToken() })
        val plain = payload.toJson()
        val envelope = BackupCrypto.encrypt(plain, password)
        QLog.d(TAG, "export 加密完成 明文=${plain.length}B 信封=${envelope.length}B")
        val db = buildUdb(config)
        // 写前先探一次读：能读不能写 ⇒ 权限问题；读写都不通 ⇒ 凭据 / 网络问题。
        // 两种情况的 HTTP 状态码往往一样（401/403），不看这一步无法区分，只能给用户一句废话。
        val existing = runCatching { remoteKeys(config) }.getOrDefault(emptyList())
        val canRead = probeRead(config, existing.firstOrNull() ?: key)
        db.setItem(key, envelope)
        // WriteQueueDriver.flush() 会把「写失败」的操作留在队列里而不抛异常，
        // 因此必须看它的**返回值**：失败计数 > 0 即代表没真正落到远端，不能报告成功。
        // 不再回查 hasPending()——并发提交时那个结论会误判（另一个 flush 正在上传，
        // 写既不在队列也还没落盘，hasPending() 的取值取决于时序）。
        val queue = queues[config.cacheKey]
        val flushed = queue?.flush()
        if (flushed != null && !flushed.clean) {
            QLog.e(TAG, "export 失败：flush 上报 ${flushed.failed} 项写失败，未落到远端" +
                "（写前探测读取=$canRead，原因=${flushed.error?.message?.take(120)}）")
            throw BackupMessageException(
                if (canRead) UiError.Res(R.string.backup_write_rejected) else describeFailure(config)
            )
        }
        QLog.d(TAG, "export 完成 tokens=${tokens.size} key=$key")
    }

    /**
     * 导入：读取远端信封 → 解密 → 还原令牌列表。
     *
     * @param key 远端文件名；默认取最近一次时间命名的备份（[listBackups] 的首项）
     * @return 令牌快照（去重 / 落库由调用方处理）
     * @throws javax.crypto.AEADBadTagException 密码错误 / 数据被篡改
     * @throws BackupFormatException 信封版本 / KDF 不受支持（需升级 App）
     */
    suspend fun importTokens(
        config: BackupConfig,
        password: CharArray,
        key: String,
    ): RestoreResult {
        if (!config.isConfigured) {
            QLog.e(TAG, "import 中止：仓库未配置")
            throw BackupMessageException(UiError.Res(R.string.backup_need_config))
        }
        QLog.d(TAG, "import 开始 key=$key config=${config.id} provider=${config.provider} repo=${config.repo}")
        val db = buildUdb(config)
        val envelope = db.getItem(key)
        if (envelope == null) {
            QLog.w(TAG, "import 结束：远端无备份文件 key=$key")
            return RestoreResult(emptyList(), 0)
        }
        QLog.d(TAG, "import 取到信封 ${envelope.length}B，开始解密")
        val plain = BackupCrypto.decrypt(envelope, password)
        val payload = parseBackupPayload(plain)
        QLog.d(TAG, "import 解密完成 tokens=${payload.tokens.size} format=${payload.format}")
        val entries = payload.tokens.mapNotNull { it.toTotpEntry() }
        return RestoreResult(entries, payload.tokens.size - entries.size)
    }

    /**
     * 列出该仓库备份目录下的**远端** `.qsc` 备份文件（udb 单层 key 即文件名）。
     *
     * 只认 `.qsc`：仓库目录里可能还放着 README.md、其它 json 等无关文件，一并列出来只会误导。
     * 排序为时间倒序（最近的备份在最前）。
     *
     * 这里刻意绕过写入队列直连远端：队列会把「写失败、仍在重试」的 key 也算进列表，
     * 于是备份明明没成功、列表里却已经出现了文件，误导用户。直连远端后，
     * 令牌失效 / 权限不足会如实抛出（[LoggedDriver] 同时把状态码写进 `[Backup]` 日志）。
     *
     * @throws IllegalStateException 未授权 / 未配置
     */
    suspend fun listBackups(config: BackupConfig): List<String> {
        if (!config.isConfigured) {
            QLog.w(TAG, "listBackups 中止：仓库未配置")
            throw BackupMessageException(UiError.Res(R.string.backup_need_config))
        }
        buildUdb(config)
        val all = remoteKeys(config)
        val keys = sortBackupNames(all.filter { isBackupName(it) })
        QLog.d(TAG, "listBackups config=${config.id} provider=${config.provider} repo=${config.repo} " +
            "备份=${keys.size} 全部=${all.size} keys=$keys 待写=${hasPendingWrites(config)}")
        return keys
    }

    /**
     * 选一个用来恢复的文件名：最近的 `.qsc` 备份；一个 `.qsc` 都没有时，
     * 兜底旧版固定文件名（早期版本写的 `qingshu_tokens_v1`，没有扩展名）。
     *
     * @return 没有可用备份时返回 `null`
     */
    suspend fun latestBackupKey(config: BackupConfig): String? {
        val all = remoteKeys(config)
        val newest = sortBackupNames(all.filter { isBackupName(it) }).firstOrNull()
        val fallback = all.firstOrNull { it == LEGACY_BACKUP_KEY }
        QLog.d(TAG, "latestBackupKey config=${config.id} 最新=$newest 旧版兜底=$fallback")
        return newest ?: fallback
    }

    /** 删除远端某个备份文件。 */
    suspend fun deleteBackup(config: BackupConfig, key: String) {
        QLog.d(TAG, "deleteBackup config=${config.id} key=$key")
        val db = buildUdb(config)
        db.removeItem(key)
        val queue = queues[config.cacheKey]
        val flushed = queue?.flush()
        if (flushed != null && !flushed.clean) {
            QLog.e(TAG, "deleteBackup 失败：flush 上报 ${flushed.failed} 项写失败" +
                "（原因=${flushed.error?.message?.take(120)}）")
            throw BackupMessageException(describeFailure(config))
        }
        QLog.d(TAG, "deleteBackup 完成 key=$key")
    }

    /**
     * 保留策略（P1-3）：只保留最近 [keep] 份备份，更旧的逐个删除。
     * 手动清理入口与每次备份成功后都会调用；单个删除失败即中断上抛，
     * 已删掉的部分保持生效，下次再清剩余的。
     *
     * @return 实际删除的文件数
     * @throws IllegalStateException 未授权 / 未配置
     */
    suspend fun pruneBackups(config: BackupConfig, keep: Int = DEFAULT_KEEP_BACKUPS): Int {
        // listBackups 已按时间倒序，drop(keep) 即较旧的文件
        val keys = listBackups(config)
        val stale = keys.drop(keep)
        for (key in stale) {
            deleteBackup(config, key)
        }
        QLog.i(TAG, "pruneBackups config=${config.id} 共${keys.size} 保留$keep 删除${stale.size}")
        return stale.size
    }

    // ---- 本机文件（SAF Uri）----

    /**
     * 导出为本机文件：内容与云端备份完全一致（同一套加密信封），扩展名 `.qsc`。
     *
     * @return 实际写入的令牌数量
     */
    suspend fun exportToUri(uri: Uri, tokens: List<TotpEntry>, password: CharArray): Int {
        val payload = BackupPayload(tokens = tokens.map { it.toBackupToken() })
        val envelope = BackupCrypto.encrypt(payload.toJson(), password)
        val name = displayName(uri)
        QLog.d(TAG, "本机导出 目标=$name 令牌=${tokens.size} 信封=${envelope.length}B")
        withContext(Dispatchers.IO) {
            // "wt" 表示截断重写：避免覆盖同名旧文件时残留尾部字节
            val out = context.contentResolver.openOutputStream(uri, "wt")
                ?: throw BackupMessageException(UiError.Res(R.string.backup_local_write_failed))
            out.use { it.write(envelope.toByteArray(Charsets.UTF_8)) }
        }
        QLog.d(TAG, "本机导出完成 $name")
        return tokens.size
    }

    /** 备份恢复结果：[entries] 为还原成功的条目，[skipped] 为被跳过的条数（未知类型/算法）。 */
    data class RestoreResult(val entries: List<TotpEntry>, val skipped: Int)

/**
 * 从本机文件恢复：读取 `.qsc` 文件 → 解密 → 还原令牌列表。
 *
 * @throws javax.crypto.AEADBadTagException 密码错误 / 文件被篡改
 * @throws BackupFormatException 信封版本 / KDF 不受支持（需升级 App）
 * @throws IOException 文件不可读或内容不是备份信封
 */
    suspend fun importFromUri(uri: Uri, password: CharArray): RestoreResult {
        val name = displayName(uri)
        val text = withContext(Dispatchers.IO) {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw BackupMessageException(UiError.Res(R.string.backup_local_read_failed))
            input.use { it.readBytes().toString(Charsets.UTF_8) }
        }
        QLog.d(TAG, "本机导入 来源=$name 读取=${text.length}B")
        if (text.isBlank()) throw BackupMessageException(UiError.Res(R.string.backup_local_file_empty))
        val plain = try {
            BackupCrypto.decrypt(text, password)
        } catch (e: javax.crypto.AEADBadTagException) {
            // 密码错误 / 文件被篡改：原样抛出，由上层提示「密码错误」
            throw e
        } catch (e: BackupFormatException) {
            // 格式不受支持（信封版本 / KDF 未知）：原样抛出，由上层提示「升级 App」
            throw e
        } catch (e: Exception) {
            // 压根不是本应用的加密信封（例如误选了普通 json / 文本文件）
            QLog.e(TAG, "本机导入失败：文件不是备份信封 $name → ${e.javaClass.simpleName}", e)
            throw BackupMessageException(UiError.Res(R.string.backup_local_not_qsc))
        }
        val payload = parseBackupPayload(plain)
        QLog.d(TAG, "本机导入解密完成 tokens=${payload.tokens.size} format=${payload.format}")
        val entries = payload.tokens.mapNotNull { it.toTotpEntry() }
        return RestoreResult(entries, payload.tokens.size - entries.size)
    }

    /** 查询 SAF Uri 的显示名（拿不到时返回空串）。 */
    fun displayName(uri: Uri): String = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }.getOrNull().orEmpty()

    /**
     * 彻底移除某个仓库：运行期驱动 + 本机密码 + 配置。
     * 同服务商下若一个仓库都不剩，则一并清掉该服务商的授权令牌（不会动远端备份文件）。
     *
     * @return 该服务商剩余的仓库数
     */
    fun removeConfig(config: BackupConfig): Int {
        releaseConfig(config.id)
        secrets.clearPassword(config.id)
        prefs.remove(config.id)
        val remaining = prefs.countByProvider(config.provider)
        if (remaining == 0) {
            udbTokenStore.clearToken(config.provider)
            QLog.d(TAG, "该服务商已无其它仓库，撤销授权 provider=${config.provider}")
        } else {
            QLog.d(TAG, "该服务商仍有 $remaining 个仓库，保留授权 provider=${config.provider}")
        }
        return remaining
    }

    /** 移除某个仓库配置时清理其运行期资源（不影响同服务商的其它仓库）。 */
    fun releaseConfig(configId: String) {
        synchronized(lock) {
            udbs.keys.filter { it.substringBefore('|') == configId }.forEach { prune(it) }
        }
    }

    private val lock = Any()
}

/**
 * 诊断包装：把底层驱动的异常打到 `[Backup]` 日志，并记住最近一次失败供 UI 提示。
 *
 * [WriteQueueDriver] 会把写失败的异常吞掉、留在队列里重试，不加这一层就只能看到
 * 「flush 后队列仍待写」，拿不到远端返回的状态码 / 响应体，无法区分「网络问题」和「令牌失效」。
 */
private class LoggedDriver(private val delegate: StorageDriver) : StorageDriver {

    override val name: String get() = "logged(${delegate.name})"

    @Volatile
    private var last: Exception? = null

    /** 最近一次失败的可读描述（未失败返回 null）。 */
    fun failureHint(): UiError? = last?.let { e ->
        when (e) {
            // 401 / 403 基本都是令牌问题，直接告诉用户重新授权，别让人去猜网络
            is UdbError.Api -> if (e.status == 401 || e.status == 403) {
                UiError.Res(R.string.backup_auth_rejected_fmt, e.status)
            } else {
                UiError.Res(R.string.backup_http_status_fmt, e.status)
            }
            // 兜底：非 HTTP 状态类异常（网络异常 / IO 异常等）。此前这里是 UiError.Text
            // 直接拼英文类名 + "unknown"，中文界面会冒出 `UnknownHostException` 这类
            // 英文技术名。改为本地化外壳包裹技术细节，与上面两个 *_fmt 分支保持一致。
            else -> UiError.Res(
                R.string.backup_generic_failed_fmt,
                e.message?.take(80) ?: e.javaClass.simpleName,
            )
        }
    }

    private suspend fun <T> trace(op: String, key: String, block: suspend () -> T): T =
        try {
            block().also { last = null }
        } catch (e: Exception) {
            last = e
            QLog.e(TAG, "远端 $op 失败 key=$key → ${e.javaClass.simpleName}: ${e.message}")
            throw e
        }

    override suspend fun getItem(key: String): String? = trace("get", key) { delegate.getItem(key) }

    override suspend fun setItem(key: String, value: String) =
        trace("set", key) { delegate.setItem(key, value) }

    override suspend fun removeItem(key: String) = trace("remove", key) { delegate.removeItem(key) }

    override suspend fun hasItem(key: String): Boolean = trace("has", key) { delegate.hasItem(key) }

    override suspend fun getKeys(): List<String> = trace("keys", "-") { delegate.getKeys() }
}
