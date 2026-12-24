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

    @Test
    fun `DownloadSpeedEstimator 同毫秒不同实例不清零速率`() {
        val estimator = DownloadSpeedEstimator()
        estimator.update(DownloadProgress(0, 100), 1_000L)
        val speed = estimator.update(DownloadProgress(mb.toLong(), 100), 2_000L)
        assertEquals(1f * mb, speed, 0.01f * mb)
        // 不同实例但时间戳相同：忽略该帧，不把已平滑速率清零
        assertEquals(
            speed,
            estimator.update(DownloadProgress((mb + 1024).toLong(), 100), 2_000L),
            0.01f * mb
        )
    }

    @Test
    fun `DownloadSpeedEstimator 20ms 高频帧按时间常数平滑突发`() {
        val estimator = DownloadSpeedEstimator(smoothingTimeConstantMs = 500f)
        var t = 1_000L
        var bytes = 0L
        estimator.update(DownloadProgress(bytes, 100), t)
        // 20ms 一帧、稳定 10 MB/s
        repeat(25) {
            t += 20L
            bytes += (0.2f * mb).toLong()
            estimator.update(DownloadProgress(bytes, 100), t)
        }
        val steady = estimator.update(DownloadProgress(bytes + (0.2f * mb).toLong(), 100), t + 20L)
        assertEquals(10f * mb, steady, 0.5f * mb)
        // 单帧突发 100 MB/s：500ms 时间常数下 20ms 帧权重仅约 0.039，平滑值不剧烈跳变
        val burst = estimator.update(DownloadProgress(bytes + (2.2f * mb).toLong(), 100), t + 40L)
        assertTrue(burst > steady)
        // 固定 0.4 权重下该帧会冲到 ~46 MB/s；时间常数平滑后仅 ~13.5 MB/s
        assertTrue(burst < steady + 4f * mb)
    }
}
