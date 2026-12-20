package com.qingshu.securitycenter.ui.update

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue

/**
 * 升级链路 UI 遮罩层（从 CodesScreen 抽出，P1-1）。
 *
 * 包含三个互斥/协同的 UI 单元，绘制顺序与抽取前 CodesScreen 保持一致：
 * 1. [UpdateDrawer]：发现新版本的底部升级抽屉（「立即升级」后按钮原位显示进度）；
 * 2. [FallbackPromptOverlay]：所有检查地址不可达时的「前往官方下载页」引导；
 * 3. [DownloadProgressOverlay]：独立进度弹窗——仅当没有升级抽屉时显示
 *   （例如强制升级由 ValidatorApp 自动下载），避免与抽屉内进度重复。
 *
 * 三个单元共用 [com.qingshu.securitycenter.ui.common.BottomSheetOverlay] 容器
 * （遮罩 + 底部圆角抽屉，P1-1 第 3 步归一）；
 * 全部状态与副作用在 [UpdateViewModel]；调用方只需一行 `UpdateOverlay(vm)`。
 * B8 文件拆分：三个子单元分别位于 UpdateDrawer.kt / UpdateFallbackOverlay.kt。
 */
@Composable
fun UpdateOverlay(vm: UpdateViewModel) {
    val dialogInfo = vm.dialogInfo
    val downloadProgress by vm.downloadProgress.collectAsState()
    val downloadStatus by vm.downloadStatus.collectAsState()

    dialogInfo?.let { info -> UpdateDrawer(vm, info, downloadStatus, downloadProgress) }
    // 三个 BottomSheetOverlay 互斥：抽屉未关时不得叠兜底引导/独立进度弹窗，
    // 否则两个遮罩同时渲染，底层抽屉被遮挡、点击行为混乱（P1-1）。
    if (vm.showFallbackPrompt && dialogInfo == null) FallbackPromptOverlay(vm)
    if (dialogInfo == null) downloadProgress?.let { DownloadProgressOverlay(it) }
}
