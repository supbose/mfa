package com.qingshu.securitycenter.auth

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.Toast
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.ui.common.UiError
import com.qingshu.securitycenter.ui.common.text
import com.qingshu.securitycenter.ui.icons.AppIcons
import com.qingshu.securitycenter.ui.theme.brandHeaderBorder
import com.qingshu.securitycenter.ui.theme.brandHeaderColors

/**
 * 全局应用锁（生命周期驱动）：
 * - enabled：用户开关 && 至少一种可用验证手段——设备具备「系统验证」能力
 *   （生物识别 或 设备凭据，见 [BiometricAuthenticator.canAuthenticate]），
 *   或用户已设置「应用锁密码」；两者皆无时不启用，不阻塞使用。
 * - locked：锁定态。进程级 ON_STOP（所有 Activity 均不可见，覆盖最小化、切走、
 *   息屏）置 true；验证通过前由 AppNav 顶层的全屏不透明覆盖层遮挡全部内容。
 * - 解锁三条通道（并存，任一通过即解锁，覆盖层同时给出入口，体验优先）：
 *   1）**系统验证**——[BiometricAuthenticator] 弹系统框：API 30+ 允许
 *      「生物识别 + 设备凭据」组合，指纹/人脸优先，也可在系统框内改用设备
 *      PIN / 图案 / 锁屏密码（设备能力不浪费）；
 *   2）**应用锁密码**——App 自己创建、本地 PBKDF2 校验（见 [AppLockPassword]），
 *      在覆盖层内输入 + 点「确定」提交；与手机锁屏凭据无关，离线可用；
 *   3）覆盖层自动/手动发起的系统验证与 2）各自独立，互不影响。
 * - prompting：防重入。BiometricPrompt 弹窗存活期间忽略再次唤起（并发请求会
 *   导致「Client not active」等静默失败）；后台化时系统会取消弹窗并回调
 *   ERROR_CANCELED，此处复位 prompting，回前台可再次发起。
 * - foregroundTick：每次回前台 +1，覆盖层以此为 key 自动重新发起一次验证，
 *   解决「覆盖层已存在（上次就是锁定态切走）时 LaunchedEffect 不会重跑」的问题。
 *
 * 冷启动即视为锁定：init 在 Application/Activity 创建时调用，locked=true，
 * 覆盖层先于任何页面渲染，验证通过前不泄露任何内容。
 *
 * 只有「真后台」才置锁（最小化、切走其他应用、息屏）。旋转 / 切换语言 / 深浅色等配置变更，
 * 以及应用主动外跳取结果（图片 / 文档选择器、权限弹窗）属于同一任务内的瞬时往返，由
 * [suppressBackgroundLock] 排除，不得触发锁定（A1）。
 */
object AppLock {
    /**
     * 看门狗兜底超时：正常路径下 prompting 的复位由验证回调驱动
     * （onAuthenticationSucceeded/Error，见 requestVerify），此处仅覆盖
     * 「弹窗被 SystemUI 静默丢弃且不回调任何错误」的极端时序。放宽到 15s
     * 是因为低端机首次唤起弹窗可能超过 4s——超时过早会把 prompting 复位，
     * 用户再点会并发唤起第二个弹窗（验证框闪两下/一直失败）。
     */
    internal const val WATCHDOG_MS = 15_000L

    /**
     * 死窗重试阈值：prompting 持续超过该时长后用户再点击视为「弹窗已死」，强制复位重发。
     * 依据：BiometricPrompt 正常显示期间是系统级窗口，遮挡应用点不到按钮——用户能点到
     * 解锁按钮仍 prompting=true，要么弹窗正在打开（低端机首弹实测可超 4s，见上），要么
     * 已死（被 SystemUI 吞掉/取消回调丢失）。8s 为首弹上限的 2 倍安全余量：期内静默
     * 忽略防并发弹窗（「Client not active」），超过则必为死窗，点击立即重发。
     */
    internal const val STUCK_RETRY_MS = 8_000L

    var enabled by mutableStateOf(false)
    var locked by mutableStateOf(false)
    var prompting by mutableStateOf(false)
    var foregroundTick by mutableStateOf(0)

    /** 设备能力（canAuthenticate 结果，init 时检测）：系统验证是否可用
     *  （生物识别 或 设备凭据），与用户开关、应用锁密码合并出 [enabled]。 */
    private var deviceCapable = false

    /** 系统验证通道是否可用（生物识别 或 设备凭据）——覆盖层据此决定是否展示
     *  「指纹 / 设备密码」快捷入口与自动唤起。 */
    val systemAuthAvailable: Boolean get() = deviceCapable

    /** 是否已设置应用锁密码（透传 [AppLockPrefs.passwordSet]，Compose 可订阅）。 */
    val passwordSet: Boolean get() = AppLockPrefs.passwordSet

    /** 设置页开关入口：开启直接生效；关闭由设置页先通过「应用锁密码 或 指纹」验证再调用。
     *  关闭时立即解锁（正在锁定的覆盖层随之消失），开启不立即锁定（下次后台才锁）。 */
    fun setUserEnabled(v: Boolean) {
        AppLockPrefs.setUserEnabled(v)
        refreshEnabled()
    }

    /** 设置 / 修改应用锁密码：写库后刷新 enabled——无生物识别的设备从此也能启用应用锁。 */
    suspend fun setPassword(password: String) {
        AppLockPrefs.setPassword(password.toCharArray())
        refreshEnabled()
    }

    /** 清除应用锁密码。设备同时无生物识别时 enabled 随之塌陷为 false（自动放行，fail-safe）。 */
    fun clearPassword() {
        AppLockPrefs.clearPassword()
        refreshEnabled()
    }

    /** 校验密码是否正确，不改动锁定态（设置页「修改密码 / 关闭应用锁」复用）。 */
    suspend fun checkPassword(password: String): Boolean =
        AppLockPrefs.verifyPassword(password.toCharArray())

    /** 解锁界面提交密码：正确则解除锁定并返回 true；错误保持锁定并返回 false。 */
    suspend fun submitPassword(password: String): Boolean {
        if (!enabled) return false
        if (!checkPassword(password)) return false
        // 密码通道成功：一并复位指纹通道的防重入标记，避免残留 prompting 卡住后续点击
        clearWatchdog()
        prompting = false
        locked = false
        return true
    }

    /** enabled = 用户开关 && (系统验证可用 || 已设应用锁密码)；不满足时同步解除锁定。 */
    private fun refreshEnabled() {
        enabled = AppLockPrefs.userEnabled && (deviceCapable || AppLockPrefs.passwordSet)
        if (!enabled) locked = false
    }

    /** 冷启动标记：init 仅在进程内首次调用时置初始锁定态。Activity 重建（旋转屏幕 /
     *  切换语言 / 深浅色切换等 recreate）会重新执行 init，若无条件重置 locked，
     *  已验证通过的用户会被误重新锁定——locked 初值只在冷启动 fail-closed 置位。 */
    internal var initialized = false

    /**
     * 「瞬时离开」抑制标记：应用离开前台但并非真实后台（属于同一任务内的瞬时往返）期间置位，
     * 此间 ProcessLifecycleOwner 发出的 ON_STOP 是伪事件，不得置锁。
     *
     * 两类来源：
     * - **配置变更重建**（旋转 / 切语言 / 深浅色）：重建耗时可能超过 ProcessLifecycleOwner
     *   的 700ms 去抖窗口，从而发出伪 ON_STOP / ON_START（A1 的真实根因）。由
     *   [onActivityStop]（isChangingConfigurations，时序最早最稳）与 [onActivityCreated]
     *   （savedInstanceState != null，覆盖 API<33 应用内切语言等手动重建）双路上报。
     * - **应用主动外跳取结果**（图片 / 文档选择器、权限弹窗）：用户是在完成一个应用内操作
     *   （导入图片 / 导入或恢复备份 / 导出备份）的中途离开，返回后应无缝继续，而非重新验证。
     *   由 [onExternalLaunch] 上报。
     *
     * 复位：[onActivityResumed] / [onExternalResult] 在回到前台时清除，保证下次真实后台
     * （最小化 / 息屏）仍正常锁定。
     */
    internal var suppressBackgroundLock = false

    /**
     * 是否正等待「应用主动外跳」返回结果（选择器 / 权限弹窗等）。
     *
     * 用途：区分「正常取结果返回」与「中途弃单离开再回来」。回到前台时该标记仍为真，
     * 说明用户并未完成这次外跳（如：从选择器直接按 Home 离开、再从最近任务切回本应用），
     * 属于真实离开，必须补锁——否则可借此绕过应用锁。
     *
     * 由 [onExternalLaunch] 置位，[onExternalResult]（结果送达，含用户取消）复位。
     */
    internal var awaitingExternalResult = false

    private val mainHandler = Handler(Looper.getMainLooper())
    private var watchdog: Runnable? = null

    /** 最近一次发起验证的单调时钟读数（SystemClock.elapsedRealtime），用于死窗判定。 */
    private var lastAttemptAt = 0L

    /**
     * 验证发起入口（测试注入点）：生产实现走 [BiometricAuthenticator] 弹系统验证框；
     * 单测替换为桩以驱动成功 / 取消 / 无回调（看门狗）等回调路径，
     * 使 AppLock 的状态机与回调处理逻辑无需真实 BiometricPrompt 即可全覆盖。
     */
    internal var authenticator: (
        activity: FragmentActivity,
        onSuccess: () -> Unit,
        onFailed: () -> Unit,
        onError: (Int, CharSequence) -> Unit,
    ) -> Unit = { activity, onSuccess, onFailed, onError ->
        BiometricAuthenticator(activity).authenticate(
            title = activity.getString(R.string.applock_prompt_title),
            subtitle = activity.getString(R.string.applock_prompt_subtitle),
            onSuccess = onSuccess,
            onFailed = onFailed,
            onError = onError
        )
    }

    private fun clearWatchdog() {
        watchdog?.let { mainHandler.removeCallbacks(it) }
        watchdog = null
    }

    /** Activity 创建时调用：初始化用户开关与设备能力；locked 初值仅冷启动置位（见 [initialized]）。 */
    fun init(context: android.content.Context) {
        AppLockPrefs.init(context)
        deviceCapable = BiometricAuthenticator.canAuthenticate(context)
        refreshEnabled()
        if (!initialized) {
            initialized = true
            locked = enabled
        }
    }

    /** 宿主 Activity.onCreate 上报：本次创建是否属于「重建」（savedInstanceState 非空）。
     *  重建（旋转 / 切语言 / 深浅色）期间抑制伪前后台事件的误锁；冷启动传 false 不改变标记。 */
    fun onActivityCreated(isRecreation: Boolean) {
        if (isRecreation) suppressBackgroundLock = true
    }

    /** 宿主 Activity.onStop 上报：本次停止是否由配置变更（isChangingConfigurations）引起。 */
    fun onActivityStop(changingConfigurations: Boolean) {
        if (changingConfigurations) suppressBackgroundLock = true
    }

    /** 宿主 Activity 主动发起「跳出去再回来取结果」的交互（图片 / 文档选择器、权限弹窗）。
     *  在 ActivityResult 的启动出口统一上报，避免每个业务调用点各自标记。 */
    fun onExternalLaunch() {
        suppressBackgroundLock = true
        awaitingExternalResult = true
    }

    /** 外跳结果已送达（含用户取消）：清除等待与抑制标记，避免后续误判 / 延迟误锁。 */
    fun onExternalResult() {
        awaitingExternalResult = false
        suppressBackgroundLock = false
    }

    /** 宿主 Activity 回到前台：复位抑制标记；若此前的外跳未取到结果（弃单离开再回来），补锁。 */
    fun onActivityResumed() {
        val abandoned = awaitingExternalResult
        awaitingExternalResult = false
        suppressBackgroundLock = false
        if (abandoned && enabled) {
            locked = true
            foregroundTick++
        }
    }

    /** 应用整体退到后台：立即锁定（下次显示必须验证）。
     *  配置变更重建 / 应用主动外跳期间的 ON_STOP 是伪事件，跳过——否则已解锁用户被误锁
     *（A1：旋转 / 切语言 / 返回自选择器）。 */
    fun onAppBackground() {
        if (!enabled) return
        if (suppressBackgroundLock) return
        locked = true
    }

    /** 应用回到前台：仅在已处于锁定态时递增 tick，驱动覆盖层重新发起验证。
     *  不在此处强制置锁——置锁职责收敛到 [onAppBackground]，否则配置变更重建 / 外跳返回时
     *  回前台会把已解锁用户重新锁上（A1）。 */
    fun onAppForeground() {
        if (!enabled) return
        if (!locked) return
        foregroundTick++
    }

    /** 发起系统验证（生物识别或设备凭据）。成功解除锁定；取消/失败保持锁定；
     *  设备凭据全部失效（ERROR_NO_BIOMETRICS / ERROR_NO_DEVICE_CREDENTIAL）时塌陷设备能力，
     *  改由应用锁密码通道兜底或自动放行。
     *  其他错误回调 [UiError] 词条模型（不在此解析字符串，展示层负责本地化）。 */
    fun requestVerify(activity: FragmentActivity, onOtherError: (UiError) -> Unit) {
        if (!enabled || !locked) return
        if (prompting) {
            // 防重入：弹窗正在打开时静默忽略（防并发「Client not active」）；
            // 超过 [STUCK_RETRY_MS] 仍 prompting 必为死窗（弹窗被吞且零回调），
            // 强制复位并继续重发——否则看门狗 15s 窗口内用户点击全部无响应。
            if (SystemClock.elapsedRealtime() - lastAttemptAt < STUCK_RETRY_MS) return
            prompting = false
        }
        prompting = true
        lastAttemptAt = SystemClock.elapsedRealtime()
        // 看门狗兜底：极端时序下（如 Activity 尚未完成 resume 时发起验证），底层弹窗可能
        // 被 SystemUI 静默丢弃且不回调任何错误——prompting 会永远卡在 true，导致之后
        // 点按验证按钮毫无反应。15 秒无任何回调则复位 prompting，允许用户重试；
        // 正常路径下成功/错误回调会先 clearWatchdog，不会走到这里。
        clearWatchdog()
        val wd = Runnable {
            watchdog = null
            if (prompting) prompting = false
        }
        watchdog = wd
        mainHandler.postDelayed(wd, WATCHDOG_MS)
        authenticator(
            activity,
            {
                clearWatchdog()
                prompting = false
                locked = false
            },
            { },
            { code, msg ->
                clearWatchdog()
                prompting = false
                when (code) {
                    // 用户主动取消/关闭弹窗：保持锁定，等待手动重试
                    BiometricPrompt.ERROR_USER_CANCELED,
                    BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                    BiometricPrompt.ERROR_CANCELED -> Unit
                    // 设备已无任何可用系统凭据（生物识别录入被移除 / 锁屏凭据被清除）：
                    // 与 canAuthenticate=false 等价，塌陷 deviceCapable 让 enabled 重新派生——
                    // 已设应用锁密码时仍可继续用密码通道解锁，否则自动放行（不把用户锁在外面）。
                    // ERROR_NO_BIOMETRICS：API 28/29 的「仅生物识别」路径；
                    // ERROR_NO_DEVICE_CREDENTIAL：API 30+ 组合路径的「设备凭据未设置」
                    //   （注意不是 ERROR_NONE_ENROLLED——那是 BiometricManager 的常量，
                    //   BiometricPrompt 侧没有该常量）。
                    BiometricPrompt.ERROR_NO_BIOMETRICS,
                    BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL -> {
                        deviceCapable = false
                        refreshEnabled()
                    }
                    else -> onOtherError(UiError.Res(R.string.applock_auth_unavailable_fmt, msg))
                }
            }
        )
    }
}

/**
 * 应用锁全屏覆盖层：不透明背景 + 品牌头部 + 解锁区，完全遮挡下层导航内容（防隐私泄露）。
 *
 * 解锁区按设备能力与用户设置**并列展示全部可用入口**（体验优先，不做取舍）：
 * 1）**应用锁密码**——输入框 + 「确定」按钮（已设置应用锁密码时）；
 * 2）**系统验证**——「指纹 / 设备密码」按钮（设备具备生物识别或设备凭据时，
 *    点击即弹系统验证框，API 30+ 可在框内自由切换指纹与设备 PIN / 图案）。
 * 两条通道并存，任一通过即解锁，各自独立防重入。
 *
 * 交互：冷启动首帧 / 每次回前台自动发起一次系统验证（仅 [AppLock.systemAuthAvailable]
 * 时）；验证失败或取消后保持锁定，用户可直接输入应用锁密码点「确定」提交，
 * 或点按钮手动重试。老用户（从未设过应用锁密码）只有系统验证通道，可在设置页随时补设。
 *
 * 宿主安全转换（P1-2）：BiometricPrompt 要求 FragmentActivity，用 `as?` 判空而非强转——
 * 非法宿主（Preview / 未来换 ComponentActivity）时不闪退，只是不发起系统验证（fail-closed）；
 * 密码通道不依赖宿主类型，运行时唯一宿主 MainActivity 即 FragmentActivity。
 */
@Composable
fun AppLockOverlay(allowAutoVerify: Boolean = true) {
    val ctx = LocalContext.current
    val activity = ctx as? FragmentActivity
    val lifecycleOwner = LocalLifecycleOwner.current

    var input by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }

    /**
     * 派生进行中的占位。PBKDF2 要走数百毫秒，期间必须挡住重复提交：
     * 「确定」与键盘的 Done 是两条独立入口，不加这道闸两者可以叠加触发多次派生，
     * 用户看到的就是解锁迟迟不响应。
     */
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    /** 提交密码：成功清空输入并解除锁定（覆盖层随 locked=false 消失）；失败标记错误并保留输入。 */
    fun submit() {
        if (busy || input.isEmpty()) return
        busy = true
        scope.launch {
            try {
                if (AppLock.submitPassword(input)) {
                    input = ""
                    wrong = false
                } else {
                    wrong = true
                }
            } finally {
                // 失败也要解开按钮，否则密码输错一次就再也点不动，只能杀进程。
                busy = false
            }
        }
    }

    fun verifyBySystemAuth() {
        // 启动层仍在显示时禁止唤起系统窗口：BiometricPrompt 是系统级弹窗，
        // Compose 的 SplashOverlay 盖不住它，必须等 onDismissed 后才放行。
        if (!allowAutoVerify) return
        val a = activity ?: return
        AppLock.requestVerify(a) { err ->
            Toast.makeText(ctx, err.text(ctx), Toast.LENGTH_SHORT).show()
        }
    }

    // 以 foregroundTick + allowAutoVerify 为 key：冷启动首帧与每次回前台都会触发一次自动系统验证；
    // 冷启动时由 SplashOverlay 淡出完成置 allowAutoVerify=true，此后 LaunchedEffect 重跑并补发验证，
    // 使系统框只出现在启动页结束之后，同时不漏掉「启动页期间切后台再回来」的前台事件。
    // 失败/取消后保持锁定，用户可改用密码通道或点按钮手动重试（requestVerify 内部防重入）。
    LaunchedEffect(AppLock.foregroundTick, allowAutoVerify) {
        if (!allowAutoVerify) return@LaunchedEffect
        if (activity != null && AppLock.locked && AppLock.enabled && AppLock.systemAuthAvailable) {
            // 挂起等待宿主完成 resume 再发起：BiometricPrompt 在 Activity 未 resumed 时
            // 发起会被底层拒绝（authenticate 抛 IllegalStateException→toast「暂不可用」），
            // 固定延迟是赌注、生命周期事实才是可靠时序；已处于 resumed 则立即执行。
            lifecycleOwner.withResumed { verifyBySystemAuth() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            // 触摸独占（防穿透）：background 只遮挡视觉不拦截触摸，若不加此修饰符，
            // 点击标题/空白等无手势节点区域时事件会穿透到同层 Box 下方的页面内容
            //（令牌卡片、开关等）。整轮手势全部消费，下层兄弟节点完全收不到事件；
            // 子节点命中优先，输入框与按钮的输入/点击不受影响。
            .pointerInput(Unit) {
                awaitEachGesture {
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                        if (event.changes.all { !it.pressed }) break
                    }
                }
            }
    ) {
        // 品牌头部（不透明，与令牌页头部同风格；含顶部刘海区域，配色随深浅模式变化）
        val header = brandHeaderColors()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(header.container)
                .brandHeaderBorder(header.border)
                .statusBarsPadding()
                .padding(top = 36.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 启动屏同款原色盾牌（splash_icon_brand）。该图内容只占整图约 40%，
            // 64dp 显示时可见盾牌约 26×32dp，与原「34dp 小图 + 56dp 圆形底」视觉大小相当。
            // tint 必须 Unspecified：Material3 Icon 默认按 LocalContentColor 染成单色，
            // 会吃掉品牌原色；去掉圆形底后直接露出透明背景的原色图标。
            Icon(
                painter = painterResource(R.drawable.splash_icon_brand),
                contentDescription = null,
                tint = Color.Unspecified,
                modifier = Modifier.size(64.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                stringResource(R.string.app_name),
                color = header.content,
                fontSize = 15.sp,
                letterSpacing = 2.sp
            )
        }
        // 锁定主体：全部可用入口并列——应用锁密码（输入 + 确定）／系统验证（指纹 / 设备密码）
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(stringResource(R.string.applock_locked), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.applock_verify_to_continue),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(24.dp))

            if (AppLock.passwordSet) {
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        // 重新输入即清除上一次的错误态，避免错误提示一直挂着
                        wrong = false
                    },
                    label = { Text(stringResource(R.string.applock_password_label)) },
                    singleLine = true,
                    isError = wrong,
                    leadingIcon = { Icon(AppIcons.Filled.Lock, contentDescription = null) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (wrong) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.applock_password_wrong),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(Modifier.height(12.dp))
                // 「确定」提交按钮：输入为空时禁用（PBKDF2 派生有百毫秒开销，空提交无意义）。
                // 设计稿 .btn：48dp 高 / 10dp 圆角
                Button(
                    onClick = { submit() },
                    enabled = input.isNotEmpty() && !busy,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(stringResource(R.string.applock_password_confirm))
                }
            }

            if (AppLock.systemAuthAvailable) {
                if (AppLock.passwordSet) {
                    Spacer(Modifier.height(18.dp))
                    Text(
                        stringResource(R.string.applock_or),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(18.dp))
                }
                // 系统验证入口：点按发起（或重新发起）系统验证框，
                // API 30+ 框内可在指纹与设备 PIN / 图案之间自由切换。
                // 设计稿 .btn-ol：48dp 高 / 10dp 圆角 / 前置 20dp 指纹图标（间距 8）
                // 高度用 heightIn(min=48dp) 而非固定 height：英文文案
                // "Unlock with fingerprint / device password" 远长于中文，窄屏会折成两行，
                // 固定 48dp 会把第二行裁掉；改为最小高度让按钮随内容增高。
                OutlinedButton(
                    onClick = { verifyBySystemAuth() },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_fingerprint),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.applock_use_system_auth))
                }
            }
        }
    }
}
