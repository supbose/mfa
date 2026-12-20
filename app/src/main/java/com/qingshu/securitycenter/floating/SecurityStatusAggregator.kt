package com.qingshu.securitycenter.floating

import androidx.compose.runtime.snapshotFlow
import com.qingshu.securitycenter.UpdateGateway
import com.qingshu.securitycenter.auth.AppLock
import com.qingshu.securitycenter.backup.BackupPrefs
import com.qingshu.securitycenter.data.repository.TotpRepository
import com.qingshu.udb.auth.TokenStore as UdbTokenStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * 安全状态聚合器（阶段 5）：把各安全子系统的**真实状态**合并为单一 [SecurityStatus]，
 * 推给进程级 [SecurityStatusProvider]，供悬浮徽标 / 面板 / 降级通知统一消费。
 *
 * 设计原则（见设计规格 §2.3 / §5）：
 * - 纯聚合、**响应式**、绝不轮询：上游里 `AppLock.enabled`（snapshotFlow）、
 *   [UpdateGateway.pendingUpdateFlow]、[TotpRepository.fatalError] 都是响应式 Flow，
 *   任一变化即触发重算，悬浮入口仅在变化时重绘。
 * - [BackupPrefs] / [UdbTokenStore] 不是 Flow（普通 SharedPreferences / EncryptedSharedPreferences），
 *   故在每次重算时就地读取最新快照；备份配置的增删改多伴随令牌库 / 登录态变化从而触发上方 Flow 重发，
 *   服务可见时也会调 [refresh] 强制校正，避免长后台下的陈旧。
 *
 * 风险口径（保守、可解释，不误报）：
 * 1) [RiskKind.APP_LOCK_DISABLED] 应用锁未启用 → 设备级防护缺口；
 * 2) [RiskKind.UPDATE_AVAILABLE]   存在待升级版本 → 过时 / 潜在漏洞；
 * 3) [RiskKind.TOKEN_DB_ERROR]     令牌库打开失败 → 数据完整性受损；
 * 4) [RiskKind.NO_CLOUD_BACKUP]    无任何「已配置且已授权」的云备份 → 数据丢失暴露。
 * 全为 false 时 riskCount=0 → 展示「防护中」。
 *
 * 启动时机：由 [com.qingshu.securitycenter.ValidatorApp.onCreate] 经 [start] 在 Application
 * 生命周期内常驻；[instance] 供前台服务在可见时调用 [refresh] 做事件驱动校正。
 */
class SecurityStatusAggregator(
    private val updateGateway: UpdateGateway,
    private val totpRepository: TotpRepository,
    private val backupPrefs: BackupPrefs,
    private val udbTokenStore: UdbTokenStore,
) {
    /** 启动响应式聚合（Application 生命周期内常驻）。 */
    fun start(scope: CoroutineScope) {
        instance = this
        scope.launch {
            combine(
                snapshotFlow { AppLock.enabled },
                updateGateway.pendingUpdateFlow,
                totpRepository.fatalError,
            ) { lockEnabled, pendingUpdate, fatalError ->
                compute(
                    lockEnabled = lockEnabled,
                    updateAvailable = pendingUpdate != null,
                    dbFatal = fatalError != null,
                )
            }.collect { SecurityStatusProvider.update(it) }
        }
    }

    /**
     * 事件驱动校正：服务可见 / 用户展开面板时调用，刷新非 Flow 的备份状态（非轮询）。
     * 解决「仅备份配置变化、上方 Flow 未重发」时的短暂陈旧，不引入任何定时唤醒。
     */
    fun refresh() {
        SecurityStatusProvider.update(compute())
    }

    private fun compute(
        lockEnabled: Boolean = AppLock.enabled,
        updateAvailable: Boolean = updateGateway.pendingUpdateFlow.value != null,
        dbFatal: Boolean = totpRepository.fatalError.value != null,
    ): SecurityStatus {
        val kinds = mutableSetOf<RiskKind>()
        if (!lockEnabled) kinds += RiskKind.APP_LOCK_DISABLED
        if (updateAvailable) kinds += RiskKind.UPDATE_AVAILABLE
        if (dbFatal) kinds += RiskKind.TOKEN_DB_ERROR
        if (!hasAuthorizedBackup()) kinds += RiskKind.NO_CLOUD_BACKUP
        return SecurityStatus(riskCount = kinds.size, riskKinds = kinds)
    }

    /** 是否存在「已填写仓库且已授权（udb 令牌存在）」的云备份配置。 */
    private fun hasAuthorizedBackup(): Boolean =
        backupPrefs.all().any { cfg -> cfg.isConfigured && udbTokenStore.getToken(cfg.provider) != null }

    companion object {
        /** 进程级单例句柄（[start] 时设置），供前台服务在可见时触发校正。 */
        var instance: SecurityStatusAggregator? = null
            private set
    }
}
