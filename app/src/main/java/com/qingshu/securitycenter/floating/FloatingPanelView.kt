package com.qingshu.securitycenter.floating

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.materialkolor.dynamicColorScheme
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.floating.RiskKind
import com.qingshu.securitycenter.floating.SecurityStatus
import com.qingshu.securitycenter.ui.icons.AppIcons
import com.qingshu.securitycenter.ui.theme.ThemePrefs
import com.qingshu.securitycenter.ui.theme.isAppThemeDark
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 展开面板（系统级 `WindowManager` 浮层）的视图工厂与状态句柄。
 *
 * 设计规格 §4.1 / §4.2：点按徽标 → 由 [FloatingEntryService] 经 [FloatingPanelState] 触发
 * 进场动画；面板为底部抽屉，视觉对齐既有 [com.qingshu.securitycenter.ui.common.BottomSheetOverlay]
 * （`colorScheme.scrim` 遮罩 + `colorScheme.surface` 底板 + 16dp 上圆角），深浅模式自洽。
 *
 * 动画：用 Compose `Animatable` + `spring` 驱动 `scale + alpha + translationY`（规格 §4.2 的
 * SpringAnimation 回弹在浮层窗口内等价于弹簧规格 stiffness≈320 / DampingRatio 0.6），并尊重系统
 * 「减少动效」（`Settings.Global.ANIMATOR_DURATION_SCALE == 0` → 直接 snapTo，无动画）。
 *
 * 退出动画结束后通过 [FloatingPanelState.onCollapsed] 通知服务 `removeView`，避免窗口残留拦截触摸。
 */
class FloatingPanelState {
    private val _visible = MutableStateFlow(false)
    val visible: StateFlow<Boolean> = _visible.asStateFlow()

    /** 退出动画播完、视图应被移除时回调（由服务设置）。 */
    var onCollapsed: (() -> Unit)? = null

    /** 进场（显示面板）。 */
    fun show() { _visible.value = true }

    /** 收起（播放退出动画，结束后触发 [onCollapsed]）。 */
    fun collapse() { _visible.value = false }
}

/** 系统「减少动效」开关：开启时所有转场直接落位，不做弹簧插值。 */
private fun isReduceMotion(ctx: Context): Boolean =
    Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

fun createFloatingPanel(
    context: Context,
    state: FloatingPanelState,
    onOpenApp: () -> Unit,
    onClose: () -> Unit
): ComposeView = ComposeView(context).apply {
    setContent {
        MaterialTheme(
            colorScheme = dynamicColorScheme(
                seedColor = ThemePrefs.seed,
                isDark = isAppThemeDark(),
                isAmoled = false
            )
        ) {
            PanelContent(state = state, onOpenApp = onOpenApp, onClose = onClose)
        }
    }
}

@Composable
private fun PanelContent(
    state: FloatingPanelState,
    onOpenApp: () -> Unit,
    onClose: () -> Unit
) {
    val visible by state.visible.collectAsState()
    val status by SecurityStatusProvider.status.collectAsState()
    val reduce = isReduceMotion(LocalContext.current)

    // 入场/出场动画驱动值（dp 为单位的位移便于与 density 换算）。
    val alpha = remember { Animatable(if (visible) 1f else 0f) }
    val scale = remember { Animatable(if (visible) 1f else 0.85f) }
    val slide = remember { Animatable(if (visible) 0f else 24f) }
    var collapsedNotified by remember { mutableStateOf(false) }

    LaunchedEffect(visible) {
        val spec = if (reduce) null else
            spring<Float>(stiffness = 320f, dampingRatio = Spring.DampingRatioMediumBouncy)
        if (visible) {
            collapsedNotified = false
            if (spec == null) {
                alpha.snapTo(1f); scale.snapTo(1f); slide.snapTo(0f)
            } else coroutineScope {
                launch { alpha.animateTo(1f, spec) }
                launch { scale.animateTo(1f, spec) }
                launch { slide.animateTo(0f, spec) }
            }
        } else {
            if (spec == null) {
                alpha.snapTo(0f); scale.snapTo(0.85f); slide.snapTo(24f)
            } else coroutineScope {
                launch { alpha.animateTo(0f, spec) }
                launch { scale.animateTo(0.85f, spec) }
                launch { slide.animateTo(24f, spec) }
            }
            if (!collapsedNotified) {
                collapsedNotified = true
                state.onCollapsed?.invoke()
            }
        }
    }

    // 遮罩随面板 alpha 同步淡入淡出（主题化 scrim，深浅模式自动正确）。
    val scrimColor = MaterialTheme.colorScheme.scrim
        .copy(alpha = MaterialTheme.colorScheme.scrim.alpha * alpha.value)
    val scrimModifier = if (visible) Modifier.clickable(
        indication = null,
        interactionSource = remember { MutableInteractionSource() }
    ) { onClose() } else Modifier

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scrimColor)
            .then(scrimModifier)
    ) {
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer {
                    this.alpha = alpha.value
                    scaleX = scale.value
                    scaleY = scale.value
                    translationY = slide.value * density
                }
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            shadowElevation = 8.dp
        ) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        AppIcons.Filled.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.floating_entry_panel_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onClose, enabled = visible) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.size(12.dp))

                val (statusText, statusColor) = when (status.display) {
                    SecurityStatus.DisplayState.PROTECTED ->
                        stringResource(R.string.floating_entry_panel_status_protected) to
                            MaterialTheme.colorScheme.primary
                    SecurityStatus.DisplayState.SCANNING ->
                        stringResource(R.string.floating_entry_panel_status_scanning) to
                            MaterialTheme.colorScheme.primary
                    SecurityStatus.DisplayState.RISK ->
                        stringResource(R.string.floating_entry_panel_status_risk_fmt, status.riskCount) to
                            MaterialTheme.colorScheme.error
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        AppIcons.Filled.Shield,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(statusText, style = MaterialTheme.typography.titleMedium, color = statusColor)
                }

                Spacer(Modifier.size(8.dp))
                Text(
                    stringResource(
                        R.string.floating_entry_panel_detail,
                        status.riskCount,
                        stringResource(if (status.scanning) R.string.common_yes else R.string.common_no)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // 具体风险项逐条列出，便于用户定位（数据源见 SecurityStatusAggregator）。
                if (status.riskKinds.isNotEmpty()) {
                    Spacer(Modifier.size(12.dp))
                    Text(
                        stringResource(R.string.floating_entry_panel_risks_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.size(6.dp))
                    status.riskKinds.forEach { kind ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 2.dp)
                        ) {
                            Icon(
                                AppIcons.Filled.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(
                                    when (kind) {
                                        RiskKind.APP_LOCK_DISABLED -> R.string.floating_risk_applock
                                        RiskKind.UPDATE_AVAILABLE -> R.string.floating_risk_update
                                        RiskKind.TOKEN_DB_ERROR -> R.string.floating_risk_db
                                        RiskKind.NO_CLOUD_BACKUP -> R.string.floating_risk_backup
                                    }
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(Modifier.size(16.dp))
                Button(
                    onClick = onOpenApp,
                    enabled = visible,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.floating_entry_panel_open))
                }
            }
        }
    }
}
