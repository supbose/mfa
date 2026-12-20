package com.qingshu.securitycenter.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.ui.icons.AppIcons
import com.qingshu.securitycenter.ui.theme.brandHeaderBorder
import com.qingshu.securitycenter.ui.theme.brandHeaderColors
import kotlinx.coroutines.delay

/**
 * 登录/注册共用 UI 组件：品牌头部 + 上浮白卡片容器、倒计时、
 * 错误条、主按钮、通道选择卡、密码强度条、目标脱敏。
 */

/**
 * 验证码重发倒计时时长（秒）—— **单一事实源**。
 *
 * 此前字面量 `60` 在 [CountdownState.start] 的默认参数、登录页两处 start 调用、
 * 注册页一处 start 调用里各写了一份（共 4 处）。改时长要同步改 4 处，漏一处就会出现
 * 「登录页 60 秒、注册页 45 秒」这种前后不一致。
 */
const val RESEND_COUNTDOWN_SEC = 60

/** 重发倒计时状态：start([RESEND_COUNTDOWN_SEC]) 后每秒递减到 0。 */
class CountdownState {
    var seconds by mutableIntStateOf(0)
        private set
    var round by mutableIntStateOf(0)
        private set

    fun start(seconds: Int = RESEND_COUNTDOWN_SEC) {
        this.seconds = seconds
        round += 1
    }

    /** 每秒递减到 0（在 LaunchedEffect 中调用）。 */
    suspend fun tickDown() {
        while (seconds > 0) {
            delay(1_000)
            seconds -= 1
        }
    }
}

@Composable
fun rememberCountdown(): CountdownState {
    val state = remember { CountdownState() }
    LaunchedEffect(state.round) {
        state.tickDown()
    }
    return state
}

/** 品牌头部（S 圆标 + 标题）+ 上浮白卡片，内容通过 [content] 提供。 */
@Composable
fun AuthScaffold(
    title: String,
    subtitle: String,
    showLogo: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        // 沉浸式关键：Scaffold 默认 contentWindowInsets 含状态栏 inset，会把内容整体推到
        // 状态栏下方——品牌头部从刘海下面才开始，状态栏露出灰底（沉浸式被截断）。
        // 归零后品牌头部铺到屏幕顶端，刘海配色由头部自身的 statusBarsPadding + 背景色负责。
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                // insets 归零后 Scaffold 不再兜底部手势条区域，由这里补齐
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
        ) {
            // 头部（含顶部刘海区域）配色随深浅模式变化，见 BrandHeader.kt
            val header = brandHeaderColors()
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(header.container)
                    .brandHeaderBorder(header.border)
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = if (showLogo) 24.dp else 8.dp, bottom = 64.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (showLogo) {
                        Box(
                            Modifier
                                .size(56.dp)
                                .background(header.content, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "S",
                                color = header.container,
                                style = MaterialTheme.typography.headlineSmall
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    Text(
                        title,
                        color = header.content,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        subtitle,
                        color = header.contentMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            Surface(
                Modifier
                    .offset(y = (-32).dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content
                )
            }
        }
    }
}

/** 卡片内分组标题。 */
@Composable
fun AuthSectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall)
}

/** 全宽胶囊主按钮，[loading] 时显示转圈并禁用。 */
@Composable
fun AuthPrimaryButton(
    text: String,
    loading: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = RoundedCornerShape(10.dp),
        // heightIn(min=48dp)：承载的英文文案较长（如 "Sign up and sign in"），
        // 系统字体放大/窄屏折行时固定 48dp 会裁掉第二行，改为最小高度自适应。
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(text)
    }
}

/** 错误提示条（红色容器，替代裸红字）。 */
@Composable
fun AuthErrorBar(message: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        androidx.compose.foundation.layout.Row(
            Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                AppIcons.Filled.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }
    }
}

/** 手机/邮箱选择卡：选中描边 + 容器色，[caption] 显示脱敏目标或说明。 */
@Composable
fun AuthChannelCard(
    title: String,
    caption: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        else BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            if (caption.isNotBlank()) {
                Text(
                    caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** 目标脱敏：138****6789 / ad***@qq.com；空值返回 [unboundLabel] 词条文案。 */
fun maskTarget(method: String, to: String?, unboundLabel: String): String {
    val v = to?.trim().orEmpty()
    if (v.isEmpty()) return unboundLabel
    return if (method == "email") {
        val at = v.indexOf('@')
        if (at <= 0) v else v.take(2) + "***" + v.substring(at)
    } else {
        if (v.length >= 7) v.take(3) + "****" + v.takeLast(4) else v
    }
}

/** 密码强度 0~3：长度 ≥8 记 1，≥10 且含字母数字记 2，≥12 且含大写和符号记 3。 */
fun passwordStrength(pw: String): Int {
    if (pw.isEmpty()) return 0
    var s = 0
    if (pw.length >= 8) s += 1
    if (pw.length >= 10 && pw.any { it.isDigit() } && pw.any { it.isLetter() }) s += 1
    if (pw.length >= 12 && pw.any { it.isUpperCase() } && pw.any { !it.isLetterOrDigit() }) s += 1
    return s.coerceAtMost(3)
}

/** 密码强度条：三段填充 + 弱/中/强标签（红/橙/主色）。 */
@Composable
fun PasswordStrengthMeter(password: String) {
    if (password.isEmpty()) return
    val s = passwordStrength(password)
    val color = when (s) {
        0, 1 -> MaterialTheme.colorScheme.error
        2 -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    val label = when (s) {
        0, 1 -> stringResource(R.string.auth_strength_weak)
        2 -> stringResource(R.string.auth_strength_medium)
        else -> stringResource(R.string.auth_strength_strong)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(3) { i ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(4.dp)
                        .background(
                            if (i < s) color else MaterialTheme.colorScheme.surfaceVariant,
                            RoundedCornerShape(2.dp)
                        )
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(stringResource(R.string.auth_strength_label, label), style = MaterialTheme.typography.labelSmall, color = color)
    }
}
