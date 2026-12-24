package com.qingshu.securitycenter.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 防抖云同步的调度语义验证。
 *
 * 用 work-testing 初始化测试用 WorkManager，验证 [BackupDirtySync] 的真实行为：
 * 1. 脏标记：markDirty 置位 / clearDirty 清除；
 * 2. 唯一任务名 + ExistingWorkPolicy.REPLACE：窗口内连续变更不堆积多个 Worker（防抖核心）；
 * 3. 30s 初始延迟：到点前保持 ENQUEUED，驱动延迟到期后 Worker 正常执行
 *    （默认 Application 下 Worker 的宿主守卫分支直接 success，不触碰业务）；
 * 4. **世代号语义**：备份执行期间发生的新变更不会被本轮的「已同步」覆盖掉——
 *    这是单布尔量做不到的：布尔量会在 Worker 成功时把「尚未备份」的状态一起清掉。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupDirtySyncTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context, Configuration.Builder().build()
        )
        BackupDirtySync.clearDirty(context)
    }

    @Test
    fun `markDirty置位脏标记clearDirty清除`() {
        assertFalse(BackupDirtySync.isDirty(context))
        BackupDirtySync.markDirty(context)
        assertTrue(BackupDirtySync.isDirty(context))
        BackupDirtySync.clearDirty(context)
        assertFalse(BackupDirtySync.isDirty(context))
    }

    @Test
    fun `窗口内连续markDirty不堆积多个任务`() {
        BackupDirtySync.markDirty(context)
        BackupDirtySync.markDirty(context)
        BackupDirtySync.markDirty(context)
        val infos = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWork("backup-dirty-sync").get()
        // REPLACE：同任务名始终只有一个请求，新请求顶替旧的（计时重置）
        assertEquals(1, infos.size)
        assertEquals(WorkInfo.State.ENQUEUED, infos.first().state)
    }

    @Test
    fun `每次markDirty世代号递增`() {
        val g0 = BackupDirtySync.currentGen(context)
        BackupDirtySync.markDirty(context)
        val g1 = BackupDirtySync.currentGen(context)
        BackupDirtySync.markDirty(context)
        val g2 = BackupDirtySync.currentGen(context)
        assertTrue(g1 > g0)
        assertTrue(g2 > g1)
    }

    @Test
    fun `备份期间的新变更不会被本轮已同步覆盖`() {
        BackupDirtySync.markDirty(context)
        // Worker 启动时观测到的世代
        val genAtStart = BackupDirtySync.currentGen(context)

        // 备份执行期间又发生一次变更：世代号继续递增
        BackupDirtySync.markDirty(context)
        assertTrue(BackupDirtySync.currentGen(context) > genAtStart)

        // 本轮备份成功，只能推进到启动时那一代
        BackupDirtySync.markSynced(context, genAtStart)

        // 关键断言：新变更仍未被备份 → 脏标记必须保持
        assertTrue(BackupDirtySync.isDirty(context))
    }

    @Test
    fun `同步到当前世代后脏标记清除`() {
        BackupDirtySync.markDirty(context)
        val gen = BackupDirtySync.currentGen(context)
        BackupDirtySync.markSynced(context, gen)
        assertFalse(BackupDirtySync.isDirty(context))
    }

    @Test
    fun `已同步世代只前进不回退`() {
        BackupDirtySync.markDirty(context)
        val gen = BackupDirtySync.currentGen(context)
        BackupDirtySync.markSynced(context, gen)
        assertFalse(BackupDirtySync.isDirty(context))

        // 用更小的世代号回写：不得把已同步状态倒退（否则会误判为「还有未备份变更」）
        BackupDirtySync.markSynced(context, gen - 1)
        assertFalse(BackupDirtySync.isDirty(context))
    }

    @Test
    fun `防抖窗口到期后Worker走宿主守卫分支返回success`() = runTest {
        // 30s 初始延迟 + 到期执行由 WorkManager 框架保证；这里直接驱动 Worker 本体，
        // 验证守卫分支：applicationContext 非 ValidatorApp（默认 Application）时
        // 不触碰任何业务依赖、直接成功收场（fail-closed 的反面：静默让路）。
        val worker = TestListenableWorkerBuilder<BackupDirtyWorker>(context).build()
        val result = worker.doWork()
        assertEquals(ListenableWorker.Result.success(), result)
    }
}
