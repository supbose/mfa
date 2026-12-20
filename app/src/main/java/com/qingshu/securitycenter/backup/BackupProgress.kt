package com.qingshu.securitycenter.backup

import androidx.annotation.StringRes

/**
 * 备份相关导入/导出任务的进度状态。
 *
 * 各 ViewModel 以 Compose 状态持有（`var progress by mutableStateOf<BackupProgress?>(null)`），
 * 非 null 时 UI 弹出模态进度框（`BackupProgressDialog`，定义在 ui/backup/BackupCommon.kt）；
 * 任务结束（无论成败）ViewModel 置空关闭，结果经既有 message / Toast 通道提示。
 */
data class BackupProgress(
    /** 当前阶段文案资源（如「解析数据…」「上传备份…」）。 */
    @param:StringRes val labelRes: Int,
    /** 0f..1f 的确定进度；null 表示不定进度（阶段粒度粗、耗时不可预估时用）。 */
    val fraction: Float? = null,
)
