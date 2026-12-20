package com.qingshu.securitycenter.network

import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.settings.LocalOnlyPrefs
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/**
 * 应用内的联网功能分类。决定「纯本地模式」开启时该功能是被拦截还是被放行。
 *
 * 之所以按功能而非按客户端划分：云端备份是唯一被允许单独放行的例外，
 * 而它横跨「仓库读写 / 令牌预检 / GitHub 授权」三个出口，需要一个共同标记。
 */
enum class NetFeature {
    /** 版本更新检查（启动 / 周期 / 手动）。 */
    UPDATE_CHECK,

    /** 更新包下载。 */
    APK_DOWNLOAD,

    /** 账号体系：登录 / 注册 / 扫码 / Token 刷新（全部经 ApiClient）。 */
    AUTH,

    /** 云端备份读写（udb 仓库 contents API）。 */
    CLOUD_BACKUP,

    /** 云端备份的 GitHub Device Flow 授权。 */
    GITHUB_AUTH,

    /** 云端备份的令牌 / 仓库预检（裸 HttpURLConnection）。 */
    BACKUP_CHECK,

    /** 时间校对：拉取网络标准时间（HTTP Date 头，裸 HttpURLConnection）。 */
    TIME_SYNC,
}

/** 纯本地模式拦截网络操作时抛出；[feature] 供 UI 层解析本地化指引文案。 */
class OfflineBlockedException(val feature: NetFeature) : IOException()

/**
 * 「纯本地模式」的唯一网络放行判定入口。
 *
 * 判定规则（`CLOUD_BACKUP` 及其附属功能为唯一例外）：
 * ```
 * 放行 = 未开启纯本地模式
 *      || (已开启 && 该功能属于云备份族 && 用户已单独放行云备份)
 * ```
 *
 * 所有网络出口（OkHttp 拦截器、裸 HttpURLConnection、qup / udb 的策略回调）
 * 都必须经由此处判定，避免各出口各写一份条件而出现遗漏。
 */
object NetworkGate {

    /** 云备份族：开启纯本地模式后，只有这一族可以凭「单独放行」恢复联网。 */
    private val CLOUD_FAMILY = setOf(
        NetFeature.CLOUD_BACKUP,
        NetFeature.GITHUB_AUTH,
        NetFeature.BACKUP_CHECK,
    )

    /** 该功能此刻是否允许联网。 */
    fun allow(feature: NetFeature): Boolean {
        if (!LocalOnlyPrefs.enabledNow) return true
        return feature in CLOUD_FAMILY && LocalOnlyPrefs.allowCloudBackupNow
    }

    /** 不允许联网时抛 [OfflineBlockedException]。 */
    fun require(feature: NetFeature) {
        if (!allow(feature)) throw OfflineBlockedException(feature)
    }

    /**
     * 该功能被拦截时给用户看的词条资源，含「怎么恢复」的可操作指引。
     * 文案与设置页「纯本地模式」的说明保持一致。
     */
    @androidx.annotation.StringRes
    fun blockMessageRes(feature: NetFeature): Int = when (feature) {
        NetFeature.UPDATE_CHECK -> R.string.net_block_update_check
        NetFeature.APK_DOWNLOAD -> R.string.net_block_apk_download
        NetFeature.AUTH -> R.string.net_block_auth
        NetFeature.CLOUD_BACKUP -> R.string.net_block_cloud_backup
        NetFeature.GITHUB_AUTH -> R.string.net_block_github_auth
        NetFeature.BACKUP_CHECK -> R.string.net_block_backup_check
        NetFeature.TIME_SYNC -> R.string.net_block_time_sync
    }
}

/**
 * 把 [NetworkGate] 挂到 OkHttp 客户端上的拦截器。
 *
 * 放在拦截器链最外层：被拦截时根本不构造、不发送请求（包括不注入令牌），
 * 因此既省一次网络往返，也避免令牌在「已声明不联网」的状态下被带出去。
 */
class NetworkGateInterceptor(private val feature: NetFeature) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        NetworkGate.require(feature)
        return chain.proceed(chain.request())
    }
}
