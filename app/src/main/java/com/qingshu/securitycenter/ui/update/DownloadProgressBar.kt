package com.qingshu.securitycenter.ui.update

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qingshu.qup.DownloadProgress

/**
 * 下载进度条（升级抽屉与独立进度弹窗共用）。
 *
 * 两种形态：
 * - 总长度已知（[DownloadProgress.totalBytes] > 0）：精确进度条。用 [animateFloatAsState]
 *   平滑追赶目标值——多线程分段下载 + 200ms 节流时中间帧可能稀疏（快下载甚至只有首尾
 *   两帧），动画能让进度条持续推进，不会出现「跳一下直接到 100% / 卡住不动」的观感。
 *   动画只是视觉平滑，不改变真实百分比文案（避免显示与实际不符）。
 * - 总长度未知（chunked 响应，totalBytes = -1）：[LinearProgressIndicator] 无参循环动画，
 *   避免 fraction 恒为 0 时进度条一直停在起点、看起来「没在下载」。
 *
 * @param progress 当前进度；null 视作未知长度，走循环动画。
 */
@Composable
internal fun DownloadProgressBar(
    progress: DownloadProgress?,
    modifier: Modifier = Modifier
) {
    val determinate = progress != null && progress.totalBytes > 0
    val targetFraction = if (determinate) {
        (progress!!.bytesDownloaded.toFloat() / progress.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f
    // 平滑追赶：目标值变化时用 300ms 过渡，帧稀疏时进度条仍有连续推进感。
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 300),
        label = "download_progress"
    )
    if (determinate) {
        Box(
            modifier
                .fillMaxWidth()
                .height(8.dp)
                .background(
                    MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(4.dp)
                )
        ) {
            Box(
                Modifier
                    .fillMaxWidth(animatedFraction)
                    .height(8.dp)
                    .background(
                        MaterialTheme.colorScheme.primary,
                        shape = RoundedCornerShape(4.dp)
                    )
            )
        }
    } else {
        // 未知长度：循环动画，明确传达「正在下载」。
        LinearProgressIndicator(
            modifier = modifier
                .fillMaxWidth()
                .height(8.dp)
        )
    }
}

/**
 * 进度百分比文案：总长度已知时显示真实百分比；未知时由调用方展示「连接中/下载中」文字。
 * 返回 null 表示当前不适合显示百分比。
 */
internal fun downloadPercentText(progress: DownloadProgress?): Int? =
    if (progress != null && progress.totalBytes > 0) progress.progressPercent else null
