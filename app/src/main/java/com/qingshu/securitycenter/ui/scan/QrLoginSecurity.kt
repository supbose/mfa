package com.qingshu.securitycenter.ui.scan

import android.content.Context
import android.net.Uri
import com.qingshu.securitycenter.BuildConfig
import com.qingshu.securitycenter.R

/**
 * 扫码登录安全守卫：解析二维码 + 域名白名单校验（防钓鱼中继攻击）。
 *
 * 二维码内容形如 `{origin}/#/scan?qrid={qrid}`（见基础版文档 §5.1/§5.2）。
 * 其中 `origin` 是 PC 网站的来源（scheme://host[:port]）。若不解析、不校验就直接把
 * 原始串当 qrid 上送并自动确认，攻击者可构造指向自己网站的二维码，使受害者手机在不知情下
 * 把攻击者的浏览器登录成功（经典中继攻击）。
 *
 * 本守卫提供两道防线：
 *  - [parseQr] 从二维码提取真实 `qrid` 与 `origin`；
 *  - [QrLoginConfig.isTrusted] 校验 `origin` 是否在白名单内，未知来源直接拒绝。
 * 加上 [ScanScreen] 的二次确认页（展示来源 + 确认按钮），构成完整防钓鱼闭环。
 *
 * 白名单来源：本端后端来源（由 BuildConfig.BASE_URL 推导，自动加入）+
 * `res/values/config.xml` 的 `qr_trusted_origins`（生产环境在此追加域名，无需改代码）。
 * [QrLoginConfig.init] 由 ValidatorApp.onCreate 调用一次。
 */
object QrLoginConfig {
    /** 内置来源：本端后端 Web 来源（与 API 同源同端口）。 */
    private val builtInOrigins: Set<String> = buildTrustedOrigins()

    /** 由 config.xml 的 `qr_trusted_origins` 追加的来源，[init] 时加载。 */
    private val configuredOrigins = LinkedHashSet<String>()

    /** 生效的白名单（内置 + 配置）。 */
    val trustedOrigins: Set<String>
        get() = builtInOrigins + configuredOrigins

    /**
     * 启动时调用一次，加载 `res/values/config.xml` 里 `qr_trusted_origins` 配置的可信来源。
     * 生产环境在此追加域名即可，无需改代码（例如 `https://auth.qingshu.com`）。
     */
    fun init(context: Context) {
        val raw = runCatching { context.getString(R.string.qr_trusted_origins) }.getOrNull()
        if (raw.isNullOrBlank()) return
        raw.split(Regex("[,\\s]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { originOf(it)?.let { o -> configuredOrigins.add(o) } }
    }

    fun isTrusted(origin: String): Boolean {
        if (trustedOrigins.contains(origin)) return true
        // 开发构建：放行本机回环与私有网段来源（PC Web 前端 dev server 端口不固定，
        // 且模拟器联调时 PC 与手机不同视角的 localhost 也不一致）。生产构建不适用。
        if (BuildConfig.DEBUG) return isLocalOrPrivateHost(origin)
        return false
    }

    private fun buildTrustedOrigins(): Set<String> {
        val set = LinkedHashSet<String>()
        // 默认信任本端后端 Web 来源（与 API 同源同端口）。
        originOf(BuildConfig.BASE_URL)?.let { set.add(it) }
        return set
    }

    /** 回环（localhost/127.0.0.1/10.0.2.2）与私有网段（192.168/10/172.16-31）主机判定。 */
    private fun isLocalOrPrivateHost(origin: String): Boolean {
        val host = Uri.parse(origin).host?.lowercase() ?: return false
        if (host == "localhost" || host == "127.0.0.1" || host == "10.0.2.2") return true
        if (host.startsWith("192.168.") || host.startsWith("10.")) return true
        if (host.startsWith("172.")) {
            val second = host.substringAfter("172.").substringBefore('.').toIntOrNull()
            if (second != null && second in 16..31) return true
        }
        return false
    }
}

/** 解析结果：PC 来源与真实 qrid。 */
data class ParsedQr(val origin: String, val qrid: String)

/**
 * 解析二维码原始串。
 *  - 形如 `http(s)://host/...?qrid=xxx` 的 URL：取 origin 与 qrid；
 *  - SPA hash 路由 `http(s)://host/#/scan?qrid=xxx`：qrid 位于 `#` 后的 fragment 内，
 *    PC 端（frontend-thin-i18n login/index.vue）正是这种格式，必须单独解析；
 *  - 裸 qrid（无来源）：视为本端后端来源（可被白名单放行）；
 *  - 无法解析或缺少 qrid：返回 null。
 */
fun parseQr(raw: String): ParsedQr? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
        // 裸 qrid：来源回退为本端后端来源。
        val origin = originOf(BuildConfig.BASE_URL) ?: return null
        return ParsedQr(origin, trimmed)
    }
    val uri = Uri.parse(trimmed)
    // qrid 可能在正式 query，也可能在 hash 路由的 fragment 内（`/#/scan?qrid=`）
    var qrid = uri.getQueryParameter("qrid")
    if (qrid.isNullOrBlank()) {
        val fragment = uri.fragment ?: return null
        val fragQuery = fragment.substringAfter('?', "")
        if (fragQuery.isNotEmpty()) {
            qrid = Uri.parse("http://_/?$fragQuery").getQueryParameter("qrid")
        }
    }
    if (qrid.isNullOrBlank()) return null
    return ParsedQr(originOf(trimmed) ?: return null, qrid)
}

/** 从 URL 提取 origin（scheme://host[:port]，省略 80/443 默认端口）。无法解析返回 null。 */
private fun originOf(url: String): String? {
    val uri = Uri.parse(url)
    if (uri.scheme == null || uri.host == null) return null
    val port = uri.port
    val portSuffix = if (port != -1 && port != 80 && port != 443) ":$port" else ""
    return "${uri.scheme}://${uri.host}$portSuffix"
}

/**
 * 对外展示的来源标签（防钓鱼信号，但不泄露内部 API 地址）：
 *  - 若来源与本端后端同源（即 API 地址，开发环境下多为内网 IP，如
 *    http://your-server.example.com:61101），统一回退为 app 名称，避免把内部服务地址
 *    暴露给最终用户；
 *  - 其它第三方 / PC 站点来源仍原样展示（这是必要的防钓鱼提示，必须让用户看清
 *    自己正在登录到哪个网站）。
 *
 * @param appName 应用名（取自 R.string.app_name），用于回退展示。
 */
fun displayOrigin(origin: String, appName: String): String =
    if (origin == originOf(BuildConfig.BASE_URL)) appName else origin
