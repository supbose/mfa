package com.qingshu.securitycenter.backup

import com.qingshu.securitycenter.QLog
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.ui.common.UiError
import org.json.JSONArray
import org.json.JSONObject

/** Logcat 过滤标签：`adb logcat -s [Backup]`。 */
private const val TAG = "[Backup]"

/** JSON 里允许的服务商别名：type/provider 字段的大小写与常用拼写都能识别。 */
private val PROVIDER_ALIASES: Map<String, String> = mapOf(
    "github" to "github", "gh" to "github",
    "gitee" to "gitee", "oschina" to "gitee",
)

/**
 * 从 JSON 文件解析出的一条仓库信息（含访问令牌）。
 *
 * 对应文件格式（参考 `docs/back-demo.json`）：
 * ```json
 * [
 *   {
 *     "name": "青数官方仓库",
 *     "type": "github",
 *     "repo": "owner/repo",
 *     "token": "ghp_xxx",
 *     "branch": "main",
 *     "dir": "/"
 *   }
 * ]
 * ```
 */
data class ImportedRepo(
    /** "github" | "gitee"（已归一化小写）。 */
    val provider: String,
    /** 名称（可空，空则 UI 回退显示仓库路径）。 */
    val name: String,
    /** owner/repo。 */
    val repo: String,
    /** 访问令牌。 */
    val token: String,
    /** 分支（缺省 main）。 */
    val branch: String,
    /** 远端目录（缺省 /qingshu-backup）。 */
    val dir: String,
)

/** JSON 解析结果：可导入的仓库 + 跳过原因（逐条给用户看）。 */
data class ImportParseResult(
    val repos: List<ImportedRepo>,
    val problems: List<UiError.Res>,
)

/**
 * 备份仓库导入 JSON 的解析。
 *
 * 宽容性设计（导入文件多为手工或第三方工具导出，格式不必严格）：
 * - 允许 `//` 行注释与 `斜杠星号` 块注释（`org.json` 不支持，解析前先剥掉）；
 * - `type` / `provider` 字段都能识别，大小写不敏感；
 * - 单条缺 `repo` / `token` 或服务商不支持时**跳过该条**并记录原因，不整体失败。
 */
object RepoImport {

    /** 文件整体不可解析（不是 JSON 数组等）时抛出，[ui] 词条直接给用户看。 */
    class ParseException(val ui: UiError.Res) : Exception(ui.toString())

    /** 解析 JSON 文本；结构错误抛 [ParseException]，单条问题记入 [ImportParseResult.problems]。 */
    fun parse(text: String): ImportParseResult {
        if (text.isBlank()) throw ParseException(UiError.Res(R.string.backup_import_empty_file))
        val clean = stripComments(text)
        val arr: JSONArray = try {
            JSONArray(clean)
        } catch (e: Exception) {
            QLog.w(TAG, "导入 JSON 解析失败：${e.message?.take(120)}")
            throw ParseException(UiError.Res(R.string.backup_import_not_json))
        }
        val repos = ArrayList<ImportedRepo>(arr.length())
        val problems = ArrayList<UiError.Res>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i)
            if (o == null) {
                problems += UiError.Res(R.string.backup_import_item_not_obj_fmt, i + 1)
                continue
            }
            val where = i + 1
            val rawType = (o.optString("type", "") + o.optString("provider", ""))
                .trim().lowercase()
            val provider = PROVIDER_ALIASES[rawType]
            if (provider == null) {
                problems += UiError.Res(R.string.backup_import_bad_provider_fmt, where, rawType)
                continue
            }
            val repo = o.optString("repo", "").trim()
            if (repo.isEmpty() || !repo.contains('/')) {
                problems += UiError.Res(R.string.backup_import_bad_repo_fmt, where)
                continue
            }
            val token = o.optString("token", "").trim()
            if (token.isEmpty()) {
                problems += UiError.Res(R.string.backup_import_no_token_fmt, where)
                continue
            }
            repos.add(
                ImportedRepo(
                    provider = provider,
                    name = o.optString("name", "").trim(),
                    repo = repo,
                    token = token,
                    branch = o.optString("branch", BackupDefaults.BRANCH).trim().ifBlank { BackupDefaults.BRANCH },
                    dir = o.optString("dir", BackupDefaults.DIR).trim().ifBlank { BackupDefaults.DIR },
                )
            )
        }
        QLog.d(TAG, "导入 JSON 解析完成 可导入=${repos.size} 跳过=${problems.size}")
        return ImportParseResult(repos, problems)
    }

    /**
     * 剥掉 JSON 里的 `//` 行注释与斜杠星号块注释。
     * 逐字符扫描并跟踪字符串字面量（含转义），令牌里即使出现 `/` 也不会误删。
     */
    private fun stripComments(text: String): String {
        if (!text.contains("//") && !text.contains("/*")) return text
        val sb = StringBuilder(text.length)
        var i = 0
        var inString = false
        while (i < text.length) {
            val c = text[i]
            if (inString) {
                sb.append(c)
                if (c == '\\' && i + 1 < text.length) {
                    sb.append(text[i + 1]); i += 2; continue
                }
                if (c == '"') inString = false
                i++
                continue
            }
            when {
                c == '"' -> { inString = true; sb.append(c); i++ }
                c == '/' && i + 1 < text.length && text[i + 1] == '/' -> {
                    while (i < text.length && text[i] != '\n') i++
                }
                c == '/' && i + 1 < text.length && text[i + 1] == '*' -> {
                    i += 2
                    while (i + 1 < text.length && !(text[i] == '*' && text[i + 1] == '/')) i++
                    i = (i + 2).coerceAtMost(text.length)
                }
                else -> { sb.append(c); i++ }
            }
        }
        return sb.toString()
    }
}
