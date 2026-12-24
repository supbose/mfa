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
 * 令牌变更后的防抖云同步。
 *
 * 背景：自动同步此前只在「启用开关 / 手动备份 / 恢复成功」等事件点被调度，
 * 令牌增删改完全不触发——「开了自动备份 → 改了令牌名字 → 换机恢复」会恢复出
 * 旧数据，与「联网时将自动同步」的 UI 文案存在语义落差。
 *
 * 链路：任一令牌写路径 → [com.qingshu.securitycenter.data.repository.TotpRepository.onDataChanged]
 * → [markDirty]（SP 脏标记 + 30s 防抖的 OneTime Worker，连续变更合并为一份快照）
 * → [BackupDirtyWorker] 对每个「已启用 + 已配置仓库 + 本机已存密码」的仓库
 * 全量导出新文件（[BackupManager.exportTokens] 自带写入队列 flush，返回即远端已提交）。
 *
 * ## 覆盖范围
 * 只要**动了数据库**（增 / 删 / 改标签 / 改名 / 换图标 / 置顶 / HOTP 计数器前进）就触发，
 * 因为这些字段都进备份载荷（[BackupToken]）；漏掉任何一个都会让换机恢复拿到与本机不一致的数据。
 * 「值未变化」的写操作不算变更——DAO 层用 `WHERE ... AND 值 != 新值` 直接不写库，
 * 因此不会产生「什么都没改也上传一份」的噪音备份。
 *
 * ## 脏标记用世代号而非布尔量
 * [markDirty] 把世代号 [KEY_GEN] 递增，Worker 成功后只把「已同步世代」推进到**它启动时**观测到的
 * 那一代（[KEY_SYNCED]）。这样：
 * - 备份执行**期间**发生的新变更（世代号又 +1）不会被本次的「已同步」覆盖掉 → 不会丢数据；
 * - 判定条件恒为 `gen > synced`，天然幂等、单调推进，无竞态窗口。
 *
 * 用单个布尔量做不到这一点：Worker 成功时清掉布尔量，若此刻刚有新的变更把布尔量置回 true，
 * 就会把「还没备份」的状态一起清掉——下一次 Worker 读到 false 直接收场，那次变更永久丢失。
 *
 * ## 语义边界
 * - 本机未存备份密码的仓库自动跳过——密码必须由用户手动输入一次，Worker 不猜；
 * - 纯本地模式未放行云备份时跳过且**保留脏标记**，放行后由补偿钩子补触发；
 * - 失败按可重试性分流：瞬时网络故障（[IOException]）走 `Result.retry()` 退避重跑；
 *   确定性错误（[BackupMessageException] 授权被拒 / 仓库未配置 / 写被拒、[OfflineBlockedException]
 *   本地模式拦截、其余未知异常）走 `Result.failure()` 终止，避免对永久坏仓库无限重试空耗电量；
 * - 失败的仓库**保留脏标记**，待用户修正后由下次变更重新触发；
 * - 成功的仓库重复产出快照由 [BackupManager.pruneBackups] 保留策略自然裁掉。
 */
object BackupDirtySync {

    private const val PREFS = "qingshu_backup_dirty"
    /** 变更世代号：每次 [markDirty] +1，单调递增。 */
    private const val KEY_GEN = "gen"
    /** 已同步世代号：成功备份后推进到该次备份启动时观测到的世代。 */
    private const val KEY_SYNCED = "synced"
    private const val WORK_NAME = "backup-dirty-sync"

    /** 防抖窗口：窗口内的连续增删改合并，只产出一份备份快照。 */
    private const val DEBOUNCE_SECONDS = 30L

    /** 世代号读改写互斥锁：并发变更必须各自拿到不同的世代号。 */
    private val lock = Any()

    /**
     * 令牌数据已变更：世代号 +1，并（重）调度 30s 后的自动同步。
     */
    fun markDirty(context: Context) {
        // 用 commit() 而非 apply()：世代号写完立刻就要被 Worker 在另一线程读取，
        // 若进程在异步落盘前被杀死，Worker 启动后会读到旧世代号而跳过备份，
        // 导致本次令牌变更丢失。commit() 同步落盘保证「调度即生效」。
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val gen = synchronized(lock) {
            val next = prefs.getLong(KEY_GEN, 0L) + 1
            prefs.edit().putLong(KEY_GEN, next).commit()
            next
        }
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
        QLog.d(TAG, "令牌数据已变更（世代=$gen）：${DEBOUNCE_SECONDS}s 后自动同步（防抖）")
    }

    /** 当前变更世代号。 */
    internal fun currentGen(context: Context): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_GEN, 0L)

    /** 是否存在尚未备份的变更（世代号领先于已同步世代号）。 */
    internal fun isDirty(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_GEN, 0L) > prefs.getLong(KEY_SYNCED, 0L)
    }

    /**
     * 推进「已同步世代」到 [gen]（只前进，不回退）。
     *
     * Worker 传入的是**它启动时**观测到的世代号：若备份期间又发生了变更（世代号更大），
     * 本次推进不会覆盖它，「已变更未备份」的信号得以保留。
     */
    internal fun markSynced(context: Context, gen: Long) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        synchronized(lock) {
            val cur = prefs.getLong(KEY_SYNCED, 0L)
            if (gen > cur) prefs.edit().putLong(KEY_SYNCED, gen).apply()
        }
    }

    /**
     * 清除脏标记（把当前世代整体标记为已同步）。
     *
     * 仅供「无需备份」的场景使用（如没有任何启用且已配置的仓库）与测试使用；
     * 正常的备份成功路径必须走 [markSynced] 并传入本轮启动时观测到的世代号。
     */
    internal fun clearDirty(context: Context) {
        markSynced(context, currentGen(context))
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
        // 本轮备份对应「启动时」的世代：备份期间的新变更世代更大，不会被本次成功覆盖。
        val gen = BackupDirtySync.currentGen(applicationContext)
        if (!BackupDirtySync.isDirty(applicationContext)) return Result.success()

        val container = app.container
        val configs = container.backupPrefs.all().filter { it.enabled && it.isConfigured }
        val tokens = container.totpRepository.getAllEntries()
        var synced = 0
        var failedTransient = 0
        var failedPermanent = 0
        var skippedNoPassword = 0
        for (config in configs) {
            // 未存密码的仓库跳过：自动备份不猜密码，用户手动备份输一次密码后即恢复自动
            val password = container.backupSecrets.getPassword(config.id) ?: run {
                skippedNoPassword++
                continue
            }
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
                // 脏标记保留，待用户修正后由下一次令牌变更重新触发。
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
                // 脏标记保留，下次变更再触发
                failedPermanent++
                QLog.e(TAG, "自动备份失败(未知) config=${config.id}", e)
            } finally {
                password.fill('\u0000')
            }
        }
        return when {
            failedTransient > 0 -> Result.retry()
            failedPermanent > 0 -> Result.failure()
            skippedNoPassword > 0 -> {
                // 有仓库因缺本机密码被跳过：它还没拿到本次数据，**不能**推进已同步世代——
                // 否则「这个仓库待备份」的信号会被其它仓库的成功一起清掉，那份数据永远补不上。
                // 保留脏标记，待用户为该仓库设密码（setPassword 会再触发一次）后补上。
                QLog.i(TAG, "自动同步部分跳过：$skippedNoPassword 个仓库缺少本机密码，保留脏标记")
                Result.success()
            }
            synced > 0 -> {
                // 只推进到本轮启动时观测到的世代：备份期间的新变更世代更大，
                // 不会被这次「已同步」清掉（这正是世代号机制要解决的竞态）。
                BackupDirtySync.markSynced(applicationContext, gen)
                QLog.i(TAG, "自动同步完成 configs=$synced 世代=$gen")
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
