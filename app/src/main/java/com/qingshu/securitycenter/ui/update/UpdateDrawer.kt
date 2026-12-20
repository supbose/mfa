package com.qingshu.securitycenter.ui.update

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.qingshu.qup.DownloadProgress
import com.qingshu.qup.VersionInfo
import com.qingshu.securitycenter.DownloadUiStatus
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.ui.common.BottomSheetOverlay
import com.qingshu.securitycenter.ui.icons.AppIcons

// 隐藏入口：顶部图标长按 N 秒切换备用下载源。三阶段手势（与「关于」长按配置页同范式）：
// ① 死区（按下 ~350ms）：位移超 1×slop 或提前抬起即取消，快速抬起无副作用（图标不响应点击）；
// ② armed（满 350ms）：外圈进度环出现 + 震动确认，之后位移超 3×slop 仍取消；
// ③ 满 3 秒：切换备用源并立即下载。进度环手感与「关于」长按一致，只是时长更短。
private const val ALT_HOLD_ARM_MS = 350L
private const val ALT_HOLD_TOTAL_MS = 3_000L
private const val ALT_HOLD_STEP_MS = 50L
private const val ALT_HOLD_MOVE_SLOP_FACTOR = 3f

/**
 * 发现新版本的底部升级抽屉（B8 从 UpdateOverlay.kt 拆出）。
 * 「立即升级」后按钮原位显示下载进度，不关闭抽屉。
 */
@Composable
internal fun UpdateDrawer(
    vm: UpdateViewModel,
    info: VersionInfo,
    downloadStatus: DownloadUiStatus,
    downloadProgress: DownloadProgress?,
) {
    // 注意：当前 isForceUpdate=true 时走 FORCE_DOWNLOAD，根本不会弹这个框，
    // 所以 dismissible=false 分支实际上不可达（保留作防御：若将来强制升级改为
    // 「弹窗 + 自动下载」的交互，这里会直接生效）。
    // 下载进行中（点击立即升级后）不允许点背景/取消关闭，避免误关中断下载；
    // 遮罩点击不关闭（onDismiss = null），保持模态拦截。
    val activeDownload = vm.upgrading && downloadStatus == DownloadUiStatus.DOWNLOADING
    val dismissible = !info.isForceUpdate && !activeDownload

    // 隐藏入口手势状态：仅构建期配置了备用源、且未在下载中时挂载。
    // 未配置时顶部图标就是普通装饰（无 pointerInput、无进度环），无任何隐藏痕迹。
    val altGestureEnabled = vm.altSourceEnabled && !vm.upgrading
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var holdProgress by remember { mutableFloatStateOf(0f) }

    BottomSheetOverlay(onDismiss = null) {
        // 顶部：图标气泡 + 标题 / 版本副标题（B3 极简风格，去掉整块彩色 banner）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        MaterialTheme.colorScheme.primary,
                        shape = CircleShape
                    )
                    .then(
                        if (altGestureEnabled) {
                            Modifier.pointerInput(vm, info) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    holdProgress = 0f
                                    var armed = false
                                    val downPos = down.position
                                    val downTime = down.uptimeMillis
                                    // 时间驱动：静止按住时触摸屏不上报事件，进度必须靠 delay 推进。
                                    val holdJob = scope.launch {
                                        delay(ALT_HOLD_ARM_MS)
                                        armed = true
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        var elapsed = 0L
                                        while (elapsed < ALT_HOLD_TOTAL_MS) {
                                            delay(ALT_HOLD_STEP_MS)
                                            elapsed += ALT_HOLD_STEP_MS
                                            holdProgress = (elapsed.toFloat() / ALT_HOLD_TOTAL_MS).coerceIn(0f, 1f)
                                            if (elapsed % 1_000L == 0L) {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            }
                                        }
                                        holdProgress = 0f
                                        vm.switchAltSourceAndDownload(info)
                                    }
                                    try {
                                        // 事件循环只做取消判定：被父级消费 / 抬指 / 滑动即放弃。
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            if (event.changes.any { it.isConsumed }) break
                                            val change = event.changes.firstOrNull { it.id == down.id }
                                                ?: break
                                            if (!change.pressed) {
                                                // 死区内快速抬起无副作用（图标本就不响应点击）
                                                if (!armed && change.uptimeMillis - downTime <
                                                    viewConfiguration.longPressTimeoutMillis
                                                ) {
                                                    holdJob.cancel()
                                                }
                                                break
                                            }
                                            val moved = (change.position - downPos).getDistance()
                                            val slop = if (armed) {
                                                viewConfiguration.touchSlop * ALT_HOLD_MOVE_SLOP_FACTOR
                                            } else {
                                                viewConfiguration.touchSlop
                                            }
                                            if (moved > slop) break
                                        }
                                    } finally {
                                        holdJob.cancel()
                                        holdProgress = 0f
                                    }
                                }
                            }
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AppIcons.Filled.SystemUpdate,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                    tint = MaterialTheme.colorScheme.onPrimary
                )
                // 长按进度环：从图标外圈顺时针填充，arm 后出现，取消/完成即消失。
                if (altGestureEnabled && holdProgress > 0f) {
                    CircularProgressIndicator(
                        progress = { holdProgress },
                        modifier = Modifier.size(44.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f),
                        strokeWidth = 3.dp
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    stringResource(R.string.update_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    stringResource(R.string.update_subtitle, info.versionName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
        // 内容区
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            // 完整更新说明（changelog 全部条目，超出高度可滚动；没有则说明则给默认文案）
            // removePrefix("-")：容忍历史 version.json 里带「- 」前缀的条目（渲染时每行已有「•」）
            val changelogLines = info.changelog
                .lineSequence()
                .map { it.trim().removePrefix("-").trim() }
                .filter { it.isNotBlank() }
                .toList()
            if (changelogLines.isEmpty()) {
                Text(
                    stringResource(R.string.update_changelog_default),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Column {
                        changelogLines.forEach { line ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    "•",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(end = 8.dp, top = 1.dp)
                                )
                                Text(
                                    line,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            if (vm.upgrading) {
                // 点击「立即升级」后不关闭抽屉，进度直接显示在按钮原位
                when (downloadStatus) {
                    DownloadUiStatus.DOWNLOADING -> {
                        val p = downloadProgress
                        val fraction = if (p != null && p.totalBytes > 0) {
                            (p.bytesDownloaded.toFloat() / p.totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        val percent = if (p != null && p.totalBytes > 0) p.progressPercent else 0
                        Column(Modifier.fillMaxWidth()) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .background(
                                        MaterialTheme.colorScheme.surfaceVariant,
                                        RoundedCornerShape(4.dp)
                                    )
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(fraction)
                                        .height(8.dp)
                                        .background(
                                            MaterialTheme.colorScheme.primary,
                                            RoundedCornerShape(4.dp)
                                        )
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                stringResource(R.string.update_progress_downloading, percent),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.outline,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    DownloadUiStatus.COMPLETED -> {
                        Text(
                            stringResource(R.string.update_status_download_done),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    DownloadUiStatus.FAILED -> {
                        Text(
                            stringResource(R.string.update_status_failed),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { vm.startDownload(info) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                stringResource(R.string.update_retry),
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        // 下载失败后提供关闭出口：非强制更新记录「忽略此版本」，
                        // 强制更新仅关闭弹窗（下次检查仍会再提示），避免失败后无任何出口被卡死
                        TextButton(
                            onClick = {
                                vm.dismissDialog()
                                if (!info.isForceUpdate) {
                                    vm.skipVersion(info.versionCode)
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Text(
                                stringResource(R.string.update_later),
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    else -> {}
                }
            } else {
                // 立即升级按钮（大号、整宽）
                Button(
                    onClick = { vm.startDownload(info) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        stringResource(R.string.update_now),
                        color = MaterialTheme.colorScheme.onPrimary,
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                // 底栏：安装包大小（来自 versionInfo.fileSize）+ 稍后提醒（可关闭时）
                val sizeMb = if (info.fileSize > 0) info.fileSize / (1024 * 1024) else 0
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (sizeMb > 0) {
                        Text(
                            stringResource(R.string.update_package_size, sizeMb),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    if (dismissible) {
                        TextButton(
                            onClick = {
                                vm.dismissDialog()
                                // 记录「忽略此版本」：否则下次冷启动或 24h 周期检查一到，
                                // 同一个版本又会弹出来，用户无法摆脱。
                                vm.skipVersion(info.versionCode)
                            },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                        ) {
                            Text(
                                stringResource(R.string.update_later),
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
