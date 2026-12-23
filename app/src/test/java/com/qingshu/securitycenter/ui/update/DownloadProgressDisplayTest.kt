package com.qingshu.securitycenter.ui.update

import com.qingshu.qup.DownloadProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 下载进度实时展示的纯逻辑测试：格式化、明细拼装、速率估算。
 * 进度条 UI 直连真实字节比例（无补间动画），这些函数决定数字是否可信、是否会乱跳。
 */
class DownloadProgressDisplayTest {

    private val mb = 1024f * 1024f

    @Test
    fun `formatBytes 按 KB 与 MB 分档`() {
        assertEquals("0 KB", formatBytes(0))
        assertEquals("512 KB", formatBytes(512 * 1024))
        assertEquals("1.0 MB", formatBytes(mb.toLong()))
        assertEquals("31.0 MB", formatBytes((31 * mb).toLong()))
    }

    @Test
    fun `formatSpeed 按KB与MB分档`() {
        assertEquals("0 KB/s", formatSpeed(0f))
        assertEquals("50 KB/s", formatSpeed(50 * 1024f))
        assertEquals("2.5 MB/s", formatSpeed(2.5f * mb))
    }

    @Test
    fun `formatRemaining 按秒与分秒展示`() {
        assertNull(formatRemaining(0, 1f))
        assertNull(formatRemaining(100, 0f))
        assertEquals("30s", formatRemaining(30L * mb.toLong(), 1f * mb))
        assertEquals("2m 5s", formatRemaining(125L * mb.toLong(), 1f * mb))
    }

    @Test
    fun `buildProgressDetail 已知长度含百分比大小速度与剩余`() {
        val p = DownloadProgress(bytesDownloaded = (10 * mb).toLong(), totalBytes = (40 * mb).toLong())
        val detail = buildProgressDetail(p, 2f * mb)
        assertEquals("25% · 10.0 MB / 40.0 MB · 2.0 MB/s", detail?.first)
        assertEquals("15s", detail?.second)
    }

    @Test
    fun `buildProgressDetail 未知长度不显示误导性百分比与总大小`() {
        val p = DownloadProgress(bytesDownloaded = (5 * mb).toLong(), totalBytes = -1)
        val detail = buildProgressDetail(p, 1f * mb)
        assertEquals("5.0 MB · 1.0 MB/s", detail?.first)
        assertNull(detail?.second)
    }

    @Test
    fun `buildProgressDetail 无速度与首帧前不显示无意义数字`() {
        assertNull(buildProgressDetail(null, 0f))
        assertNull(buildProgressDetail(DownloadProgress(0, 100), 0f))
        val p = DownloadProgress(bytesDownloaded = (2 * mb).toLong(), totalBytes = (10 * mb).toLong())
        assertEquals("20% · 2.0 MB / 10.0 MB", buildProgressDetail(p, 0f)?.first)
        assertNull(buildProgressDetail(p, 0f)?.second)
    }

    @Test
    fun `DownloadSpeedEstimator 按帧差估算并平滑`() {
        val estimator = DownloadSpeedEstimator()
        // 首帧建立基线，无速度
        assertEquals(0f, estimator.update(DownloadProgress(0, 100), 1_000L))
        // 1 秒内 1MB → 1 MB/s
        assertEquals(1f * mb, estimator.update(DownloadProgress(mb.toLong(), 100), 2_000L), 1f)
        // 再 1 秒内 1MB → 仍为 1 MB/s
        assertEquals(1f * mb, estimator.update(DownloadProgress((2 * mb).toLong(), 100), 3_000L), 1f)
    }

    @Test
    fun `DownloadSpeedEstimator 同一帧重复重组不清零速率`() {
        val estimator = DownloadSpeedEstimator()
        estimator.update(DownloadProgress(0, 100), 1_000L)
        val frame = DownloadProgress(mb.toLong(), 100)
        assertEquals(1f * mb, estimator.update(frame, 2_000L), 1f)
        assertEquals(1f * mb, estimator.update(frame, 2_000L), 1f)
    }

    @Test
    fun `DownloadSpeedEstimator 停顿或换源回跳时清零旧速率`() {
        val estimator = DownloadSpeedEstimator()
        estimator.update(DownloadProgress(0, 100), 1_000L)
        estimator.update(DownloadProgress(mb.toLong(), 100), 2_000L)
        assertTrue(estimator.update(DownloadProgress(mb.toLong(), 100), 4_000L) == 0f)
        estimator.update(DownloadProgress((2 * mb).toLong(), 100), 5_000L)
        assertEquals(0f, estimator.update(DownloadProgress(0, 100), 6_000L))
    }
}
