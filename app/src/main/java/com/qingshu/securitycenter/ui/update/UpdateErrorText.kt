package com.qingshu.securitycenter.ui.update

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import com.qingshu.qup.UpdateError
import com.qingshu.securitycenter.R
import java.util.Locale

/**
 * 按 AppCompat 当前应用语言包装 Context。
 *
 * UpdateViewModel / ValidatorApp 持有的是 Application context；切到英文后 per-app locale
 * 只重建 Activity，appContext 的 resources 可能仍是中文，直接 getString 会出中文提示。
 * 跟随系统语言（tags 为空）时不包裹，交给系统配置即可。
 */
internal fun Context.withAppLocale(): Context {
    val tags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
    if (tags.isEmpty()) return this
    val locale = Locale.forLanguageTag(tags.substringBefore(','))
    if (locale.language.isEmpty()) return this
    val config = Configuration(resources.configuration).apply {
        setLocales(LocaleList(locale))
    }
    return createConfigurationContext(config)
}

/**
 * 把 qup 的 [UpdateError] 映射为宿主双语文案。
 *
 * 背景：qup 库的 [UpdateError.userMessage] 是硬编码中文且库内无 Context，切到英文后
 * 宿主 toast 会中英混杂。方案 A 不改库、不重出 AAR，由宿主按错误类型 + 参数重建文案，
 * 全部走宿主 string 资源，从而随 per-app locale 切换。
 *
 * 对 [UpdateError.ConfigError]：detail 是写给开发者的配置诊断，含专有名词（如
 * QSC_CDN_BASE_URL / UpdateConfig.xxx）与 URL 变量，翻译反而丢失信息，原样透出；
 * 仅对宿主已接管的固定场景（本地模式拦截）给出双语文案。
 */
fun Throwable.localizedUpdateMessage(context: Context): String = when (this) {
    is UpdateError.NetworkError -> networkErrorText(context, detail)
    is UpdateError.ServerError -> context.getString(R.string.update_err_server, code)
    is UpdateError.ParseError -> context.getString(R.string.update_err_parse)
    is UpdateError.AllEndpointsUnavailable -> context.getString(R.string.update_err_all_endpoints)
    is UpdateError.DownloadError -> context.getString(R.string.update_err_download)
    is UpdateError.ChecksumMismatch -> context.getString(R.string.update_err_checksum_mismatch)
    is UpdateError.MissingChecksum -> context.getString(R.string.update_err_missing_checksum)
    is UpdateError.InvalidChecksum -> context.getString(R.string.update_err_invalid_checksum, fieldName)
    is UpdateError.ApkInvalid -> context.getString(R.string.update_err_apk_invalid)
    is UpdateError.ApkPackageMismatch -> context.getString(R.string.update_err_apk_package_mismatch)
    is UpdateError.ApkVersionMismatch -> context.getString(R.string.update_err_apk_version_mismatch)
    is UpdateError.ApkSignatureMismatch -> context.getString(R.string.update_err_apk_signature_mismatch)
    is UpdateError.StorageInsufficient -> context.getString(
        R.string.update_err_storage,
        requiredBytes.ceilMegabytes(),
        availableBytes.floorMegabytes()
    )

    is UpdateError.InstallError -> context.getString(R.string.update_err_install, detail)
    is UpdateError.NotInitialized -> context.getString(R.string.update_err_not_initialized)
    is UpdateError.ConfigError -> configErrorText(context, detail)
    else -> context.getString(R.string.update_err_unknown, message ?: "")
}

/**
 * [UpdateError.NetworkError] 分类：复刻 qup 的 detail 判定规则（按英文技术关键字匹配，
 * 这些关键字来自 OkHttp / 系统异常，不随语言变化），文案换成宿主双语资源。
 */
private fun networkErrorText(context: Context, detail: String): String {
    if (detail.contains("WiFi", ignoreCase = true)) {
        return context.getString(R.string.update_err_net_wifi)
    }
    val parts = detail.split(" \\| ".toRegex(), limit = 2)
    val url = if (parts.size == 2) parts[0] else ""
    val reason = if (parts.size == 2) parts[1] else detail
    val hint = context.getString(
        when {
            reason.contains("resolve host", ignoreCase = true) ||
                reason.contains("No address associated", ignoreCase = true) ||
                reason.contains("unknown host", ignoreCase = true) -> R.string.update_err_net_dns

            reason.contains("Connection refused", ignoreCase = true) ||
                reason.contains("Connection failed", ignoreCase = true) -> R.string.update_err_net_refused

            reason.contains("timed out", ignoreCase = true) ||
                reason.contains("timeout", ignoreCase = true) -> R.string.update_err_net_timeout

            reason.contains("SSL", ignoreCase = true) ||
                reason.contains("certificate", ignoreCase = true) ||
                reason.contains("Trust anchor", ignoreCase = true) ||
                reason.contains("Handshake", ignoreCase = true) -> R.string.update_err_net_ssl

            else -> R.string.update_err_net_generic
        }
    )
    return if (url.isNotEmpty()) context.getString(R.string.update_err_net_with_url, hint, url) else hint
}

private fun configErrorText(context: Context, detail: String): String =
    when (detail) {
        "宿主已禁止联网，已跳过版本检查" -> context.getString(R.string.update_err_cfg_local_only_check)
        "宿主已禁止联网，已停止下载更新包" -> context.getString(R.string.update_err_cfg_local_only_download)
        else -> detail
    }

private const val BYTES_PER_MB = 1024L * 1024L

/** 向上取整：用于「需要多少空间」，避免低估需求。与 qup 的 ceilMegabytes 一致。 */
private fun Long.ceilMegabytes(): Long = (this + BYTES_PER_MB - 1) / BYTES_PER_MB

/** 向下取整：用于「还剩多少空间」，避免夸大可用量。与 qup 的 floorMegabytes 一致。 */
private fun Long.floorMegabytes(): Long = this / BYTES_PER_MB
