package com.qingshu.securitycenter.ui.navigation

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.qingshu.securitycenter.R
import kotlinx.coroutines.delay

/** 品牌启动页背景蓝，与 Theme.ValidatorApp.Splash 的 windowSplashScreenBackground 一致。 */
private val SplashBlue = Color(0xFF0071BC)

/** 淡出动画时长；与下方 fadeOut 的 tween 保持一致，结束后才回调 [SplashOverlay.onDismissed]。 */
private const val SPLASH_EXIT_DURATION_MS = 220

/**
 * 应用内启动层（覆盖在 AppNav 与 AppLockOverlay 之上）。
 *
 * Android 12+ 系统 splash 的图标受圆形遮罩与透明边距影响，且 starting window 的主题切换
 * 时序不可控，容易出现「只有背景、没有图标」的表现。这里由 Compose 直接绘制品牌蓝底 +
 * 盾牌图标 + 应用名字样，保证 API 26–36 视觉完全一致；退出条件与系统 splash 解耦：
 *
 * - 最短展示时长取 `BuildConfig.MIN_SPLASH_DURATION_MS`（key.yml 可配，硬锁 >= 2000ms），
 *   计时起点为进程级 `coldStartUptimeMillis`，因此旋转 / 切语言等配置变更重建不会重复显示；
 * - 同时等待 `startupReady`（Application + MainActivity 同步初始化完成），就绪且到时后才淡出；
 * - 淡出期间仍覆盖应用内容，避免锁屏页或主界面提前露出；
 * - 淡出动画结束后回调 [onDismissed]，供上层放行系统级验证弹窗（BiometricPrompt 是系统窗口，
 *   Compose 层无法遮挡，必须等启动层真正退出后才能唤起，否则会压在启动页上）。
 */
@Composable
fun SplashOverlay(
    coldStartUptimeMillis: Long,
    startupReady: Boolean,
    minDurationMs: Long,
    onDismissed: () -> Unit
) {
    var timeReached by remember(coldStartUptimeMillis) {
        mutableStateOf(SystemClock.uptimeMillis() - coldStartUptimeMillis >= minDurationMs)
    }
    LaunchedEffect(coldStartUptimeMillis, minDurationMs) {
        val remain = minDurationMs - (SystemClock.uptimeMillis() - coldStartUptimeMillis)
        if (remain > 0) delay(remain)
        timeReached = true
    }
    val visible = !startupReady || !timeReached
    // 仅在真正显示过并淡出完成后回调；配置变更重建等「首次组合即无需显示」的场景立即放行，
    // 避免省掉这次回调导致回前台后自动验证被永久挡住。
    var hasShown by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) {
            hasShown = true
        } else if (hasShown) {
            delay(SPLASH_EXIT_DURATION_MS.toLong())
            onDismissed()
        } else {
            onDismissed()
        }
    }
    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(durationMillis = SPLASH_EXIT_DURATION_MS, easing = FastOutSlowInEasing))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SplashBlue),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // 源图 1152x1152 中盾牌占约 40%~50%，放大到 260dp 后可见部分约 105x130dp
                Image(
                    painter = painterResource(R.drawable.splash_icon_brand),
                    contentDescription = null,
                    modifier = Modifier.size(260.dp)
                )
                Spacer(Modifier.height(20.dp))
                // 源图 800x320 中文字占约 67%x41%，宽 240dp 对应可见字宽约 161dp
                Image(
                    painter = painterResource(R.drawable.splash_brand_text),
                    contentDescription = stringResource(R.string.app_name),
                    modifier = Modifier.width(240.dp)
                )
            }
        }
    }
}
