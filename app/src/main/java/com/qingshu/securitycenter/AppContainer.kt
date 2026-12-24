package com.qingshu.securitycenter

import android.content.Context
import com.qingshu.securitycenter.data.local.TokenStore
import com.qingshu.securitycenter.data.local.db.TotpDatabase
import com.qingshu.securitycenter.data.remote.ApiClient
import com.qingshu.securitycenter.data.remote.AuthService
import com.qingshu.securitycenter.data.remote.QrService
import com.qingshu.securitycenter.data.repository.AuthRepository
import com.qingshu.securitycenter.data.repository.QrRepository
import com.qingshu.securitycenter.data.repository.TotpRepository
import com.qingshu.securitycenter.backup.BackupDirtySync
import com.qingshu.securitycenter.backup.BackupManager
import com.qingshu.securitycenter.backup.BackupPrefs
import com.qingshu.securitycenter.backup.BackupSecrets
import com.qingshu.securitycenter.floating.SecurityStatusAggregator
import com.qingshu.udb.auth.TokenStore as UdbTokenStore

/**
 * 轻量手动 DI 容器（基础版不引入 Hilt）。
 *
 * 组装点：唯一调用方是 [ValidatorApp.onCreate]（`AppContainer(this)`），
 * 因此这里依赖 ValidatorApp 具体类是合法的组装细节；下游（UI / ViewModel）
 * 一律依赖 [UpdateGateway] / [LocalOnlyController] 接口，不再接触 Application（P1-2）。
 */
class AppContainer(app: ValidatorApp) {
    /** 应用级 Context：供需要全局 Context 的组件（ViewModel toast / 启动 Intent）使用。 */
    val appContext: Context = app.applicationContext

    /** 升级链路网关（状态 Flow + 下载入口）。 */
    val updateGateway: UpdateGateway = app

    /** 纯本地模式切换入口。 */
    val localOnlyController: LocalOnlyController = app

    private val tokenStore = TokenStore(app)
    private val db = TotpDatabase.create(app)

    init {
        ApiClient.tokenStore = tokenStore
    }

    val authRepository: AuthRepository = AuthRepository(
        ApiClient.retrofit.create(AuthService::class.java),
        tokenStore
    )

    init {
        // Authenticator 刷新失败清空令牌 → 登录态流转回登录页
        tokenStore.onCleared = { authRepository.notifyTokensCleared() }
    }

    val totpRepository: TotpRepository = TotpRepository(db.totpDao())

    val qrRepository: QrRepository = QrRepository(
        ApiClient.retrofit.create(QrService::class.java)
    )

    /** udb 云备份库的令牌加密存储（GitHub/Gitee PAT / OAuth token），与本项目登录态 TokenStore 分离。 */
    val udbTokenStore: UdbTokenStore = UdbTokenStore(app)

    /** 云备份配置（名称/仓库/分支等非敏感项）。 */
    val backupPrefs: BackupPrefs = BackupPrefs(app)

    /** 云备份密码本机加密存储（按仓库配置 id 隔离）。 */
    val backupSecrets: BackupSecrets = BackupSecrets(app)

    /** 云备份核心：构造 Udb 实例 + 令牌加密导出/解密导入。 */
    val backupManager: BackupManager = BackupManager(app, udbTokenStore, backupPrefs, backupSecrets)

    init {
        // 任一令牌数据变更（增 / 删 / 改标签 / 改名 / 换图标 / 置顶 / HOTP 计数器前进）
        // 都会触发云备份防抖同步——只要用户开了「自动同步」，本机数据的任何改动都应落到云端，
        // 否则换机恢复会拿到旧数据。Repository 只上抛「数据已变更」回调，
        // 备份细节（配置 / 密码 / 纯本地闸门）收敛在 backup 层。
        totpRepository.onDataChanged = { BackupDirtySync.markDirty(appContext) }
    }

    /**
     * 悬浮入口状态聚合器（阶段 5）：把应用锁 / 版本更新 / 令牌库 / 云备份的真实状态
     * 合并进 [com.qingshu.securitycenter.floating.SecurityStatusProvider]，供悬浮徽标 / 面板消费。
     * 构造即就绪，由 [com.qingshu.securitycenter.ValidatorApp.onCreate] 经 [start] 在应用
     * 生命周期内常驻驱动（响应式、绝不轮询）。
     */
    val securityAggregator: SecurityStatusAggregator = SecurityStatusAggregator(
        updateGateway = updateGateway,
        totpRepository = totpRepository,
        backupPrefs = backupPrefs,
        udbTokenStore = udbTokenStore,
    )
}
