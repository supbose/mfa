package com.qingshu.securitycenter

import com.qingshu.qup.DownloadProgress
import com.qingshu.qup.VersionInfo
import kotlinx.coroutines.flow.StateFlow

/**
 * 升级链路网关：Application 层实现（[ValidatorApp]），UI / ViewModel 依赖此接口
 * 而非 Application 具体类（P1-2），避免「谁都可以拿到全局 Application」的隐式依赖，
 * 也让 Preview / 测试可用假实现构造环境。
 */
interface UpdateGateway {
    /** 后台 Worker / 启动检查发现的新版本（实时通知前台弹窗）。 */
    val pendingUpdateFlow: StateFlow<VersionInfo?>

    /** 所有版本检查地址均不可达，需引导用户前往官方下载页。 */
    val allEndpointsDownFlow: StateFlow<Boolean>

    /**
     * 下载地址全部不可用（CDN 候选列表 + 兜底基地址均网络失败），
     * 需引导用户前往官方下载页。与 [allEndpointsDownFlow] 的区别：
     * 前者是「不知道有没有新版本」，这个是「有新版本但下不动」。
     */
    val downloadUnavailableFlow: StateFlow<Boolean>

    /** 下载总状态（IDLE / DOWNLOADING / COMPLETED / FAILED）。 */
    val downloadStatusFlow: StateFlow<DownloadUiStatus>

    /** 下载进度（自动下载与手动下载共用）。 */
    val downloadProgressFlow: StateFlow<DownloadProgress?>

    /** 消费待处理更新（SharedPreferences + StateFlow），避免与实时监听重复弹窗。 */
    fun consumePendingUpdate(): VersionInfo?

    /** 重置「所有地址不可达」事件，避免重复弹引导。 */
    fun consumeAllEndpointsDown()

    /** 重置「下载地址全部不可用」事件，避免重复弹引导。 */
    fun consumeDownloadUnavailable()

    /** 统一下载入口：自动下载（强制升级）与用户点「立即升级」都走这里。 */
    fun startDownload(info: VersionInfo)
}

/** 纯本地模式切换入口（设置页在用户二次确认后调用，是模式切换的唯一路径）。 */
interface LocalOnlyController {
    fun applyLocalOnly(on: Boolean)
}
