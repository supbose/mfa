package com.qingshu.securitycenter.backup

import com.qingshu.securitycenter.BuildConfig
import com.qingshu.securitycenter.QLog
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.network.NetFeature
import com.qingshu.securitycenter.network.NetworkGate
import com.qingshu.securitycenter.ui.common.UiError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Logcat 过滤标签：`adb logcat -s [Backup]`。 */
private const val TAG = "[Backup]"

/**
 * 访问令牌与仓库权限预检。
 *
 * 云仓库读写失败的原因常常被一句「请检查网络与仓库权限」掩盖：令牌过期、令牌只有只读权限、
 * 仓库不存在、分支名写错（main / master）这四种情况处理方式完全不同。这里用两三个
 * 只读请求把它们区分开，在**保存配置时**就把结论告诉用户，而不是等到备份失败才猜。
 *
 * 失败抛 [BackupMessageException]（携带可直接展示的本地化词条）；
 * 校验通过返回 [UiError.Res] 结论词条。
 */
object BackupTokenCheck {

    /** 校验令牌有效性，成功返回账号名（如 `octocat`）。 */
    suspend fun verifyToken(provider: String, token: String): String {
        // 纯本地模式：无放行时直接以 OfflineBlockedException 结束，不发请求
        NetworkGate.require(NetFeature.BACKUP_CHECK)
        val json = get(provider, "${apiBase(provider)}/user", token)
        val login = runCatching { JSONObject(json).optString("login") }.getOrDefault("")
        QLog.d(TAG, "令牌校验通过 provider=$provider 账号=${login.ifBlank { "(未返回 login)" }}")
        return login.ifBlank { providerLabel(provider) }
    }

    /**
     * 校验「该令牌能否读写该仓库的该分支」。成功返回一句可展示的结论。
     *
     * GitHub / Gitee 的仓库详情都带 `permissions.push`，据此提前发现只读令牌；
     * 再探测一次分支，避免分支名写错（默认 main，但很多仓库是 master）。
     */
    suspend fun verifyRepo(provider: String, token: String, repo: String, branch: String): UiError.Res {
        NetworkGate.require(NetFeature.BACKUP_CHECK)
        val base = apiBase(provider)
        val repoJson = get(provider, "$base/repos/$repo", token)
        val obj = runCatching { JSONObject(repoJson) }.getOrNull()
            ?: throw BackupMessageException(UiError.Res(R.string.backup_repo_parse_failed))

        val isPrivate = obj.optBoolean("private", false)
        val perms = obj.optJSONObject("permissions")
        val canPush = perms?.optBoolean("push", false)
            ?: perms?.optBoolean("admin", false)
            ?: true // 没返回 permissions 时不据此拦人，只提示

        if (!canPush) {
            QLog.e(TAG, "仓库校验失败 provider=$provider repo=$repo 令牌只读")
            throw BackupMessageException(UiError.Res(R.string.backup_repo_readonly_fmt, repo))
        }

        // 分支必须存在，否则写入会 404 / 422（最常见的是把默认分支写成 main）
        try {
            get(provider, "$base/repos/$repo/branches/$branch", token)
        } catch (e: IOException) {
            QLog.e(TAG, "分支校验失败 provider=$provider repo=$repo branch=$branch", e)
            throw BackupMessageException(UiError.Res(R.string.backup_branch_missing_fmt, branch))
        }

        val visibility = if (isPrivate) "private" else "public"
        QLog.d(TAG, "仓库校验通过 provider=$provider repo=$repo branch=$branch $visibility push=$canPush")
        return UiError.Res(
            if (isPrivate) R.string.backup_repo_ok_private_fmt else R.string.backup_repo_ok_public_fmt,
            branch,
        )
    }

    private fun apiBase(provider: String): String = when (provider) {
        "github" -> BuildConfig.GITHUB_API_URL
        "gitee" -> BuildConfig.GITEE_API_URL
        else -> throw BackupMessageException(UiError.Res(R.string.backup_provider_unsupported_fmt, provider))
    }

    /** 发一个带认证的 GET，返回响应体；非 2xx 抛 [BackupMessageException]（词条可直接展示）。 */
    private suspend fun get(provider: String, url: String, token: String): String =
        withContext(Dispatchers.IO) {
            val auth = if (provider == "gitee") "token $token" else "Bearer $token"
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15_000
                    readTimeout = 15_000
                    setRequestProperty("Authorization", auth)
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("User-Agent", "qingshu-security-center")
                }
                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    // 只记状态码，URL 可能含 token（Gitee），绝不整体入日志
                    QLog.e(TAG, "预检请求失败 provider=$provider HTTP $code body=${body.take(200)}")
                    throw BackupMessageException(describe(provider, code, body))
                }
                body
            } catch (e: IOException) {
                throw e
            } catch (e: Exception) {
                QLog.e(TAG, "预检请求异常 provider=$provider", e)
                throw BackupMessageException(
                    UiError.Res(
                        R.string.backup_conn_failed_fmt,
                        providerLabel(provider),
                        e.message ?: e.javaClass.simpleName,
                    )
                )
            } finally {
                conn?.disconnect()
            }
        }

    private fun describe(provider: String, code: Int, body: String): UiError.Res {
        val detail = runCatching { JSONObject(body).optString("message") }.getOrDefault("")
            .ifBlank { body.take(120) }
        return when (code) {
            401 -> UiError.Res(R.string.backup_token_http_401)
            403 -> if (detail.isBlank()) UiError.Res(R.string.backup_token_http_403)
            else UiError.Res(R.string.backup_token_http_403_detail_fmt, detail)
            404 -> UiError.Res(R.string.backup_token_http_404)
            else -> if (detail.isBlank()) UiError.Res(R.string.backup_http_fmt, providerLabel(provider), code)
            else UiError.Res(R.string.backup_http_detail_fmt, providerLabel(provider), code, detail)
        }
    }
}
