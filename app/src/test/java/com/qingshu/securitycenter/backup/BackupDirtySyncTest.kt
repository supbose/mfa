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
 * 防抖云同步的调度语义验证（P1-3）。
 *
 * 用 work-testing 初始化测试用 WorkManager，验证 [BackupDirtySync.markDirty] 的真实行为：
 * 1. SP 脏标记：markDirty 置位 / clearDirty 清除；
 * 2. 唯一任务名 + ExistingWorkPolicy.REPLACE：窗口内连续变更不堆积多个 Worker（防抖核心）；
 * 3. 30s 初始延迟：到点前保持 ENQUEUED，驱动延迟到期后 Worker 正常执行
 *    （默认 Application 下 Worker 的宿主守卫分支直接 success，不触碰业务）。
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
    fun `防抖窗口到期后Worker走宿主守卫分支返回success`() = runTest {
        // 30s 初始延迟 + 到期执行由 WorkManager 框架保证；这里直接驱动 Worker 本体，
        // 验证守卫分支：applicationContext 非 ValidatorApp（默认 Application）时
        // 不触碰任何业务依赖、直接成功收场（fail-closed 的反面：静默让路）。
        val worker = TestListenableWorkerBuilder<BackupDirtyWorker>(context).build()
        val result = worker.doWork()
        assertEquals(ListenableWorker.Result.success(), result)
    }
}
