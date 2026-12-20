package com.qingshu.securitycenter.backup

import android.content.Context
import com.qingshu.securitycenter.QLog
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.qingshu.securitycenter.ValidatorApp
import com.qingshu.securitycenter.network.OfflineBlockedException
import com.qingshu.securitycenter.settings.LocalOnlyPrefs
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException

/** Logcat 过滤标签：与备份链路共用 `[Backup]`，`adb logcat -s [Backup]` 一并可见。 */
private const val TAG = "[Backup]"

/**
 * 令牌变更后的防抖云同步（P1-3）。
 *
 * 背景：自动同步此前只在「启用开关 / 手动备份 / 恢复成功」等事件点被调度，
 * 令牌增删改完全不触发——「开了自动备份 → 新加一个令牌 → 换机恢复」会恢复出
 * 旧列表，与「联网时将自动同步」的 UI 文案存在语义落差。
 *
 * 链路：添加令牌路径 → [TotpRepository.onTokenAdded] → [markDirty]
 * （SP 脏标记 + 30s 防抖的 OneTime Worker，连续变更合并为一份快照）
 * → [BackupDirtyWorker] 对每个「已启用 + 已配置仓库 + 本机已存密码」的仓库
 * 全量导出新文件（[BackupManager.exportTokens] 自带写入队列 flush，返回即远端已提交）。
 *
 * 语义边界：
 * - 本机未存备份密码的仓库自动跳过——密码必须由用户手动输入一次，Worker 不猜；
 * - 纯本地模式未放行云备份时跳过且**保留脏标记**，关闭模式后的下次添加令牌兜底；
 * - 本机未存密码的仓库跳过且**保留脏标记**（区别于「清空脏标记」），待用户设密码后由
 *   下次添加令牌触发，避免丢掉「已变更但未备份」的信号；
 * - 失败按可重试性分流：瞬时网络故障（[IOException]）走 `Result.retry()` 退避重跑；
 *   确定性错误（[BackupMessageException] 授权被拒 / 仓库未配置 / 写被拒、[OfflineBlockedException]
 *   本地模式拦截、其余未知异常）走 `Result.failure()` 终止，避免对永久坏仓库无限重试空耗电量；
 *   失败的仓库**保留脏标记**，待用户修正后由下次令牌变更重新触发；
 *   成功的仓库重复产出快照由 [BackupManager.pruneBackups] 保留策略自然裁掉。
 */
object BackupDirtySync {

    private const val PREFS = "qingshu_backup_dirty"
    private const val KEY_DIRTY = "dirty"
    private const val WORK_NAME = "backup-dirty-sync"

    /** 防抖窗口：窗口内的连续增删改合并，只产出一份备份快照。 */
    private const val DEBOUNCE_SECONDS = 30L

    /** 令牌已变更：打脏标记并（重）调度 30s 后的自动同步。 */
    fun markDirty(context: Context) {
        // 用 commit() 而非 apply()：脏标记写完立刻就要被 Worker 在另一线程读取，
        // 若进程在异步落盘前被杀死，Worker 启动后 isDirty() 会读到 false 而跳过备份，
        // 导致本次令牌变更丢失。commit() 同步落盘保证「调度即生效」。
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_DIRTY, true).commit()
        val request = OneTimeWorkRequestBuilder<BackupDirtyWorker>()
            .setInitialDelay(DEBOUNCE_SECONDS, TimeUnit.SECONDS)
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, DEBOUNCE_SECONDS, TimeUnit.SECONDS)
            .build()
        // REPLACE：窗口内每次变更都重置计时，实现防抖
        WorkManager.getInstance(context)
            .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        QLog.d(TAG, "令牌已添加：${DEBOUNCE_SECONDS}s 后自动同步（防抖）")
    }

    internal fun isDirty(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_DIRTY, false)

    internal fun clearDirty(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_DIRTY, false).apply()
    }
}

/** 防抖到期执行：逐仓库自动备份 + 应用保留策略。 */
class BackupDirtyWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? ValidatorApp ?: return Result.success()
        if (LocalOnlyPrefs.enabledNow && !LocalOnlyPrefs.allowCloudBackupNow) {
            QLog.i(TAG, "纯本地模式未放行云备份：跳过自动同步（保留脏标记）")
            return Result.success()
        }
        if (!BackupDirtySync.isDirty(applicationContext)) return Result.success()

        val container = app.container
        val configs = container.backupPrefs.all().filter { it.enabled && it.isConfigured }
        val tokens = container.totpRepository.getAllEntries()
        var synced = 0
        var failedTransient = 0
        var failedPermanent = 0
        for (config in configs) {
            // 未存密码的仓库跳过：自动备份不猜密码，用户手动备份输一次密码后即恢复自动
            val password = container.backupSecrets.getPassword(config.id) ?: continue
            try {
                val key = container.backupManager.exportTokens(config, tokens, password)
                container.backupManager.pruneBackups(config)
                synced++
                QLog.i(TAG, "自动备份完成 config=${config.id} key=$key tokens=${tokens.size}")
            } catch (e: CancellationException) {
                // 取消（WorkManager 停止任务）不能被计入 failed 并降级成 Result.retry()：
                // 那会让一次正常取消看起来像「备份失败、稍后重试」。密码仍在 finally 里清零。
                throw e
            } catch (e: BackupMessageException) {
                // 确定性、需用户介入的错误（授权被拒 / 仓库未配置 / 写被拒 / 令牌失效）：
                // 重试只会让 WorkManager 按退避反复唤醒设备空耗电量，按失败终止；
                // 脏标记保留，待用户修正后由下一次添加令牌重新触发。
                failedPermanent++
                QLog.e(TAG, "自动备份失败(确定性) config=${config.id}", e)
            } catch (e: OfflineBlockedException) {
                // 纯本地模式闸门：非瞬时故障，不应重试
                failedPermanent++
                QLog.w(TAG, "自动备份被本地模式拦截 config=${config.id}", e)
            } catch (e: IOException) {
                // 纯网络瞬时故障（连接中断 / 读超时）：退避重试
                failedTransient++
                QLog.e(TAG, "自动备份失败(瞬时) config=${config.id}", e)
            } catch (e: Exception) {
                // 其余未知异常：保守地不重试（宁可本次放弃，也不要无限重试把设备反复唤醒），
                // 脏标记保留，下次添加令牌再触发
                failedPermanent++
                QLog.e(TAG, "自动备份失败(未知) config=${config.id}", e)
            } finally {
                password.fill('\u0000')
            }
        }
        return when {
            failedTransient > 0 -> Result.retry()
            failedPermanent > 0 -> Result.failure()
            synced > 0 -> {
                BackupDirtySync.clearDirty(applicationContext)
                QLog.i(TAG, "自动同步完成 configs=$synced")
                Result.success()
            }
            configs.isNotEmpty() -> {
                // 所有目标仓库都因缺少本机密码被跳过：保留脏标记，
                // 用户设密码或下次令牌变更时再触发，避免把「已变更但未备份」的信号丢掉
                QLog.i(TAG, "自动同步跳过：目标仓库均缺少本机密码，保留脏标记")
                Result.success()
            }
            else -> {
                // 没有任何启用且已配置的仓库，无需备份，清除脏标记
                BackupDirtySync.clearDirty(applicationContext)
                QLog.i(TAG, "无启用仓库，自动同步跳过")
                Result.success()
            }
        }
    }
}
