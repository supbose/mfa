package com.qingshu.securitycenter.ui.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.qingshu.qup.DownloadProgress
import com.qingshu.qup.UpdateAction
import com.qingshu.qup.UpdateError
import com.qingshu.qup.UpdateManager
import com.qingshu.qup.UpdateResult
import com.qingshu.qup.VersionInfo
import com.qingshu.qup.resolveUpdateAction
import com.qingshu.securitycenter.AppContainer
import com.qingshu.securitycenter.BuildConfig
import com.qingshu.securitycenter.DownloadUiStatus
import com.qingshu.securitycenter.UpdateGateway
import com.qingshu.securitycenter.network.NetFeature
import com.qingshu.securitycenter.network.NetworkGate
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.settings.LocalOnlyPrefs
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * 升级链路状态与逻辑（从 CodesScreen 抽出，P1-1）：
 * 升级抽屉 / 独立进度弹窗 / 兜底引导三类 UI 的全部状态，以及手动检查更新、
 * 全局版本通知派发、下载、跳过版本、官方下载页跳转。
 *
 * 依赖只面向 [UpdateGateway] 接口（实现为 ValidatorApp，P1-2 去除 Application 强转）。
 *
 * 流程契约（与 ValidatorApp 共用 qup 的 resolveUpdateAction，两处不再各自解释）：
 * - DIALOG → 弹升级抽屉；NOTIFY → toast；FORCE_DOWNLOAD → ValidatorApp 已自动下载
 *   （进度走独立进度弹窗），此处不得再触发下载，否则会叠加成两次下载；
 * - 手动「检查更新」成功时，checkUpdate 内部 listener 也会投递 pendingUpdateFlow，
 *   [latestDialogInfo] 记录已弹版本做幂等，避免同一版本既弹窗又重复提示。
 */
class UpdateViewModel(
    private val context: Context,
    private val gateway: UpdateGateway
) : ViewModel() {

    /** 升级链路的文案统一走这里：appContext 切语言后 resources 可能仍是旧 locale。 */
    private val localizedContext: Context
        get() = context.withAppLocale()

    /** 手动检查更新进行中（设置页按钮转圈）。 */
    var checkingUpdate by mutableStateOf(false)
        private set

    /** 本会话内已确认存在新版本：设置页「检查更新」入口亮红框提示。 */
    var hasNewVersion by mutableStateOf(false)
        private set

    /** 非空 = 升级抽屉待展示。 */
    var dialogInfo by mutableStateOf<VersionInfo?>(null)
        private set

    /** 已点「立即升级」，抽屉按钮原位显示进度。 */
    var upgrading by mutableStateOf(false)
        private set

    /** 所有检查地址不可达 → 展示「前往官方下载页」引导。 */
    var showFallbackPrompt by mutableStateOf(false)
        private set

    /** 纯本地模式（应用层断网）：检查更新被拦截。 */
    var localOnly by mutableStateOf(false)
        private set

    val downloadStatus: StateFlow<DownloadUiStatus> = gateway.downloadStatusFlow
    val downloadProgress: StateFlow<DownloadProgress?> = gateway.downloadProgressFlow

    /** 最近一次已弹窗的版本：手动检查先于全局通知处理同一版本时做幂等判断。 */
    private var latestDialogInfo: VersionInfo? = null

    /**
     * 隐藏入口：备用下载源开关与当前下标。
     * 列表来自构建期 [BuildConfig.ALT_DOWNLOAD_URLS]（key.yml 可配），空 = 入口不存在。
     * 下标 -1 = 用 version.json 原地址（默认源），0..n-1 = 备用列表下标。
     */
    val altSources: List<String> = BuildConfig.ALT_DOWNLOAD_URLS.toList()
    val altSourceEnabled: Boolean get() = altSources.isNotEmpty()
    var altSourceIndex by mutableStateOf(AltDownloadSource.DEFAULT_INDEX)
        private set

    /**
     * 手动「检查更新」进行中：期间 checkUpdate() 内部调用的 checkUpdate 也会经 listener
     * 把结果投到 pendingUpdateFlow，本 collector 若再处理同一版本，NOTIFY 动作会重复 toast，
     * 与 checkUpdate() 的弹窗形成「弹窗+提示消息」双弹。置此标记让 collector 让权，
     * 结果统一由 checkUpdate() 自己处理（弹窗或提示）。
     */
    private var manualCheckInFlight = false

    init {
        viewModelScope.launch { LocalOnlyPrefs.enabled.collect { localOnly = it } }
        viewModelScope.launch {
            gateway.pendingUpdateFlow.collect { info ->
                if (info == null) return@collect
                // 手动检查进行中：结果由 checkUpdate() 自行处理（弹窗或提示），此处只清掉
                // pending 避免遗留，不重复响应，否则同一新版本既弹窗又 toast。
                if (manualCheckInFlight) {
                    gateway.consumePendingUpdate()
                    return@collect
                }
                gateway.consumePendingUpdate()
                // 手动检查已处理过同一版本，此处不再重复提示
                if (latestDialogInfo == info) return@collect
                hasNewVersion = true
                when (resolveUpdateAction(info, UpdateManager.getInstance().getConfig())) {
                    UpdateAction.DIALOG -> showDialog(info)
                    UpdateAction.NOTIFY -> toast(localizedContext.getString(R.string.update_toast_new_version, info.versionName))
                    // FORCE_DOWNLOAD 已由 ValidatorApp 自动下载（进度走独立进度弹窗），
                    // 此处不再弹升级抽屉，否则用户点「立即升级」会触发第二次下载。
                    UpdateAction.FORCE_DOWNLOAD, UpdateAction.SILENT -> Unit
                }
            }
        }
        viewModelScope.launch {
            gateway.allEndpointsDownFlow.collect { down ->
                if (down) {
                    // 先关升级抽屉，确保兜底引导与抽屉互斥、不会叠两层遮罩（P1-1）。
                    dismissDialog()
                    showFallbackPrompt = true
                    gateway.consumeAllEndpointsDown()
                }
            }
        }
        viewModelScope.launch {
            // 第三层兜底：版本检查成功、但下载阶段 CDN 列表 + 兜底基地址全部网络失败时，
            // 复用同一个「前往官方下载页」引导面板（文案已覆盖两种场景）。
            gateway.downloadUnavailableFlow.collect { down ->
                if (down) {
                    // 下载阶段全失败：先关升级抽屉，再展示兜底引导，避免遮罩叠加（P1-1）。
                    dismissDialog()
                    showFallbackPrompt = true
                    gateway.consumeDownloadUnavailable()
                }
            }
        }
    }

    /** 弹出升级抽屉；内容变化时重置升级态，避免沿用上一次的 upgrading 残留。 */
    fun showDialog(info: VersionInfo) {
        latestDialogInfo = info
        dialogInfo = info
        upgrading = false
    }

    /** 关闭升级抽屉并复位升级态。 */
    fun dismissDialog() {
        dialogInfo = null
        upgrading = false
    }

    fun dismissFallback() {
        showFallbackPrompt = false
    }

    /** 统一下载入口（Application 层实现），进度直接显示在抽屉按钮原位。 */
    fun startDownload(info: VersionInfo) {
        upgrading = true
        gateway.startDownload(info)
    }

    /**
     * 隐藏入口：切换备用下载源并立即用新地址下载。
     * 由升级抽屉顶部「安全更新可用」图标长按 3 秒触发（仅 [altSourceEnabled] 时挂载手势）。
     *
     * - 下载中长按无效，避免与正在跑的下载抢同一个文件 / 单飞护栏。判据同时看
     *   [upgrading]（用户手动点「立即升级」）与 [downloadStatus]（FORCE_DOWNLOAD
     *   由 ValidatorApp 自动下载，只置 DOWNLOADING 不置 upgrading，P2-3）；
     * - 下标在「默认 → 备用0 → … → 默认」间循环，规则见 [AltDownloadSource.nextIndex]；
     * - 只改 downloadUrl 这一个字段（[VersionInfo.copy]），摘要 / 大小 / 版本号全部保留，
     *   qup 的校验链路不变；备用地址规范化成完整 URL 后，qup 的 resolveDownloadUrls
     *   遇到含 :// 的地址原样使用，不会再拼 CDN 基地址。
     *
     * @return 是否真的切换并触发了下载（供长按手势决定是否给成功反馈）。
     */
    fun switchAltSourceAndDownload(info: VersionInfo): Boolean {
        // P2-3：FORCE_DOWNLOAD 自动下载只置 downloadStatus，不置 upgrading，
        // 单看 upgrading 会放行切源、触发第二次 startDownload，被 qup 单飞护栏拒绝后
        // 经 onFailure 把正在进行的第一次下载状态改成 FAILED。
        if (!altSourceEnabled || upgrading || downloadStatus.value == DownloadUiStatus.DOWNLOADING) return false
        val next = AltDownloadSource.nextIndex(altSourceIndex, altSources.size)
        altSourceIndex = next
        val effectiveInfo = if (next == AltDownloadSource.DEFAULT_INDEX) {
            info
        } else {
            val url = AltDownloadSource.normalize(altSources[next], info.downloadUrl)
            info.copy(downloadUrl = url)
        }
        // 用 version.json 里的 versionName 展示更直观；地址本身可能较长，toast 用长时长。
        val label = if (next == AltDownloadSource.DEFAULT_INDEX) {
            localizedContext.getString(R.string.update_alt_source_default)
        } else {
            localizedContext.getString(R.string.update_alt_source_switched, effectiveInfo.downloadUrl)
        }
        toast(label, long = true)
        startDownload(effectiveInfo)
        return true
    }

    /** 记录「忽略此版本」：否则下次冷启动或 24h 周期检查一到，同一版本又会弹出。 */
    fun skipVersion(versionCode: Int) {
        viewModelScope.launch {
            runCatching { UpdateManager.getInstance().skipVersion(versionCode) }
        }
    }

    /** 用系统浏览器打开官方下载页（兜底引导）。 */
    fun openOfficialSite() {
        val url = BuildConfig.OFFICIAL_SITE_URL
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            toast(localizedContext.getString(R.string.update_toast_no_browser, url))
        }
    }

    /**
     * 设置页「检查更新」：用户主动检查时 ignoreSkipped=true 清除忽略记录，否则曾点过
     * 「稍后提醒」的版本会一直被判为最新，主动检查形同失效。
     */
    fun checkUpdate() {
        if (checkingUpdate) return
        // 纯本地模式：不发起请求，直接给出「去哪里关闭」的可操作提示
        if (localOnly) {
            toast(localizedContext.getString(NetworkGate.blockMessageRes(NetFeature.UPDATE_CHECK)))
            return
        }
        checkingUpdate = true
        // 标记手动检查进行中：让 pendingUpdateFlow 的 collector 让权（见 init 内 collector 注释），
        // 本方法自行决定弹窗或提示，避免重复提示。
        manualCheckInFlight = true
        viewModelScope.launch {
            try {
                val result = UpdateManager.getInstance().checkUpdate(ignoreSkipped = true)
                when (result) {
                    is UpdateResult.NewVersion -> {
                        hasNewVersion = true
                        // 不依赖 collector：checkUpdate 自己处理结果，避免双弹。
                        // FORCE_DOWNLOAD 不弹抽屉——ValidatorApp 已自动下载（进度走独立进度弹窗），
                        // 此处若再弹抽屉，用户点「立即升级」会触发第二次下载。
                        // FORCE_DOWNLOAD 之外的动作一律弹窗：用户主动点了「检查更新」就是想看到
                        // 升级入口，即便服务端 autoUpdate=false（自动检查时才只 toast）。
                        val action = resolveUpdateAction(
                            result.versionInfo,
                            UpdateManager.getInstance().getConfig()
                        )
                        if (action != UpdateAction.FORCE_DOWNLOAD) {
                            showDialog(result.versionInfo)
                        }
                    }
                    is UpdateResult.UpToDate -> {
                        // 服务端已无更新：撤掉设置页「检查更新」的红框提示
                        hasNewVersion = false
                        toast(
                            localizedContext.getString(
                                R.string.update_toast_up_to_date,
                                UpdateManager.getInstance().getCurrentVersionName()
                            ),
                            long = false
                        )
                    }
                    is UpdateResult.Error ->
                        // 所有地址不可达走前台引导提示（带官方下载入口），不重复 toast
                        if (result.error !is UpdateError.AllEndpointsUnavailable) {
                            toast(
                                localizedContext.getString(
                                    R.string.update_toast_check_failed,
                                    result.error.localizedUpdateMessage(localizedContext)
                                )
                            )
                        }
                }
            } catch (e: Exception) {
                toast(
                    localizedContext.getString(
                        R.string.update_toast_check_failed,
                        e.localizedUpdateMessage(localizedContext)
                    )
                )
            } finally {
                checkingUpdate = false
                manualCheckInFlight = false
            }
        }
    }

    private fun toast(message: String, long: Boolean = true) {
        Toast.makeText(localizedContext, message, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
    }
}

private class UpdateVmFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        UpdateViewModel(container.appContext, container.updateGateway) as T
}

/** Compose 层工厂入口：与 [UpdateViewModel] 配对使用。 */
fun updateVmFactory(container: AppContainer): ViewModelProvider.Factory = UpdateVmFactory(container)
