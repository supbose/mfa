package com.qingshu.securitycenter.floating

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.materialkolor.dynamicColorScheme
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.ui.icons.AppIcons
import com.qingshu.securitycenter.ui.theme.ThemePrefs
import com.qingshu.securitycenter.ui.theme.isAppThemeDark
import androidx.compose.runtime.collectAsState

/**
 * 悬浮徽标视图工厂（系统级 `WindowManager` 窗口的内容层）。
 *
 * 设计规格 §3 / §4：徽标是极简 Compose 圆标，实时反映 [SecurityStatusProvider] 状态
 * （防护中 / 扫描中 / 风险计数）；支持点按（展开）与拖拽（重定位 + 边缘磁吸，磁吸逻辑在
 * [FloatingEntryService]）。深浅模式与种子色复用 [ThemePrefs]（轻量主题，不触碰 Activity
 * 窗口——[com.qingshu.securitycenter.ui.theme.ValidatorTheme] 的 SideEffect 会将 Service
 * 上下文强转 Activity 而崩溃，故此处只用 MaterialKolor 展开配色）。
 *
 * 主题响应式：直接在 content 内读取 [ThemePrefs.seed]/[ThemePrefs.mode]（均为 Compose 状态），
 * 用户切换主题时徽标自动重组，与 App 内一致。
 */
@OptIn(ExperimentalMaterial3Api::class)
fun createFloatingBadge(
    context: Context,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onDrag: (dx: Float, dy: Float) -> Unit,
    onDragEnd: () -> Unit
): ComposeView = ComposeView(context).apply {
    setContent {
        MaterialTheme(
            colorScheme = dynamicColorScheme(
                seedColor = ThemePrefs.seed,
                isDark = isAppThemeDark(),
                isAmoled = false
            )
        ) {
            BadgeContent(
                onTap = onTap,
                onLongPress = onLongPress,
                onDrag = onDrag,
                onDragEnd = onDragEnd
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BadgeContent(
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit
) {
    val status by SecurityStatusProvider.status.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            // 点按与拖拽分属两个 pointerInput，二者可并存：
            // - detectTapGestures 负责纯点按（未越过 touch slop 的按下-抬起）；
            // - detectDragGestures 负责拖拽，越过 slop 后消费位置变化，点按随之取消。
            // 注意不能靠 detectDragGestures 的 onDragEnd/onDragCancel 兼做点按判定——
            // foundation 1.11 的实现在「未越过 slop 即抬起」时既不回调 onDragEnd 也不回调
            // onDragCancel（`if (drag != null)` 无 else 分支），纯点按会静默无响应。
            .pointerInput(Unit) {
                // 点按唤起应用；长按展开就地面板（面板因此不是死代码，也不占用点按语义）。
                detectTapGestures(
                    onTap = { onTap() },
                    onLongPress = { onLongPress() }
                )
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDrag = { change, dragAmount ->
                        onDrag(dragAmount.x, dragAmount.y)
                        change.consume()
                    },
                    onDragEnd = { onDragEnd() }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            tonalElevation = 6.dp,
            shadowElevation = 6.dp,
            modifier = Modifier.size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    AppIcons.Filled.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
        if (status.riskCount > 0) {
            Badge(
                containerColor = MaterialTheme.colorScheme.error,
                modifier = Modifier.align(Alignment.TopEnd)
            ) {
                Text(status.riskCount.toString(), fontSize = 10.sp)
            }
        }
    }
}
