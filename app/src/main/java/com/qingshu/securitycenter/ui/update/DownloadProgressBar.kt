package com.qingshu.securitycenter.ui.update

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.qingshu.qup.DownloadProgress
import com.qingshu.securitycenter.R
import java.util.Locale
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * 实时下载进度条（升级抽屉与独立进度弹窗共用）。
 *
 * - 总长度已知（[DownloadProgress.totalBytes] > 0）：进度条直接按
 *   `bytesDownloaded / totalBytes` 渲染，**不做补间动画**——qup 已把进度节流压到
 *   100ms，补间只会让画面滞后于真实进度、甚至显示「假推进」，实时显示时用真实值最可信。
 * - 总长度未知（chunked 响应，totalBytes = -1）：[LinearProgressIndicator] 无参循环动画，
 *   配合下方「已下载 X MB · 速度」传达真实进展，避免 fraction 恒为 0 停在起点。
 *
 * @param progress 当前进度；null 视作尚未收到首帧（连接中）。
 */
@Composable
internal fun DownloadProgressBar(
    progress: DownloadProgress?,
    modifier: Modifier = Modifier
) {
    val determinate = progress != null && progress.totalBytes > 0
    if (determinate) {
        val fraction = (progress!!.bytesDownloaded.toFloat() / progress.totalBytes.toFloat())
            .coerceIn(0f, 1f)
        val trackColor = MaterialTheme.colorScheme.surfaceVariant
        val fillColor = MaterialTheme.colorScheme.primary
        Box(
            modifier
                .fillMaxWidth()
                .height(8.dp)
                .background(trackColor, shape = RoundedCornerShape(4.dp))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .height(8.dp)
                    .background(fillColor, shape = RoundedCornerShape(4.dp))
            )
        }
    } else {
        LinearProgressIndicator(
            modifier = modifier
                .fillMaxWidth()
                .height(8.dp)
        )
    }
}

/**
 * 下载状态文案：连接中 / 下载中 / 100% 后的合并校验阶段。
 * 多线程分段下载在全部段读完时进度即达 100%，随后还有合并与 SHA-256 校验，
 * 此时明确告知「正在校验」，避免用户盯着 100% 以为卡住。
 */
@Composable
internal fun downloadStatusText(progress: DownloadProgress?): String = when {
    progress == null || progress.bytesDownloaded <= 0L ->
        stringResource(R.string.update_status_connecting)
    progress.isComplete || (progress.totalBytes > 0 && progress.progressPercent >= 100) ->
        stringResource(R.string.update_status_verifying)
    else -> stringResource(R.string.update_status_downloading)
}

/**
 * 实时下载明细行：`百分比 · 已下/总大小 · 速度 · 剩余时间`（未知总长时省略百分比与总大小）。
 * 由 [DownloadSpeedEstimator] 按连续帧做 EMA 平滑，避免瞬时抖动导致数字乱跳。
 */
@Composable
internal fun DownloadProgressDetail(
    progress: DownloadProgress?,
    modifier: Modifier = Modifier
) {
    val estimator = remember { DownloadSpeedEstimator() }
    val speed = progress?.let { estimator.update(it) } ?: 0f
    val detail = buildProgressDetail(progress, speed)
    if (detail != null) {
        val eta = detail.second
        val text = if (eta != null) {
            "${detail.first} · ${stringResource(R.string.update_progress_eta, eta)}"
        } else {
            detail.first
        }
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
            // 定宽 + 单行：速度/ETA 位数变化或窄屏时既不左右跳，也不折行顶动抽屉高度
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = modifier.fillMaxWidth()
        )
    }
}

/** 升级抽屉内「状态 + 百分比」单行：左侧状态、右侧真实百分比。 */
@Composable
internal fun DownloadProgressHeader(progress: DownloadProgress?) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            downloadStatusText(progress),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.weight(1f))
        val percent = downloadPercentText(progress)
        if (percent != null) {
            Text(
                "$percent%",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                // 固定宽度右对齐：9%→10%→100% 位数变化时左侧不跳动
                textAlign = TextAlign.End,
                modifier = Modifier.width(56.dp)
            )
            Spacer(Modifier.width(2.dp))
        }
    }
}

/**
 * 进度百分比文案：总长度已知时显示真实百分比；未知时返回 null。
 */
internal fun downloadPercentText(progress: DownloadProgress?): Int? =
    if (progress != null && progress.totalBytes > 0) progress.progressPercent else null

/**
 * 根据当前进度与平滑速率拼出明细文案；无有效数据时返回 null。
 * 返回 `Pair(明细, 预计剩余时间)`，剩余时间的本地化文案由 Composable 追加。
 */
internal fun buildProgressDetail(
    progress: DownloadProgress?,
    speedBytesPerSec: Float
): Pair<String, String?>? {
    if (progress == null || progress.bytesDownloaded <= 0L) return null
    val parts = mutableListOf<String>()
    if (progress.totalBytes > 0) {
        parts.add("${progress.progressPercent}%")
        parts.add("${formatBytes(progress.bytesDownloaded)} / ${formatBytes(progress.totalBytes)}")
    } else {
        parts.add(formatBytes(progress.bytesDownloaded))
    }
    if (speedBytesPerSec > 0f) parts.add(formatSpeed(speedBytesPerSec))
    val eta = if (progress.totalBytes > 0 && speedBytesPerSec > 0f) {
        formatRemaining(progress.totalBytes - progress.bytesDownloaded, speedBytesPerSec)
    } else null
    return parts.joinToString(" · ") to eta
}

/** 字节数格式化：< 1MB 用 KB，其余保留 1 位小数 MB。 */
internal fun formatBytes(bytes: Long): String {
    val mb = bytes / (1024f * 1024f)
    return if (mb >= 1f) String.format(Locale.US, "%.1f MB", mb)
    else String.format(Locale.US, "%.0f KB", bytes / 1024f)
}

/** 速率格式化：< 0.1 MB/s 用 KB/s，其余保留 1 位小数 MB/s。 */
internal fun formatSpeed(bytesPerSec: Float): String {
    val mb = bytesPerSec / (1024f * 1024f)
    return if (mb >= 0.1f) String.format(Locale.US, "%.1f MB/s", mb)
    else String.format(Locale.US, "%.0f KB/s", bytesPerSec / 1024f)
}

/** 预计剩余时间（mm:ss / Ns）；无有效速率或已到末尾时返回 null。 */
internal fun formatRemaining(remainingBytes: Long, bytesPerSec: Float): String? {
    if (remainingBytes <= 0L || bytesPerSec <= 0f) return null
    val seconds = (remainingBytes / bytesPerSec).roundToInt()
    return when {
        seconds <= 0 -> null
        seconds < 60 -> "${seconds}s"
        else -> "${seconds / 60}m ${seconds % 60}s"
    }
}

/**
 * 实时速率估算：按相邻进度帧计算瞬时速率后做基于时间常数的 EMA 平滑。
 *
 * 固定权重（0.6 旧 + 0.4 新）在 20ms 进度帧下等效时间常数仅约 40ms，几乎不平滑；
 * 改为 `alpha = 1 - exp(-dt / τ)`（τ 默认 500ms），dt 越小新帧权重越低，
 * 既能跟住真实速率变化，又不会把网络突发放大成数字乱跳。
 *
 * 进度回跳（failover 换源重下）或长时间无字节推进时清零，避免沿用过期速率；
 * 同一毫秒内到达的不同进度实例直接忽略，不把已平滑的速率清零。
 */
internal class DownloadSpeedEstimator(
    private val smoothingTimeConstantMs: Float = 500f
) {
    private var lastProgress: DownloadProgress? = null
    private var lastBytes = -1L
    private var lastTimeMs = 0L
    private var smoothedBytesPerSec = 0f

    fun update(progress: DownloadProgress, nowMs: Long = System.currentTimeMillis()): Float {
        // 同一帧可能因其它 state 变化触发多次重组，直接复用上次速率，
        // 否则 nowMs <= lastTimeMs 会把速度/剩余时间误清零导致数字闪烁。
        if (lastProgress === progress) return smoothedBytesPerSec
        lastProgress = progress
        val bytes = progress.bytesDownloaded
        if (lastBytes < 0L || bytes < lastBytes) {
            lastBytes = bytes
            lastTimeMs = nowMs
            smoothedBytesPerSec = 0f
            return 0f
        }
        // 同一毫秒内到达的不同进度实例：忽略该帧，保留已平滑速率
        if (nowMs <= lastTimeMs) return smoothedBytesPerSec
        val delta = bytes - lastBytes
        val elapsedMs = nowMs - lastTimeMs
        lastBytes = bytes
        lastTimeMs = nowMs
        if (delta <= 0L) {
            // 停顿超过 1s 才清零，避免个别空帧让速度/ETA 瞬间消失
            if (elapsedMs >= 1_000L) smoothedBytesPerSec = 0f
            return smoothedBytesPerSec
        }
        val instant = delta * 1000f / elapsedMs
        val alpha = (1f - exp(-elapsedMs / smoothingTimeConstantMs)).coerceIn(0f, 1f)
        smoothedBytesPerSec = if (smoothedBytesPerSec <= 0f) instant
        else smoothedBytesPerSec * (1f - alpha) + instant * alpha
        return smoothedBytesPerSec
    }
}
