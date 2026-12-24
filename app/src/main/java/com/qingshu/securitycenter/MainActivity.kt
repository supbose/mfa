package com.qingshu.securitycenter

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import com.qingshu.securitycenter.auth.AppLock
import com.qingshu.securitycenter.ui.navigation.AppNav
import com.qingshu.securitycenter.ui.navigation.SplashOverlay
import com.qingshu.securitycenter.ui.theme.ThemePrefs
import com.qingshu.securitycenter.ui.theme.ValidatorTheme

// 继承 AppCompatActivity：①它是 FragmentActivity 子类，androidx.biometric.BiometricPrompt
// 的宿主要求不变（auth/AppLock.kt 的 AppLockOverlay 依赖此点，已用 as? 判空容错）；
// ②应用级国际化（P0）要求 autoStoreLocales 走 AppCompatActivity 承载
// AppCompatDelegate.setApplicationLocales（API 26-32 持久化 + 重建分发）。
// AppCompatActivity 本身是 ComponentActivity 子类，Compose 的 setContent 不受影响。
//
// 启动页：两段衔接——系统 starting window（Manifest 入口主题 Theme.ValidatorApp.Splash）
// 提供品牌蓝底无缝过渡，随后由 Compose 应用内 SplashOverlay 绘制品牌蓝底 + 盾牌 + 品牌字，
// 保证「至少 BuildConfig.MIN_SPLASH_DURATION_MS 且初始化就绪」后才淡出；
// 不依赖 Android 12+ 系统 splash 的圆形图标遮罩，API 26–36 视觉一致。
//
// 状态栏/刘海：enableEdgeToEdge 开启全屏沉浸，窗口绘制延伸到系统栏底下，
// 各页面头部背景色（colorScheme.primary 等）自然填充刘海区域，
// 与内容区顶部逐像素一致；页面切换 / 主题种子色 / 明暗模式变化时自动跟随，
// 图标明暗由 ValidatorTheme 中的 SideEffect 按当前模式同步。
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // 必须在 super.onCreate 之前：读取 Splash 主题的 compat 属性，
        // 并把 Activity 主题切到 postSplashScreenTheme（主运行主题）。
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        val app = application as ValidatorApp
        splashScreen.setKeepOnScreenCondition {
            // 只等同步初始化就绪，不在此处占满 2s：否则会与 Compose 启动层叠加成两段等待。
            // 首帧绘制前每帧回调，因此就绪信号只能用不依赖 Compose 首帧的同步初始化状态。
            !app.startupReady.value
        }
        enableEdgeToEdge()
        ThemePrefs.init(this)
        AppLock.init(this)
        // 上报重建标记：savedInstanceState 非空 => 本次创建是配置变更（旋转 / 切语言 /
        // 深浅色）引发的重建，而非冷启动。重建期间 ProcessLifecycleOwner 可能因重建耗时
        // 超过其去抖窗口而发出伪 ON_STOP/ON_START，必须排除，否则已解锁用户被误重新锁定（A1）。
        AppLock.onActivityCreated(savedInstanceState != null)
        // 全局应用锁：进程级前后台监听（ProcessLifecycleOwner 在最后一个 Activity
        // 停止时回调 ON_STOP，任一 Activity 可见时回调 ON_START），覆盖所有「重新显示」
        // 路径——最小化恢复、从最近任务/其他应用切回、息屏后亮屏、后台切前台。
        // 后台即置锁定态，回前台由 AppNav 顶层覆盖层强制验证后方可使用。
        // 只在进程内注册一次：本方法会随 Activity 重建重复执行，重复 addObserver 会让
        // 观察者随每次旋转累积。
        if (!backgroundObserverInstalled) {
            backgroundObserverInstalled = true
            ProcessLifecycleOwner.get().lifecycle.addObserver(
                LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_STOP -> AppLock.onAppBackground()
                        Lifecycle.Event.ON_START -> AppLock.onAppForeground()
                        else -> Unit
                    }
                }
            )
        }
        // 所有同步初始化完成后才允许启动屏退出（仍需满足 ≥2s）。
        app.markStartupReady()
        setContent {
            ValidatorTheme {
                val startupReady by app.startupReady.collectAsState()
                var splashDismissed by remember { mutableStateOf(false) }
                Box(Modifier.fillMaxSize()) {
                    // 启动层退出前不允许自动唤起系统验证弹窗（BiometricPrompt 不受 Compose 遮挡）
                    AppNav(app.container, allowAutoVerify = splashDismissed)
                    // 应用内启动层盖在 AppNav 与 AppLockOverlay 之上，到时且就绪后淡出
                    SplashOverlay(
                        coldStartUptimeMillis = app.coldStartUptimeMillis,
                        startupReady = startupReady,
                        minDurationMs = BuildConfig.MIN_SPLASH_DURATION_MS,
                        onDismissed = { splashDismissed = true }
                    )
                }
            }
        }
    }

    // ─────────────────── 应用锁生命周期桥接 ───────────────────
    // 只有「真实后台」（最小化 / 切走其他应用 / 息屏）才应锁定。以下两类都发生在同一任务内、
    // 属于「瞬时离开」，若照常锁定会把已解锁用户误锁（A1），故统一上报给 AppLock 抑制：
    //   ① 配置变更重建（旋转 / 切语言 / 深浅色）；
    //   ② 应用主动外跳取结果（图片 / 文档选择器、权限弹窗）——导入图片、导入 / 恢复 / 导出备份。

    /** 应用主动「跳出去再回来取结果」的统一出口：ActivityResult 的普通启动路径最终都会
     *  落到 startActivityForResult，业务侧无需在每个调用点各自标记（新增选择器自动覆盖）。
     *  注：权限请求走 ActivityCompat.requestPermissions，而 Activity.requestPermissions 是
     *  final 无法拦截，故权限弹窗在调用点显式上报（见 ScanScreen 相机权限）。 */
    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun startActivityForResult(intent: Intent, requestCode: Int, options: Bundle?) {
        AppLock.onExternalLaunch()
        super.startActivityForResult(intent, requestCode, options)
    }

    /** 外跳结果送达（含用户取消）：解除等待标记，避免正常返回被误判为「弃单」。 */
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        AppLock.onExternalResult()
        super.onActivityResult(requestCode, resultCode, data)
    }

    override fun onResume() {
        super.onResume()
        // 复位瞬时往返的抑制标记；若此前外跳未取到结果即返回（从选择器直接离开再回来），补锁。
        AppLock.onActivityResumed()
    }

    override fun onStop() {
        super.onStop()
        // isChangingConfigurations 为真 => 本次停止是系统配置变更引起的重建，而非真实后台。
        AppLock.onActivityStop(isChangingConfigurations)
    }

    private companion object {
        /** 进程级前后台监听是否已注册（同进程内跨 Activity 实例有效）。 */
        var backgroundObserverInstalled = false
    }
}
