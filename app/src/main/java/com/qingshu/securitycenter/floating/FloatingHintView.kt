package com.qingshu.securitycenter.floating

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import com.materialkolor.dynamicColorScheme
import com.qingshu.securitycenter.ui.theme.ThemePrefs
import com.qingshu.securitycenter.ui.theme.isAppThemeDark
import kotlinx.coroutines.delay

/** 提示气泡可见时长（毫秒）：够读一行字，随后自动淡出，不打扰（设计规格 §4.4）。 */
private const val HINT_VISIBLE_MS = 3600L
private const val HINT_FADE_IN_MS = 180
private const val HINT_FADE_OUT_MS = 320

/**
 * 徽标旁的「点击打开安全中心」提示气泡视图工厂（独立 `WindowManager` 窗口）。
 *
 * 独立成窗口而非塞进徽标窗口，是为了**不撑大徽标的可点击/触摸区域**——徽标窗口只有
 * 48dp 见方，若把文字一起放进去，气泡区域也会拦住底下的应用点击。
 *
 * 生命周期：淡入 → 停留 [HINT_VISIBLE_MS] → 淡出 → 回调 [onDismiss]（由
 * [FloatingEntryService] 移除该窗口）。窗口自身 `FLAG_NOT_TOUCHABLE`，点击穿透到下层。
 */
fun createFloatingHint(
    context: Context,
    text: String,
    onDismiss: () -> Unit
): ComposeView = ComposeView(context).apply {
    setContent {
        val colorScheme = dynamicColorScheme(
            seedColor = ThemePrefs.seed,
            isDark = isAppThemeDark(),
            isAmoled = false
        )
        val alpha = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            alpha.animateTo(1f, tween(HINT_FADE_IN_MS))
            delay(HINT_VISIBLE_MS)
            alpha.animateTo(0f, tween(HINT_FADE_OUT_MS))
            onDismiss()
        }
        MaterialTheme(colorScheme = colorScheme) {
            Box(modifier = Modifier.graphicsLayer { this.alpha = alpha.value }) {
                HintChip(text = text)
            }
        }
    }
}

@Composable
private fun HintChip(text: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        tonalElevation = 3.dp,
        shadowElevation = 3.dp
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
