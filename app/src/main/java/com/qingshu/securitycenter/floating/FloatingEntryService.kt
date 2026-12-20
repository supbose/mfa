package com.qingshu.securitycenter.floating

import android.animation.ValueAnimator
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.Rect
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.qingshu.securitycenter.MainActivity
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.floating.SecurityStatusAggregator
import com.qingshu.securitycenter.ui.update.withAppLocale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach

/**
 * 悬浮入口承载服务（前台服务）。
 *
 * 阶段 1–2：常驻通知（降级通道，无 `SYSTEM_ALERT_WINDOW` 也工作）。
 * 阶段 3：在已授权悬浮窗权限时，经 `WindowManager`(`TYPE_APPLICATION_OVERLAY`) 添加常驻徽标，
 *   落实设计规格 §3（刘海/挖孔避让、横竖屏重排、深色模式复用 ThemePrefs）与 §4（点按展开、
 *   拖拽重定位 + 边缘磁吸）。无权限时徽标不添加，仅保留通知降级。
 * 阶段 4：点按徽标 → 同窗口体系下弹出底部面板（[FloatingPanelView]），进场/出场走 Compose 弹簧
 *   动画并尊重系统「减少动效」；磁吸改为 [OvershootInterpolator] 回弹（零额外依赖的 Spring 近似）；
 *   落实规格 §5：内存紧张（onTrimMemory UI_HIDDEN）收起面板仅留徽标，省电/Doze 时隐藏徽标降耗。
 *
 * 前台服务类型：`specialUse`（悬浮 UI 无专属类型）；API 34+ 必须声明
 * `FOREGROUND_SERVICE_TYPE_SPECIAL_USE` 与对应权限，否则 `startForeground()` 抛异常。
 */
class FloatingEntryService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var notificationManager: NotificationManager
    private lateinit var windowManager: WindowManager

    /** Service 不随 Activity 重建，文案统一按当前 per-app locale 取，避免切语言后仍是旧文案。 */
    private val localizedContext: Context
        get() = withAppLocale()

    /** 悬浮徽标视图（无权限时为 null）。 */
    private var badgeView: ComposeView? = null
    private var badgeParams: WindowManager.LayoutParams? = null
    /** 当前徽标坐标（拖拽/磁吸/重排共用，不缓存屏幕值）。 */
    private var badgeX = 0
    private var badgeY = 0

    /** 展开面板（独立全屏浮层窗口）。 */
    private var panelView: ComposeView? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private val panelState = FloatingPanelState()

    /** 应用是否处于前台（前台时徽标隐藏，避免在自己界面上叠一层）。 */
    private var appForeground = false

    /** 进程级前后台监听：应用在前台时隐藏徽标，回到后台恢复显示并提示「点击打开」。 */
    private val foregroundObserver = object : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) {
            appForeground = true
            // 回到前台：徽标必须让位，面板与提示气泡一并撤掉。
            dismissHint()
            if (panelView != null) panelState.collapse()
            applyBadgeVisibility()
        }

        override fun onStop(owner: LifecycleOwner) {
            appForeground = false
            applyBadgeVisibility()
            if (badgeView?.visibility == View.VISIBLE) showHint()
        }
    }

    /** 「点击打开安全中心」提示气泡（独立窗口，自动淡出）。 */
    private var hintView: ComposeView? = null
    private var hintParams: WindowManager.LayoutParams? = null
    private var hintLifecycleOwner: ComposeWindowLifecycleOwner? = null

    /** 徽标窗口的 Compose 生命周期宿主（系统窗口无 Activity 视图树，须自建）。 */
    private var badgeLifecycleOwner: ComposeWindowLifecycleOwner? = null
    /** 面板窗口的 Compose 生命周期宿主。 */
    private var panelLifecycleOwner: ComposeWindowLifecycleOwner? = null

    /** 省电 / Doze 广播：进入时隐藏徽标降耗，退出恢复（设计规格 §5）。 */
    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) {
            when (intent?.action) {
                PowerManager.ACTION_POWER_SAVE_MODE_CHANGED,
                PowerManager.ACTION_DEVICE_IDLE_MODE_CHANGED -> applyBadgeVisibility()
            }
        }
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            // 横竖屏/折叠屏：重算并 clamp 徽标位置（设计规格 §3.2）。
            relayoutBadge()
        }
    }

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createChannelIfNeeded()
        runCatching {
            ContextCompat.registerReceiver(
                this,
                powerReceiver,
                IntentFilter().apply {
                    addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
                    addAction(PowerManager.ACTION_DEVICE_IDLE_MODE_CHANGED)
                },
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
        // 初始前后台态：服务可能在应用前台时（设置页开启）启动，此时不应立刻弹徽标。
        appForeground = ProcessLifecycleOwner.get().lifecycle.currentState
            .isAtLeast(Lifecycle.State.STARTED)
        ProcessLifecycleOwner.get().lifecycle.addObserver(foregroundObserver)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // 立即提升为前台（几秒内必须调用，否则系统杀服务）。
        ServiceCompat.startForeground(
            this,
            NOTIF_ID,
            buildNotification(SecurityStatusProvider.status.value),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        )
        // 订阅状态：仅重建通知文本（不重建前台服务本身），状态变化即刷新常驻通知。
        SecurityStatusProvider.status
            .onEach { notificationManager.notify(NOTIF_ID, buildNotification(it)) }
            .launchIn(scope)
        // 悬浮徽标按需挂载：偏好开启（badge_visible，默认关）且已授权悬浮窗权限才显示悬浮球；
        // 否则摘除（子开关中途切换时服务经 start() 重入此处，实时生效）。仅通知模式不受影响。
        if (FloatingEntryController.isBadgeEnabled(this) &&
            FloatingEntryController.hasOverlayPermission(this)
        ) addBadge() else removeBadge()
        // START_STICKY：被系统回收后重建仍保持常驻（用户未主动关闭开关前持续存活）。
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // 内存紧张（UI 已隐藏）时收起面板，仅留徽标（设计规格 §5）。
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN && panelView != null) {
            panelState.collapse()
        }
    }

    override fun onDestroy() {
        removeBadge()
        removePanel()
        dismissHint()
        ProcessLifecycleOwner.get().lifecycle.removeObserver(foregroundObserver)
        scope.cancel()
        runCatching {
            (getSystemService(Context.DISPLAY_SERVICE) as DisplayManager)
                .unregisterDisplayListener(displayListener)
        }
        runCatching { unregisterReceiver(powerReceiver) }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    // ─────────────────── 悬浮徽标窗口 ───────────────────

    private fun addBadge() {
        if (badgeView != null) return
        if (!FloatingEntryController.hasOverlayPermission(this)) return
        val size = (BADGE_DP * density).toInt()
        val m = (EDGE_MARGIN_DP * density).toInt()
        badgeView = createFloatingBadge(
            this,
            // 点按 = 唤起应用（徽标的首要语义）；面板改由长按展开。
            onTap = { openApp() },
            onLongPress = { togglePanel() },
            onDrag = { dx, dy ->
                dismissHint()
                moveBadgeBy(dx, dy)
            },
            onDragEnd = { magnetBadge() }
        )
        badgeParams = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            // 不抢底层前台应用焦点（FLAG_NOT_FOCUSABLE）+ 自身仍可接收点击（NOT_TOUCH_MODAL）。
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            if (Build.VERSION.SDK_INT >= 28) {
                // 绝不与刘海/挖孔重叠（设计规格 §3.1）。
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER
            }
            gravity = Gravity.TOP or Gravity.START
            // 初始贴右上：START 重力下 x 为距左距离，故 x = 屏宽 - size - margin。
            badgeX = screenBounds().width() - size - m
            badgeY = statusBarHeight() + m
            x = badgeX
            y = badgeY
        }
        try {
            // 系统窗口不继承 Activity 视图树：挂窗前必须注入 ViewTreeLifecycleOwner /
            // ViewTreeSavedStateRegistryOwner，否则 ComposeView 挂窗即抛
            // "Composed into the View which doesn't propagate ViewTreeLifecycleOwner!"。
            // 注意：AndroidX 2.10 起这两个是 View 的扩展函数，没有 ViewTreeLifecycleOwner 类可 import。
            val owner = ComposeWindowLifecycleOwner().apply { create() }
            badgeView!!.setViewTreeLifecycleOwner(owner)
            badgeView!!.setViewTreeSavedStateRegistryOwner(owner)
            badgeLifecycleOwner = owner
            windowManager.addView(badgeView, badgeParams)
            (getSystemService(Context.DISPLAY_SERVICE) as DisplayManager)
                .registerDisplayListener(displayListener, null)
            applyBadgeVisibility()
            if (badgeView?.visibility == View.VISIBLE) showHint()
            // 徽标可见时校正一次非 Flow 的备份状态（事件驱动，非轮询）。
            SecurityStatusAggregator.instance?.refresh()
        } catch (e: Exception) {
            // 权限在中途被撤销等异常：放弃徽标，仅保留通知降级。
            removeBadge()
        }
    }

    private fun removeBadge() {
        badgeView?.let { runCatching { windowManager.removeView(it) } }
        badgeView = null
        badgeParams = null
        // 徽标没了，提示气泡也随之失去意义。
        dismissHint()
        // 销毁该窗口的生命周期宿主，让 WindowRecomposer 随之停止。
        badgeLifecycleOwner?.destroy()
        badgeLifecycleOwner = null
    }

    /** 拖拽：实时跟随 + clamp 到屏幕内且不压状态栏/导航栏（设计规格 §4.3）。 */
    private fun moveBadgeBy(dx: Float, dy: Float) {
        val p = badgeParams ?: return
        badgeX += dx.toInt()
        badgeY += dy.toInt()
        clampBadge()
        p.x = badgeX
        p.y = badgeY
        runCatching { windowManager.updateViewLayout(badgeView, p) }
    }

    /** 松手：磁吸到最近的水平边缘，并用 Overshoot 回弹（设计规格 §4.3 Spring 近似）。 */
    private fun magnetBadge() {
        val p = badgeParams ?: return
        val size = p.width
        val m = (EDGE_MARGIN_DP * density).toInt()
        val mid = screenBounds().width() / 2
        val targetX = if (badgeX + size / 2 < mid) m
        else (screenBounds().width() - size - m)
        val startX = badgeX
        if (startX == targetX) return
        ValueAnimator.ofFloat(startX.toFloat(), targetX.toFloat()).apply {
            duration = 320
            interpolator = OvershootInterpolator(2.2f)
            addUpdateListener { anim ->
                badgeX = (anim.animatedValue as Float).toInt()
                p.x = badgeX
                runCatching { windowManager.updateViewLayout(badgeView, p) }
            }
        }.start()
    }

    /** 横竖屏/折叠屏变化后重算并 clamp（不缓存屏幕值，见设计规格 §3.2）。 */
    private fun relayoutBadge() {
        val p = badgeParams ?: return
        clampBadge()
        p.x = badgeX
        p.y = badgeY
        runCatching { windowManager.updateViewLayout(badgeView, p) }
    }

    /** 将徽标坐标 clamp 到 [状态栏底部, 屏高-导航栏-徽标高] × [0, 屏宽-徽标宽]。 */
    private fun clampBadge() {
        val p = badgeParams ?: return
        val size = p.width
        val maxX = (screenBounds().width() - size).coerceAtLeast(0)
        val maxY = (screenBounds().height() - size - navBarHeight()).coerceAtLeast(0)
        badgeX = badgeX.coerceIn(0, maxX)
        badgeY = badgeY.coerceIn(statusBarHeight(), maxY)
    }

    // ─────────────────── 展开面板窗口（阶段 4） ───────────────────

    /** 点按徽标：面板未开则弹出，已开则收起。 */
    private fun togglePanel() {
        if (panelView == null) {
            // 展开前校正一次（确保备份等时效性状态为最新，事件驱动、非轮询）。
            SecurityStatusAggregator.instance?.refresh()
            addPanel()
            panelState.show()
        } else {
            panelState.collapse()
        }
    }

    private fun addPanel() {
        if (panelView != null) return
        if (!FloatingEntryController.hasOverlayPermission(this)) return
        panelState.onCollapsed = { removePanel() }
        panelView = createFloatingPanel(
            context = this,
            state = panelState,
            onOpenApp = {
                openApp()
                // 面板是 TYPE_APPLICATION_OVERLAY，永远盖在应用窗口之上：
                // 启动应用后必须收起面板，否则应用在前台被挡住、看起来像"没打开"。
                panelState.collapse()
            },
            onClose = { panelState.collapse() }
        )
        panelParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            // 不抢底层焦点；窗口内遮罩/面板自行接收点击，模态行为由 Compose 内容控制。
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            if (Build.VERSION.SDK_INT >= 28) {
                // 底部抽屉不覆盖刘海区域，用 NEVER 最安全。
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_NEVER
            }
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
        }
        try {
            // 与徽标同理：挂窗前注入生命周期宿主。
            val owner = ComposeWindowLifecycleOwner().apply { create() }
            panelView!!.setViewTreeLifecycleOwner(owner)
            panelView!!.setViewTreeSavedStateRegistryOwner(owner)
            panelLifecycleOwner = owner
            windowManager.addView(panelView, panelParams)
            android.util.Log.d("[FloatingEntry]", "panel added")
        } catch (e: Exception) {
            android.util.Log.e("[FloatingEntry]", "addPanel failed", e)
            removePanel()
        }
    }

    private fun removePanel() {
        panelView?.let { runCatching { windowManager.removeView(it) } }
        panelView = null
        panelParams = null
        panelLifecycleOwner?.destroy()
        panelLifecycleOwner = null
    }

    /** 点按徽标 / 面板按钮：用户手势触发，安全启动主页面。 */
    private fun openApp() {
        dismissHint()
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(intent) }
    }

    /**
     * 徽标可见性统一出口：以下任一情形隐藏（GONE，零绘制）——
     * 1. 应用在前台（[appForeground]）：自己的界面上不再叠一层；
     * 2. 省电 / Doze：降耗（设计规格 §5）。
     * 任一条件解除即恢复常驻。
     */
    private fun applyBadgeVisibility() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val powerHidden = pm.isPowerSaveMode ||
            (Build.VERSION.SDK_INT >= 23 && pm.isDeviceIdleMode)
        badgeView?.visibility = if (appForeground || powerHidden) View.GONE else View.VISIBLE
    }

    // ─────────────────── 提示气泡 ───────────────────

    /** 显示「点击打开安全中心」提示气泡，贴徽标一侧摆放；已在展示则先撤掉复用。 */
    private fun showHint() {
        if (hintView != null) dismissHint()
        val view = createFloatingHint(
            context = this,
            text = localizedContext.getString(R.string.floating_entry_hint_open_app),
            onDismiss = { dismissHint() }
        )
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            // 提示只是视觉指引：不抢焦点、不吃点击（点击穿透到下层），也不影响徽标触控区。
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = badgeX
            y = badgeY
        }
        try {
            val owner = ComposeWindowLifecycleOwner().apply { create() }
            view.setViewTreeLifecycleOwner(owner)
            view.setViewTreeSavedStateRegistryOwner(owner)
            hintLifecycleOwner = owner
            hintView = view
            hintParams = params
            windowManager.addView(view, params)
            // 宽度需等布局完成后才知道，故 post 一次把气泡挪到徽标一侧、并与其垂直居中。
            view.post {
                val p = hintParams ?: return@post
                val w = view.width
                if (w > 0 && badgeParams != null) {
                    val badgeSize = badgeParams!!.width
                    val gap = (4 * density).toInt()
                    val onLeftHalf = badgeX + badgeSize / 2 < screenBounds().width() / 2
                    val targetX = if (onLeftHalf) badgeX + badgeSize + gap
                    else badgeX - w - gap
                    p.x = targetX.coerceIn(0, (screenBounds().width() - w).coerceAtLeast(0))
                    p.y = (badgeY + (badgeSize - view.height) / 2)
                        .coerceIn(statusBarHeight(), (screenBounds().height() - view.height).coerceAtLeast(0))
                    runCatching { windowManager.updateViewLayout(view, p) }
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("[FloatingEntry]", "showHint failed", e)
            dismissHint()
        }
    }

    /** 移除提示气泡（淡出结束 / 回到前台 / 开始拖拽 / 服务销毁）。 */
    private fun dismissHint() {
        hintView?.let { runCatching { windowManager.removeView(it) } }
        hintView = null
        hintParams = null
        hintLifecycleOwner?.destroy()
        hintLifecycleOwner = null
    }

    // ─────────────────── 尺寸/边距工具 ───────────────────

    private val density: Float get() = resources.displayMetrics.density

    private fun screenBounds(): Rect = if (Build.VERSION.SDK_INT >= 30) {
        windowManager.maximumWindowMetrics.bounds
    } else {
        val d = android.util.DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getRealMetrics(d)
        Rect(0, 0, d.widthPixels, d.heightPixels)
    }

    private fun statusBarHeight(): Int {
        val resId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resId > 0) resources.getDimensionPixelSize(resId)
        else (24 * density).toInt()
    }

    private fun navBarHeight(): Int {
        val resId = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        return if (resId > 0) resources.getDimensionPixelSize(resId)
        else (0 * density).toInt()
    }

    // ─────────────────── 常驻通知（降级通道） ───────────────────

    private fun createChannelIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                localizedContext.getString(R.string.floating_entry_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = localizedContext.getString(R.string.floating_entry_channel_desc)
                setShowBadge(true)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(status: SecurityStatus): Notification {
        val text = when (status.display) {
            SecurityStatus.DisplayState.PROTECTED -> localizedContext.getString(R.string.floating_entry_status_protected)
            SecurityStatus.DisplayState.SCANNING -> localizedContext.getString(R.string.floating_entry_status_scanning)
            SecurityStatus.DisplayState.RISK ->
                localizedContext.getString(R.string.floating_entry_status_risk_fmt, status.riskCount)
        }
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_security_status)
            .setContentTitle(localizedContext.getString(R.string.floating_entry_title))
            .setContentText(text)
            .setOngoing(true)          // 常驻、不可滑除
            .setOnlyAlertOnce(true)    // 状态刷新不重复响铃/振动
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC) // 锁屏可见（仅状态摘要，无敏感内容）
            .setContentIntent(openAppIntent())

        // 有风险时附大文本，作为降级通道的主要信息面（点按进 App 处理）。
        if (status.display == SecurityStatus.DisplayState.RISK) {
            builder.setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    localizedContext.getString(R.string.floating_entry_status_risk_big_fmt, status.riskCount)
                )
            )
        }
        return builder.build()
    }

    /** 点按通知 → 打开安全中心主页（降级通道下"展开回完整面板"的入口）。 */
    private fun openAppIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        return PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val NOTIF_ID = 1001
        const val CHANNEL_ID = "floating_entry_status"
        private const val BADGE_DP = 48f
        private const val EDGE_MARGIN_DP = 8f

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, FloatingEntryService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingEntryService::class.java))
        }
    }
}
