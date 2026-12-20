package com.qingshu.securitycenter.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * 全屏遮罩 + 底部圆角白色抽屉的通用容器（P1-1 第 3 步：升级抽屉 / 兜底引导 /
 * 独立进度弹窗三者共用的结构归一）。
 *
 * - 遮罩点击：传入 [onDismiss] 时触发（如兜底引导点背景关闭）；传 null 则仅消费
 *   点击保持模态（如下载进行中 / 强制升级，不允许误触关闭或穿透到底层界面）；
 * - 内容放在 [content]（ColumnScope），内边距与对齐由调用方在内容块自行处理。
 */
@Composable
fun BottomSheetOverlay(
    onDismiss: (() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            // 用 colorScheme.scrim 而非写死半透明黑：跟随主题，深浅模式都正确
            .background(MaterialTheme.colorScheme.scrim)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onDismiss?.invoke() },
        contentAlignment = Alignment.BottomCenter
    ) {
        // 底板消费点击：点抽屉本体不触发遮罩行为
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // 必须是 colorScheme.surface 而非写死白色：三个调用方（升级抽屉 /
                // 兜底引导 / 进度弹窗）的文字全部用 colorScheme.onSurface，深色模式下
                // onSurface 是浅色，配白底就是白字白底、完全不可读。
                .background(
                    MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                )
                .clickable(enabled = false, onClick = {})
        ) {
            content()
        }
    }
}
