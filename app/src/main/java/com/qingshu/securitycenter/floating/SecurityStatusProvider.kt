package com.qingshu.securitycenter.floating

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 安全中心全局状态源（进程级单例）。
 *
 * 悬浮入口（前台服务）与 App 内页面共用同一份状态，避免重复计算 / 双数据源漂移。
 * 状态由各安全子系统**主动推送**（经 [SecurityStatusAggregator] 聚合），悬浮入口仅订阅，
 * 状态变化时才重绘——绝不轮询，是常驻不耗电的前提（见设计规格 §2.3 / §5）。
 */
enum class RiskKind {
    /** 应用锁未启用：设备级防护缺口。 */
    APP_LOCK_DISABLED,

    /** 存在待升级版本：过时 / 潜在漏洞。 */
    UPDATE_AVAILABLE,

    /** 令牌库打开失败：数据完整性受损。 */
    TOKEN_DB_ERROR,

    /** 无「已配置且已授权」的云备份：数据丢失暴露。 */
    NO_CLOUD_BACKUP,
}

data class SecurityStatus(
    /** 待处理风险数量（= [riskKinds].size，0 表示无风险）。 */
    val riskCount: Int = 0,
    /** 是否正在扫描 / 检查中（预留：当前无后台扫描任务，恒为 false）。 */
    val scanning: Boolean = false,
    /** 具体风险项（驱动面板逐条列出，便于用户定位）。 */
    val riskKinds: Set<RiskKind> = emptySet(),
) {
    /** 归一化展示态，供通知 / 徽标消费。 */
    val display: DisplayState
        get() = when {
            scanning -> DisplayState.SCANNING
            riskCount > 0 -> DisplayState.RISK
            else -> DisplayState.PROTECTED
        }

    enum class DisplayState { PROTECTED, RISK, SCANNING }
}

object SecurityStatusProvider {
    private val _status = MutableStateFlow(SecurityStatus())

    /** 只读状态流，供 UI / 前台服务订阅。 */
    val status: StateFlow<SecurityStatus> = _status.asStateFlow()

    /** 整体替换状态。 */
    fun update(status: SecurityStatus) {
        _status.value = status
    }

    /** 按字段增量更新（未传字段沿用当前值）。 */
    fun update(
        riskCount: Int = _status.value.riskCount,
        scanning: Boolean = _status.value.scanning,
        riskKinds: Set<RiskKind> = _status.value.riskKinds,
    ) {
        val next = _status.value.copy(riskCount = riskCount, scanning = scanning, riskKinds = riskKinds)
        if (next != _status.value) _status.value = next
    }
}
