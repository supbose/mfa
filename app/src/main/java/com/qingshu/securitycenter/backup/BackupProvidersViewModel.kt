package com.qingshu.securitycenter.backup

import android.app.Application
import android.net.Uri
import com.qingshu.securitycenter.QLog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.ui.common.UiError
import com.qingshu.securitycenter.ui.common.text
import com.qingshu.securitycenter.ui.update.withAppLocale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Logcat 过滤标签：`adb logcat -s [Backup]`。 */
private const val TAG = "[Backup]"

/**
 * 云备份首页（仓库列表）ViewModel：列出已添加的备份仓库及其授权 / 启用状态。
 *
 * 同一服务商可以添加多个仓库，每个仓库是一条独立配置（主键为 [BackupConfig.id]）。
 * 每次进入页面调用 [refresh]，从而在配置页保存返回后能立刻反映最新状态。
 */
class BackupProvidersViewModel(
    app: Application,
    private val manager: BackupManager,
) : AndroidViewModel(app) {

    var configs by mutableStateOf<List<BackupConfig>>(emptyList())
        private set

    /** 已授权的服务商集合（令牌按服务商保存，同服务商的仓库共享）。 */
    var authorizedProviders by mutableStateOf<Set<String>>(emptySet())
        private set

    private val _message = MutableStateFlow<UiError?>(null)
    val message: StateFlow<UiError?> = _message.asStateFlow()

    /** 待解密的导入文件（加密信封场景）：非空时 UI 弹出口令输入框。 */
    private val _pendingDecrypt = MutableStateFlow<String?>(null)
    val pendingDecrypt: StateFlow<String?> = _pendingDecrypt.asStateFlow()

    /**
     * 导入/导出任务进度：非空时 UI 弹出模态进度框（`BackupProgressDialog`）。
     * 任务结束（无论成败）置空关闭，结果经 [message] 提示。
     */
    var progress by mutableStateOf<BackupProgress?>(null)
        private set

    init {
        // 数据写入驱动列表实时刷新：新增 / 删除 / 导入 / 开关变更后立即反映，不依赖导航生命周期
        viewModelScope.launch { manager.prefs.changed.collect { refresh() } }
    }

    fun clearMessage() { _message.value = null }

    /** 对外设置一条提示消息（导出成功 / 失败 / 无内容等由调用方决定文案）。 */
    fun setMessage(ui: UiError) { _message.value = ui }

    fun clearPendingDecrypt() { _pendingDecrypt.value = null }

    fun refresh() {
        val list = manager.prefs.all()
        configs = list
        authorizedProviders = list.filter { manager.isAuthorized(it.provider) }
            .map { it.provider }
            .toSet()
        QLog.d(
            TAG,
            "仓库列表刷新 数量=${list.size} " +
                "明细=" + list.joinToString {
                    "${it.id}/${it.provider}(name=${it.name.ifBlank { "-" }},repo=${it.repo.ifBlank { "-" }}," +
                        "enabled=${it.enabled},auth=${manager.isAuthorized(it.provider)})"
                }
        )
    }

    /** 某服务商已添加的仓库数量。 */
    fun countOf(provider: String): Int = configs.count { it.provider == provider }

    /** 该服务商是否已授权。 */
    fun isAuthorized(provider: String): Boolean = authorizedProviders.contains(provider)

    /**
     * 新增一个仓库配置（同一服务商可多次添加），返回新的配置 id 供导航使用。
     * 名称先留空，由用户在配置页自定；列表会回退显示仓库路径。
     */
    fun add(provider: String): String {
        val id = newConfigId()
        QLog.d(TAG, "添加仓库配置 provider=$provider id=$id")
        manager.prefs.upsert(BackupConfig(id = id, provider = provider))
        refresh()
        return id
    }

    /**
     * 删除某个仓库（列表里的删除按钮）。
     *
     * 只清本机：配置 + 本机密码 + 运行期驱动；同服务商下若无其它仓库，才一并撤销授权令牌。
     * **不会**删除远端仓库里的备份文件（那是用户在云端的资产，要删请到备份列表页单条删除）。
     */
    fun remove(config: BackupConfig) {
        QLog.d(TAG, "删除仓库配置 id=${config.id} provider=${config.provider} name=${config.name}")
        val remaining = manager.removeConfig(config)
        refresh()
        _message.value = if (remaining == 0) {
            UiError.Res(R.string.backup_repo_deleted_revoked_fmt, config.displayName)
        } else {
            UiError.Res(R.string.backup_repo_deleted_fmt, config.displayName)
        }
    }

    // ---- JSON 文件批量导入 ----

    /**
     * 从 SAF 选中的 JSON 文件导入仓库配置（SAF 选择器回调）。
     *
     * 文件格式见 `docs/back-demo.json`：对象数组，字段 name/type/repo/token/branch/dir，
     * 允许注释；解析在 [RepoImport.parse]。取消选择（uri == null）直接忽略。
     */
    fun importFromUri(uri: Uri?) {
        if (uri == null) {
            QLog.d(TAG, "导入 JSON 取消")
            return
        }
        viewModelScope.launch {
            progress = BackupProgress(R.string.backup_progress_read_file)
            // 读文件 + 取显示名都在 IO，避免 contentResolver 同步 I/O 卡主线程
            val (text, name) = withContext(Dispatchers.IO) {
                val n = manager.displayName(uri)
                val t = runCatching {
                    getApplication<Application>().contentResolver.openInputStream(uri)
                        ?.use { it.readBytes().toString(Charsets.UTF_8) }
                }.onFailure { QLog.e(TAG, "导入 JSON 读取失败", it) }.getOrNull()
                t to n
            }
            if (text.isNullOrBlank()) {
                progress = null
                _message.value = UiError.Res(R.string.backup_import_read_failed)
                return@launch
            }
            QLog.d(TAG, "导入 JSON 文件=$name 大小=${text.length}B")
            // 加密信封不能直接解析，先记下待解密文本，由 UI 弹出口令输入框
            if (RepoConfigExchange.isEncryptedEnvelope(text)) {
                QLog.d(TAG, "导入文件为加密信封，等待用户输入口令")
                progress = null
                _pendingDecrypt.value = text
                return@launch
            }
            importPlainText(text)
        }
    }

    /**
     * 解析 + 落库整体放到 IO：EncryptedSharedPreferences 写令牌（整文件重加密）、
     * SharedPreferences 序列化、授权令牌读取都较重，放主线程会导致点击导入瞬间卡顿。
     * 解析失败直接提示并返回；成功则在主线程刷新列表 + 弹结果。
     * 进度：解析（35%）→ 合并落库（75%）→ 结束置空。
     */
    private suspend fun importPlainText(text: String) {
        progress = BackupProgress(R.string.backup_progress_parse, 0.35f)
        val result = parseImport(text)
        if (result == null) {
            progress = null
            return
        }
        progress = BackupProgress(R.string.backup_progress_merge, 0.75f)
        val outcome = withContext(Dispatchers.IO) { importReposIO(result) }
        progress = null
        refresh()
        _message.value = buildImportMessage(outcome)
    }

    /** IO 线程解析；解析失败直接设置提示并返回 null。 */
    private suspend fun parseImport(text: String): ImportParseResult? = withContext(Dispatchers.IO) {
        val inner = RepoConfigExchange.toInner(text)
        try {
            RepoImport.parse(inner)
        } catch (e: RepoImport.ParseException) {
            _message.value = e.ui
            null
        }
    }

    /**
     * 导入加密信封：用口令解密后再走与普通导入相同的落库逻辑。
     * 解密 + 落库都放在 IO 线程，避免 GCM 解密 / EncryptedSharedPreferences 写令牌卡主线程。
     * 口令错误时 GCM 校验失败，仅提示重新输入（保留待解密文本，便于重试）；解析失败同理。
     */
    fun importDecrypted(passphrase: String) {
        val enc = _pendingDecrypt.value ?: return
        viewModelScope.launch {
            progress = BackupProgress(R.string.backup_progress_decrypt, 0.3f)
            val result = withContext(Dispatchers.IO) {
                val inner = try {
                    RepoConfigExchange.decrypt(enc, passphrase)
                } catch (e: Exception) {
                    QLog.e(TAG, "导入解密失败（口令可能错误）", e)
                    _message.value = UiError.Res(R.string.backup_import_wrong_pass)
                    return@withContext null
                }
                try {
                    RepoImport.parse(inner)
                } catch (e: RepoImport.ParseException) {
                    _message.value = e.ui
                    return@withContext null
                }
            }
            // 解密 / 解析失败：保留 pendingDecrypt 便于重试，提示已在 IO 内设置
            if (result == null) {
                progress = null
                return@launch
            }
            progress = BackupProgress(R.string.backup_progress_merge, 0.75f)
            val outcome = withContext(Dispatchers.IO) { importReposIO(result) }
            progress = null
            _pendingDecrypt.value = null
            refresh()
            _message.value = buildImportMessage(outcome)
        }
    }

    /**
     * 构造导出文本：仅包含「已授权」的仓库（含其访问令牌），保证导出文件可再次导入还原。
     * 无任何已授权仓库时返回 null（调用方提示用户）。
     * passphrase 非 null/空 → 加密信封；否则 → 明文裸数组。
     */
    fun buildExportText(passphrase: String?): String? {
        val entries = manager.prefs.all().mapNotNull { c ->
            val token = manager.udbTokenStore.getToken(c.provider)
            if (token.isNullOrBlank()) null
            else ExportEntry(c.provider, c.name, c.repo, token, c.branch, c.dir)
        }
        if (entries.isEmpty()) return null
        return RepoConfigExchange.export(entries, passphrase)
    }

    /** 生成导出文本（IO + 进度提示）。无任何已授权仓库时返回 null（调用方提示用户）。 */
    suspend fun buildExportTextTracked(passphrase: String?): String? {
        progress = BackupProgress(R.string.backup_progress_build_config, 0.4f)
        val text = withContext(Dispatchers.IO) { buildExportText(passphrase) }
        progress = null
        return text
    }

    /**
     * 写出导出配置文件（IO + 进度提示），成功 / 失败经 [message] 提示。
     * 从页面协程迁到 VM：与导入共用同一 [progress] 通道，写入期间弹模态进度框。
     */
    suspend fun writeExportTo(uri: Uri, text: String) {
        progress = BackupProgress(R.string.backup_progress_write, 0.8f)
        val ok = withContext(Dispatchers.IO) {
            try {
                val out = getApplication<Application>().contentResolver.openOutputStream(uri)
                    ?: return@withContext false
                out.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                true
            } catch (e: Exception) {
                QLog.e(TAG, "导出配置文件写入失败", e)
                false
            }
        }
        progress = null
        _message.value = if (ok) {
            UiError.Res(R.string.backup_export_done)
        } else {
            UiError.Res(R.string.backup_export_write_failed)
        }
    }

    /**
     * 落库一批解析好的仓库（纯 I/O，应在 [Dispatchers.IO] 调用）。
     *
     * 合并策略：**覆盖优先 + 一次性原子合并**——读一次全量，内存里完成归并与建条，
     * 再经 [BackupPrefs.upsertAll] 锁内一次写回（逐条 upsert 是 N 次「读-改-写」，
     * 并发写交错时会整体覆盖、丢刚导入的条目，故必须一次写回）。
     *
     * - 与本机「服务商 + 仓库路径」（忽略大小写）相同的条目：用文件里的 name / branch / dir
     *   **覆盖**现有配置（保留原 id / enabled，路由与缓存命名空间不变）；
     *   文件内部重复出现同一条目时后者覆盖前者；
     * - 其余条目作为新增追加。
     *
     * 令牌策略（按服务商共享，**同样覆盖优先**）：文件令牌与本机现用令牌不同时以文件为准——
     * 用户可能在导出后更换过令牌，导入的意图就是把新令牌带过来；每个服务商只提示一次。
     *
     * 仅做数据落库，不触碰 Compose 状态；返回 [ImportOutcome] 供主线程刷新与提示。
     */
    private fun importReposIO(result: ImportParseResult): ImportOutcome {
        val notices = result.problems.toMutableList()
        val existing = manager.prefs.all()
        // 批内归并：同 provider+repo 后者覆盖前者（去重维度与本机一致）
        val merged = LinkedHashMap<String, ImportedRepo>()
        result.repos.forEach { e -> merged["${e.provider}|${e.repo.lowercase()}"] = e }
        val fileTokens = LinkedHashMap<String, String>() // provider → 文件令牌（后者覆盖前者）
        val batch = ArrayList<BackupConfig>(merged.size)
        var added = 0
        var updated = 0
        merged.values.forEach { e ->
            fileTokens[e.provider] = e.token
            val hit = existing.firstOrNull {
                it.provider == e.provider && it.repo.equals(e.repo, ignoreCase = true)
            }
            if (hit != null) {
                // 覆盖：保留原 id / enabled，仅同步文件里的展示字段
                batch += hit.copy(name = e.name, branch = e.branch, dir = e.dir)
                updated++
                QLog.d(TAG, "导入覆盖 id=${hit.id} provider=${e.provider} repo=${e.repo} " +
                    "branch=${e.branch} dir=${e.dir}")
            } else {
                batch += BackupConfig(
                    id = newConfigId(),
                    provider = e.provider,
                    name = e.name,
                    repo = e.repo,
                    branch = e.branch,
                    dir = e.dir,
                )
                added++
                QLog.d(TAG, "导入新增 provider=${e.provider} repo=${e.repo} " +
                    "branch=${e.branch} dir=${e.dir}")
            }
        }
        // 一次写回：整批原子合并进现有列表，并发写不会互相覆盖
        if (batch.isNotEmpty()) manager.prefs.upsertAll(batch)
        // 令牌按服务商共享：与现用不同即覆盖（用户可能已更换过令牌）
        val tokenUpdated = ArrayList<String>()
        fileTokens.forEach { (provider, token) ->
            val current = manager.udbTokenStore.getToken(provider)
            if (current != token) {
                manager.udbTokenStore.saveToken(provider, token)
                tokenUpdated += provider
                QLog.d(TAG, "导入覆盖令牌 provider=$provider（长度=${token.length}，内容不落日志）")
            }
        }
        tokenUpdated.forEach { p ->
            notices += UiError.Res(R.string.backup_import_token_updated_fmt, providerLabel(p))
        }
        QLog.d(TAG, "导入完成 新增=$added 覆盖=$updated 令牌更新=${tokenUpdated.size} 提示=${notices.size}")
        return ImportOutcome(added, updated, notices)
    }

    /** 导入结果（新增数 + 覆盖数 + 各条提示），供主线程拼提示。 */
    private data class ImportOutcome(val added: Int, val updated: Int, val notices: List<UiError>)

    /** 主线程：依据 [ImportOutcome] 拼出一次性提示文案。 */
    private fun buildImportMessage(outcome: ImportOutcome): UiError {
        // 复合结果消息（新增/覆盖汇总 + 多条提示拼接）是一次性 Toast，直接解析成文本透出
        val ctx = getApplication<Application>().withAppLocale()
        val summary = ctx.getString(R.string.backup_import_done2_fmt, outcome.added, outcome.updated)
        val notices = outcome.notices.map { it.text(ctx) }
        return when {
            outcome.added == 0 && outcome.updated == 0 && notices.isEmpty() ->
                UiError.Res(R.string.backup_import_none)
            notices.isEmpty() ->
                UiError.Res(R.string.backup_import_done2_fmt, outcome.added, outcome.updated)
            // 用换行而非「；」拼接：分号是中文标点，英文界面下会漏出全角符号；
            // 而 Toast 本身支持多行，换行既不依赖语言也更易读。
            else -> UiError.Text((listOf(summary) + notices).joinToString("\n"))
        }
    }
}

/** 工厂：从 AppContainer 注入 BackupManager。 */
class BackupProvidersVmFactory(
    private val app: Application,
    private val manager: BackupManager,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        BackupProvidersViewModel(app, manager) as T
}
