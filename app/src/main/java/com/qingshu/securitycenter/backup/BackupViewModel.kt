package com.qingshu.securitycenter.backup

import android.app.Application
import com.qingshu.securitycenter.QLog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.data.repository.TotpRepository
import com.qingshu.securitycenter.network.NetFeature
import com.qingshu.securitycenter.network.NetworkGate
import com.qingshu.securitycenter.network.OfflineBlockedException
import com.qingshu.securitycenter.ui.common.UiError
import com.qingshu.securitycenter.ui.common.text
import com.qingshu.udb.auth.GithubAuth
import com.qingshu.udb.sync.UdbSyncWorker
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Logcat 过滤标签：`adb logcat -s [Backup]`。 */
private const val TAG = "[Backup]"

/** 表单落盘防抖窗口：停止输入该时长后写一次，避免击键即写重复全量 JSON IO。 */
private const val PERSIST_DEBOUNCE_MS = 500L

/** 需要用户手工输入密码的操作（本机没存密码、或存的那份解密失败时使用）。 */
enum class PasswordOp { BACKUP, RESTORE }

/**
 * 单个备份仓库页的 ViewModel：管理该仓库的配置、授权（GitHub Device Flow 或 PAT）、
 * 备份密码加密的导出 / 导入、远端备份文件列表，以及后台同步调度。
 *
 * 安全约束：
 * - 云厂商 token 经 udb 的 [com.qingshu.udb.auth.TokenStore]（EncryptedSharedPreferences）加密存储；
 * - 备份密码默认加密保存在本机（[BackupSecrets]），添加仓库时输入一次，之后自动使用；
 *   本机没有（换机 / 重装）或解密失败时才再次询问。
 */
class BackupViewModel(
    app: Application,
    private val manager: BackupManager,
    private val totpRepository: TotpRepository,
    /** 本页面对应的仓库配置 id（"github"/"gitee" 服务商为其属性）。 */
    val configId: String,
) : AndroidViewModel(app) {

    private val ctx = app.applicationContext
    val githubClientId: String = ctx.getString(R.string.github_oauth_client_id).trim()

    /** 首次构造时的配置快照（用于回填表单）。 */
    private val initial: BackupConfig = manager.prefs.getById(configId)
        ?: BackupConfig(id = configId, provider = "github")

    /** 本页对应的服务商类型（"github" / "gitee"），由配置决定，页面生命周期内不变。 */
    val provider: String = initial.provider

    var displayName by mutableStateOf(initial.name)
    var repoName by mutableStateOf(initial.repo)
    var branch by mutableStateOf(initial.branch)
    var dir by mutableStateOf(initial.dir)
    var enabled by mutableStateOf(initial.enabled)

    var busy by mutableStateOf(false)

    /** 云端备份/恢复进度：非空时 UI 弹模态进度框，结束（成败皆可）置空。 */
    var progress by mutableStateOf<BackupProgress?>(null)
        private set
    var authorized by mutableStateOf(false)

    /** 已授权账号名（本次会话内校验得到的，仅用于展示）。 */
    var authorizedAs by mutableStateOf("")

    /** 已保存密码槽位是否存在（构造时只查键存在性，不触发解密）。 */
    var passwordSaved by mutableStateOf(manager.secrets.contains(configId))
        private set

    /** 远端备份文件列表（udb 单层 key，即仓库目录下的文件名）。 */
    var remoteKeys by mutableStateOf<List<String>>(emptyList())
        private set
    var loadingList by mutableStateOf(false)
        private set

    /** 需要用户手工输入密码的操作；UI 根据它弹出密码框。 */
    var manualPasswordOp by mutableStateOf<PasswordOp?>(null)
        private set

    /** 手工输入密码框里的提示词条。 */
    var manualPasswordHintRes by mutableStateOf<Int?>(null)
        private set

    /** GitHub Device Flow：引导框可见性 + 待用户填入的验证码与验证地址（均为字符串，避免跨模块暴露嵌套类型）。 */
    var showDeviceFlow by mutableStateOf(false)
    var deviceUri by mutableStateOf("")
    var deviceUserCode by mutableStateOf("")
    var polling by mutableStateOf(false)

    private val _message = MutableStateFlow<UiError?>(null)
    val message: StateFlow<UiError?> = _message.asStateFlow()

    fun clearMessage() { _message.value = null }

    /** 当前表单对应的配置对象。 */
    val config: BackupConfig
        get() = BackupConfig(
            id = configId,
            provider = provider,
            name = displayName.trim(),
            repo = repoName.trim(),
            branch = branch.trim().ifBlank { BackupDefaults.BRANCH },
            dir = dir.trim().ifBlank { BackupDefaults.DIR },
            enabled = enabled,
        )

    /** 页面标题：自定义名称优先。 */
    val title: String get() = config.displayName

    /** 仓库是否已填写。 */
    val isConfigured: Boolean get() = repoName.isNotBlank()

    /** 是否满足备份/恢复的前置条件。 */
    val ready: Boolean get() = authorized && isConfigured

    private val githubAuth = GithubAuth(githubClientId)

    /** 最近一次恢复是否用的是本机保存的密码（用于决定失败后是否改问用户）。 */
    private var restoreUsedSavedPassword = false

    /** 本机没有保存密码时，等待用户在密码框里输入后要恢复的那一份备份文件名。 */
    private var pendingRestoreKey: String? = null

    init {
        // 数据写入驱动「启用」开关实时刷新：配置页 / 备份页跨实例复用、返回时无需依赖导航生命周期，
        // 任一屏改动 enabled 立即同步到本屏内存态，消除「返回配置页开关没同步」的问题。
        viewModelScope.launch {
            manager.prefs.changed.collect {
                enabled = manager.prefs.getById(configId)?.enabled ?: enabled
            }
        }
        refreshAuthorized()
        QLog.d(
            TAG,
            "init config=$configId provider=$provider name=${displayName.ifBlank { "(未填)" }} " +
                "repo=${repoName.ifBlank { "(未填)" }} branch=$branch dir=$dir enabled=$enabled " +
                "authorized=$authorized 本机密码=${passwordSaved} githubClientId配置=${githubClientId.isNotBlank()}"
        )
    }

    fun refreshAuthorized() {
        authorized = manager.isAuthorized(provider)
        QLog.d(TAG, "refreshAuthorized config=$configId provider=$provider authorized=$authorized")
    }

    /**
     * 用持久化配置整体回填页面快照（名称 / 仓库 / 分支 / 目录 / 启用）+ 重新判定授权。
     *
     * 供**没有可编辑表单**的备份列表页（`backup-repo-$id`）在返回本屏时调用：该页会复用
     * 后台栈里的旧 VM 实例，其内存态停留在进页那一刻——配置页改名 / 换仓库 / 换目录后返回，
     * 标题、仓库行、以及 [refreshBackups] 实际查询的仓库都会是旧值（表现为「返回后显示没同步」）。
     * 配置页（`backup-config-$id`）有编辑态，**不要**调用本方法，否则会覆盖用户正在输入的内容。
     */
    fun reload() {
        val c = manager.prefs.getById(configId) ?: return
        displayName = c.name
        repoName = c.repo
        branch = c.branch
        dir = c.dir
        enabled = c.enabled
        QLog.d(
            TAG,
            "reload config=$configId name=${c.name.ifBlank { "-" }} repo=${c.repo.ifBlank { "-" }} " +
                "branch=$branch dir=$dir enabled=$enabled"
        )
        refreshAuthorized()
    }

    /**
     * 表单落盘：击键只更新内存态，停止输入 [PERSIST_DEBOUNCE_MS] 后写一次。
     *
     * [BackupPrefs.upsert] 每次都要读全量 JSON、解析、重建再写盘；击键即写会让
     * 主线程按字符数重复这套 IO，快速输入时掉帧。防抖把写次数从 O(击键) 降到
     * O(输入段)，[onCleared] 与 [save] 负责冲刷挂起的写入，不丢编辑。
     */
    private var persistJob: Job? = null

    private fun persist() {
        persistJob?.cancel()
        persistJob = viewModelScope.launch {
            delay(PERSIST_DEBOUNCE_MS)
            // 表单写入保留已持久化的 enabled，避免把别的实例刚开的开关覆盖掉
            manager.prefs.upsertPreservingEnabled(config)
        }
    }

    /** 立即冲刷未落盘的表单变更（显式保存与页面销毁前调用）。 */
    private fun flushPersist() {
        persistJob?.cancel()
        persistJob = null
        // 表单写入保留已持久化的 enabled，避免把别的实例刚开的开关覆盖掉
        manager.prefs.upsertPreservingEnabled(config)
    }

    override fun onCleared() {
        // viewModelScope 在 onCleared 前已取消，防抖任务不会执行，此处同步落盘兜底。
        // 用 upsertPreservingEnabled：只读回自己改过的表单字段，绝不回写内存态 enabled，
        // 否则「更早创建、enabled 仍为 false」的备份页实例会在退出时把开关覆盖回关。
        persistJob?.cancel()
        manager.prefs.upsertPreservingEnabled(config)
        super.onCleared()
    }

    /** 供表单编辑后调用：更新内存态并防抖落盘。 */
    fun onName(v: String) { displayName = v; persist() }
    fun onRepo(v: String) { repoName = v; persist() }
    fun onBranch(v: String) { branch = v; persist() }
    fun onDir(v: String) { dir = v; persist() }

    /** 显式保存：规范化并立即落盘。 */
    fun save(): Boolean {
        if (!isConfigured) {
            QLog.w(TAG, "save 中止：仓库未填写 config=$configId")
            _message.value = UiError.Res(R.string.backup_need_config)
            return false
        }
        displayName = config.name
        repoName = config.repo
        branch = config.branch
        dir = config.dir
        flushPersist()
        QLog.d(TAG, "save 完成 config=$configId name=${displayName.ifBlank { "-" }} repo=$repoName branch=$branch dir=$dir")
        return true
    }

    // ---- 备份密码（本机保存） ----

    /** 在本机保存密码（加密存储），之后备份/恢复不再询问。 */
    fun setPassword(password: CharArray) {
        manager.secrets.savePassword(configId, password)
        passwordSaved = true
        // 保存密码后立刻触发一次自动备份：之前因缺密码被跳过、保留下来的脏标记
        // 此刻可真正落盘，避免「改了数据却要等下次再改才备份」的空窗。
        BackupDirtySync.markDirty(ctx)
        _message.value = UiError.Res(R.string.backup_pwd_saved_local)
    }

    /** 清除本机保存的密码（之后每次备份/恢复都需输入）。 */
    fun clearSavedPassword() {
        manager.secrets.clearPassword(configId)
        passwordSaved = false
        _message.value = UiError.Res(R.string.backup_pwd_cleared)
    }

    // ---- 授权 ----

    fun applyEnabled(on: Boolean) {
        // 注意：此处**不**拦截「纯本地模式 / 未单独放行云备份」——enabled 表达的是用户意图，
        // 真正的联网闸门在 Worker 运行时（UdbSyncWorker 经 UdbGate、BackupDirtyWorker 经 NetworkGate
        // 判定），放行后自动备份自然生效。若提前 return，开关会被 Compose 重读 checked 弹回 OFF，
        // 表现为「自动备份自己关掉了」且偏好根本没落盘。
        if (on && !ready) {
            QLog.w(TAG, "applyEnabled 中止：未授权或未配置 config=$configId")
            _message.value = UiError.Res(R.string.backup_enable_not_ready)
            return
        }
        QLog.d(TAG, "启用开关 config=$configId -> $on")
        enabled = on
        // 开关走独立、原子的 setEnabled 写入，避免被本实例或其它实例的表单 upsert 覆盖；
        // 之后 flushPersist 用 upsertPreservingEnabled 保留这条已落盘的 enabled，并顺带落盘表单字段。
        manager.prefs.setEnabled(configId, on)
        flushPersist()
        if (on) {
            UdbSyncWorker.schedule(ctx)
            // 启用即触发一次自动备份：把本机已有的令牌集立即推到云端，
            // 否则「开启备份」后只要不再改令牌就永远没有首份备份。
            // 若本机尚未存密码，Worker 会跳过并保留脏标记，待用户设密码后由下次变更再触发。
            BackupDirtySync.markDirty(ctx)
        }
        _message.value = UiError.Res(if (on) R.string.backup_enabled_on else R.string.backup_enabled_off)
    }

    fun startDeviceFlow() {
        QLog.d(TAG, "deviceFlow 请求 config=$configId provider=$provider")
        // 纯本地模式：Device Flow 属云端备份族，需先单独放行才可用
        if (!NetworkGate.allow(NetFeature.GITHUB_AUTH)) {
            QLog.w(TAG, "deviceFlow 中止：纯本地模式未放行云端备份 config=$configId")
            _message.value = UiError.Res(NetworkGate.blockMessageRes(NetFeature.GITHUB_AUTH))
            return
        }
        if (provider != "github") {
            _message.value = UiError.Res(R.string.backup_gitee_use_pat)
            return
        }
        if (githubClientId.isBlank()) {
            QLog.w(TAG, "deviceFlow 中止：未配置 github_oauth_client_id")
            _message.value = UiError.Res(R.string.backup_no_oauth_client)
            return
        }
        if (!isConfigured) {
            QLog.w(TAG, "deviceFlow 中止：仓库未填写")
            _message.value = UiError.Res(R.string.backup_need_config)
            return
        }
        viewModelScope.launch {
            busy = true
            try {
                val dc = githubAuth.requestDeviceCode()
                deviceUri = dc.verificationUri
                deviceUserCode = dc.userCode
                showDeviceFlow = true
                polling = true
                QLog.d(TAG, "deviceFlow 拿到 deviceCode，等待用户在浏览器确认 uri=${dc.verificationUri}")
                val token = githubAuth.pollForToken(dc)
                manager.udbTokenStore.saveToken("github", token)
                authorized = true
                authorizedAs = ""
                showDeviceFlow = false
                polling = false
                QLog.d(TAG, "deviceFlow 授权成功，令牌已加密写入 udbTokenStore")
                _message.value = UiError.Res(R.string.backup_github_auth_ok)
            } catch (e: OfflineBlockedException) {
                showDeviceFlow = false
                polling = false
                _message.value = UiError.Res(NetworkGate.blockMessageRes(e.feature))
            } catch (e: Exception) {
                showDeviceFlow = false
                polling = false
                QLog.e(TAG, "deviceFlow 授权失败", e)
                _message.value = UiError.Res(R.string.backup_auth_failed_fmt, e.message ?: e.javaClass.simpleName)
            } finally {
                busy = false
            }
        }
    }

    fun cancelDeviceFlow() {
        QLog.d(TAG, "deviceFlow 用户取消")
        showDeviceFlow = false
        polling = false
    }

    /**
     * 保存并校验访问令牌：先向服务商 `/user` 发一次请求，
     * 令牌无效 / 权限不足会立刻报错，而不是等到备份时才失败。
     */
    fun authorizePat(pat: String) {
        val t = pat.trim()
        if (t.isBlank()) {
            QLog.w(TAG, "authorizePat 中止：令牌为空")
            _message.value = UiError.Res(R.string.backup_pat_empty)
            return
        }
        viewModelScope.launch {
            busy = true
            try {
                val login = BackupTokenCheck.verifyToken(provider, t)
                manager.udbTokenStore.saveToken(provider, t)
                authorized = true
                authorizedAs = login
                QLog.d(TAG, "authorizePat provider=$provider 校验通过并已保存（长度=${t.length}，不回显内容）")
                _message.value = UiError.Res(R.string.backup_pat_verified_fmt, providerLabel(provider), login)
            } catch (e: OfflineBlockedException) {
                authorized = manager.isAuthorized(provider)
                _message.value = UiError.Res(NetworkGate.blockMessageRes(e.feature))
            } catch (e: Exception) {
                authorized = manager.isAuthorized(provider)
                QLog.e(TAG, "authorizePat 校验失败 provider=$provider", e)
                _message.value = when (e) {
                    is BackupMessageException -> e.ui
                    // 有意让服务端 / udb 的原文透出：后端 error.message 与 udb 的
                    // UdbError 文案本身就是中文，比本地兜底词条更具体（例如
                    // 「请求参数非法: 该通道未绑定」）。不要改成 UiError.Res，
                    // 否则用户只能看到笼统的「令牌校验失败」。
                    else -> e.message?.let { UiError.Text(it) } ?: UiError.Res(R.string.backup_pat_check_failed)
                }
            } finally {
                busy = false
            }
        }
    }

    /**
     * 保存后做一次仓库预检：令牌能否读、有没有写权限、分支是否存在。
     *
     * 这几项正是「备份总是失败」的常见原因，提前查清比事后猜要省事得多。
     * 未授权时跳过（允许先配置仓库、稍后再授权）。[onDone] 在主线程回调。
     */
    fun verifyRepo(onDone: (Boolean) -> Unit) {
        val token = manager.udbTokenStore.getToken(provider)
        if (!authorized || token.isNullOrBlank()) {
            QLog.d(TAG, "verifyRepo 跳过：未授权 config=$configId")
            onDone(true)
            return
        }
        val c = config
        viewModelScope.launch {
            busy = true
            try {
                val summary = BackupTokenCheck.verifyRepo(provider, token, c.repo, c.branch)
                QLog.d(TAG, "verifyRepo 通过 config=$configId ${summary.text(ctx)}")
                _message.value = summary
                onDone(true)
            } catch (e: OfflineBlockedException) {
                QLog.e(TAG, "verifyRepo 失败 config=$configId", e)
                _message.value = UiError.Res(NetworkGate.blockMessageRes(e.feature))
                onDone(false)
            } catch (e: BackupMessageException) {
                QLog.e(TAG, "verifyRepo 失败 config=$configId", e)
                _message.value = e.ui
                onDone(false)
            } catch (e: Exception) {
                QLog.e(TAG, "verifyRepo 失败 config=$configId", e)
                // 同上：优先透出服务端 / udb 的中文原文，本地词条仅作兜底。
                _message.value = e.message?.let { UiError.Text(it) } ?: UiError.Res(R.string.backup_repo_check_failed)
                onDone(false)
            } finally {
                busy = false
            }
        }
    }

    /** 撤销授权：清掉本服务商的令牌（同服务商下所有仓库都会变为未授权）。 */
    fun revoke() {
        QLog.d(TAG, "revoke provider=$provider")
        manager.udbTokenStore.clearToken(provider)
        authorized = false
        authorizedAs = ""
        QLog.d(TAG, "revoke 完成 provider=$provider")
        _message.value = UiError.Res(R.string.backup_revoked)
    }

    /** 拉取远端仓库备份目录下的文件列表。 */
    fun refreshBackups() {
        if (!isConfigured) {
            remoteKeys = emptyList()
            return
        }
        if (!authorized) {
            remoteKeys = emptyList()
            QLog.w(TAG, "refreshBackups 跳过：未授权 config=$configId")
            return
        }
        QLog.d(TAG, "refreshBackups 请求 config=$configId")
        viewModelScope.launch {
            loadingList = true
            try {
                remoteKeys = manager.listBackups(config)
                QLog.d(TAG, "refreshBackups 完成 数量=${remoteKeys.size}")
            } catch (e: OfflineBlockedException) {
                _message.value = UiError.Res(NetworkGate.blockMessageRes(e.feature))
            } catch (e: BackupMessageException) {
                _message.value = e.ui
            } catch (e: Exception) {
                QLog.e(TAG, "refreshBackups 失败", e)
                _message.value = UiError.Res(R.string.backup_list_load_failed_fmt, e.message ?: e.javaClass.simpleName)
            } finally {
                loadingList = false
            }
        }
    }

    // ---- 备份 / 恢复 ----

    /**
     * 立即备份：本机有保存的密码就直接用，没有才弹框让用户输入。
     */
    fun requestBackup() {
        viewModelScope.launch {
            // getPassword 触发 Keystore 解密，下沉 IO 线程，避免主线程卡顿
            val saved = withContext(Dispatchers.IO) { manager.secrets.getPassword(configId) }
            if (saved != null) {
                QLog.d(TAG, "requestBackup 使用本机保存的密码 config=$configId")
                doBackup(saved)
            } else {
                QLog.d(TAG, "requestBackup 本机无密码，改为询问用户 config=$configId")
                askPassword(PasswordOp.BACKUP, R.string.backup_pwd_hint_save_local)
            }
        }
    }

    /**
     * 恢复备份：默认恢复**最近一次**的 `.qsc` 备份。
     *
     * 本机有保存的密码就直接用；若那份密码解不开（例如备份来自另一台设备用别的密码加密），
     * 会再问一次正确的密码。想恢复某一份具体的备份，用列表里每一行的「恢复」。
     */
    fun requestRestore() {
        remoteKeys.firstOrNull()?.let { restoreBackup(it); return }
        // 列表可能还没读到或确实为空：回查一次远端（含旧版固定文件名的兜底）
        QLog.d(TAG, "requestRestore 列表为空，回查远端 config=$configId")
        viewModelScope.launch {
            val key = try {
                manager.latestBackupKey(config)
            } catch (e: Exception) {
                QLog.e(TAG, "requestRestore 回查远端失败", e)
                null
            }
            if (key == null) {
                _message.value = UiError.Res(R.string.backup_none_yet)
            } else {
                restoreBackup(key)
            }
        }
    }

    /** 恢复指定的某一份备份（列表里点某条）。 */
    fun restoreBackup(key: String) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { manager.secrets.getPassword(configId) }
            if (saved != null) {
                restoreUsedSavedPassword = true
                QLog.d(TAG, "restoreBackup 使用本机保存的密码 config=$configId key=$key")
                doRestore(saved, key)
            } else {
                restoreUsedSavedPassword = false
                pendingRestoreKey = key
                QLog.d(TAG, "restoreBackup 本机无密码，改为询问用户 config=$configId key=$key")
                askPassword(PasswordOp.RESTORE, R.string.backup_pwd_hint_restore)
            }
        }
    }

    private fun askPassword(op: PasswordOp, hintRes: Int) {
        manualPasswordHintRes = hintRes
        manualPasswordOp = op
    }

    /** 关闭密码输入框（用户取消）。 */
    fun dismissPasswordPrompt() {
        manualPasswordOp = null
    }

    /** 密码框确认（恢复）：用之前选定的那份备份；没选定就取最近的一份。 */
    fun submitRestorePassword(pwd: CharArray) {
        val key = pendingRestoreKey
        pendingRestoreKey = null
        if (key != null) {
            doRestore(pwd, key)
            return
        }
        QLog.d(TAG, "submitRestorePassword 未指定文件，回查最近备份 config=$configId")
        viewModelScope.launch {
            val latest = runCatching { manager.latestBackupKey(config) }.getOrNull()
            if (latest == null) {
                // 未进入 doRestore，本路径自行擦除入参明文
                pwd.fill('\u0000')
                _message.value = UiError.Res(R.string.backup_none_yet)
            } else {
                doRestore(pwd, latest)
            }
        }
    }

    fun doBackup(password: CharArray) {
        QLog.d(TAG, "doBackup 触发 config=$configId")
        viewModelScope.launch {
            busy = true
            try {
                progress = BackupProgress(R.string.backup_progress_prepare, 0.15f)
                val tokens = totpRepository.getAllEntries()
                // 每次备份写一个新文件：`2026-9-13-16-12-4.qsc`，历史备份不会被覆盖
                val key = backupFileName()
                progress = BackupProgress(R.string.backup_progress_upload, 0.5f)
                manager.exportTokens(config, tokens, password, key)
                // 备份成功即记住密码：下次不用再输
                manager.secrets.savePassword(configId, password)
                passwordSaved = true
                UdbSyncWorker.schedule(ctx)
                progress = null
                QLog.d(TAG, "doBackup 成功 tokens=${tokens.size} key=$key 密码已存本机")
                _message.value = UiError.Res(R.string.backup_done_fmt, tokens.size, key)
                refreshBackups()
                // 保留策略：新增了文件才可能超限，备份成功后顺手裁剪到最近 N 份；
                // 失败静默（不影响本次备份结果），下次备份或手动清理再补
                try {
                    manager.pruneBackups(config)
                } catch (e: Exception) {
                    QLog.w(TAG, "备份后自动裁剪失败（忽略）", e)
                }
            } catch (e: OfflineBlockedException) {
                QLog.e(TAG, "doBackup 失败", e)
                _message.value = UiError.Res(NetworkGate.blockMessageRes(e.feature))
            } catch (e: BackupMessageException) {
                QLog.e(TAG, "doBackup 失败", e)
                _message.value = e.ui
            } catch (e: Exception) {
                QLog.e(TAG, "doBackup 失败", e)
                _message.value = UiError.Res(R.string.backup_failed_fmt, e.message ?: e.javaClass.simpleName)
            } finally {
                // 明文密码用后立即擦除（数组为本次独占：getPassword 每次返回新数组，
                // UI 侧传 toCharArray() 新副本），与 BackupDirtySync 的擦除语义一致
                password.fill('\u0000')
                progress = null
                busy = false
            }
        }
    }

    fun doRestore(password: CharArray, key: String) {
        QLog.d(TAG, "doRestore 触发 config=$configId key=$key")
        viewModelScope.launch {
            busy = true
            try {
                progress = BackupProgress(R.string.backup_progress_download, 0.3f)
                // 下载 + PBKDF2 解密整体下沉 IO（importTokens 内部下载走 IO，解密在调用线程）
                val imported = withContext(Dispatchers.IO) { manager.importTokens(config, password, key) }
                progress = BackupProgress(R.string.backup_progress_restore, 0.85f)
                val added = totpRepository.importEntries(imported.entries)
                // 解密成功说明密码正确，记到本机，下次直接用
                manager.secrets.savePassword(configId, password)
                passwordSaved = true
                progress = null
                QLog.d(TAG, "doRestore 成功 云端拉取=${imported.entries.size} 跳过=${imported.skipped} 本地新增=$added 密码已存本机")
                _message.value = when {
                    imported.entries.isEmpty() -> UiError.Res(R.string.backup_restore_empty_fmt, key)
                    added > 0 -> if (imported.skipped > 0) {
                        UiError.Res(R.string.backup_restore_skipped, added, imported.skipped)
                    } else {
                        UiError.Res(R.string.backup_restore_done, added)
                    }
                    else -> UiError.Res(R.string.backup_restore_nothing_new)
                }
            } catch (e: OfflineBlockedException) {
                QLog.e(TAG, "doRestore 失败", e)
                _message.value = UiError.Res(NetworkGate.blockMessageRes(e.feature))
            } catch (e: Exception) {
                // AEADBadTagException → 密码错误 / 数据被篡改；BackupFormatException → 格式过新
                QLog.e(TAG, "doRestore 失败", e)
                when (e) {
                    is javax.crypto.AEADBadTagException ->
                        if (restoreUsedSavedPassword) {
                            // 本机存的那份密码解不开这份备份：问用户要正确的密码
                            restoreUsedSavedPassword = false
                            manager.secrets.clearPassword(configId)
                            passwordSaved = false
                            QLog.w(TAG, "本机保存的密码无法解密该备份，已清除并改由用户输入")
                            _message.value = UiError.Res(R.string.backup_saved_pwd_not_match)
                            pendingRestoreKey = key
                            askPassword(PasswordOp.RESTORE, R.string.backup_pwd_hint_restore_other)
                        } else {
                            _message.value = UiError.Res(R.string.backup_restore_wrong_pwd)
                        }
                    is BackupFormatException ->
                        _message.value = UiError.Res(R.string.backup_format_unsupported)
                    is BackupMessageException ->
                        _message.value = e.ui
                    else ->
                        _message.value = UiError.Res(R.string.backup_restore_failed_fmt, e.message ?: e.javaClass.simpleName)
                }
            } finally {
                password.fill('\u0000')
                progress = null
                busy = false
            }
        }
    }

    /** 删除远端某个备份文件。 */
    fun removeBackup(key: String) {
        QLog.d(TAG, "removeBackup 请求 config=$configId key=$key")
        viewModelScope.launch {
            busy = true
            try {
                manager.deleteBackup(config, key)
                _message.value = UiError.Res(R.string.backup_delete_done_fmt, key)
                refreshBackups()
            } catch (e: BackupMessageException) {
                QLog.e(TAG, "removeBackup 失败", e)
                _message.value = e.ui
            } catch (e: Exception) {
                QLog.e(TAG, "removeBackup 失败", e)
                _message.value = UiError.Res(R.string.backup_delete_failed_fmt, e.message ?: e.javaClass.simpleName)
            } finally {
                busy = false
            }
        }
    }

    /**
     * 手动清理（保留策略，P1-3）：只保留最近 [DEFAULT_KEEP_BACKUPS] 份，
     * 更旧的逐个删除。备份文件只增不减，旧密钥长期留在第三方仓库是安全隐患。
     */
    fun pruneBackups() {
        QLog.d(TAG, "pruneBackups 请求 config=$configId")
        viewModelScope.launch {
            busy = true
            try {
                val removed = manager.pruneBackups(config)
                _message.value = if (removed == 0) {
                    UiError.Res(R.string.backup_prune_none, DEFAULT_KEEP_BACKUPS)
                } else {
                    UiError.Res(R.string.backup_prune_done, removed, DEFAULT_KEEP_BACKUPS)
                }
                refreshBackups()
            } catch (e: BackupMessageException) {
                QLog.e(TAG, "pruneBackups 失败", e)
                _message.value = e.ui
            } catch (e: Exception) {
                QLog.e(TAG, "pruneBackups 失败", e)
                _message.value = UiError.Res(R.string.backup_prune_failed, e.message ?: e.javaClass.simpleName)
            } finally {
                busy = false
            }
        }
    }

    /**
     * 移除本仓库：清配置 + 摘驱动 + 清本机密码。
     * 同服务商下若还有其它仓库，则保留该服务商的授权令牌；一个都不剩时才一并撤销。
     * 不会删除远端仓库里已有的备份文件。
     */
    fun removeConfig() {
        QLog.d(TAG, "removeConfig config=$configId provider=$provider")
        manager.removeConfig(config)
        authorized = false
        enabled = false
        remoteKeys = emptyList()
        _message.value = UiError.Res(R.string.backup_removed)
    }
}

/** 工厂：从 AppContainer 注入 BackupManager 与 TotpRepository（按仓库配置 id 构造）。 */
class BackupVmFactory(
    private val app: Application,
    private val manager: BackupManager,
    private val totpRepository: TotpRepository,
    private val configId: String,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        BackupViewModel(app, manager, totpRepository, configId) as T
}
