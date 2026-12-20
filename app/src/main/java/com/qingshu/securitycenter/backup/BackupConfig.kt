package com.qingshu.securitycenter.backup

import android.content.Context
import android.content.SharedPreferences
import com.qingshu.securitycenter.QLog
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Logcat 过滤标签：`adb logcat -s [Backup]`。 */
private const val TAG = "[Backup]"

/**
 * 备份仓库的缺省值 —— **单一事实源**。
 *
 * 此前 "main" 与 "/qingshu-backup" 在 [BackupConfig] 的构造默认值、[BackupPrefs]
 * 的旧记录兜底与旧版迁移、[RepoImport] 的 JSON 解析兜底、[BackupViewModel] 的表单
 * 兜底里各写了一份（共 6 处）。改默认目录要同步改 6 处，漏一处就会出现
 * 「新建配置用新目录、老配置仍写旧目录」的静默分裂，且两端都以为自己是对的。
 * 统一收敛到这里，改一处即可。
 */
object BackupDefaults {
    /** 默认分支名。 */
    const val BRANCH = "main"

    /** 云端默认备份目录。 */
    const val DIR = "/qingshu-backup"
}

/** 已支持的备份服务商。 */
val BACKUP_PROVIDERS: List<String> = listOf("github", "gitee")

/** 服务商展示名。 */
fun providerLabel(provider: String): String = when (provider) {
    "gitee" -> "Gitee"
    "github" -> "GitHub"
    else -> provider
}

/** 生成一个新的仓库配置 id（路由 / 数据存储 / 缓存命名空间的主键）。 */
fun newConfigId(): String = "c" + UUID.randomUUID().toString().replace("-", "").take(10)

/**
 * 单个备份仓库的配置（非敏感部分）。
 *
 * 注意：provider 的访问令牌 **不** 存这里，而是存在 udb 的 [com.qingshu.udb.auth.TokenStore]
 * （EncryptedSharedPreferences）；备份密码存在 [BackupSecrets]（同样加密）。
 * 本配置只保存名称 / 仓库 / 分支等非敏感信息，用普通 SharedPreferences 即可。
 *
 * **同一服务商可以添加多个仓库**，因此主键是 [id] 而不是 provider：
 * 「GitHub 个人仓库」和「GitHub 工作仓库」是两条独立配置，互不影响。
 */
data class BackupConfig(
    /** 唯一主键（路由参数 / 驱动缓存命名空间）。 */
    val id: String,
    /** "github" | "gitee"。 */
    val provider: String,
    /** 用户自定义名称（可空，空则回退到仓库路径）。 */
    val name: String = "",
    /** owner/repo。 */
    val repo: String = "",
    val branch: String = BackupDefaults.BRANCH,
    val dir: String = BackupDefaults.DIR,
    val enabled: Boolean = false,
) {
    /** 仓库是否已填写（填写后才允许授权校验 / 备份 / 恢复）。 */
    val isConfigured: Boolean get() = repo.isNotBlank()

    /** 列表与标题使用的展示名：自定义名称 → 仓库路径 → 服务商名。 */
    val displayName: String
        get() = name.trim().ifBlank { repo.trim() }.ifBlank { providerLabel(provider) }

    /** 驱动缓存命名空间的唯一键：同一配置换仓库/分支/目录即视为不同实例。 */
    val cacheKey: String get() = "$id|$provider|$repo|$branch|$dir"
}

/**
 * 备份仓库配置持久化（普通 SharedPreferences，内容不含密钥）。
 *
 * 支持同一服务商下多个仓库，历史版本只支持单条配置，首次读取时会自动迁移为列表
 * （[migrateLegacy] 处理更早的单键格式，[parse] 为没有 id 的旧记录补上 id），旧数据不丢。
 */
class BackupPrefs(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("qingshu_backup", Context.MODE_PRIVATE)

    /**
     * 读-改-写互斥锁：所有写路径（[upsertAll]/[remove]）都是「读全量 → 内存改 → 整体写回」，
     * 不加锁时两个并发写各自基于旧快照写回，后写整体覆盖先写，刚落库的条目会被无声抹掉
     * （批量 JSON 导入期间防抖落盘 / onCleared 兜底 upsert 交错即触发）。
     */
    private val lock = Any()

    /**
     * 任意仓库配置（含 enabled 开关）写入后发射，供各备份屏实时刷新。
     * extraBufferCapacity=1：即便此刻没有 collector，也不丢最近一次变更。
     *
     * 此前各屏只在「进入时 / ON_RESUME」手动 refresh 一次快照，复用后台栈里旧 VM 实例时
     * 其内存态 `enabled` 仍是进页时的老值，表现为「返回配置页开关没同步」。改为由数据写入
     * 驱动刷新，不依赖导航生命周期，彻底消除这一类问题。
     */
    private val _changed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val changed: SharedFlow<Unit> = _changed.asSharedFlow()

    /** 已添加的备份仓库列表（顺序即用户添加顺序）。 */
    fun all(): List<BackupConfig> = synchronized(lock) { read() }

    fun getById(id: String): BackupConfig? = all().firstOrNull { it.id == id }

    /** 某服务商下已添加的仓库数量。 */
    fun countByProvider(provider: String): Int = all().count { it.provider == provider }

    /** 新增或更新某个仓库配置（按 [BackupConfig.id] 匹配）。 */
    fun upsert(config: BackupConfig) = upsertAll(listOf(config))

    /**
     * 批量原子合并写入：锁内读一次全量，内存里按 [BackupConfig.id] 合并后**一次写回**。
     *
     * 逐条 [upsert] 是 N 次「读-改-写」，竞态窗口随条数放大；批量导入走这里，
     * 把窗口压缩到 1 次（配合 [lock] 串行化，导入期间任何并发写都不会互相覆盖）。
     */
    fun upsertAll(configs: List<BackupConfig>) {
        synchronized(lock) {
            val list = read().toMutableList()
            configs.forEach { c ->
                val idx = list.indexOfFirst { it.id == c.id }
                if (idx >= 0) list[idx] = c else list.add(c)
            }
            write(list)
        }
    }

    /**
     * 仅更新某个仓库配置的「启用」开关，读-改-写原子。
     *
     * 与表单字段的 [upsertPreservingEnabled] 分离，是为了修一个真实的踩踏 bug：
     * 配置页（key=`backup-config-$id`）与备份页（key=`backup-repo-$id`）会各自持有
     * 同一个 configId 的 [BackupViewModel]，两者都在内存里存一份 `enabled`，
     * 并在 [onCleared] 用整条 [upsert] 覆盖落盘。先开开关后退出备份页时，
     * 备份页那份「更早创建、enabled 仍为 false」的实例会把自己的 false 覆盖回去，
     * 表现为「开启自动备份、退出页面又自动关掉」。此方法与表单写入解耦后，
     * `enabled` 的写入只走这里，表单写入不再触碰它。
     */
    fun setEnabled(configId: String, on: Boolean) {
        synchronized(lock) {
            val list = read().toMutableList()
            val idx = list.indexOfFirst { it.id == configId }
            if (idx >= 0) {
                list[idx] = list[idx].copy(enabled = on)
            } else {
                // 尚无配置条目（极端：先开开关、后填表）时建最小占位，provider 待 save 补全
                list.add(BackupConfig(id = configId, provider = "github", enabled = on))
            }
            write(list)
        }
    }

    /**
     * 合并写入表单字段，但「启用」开关以已持久化的为准——防止本实例内存态 `enabled`
     * （可能落后于其它实例）在 [onCleared] / 防抖落盘时把别人刚置的 `true` 覆盖回 `false`。
     * 新建条目（尚无可合并的已存记录）时直接采用入参，保持原有语义。
     */
    fun upsertPreservingEnabled(config: BackupConfig) {
        synchronized(lock) {
            val list = read().toMutableList()
            val idx = list.indexOfFirst { it.id == config.id }
            val merged = if (idx >= 0) config.copy(enabled = list[idx].enabled) else config
            if (idx >= 0) list[idx] = merged else list.add(merged)
            write(list)
        }
    }

    /** 移除某个仓库配置（只清配置，不动远端仓库、授权令牌与本机密码）。 */
    fun remove(id: String) {
        QLog.d(TAG, "移除仓库配置 id=$id")
        synchronized(lock) { write(read().filterNot { it.id == id }) }
    }

    // ---- 内部实现（read/write/migrateLegacy 必须在 [lock] 内调用）----

    private fun read(): List<BackupConfig> {
        val raw = prefs.getString(KEY_PROVIDERS, null) ?: return migrateLegacy()
        return runCatching { parse(raw) }.getOrElse {
            QLog.e(TAG, "解析仓库配置失败，已回退为空列表", it)
            emptyList()
        }
    }

    private fun write(list: List<BackupConfig>) {
        val arr = JSONArray()
        list.forEach { c ->
            arr.put(
                JSONObject().apply {
                    put("id", c.id)
                    put("provider", c.provider)
                    put("name", c.name)
                    put("repo", c.repo)
                    put("branch", c.branch)
                    put("dir", c.dir)
                    put("enabled", c.enabled)
                }
            )
        }
        prefs.edit().putString(KEY_PROVIDERS, arr.toString()).apply()
        _changed.tryEmit(Unit)
    }

    private fun parse(raw: String): List<BackupConfig> {
        val arr = JSONArray(raw)
        val out = ArrayList<BackupConfig>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val provider = o.optString("provider", "").trim()
            if (provider.isEmpty()) continue
            out.add(
                BackupConfig(
                    // 旧版本没有 id：用 provider 兜底，保证升级后原有配置的路由/缓存仍然可用
                    id = o.optString("id", "").ifBlank { provider },
                    provider = provider,
                    name = o.optString("name", ""),
                    repo = o.optString("repo", ""),
                    branch = o.optString("branch", BackupDefaults.BRANCH).ifBlank { BackupDefaults.BRANCH },
                    dir = o.optString("dir", BackupDefaults.DIR).ifBlank { BackupDefaults.DIR },
                    enabled = o.optBoolean("enabled", false),
                )
            )
        }
        return out
    }

    /** 旧版单配置键 → 列表；迁移后删除旧键。 */
    private fun migrateLegacy(): List<BackupConfig> {
        val provider = prefs.getString(KEY_LEGACY_PROVIDER, null)
        if (provider.isNullOrBlank()) {
            write(emptyList())
            return emptyList()
        }
        val cfg = BackupConfig(
            id = provider,
            provider = provider,
            repo = prefs.getString(KEY_LEGACY_REPO, "") ?: "",
            branch = prefs.getString(KEY_LEGACY_BRANCH, BackupDefaults.BRANCH) ?: BackupDefaults.BRANCH,
            dir = prefs.getString(KEY_LEGACY_DIR, BackupDefaults.DIR) ?: BackupDefaults.DIR,
            enabled = prefs.getBoolean(KEY_LEGACY_ENABLED, false),
        )
        QLog.d(TAG, "迁移旧版单服务商配置 provider=$provider repo=${cfg.repo}")
        write(listOf(cfg))
        prefs.edit()
            .remove(KEY_LEGACY_PROVIDER)
            .remove(KEY_LEGACY_REPO)
            .remove(KEY_LEGACY_BRANCH)
            .remove(KEY_LEGACY_DIR)
            .remove(KEY_LEGACY_ENABLED)
            .apply()
        return listOf(cfg)
    }

    private companion object {
        const val KEY_PROVIDERS = "providers"
        const val KEY_LEGACY_PROVIDER = "provider"
        const val KEY_LEGACY_REPO = "repo"
        const val KEY_LEGACY_BRANCH = "branch"
        const val KEY_LEGACY_DIR = "dir"
        const val KEY_LEGACY_ENABLED = "enabled"
    }
}
