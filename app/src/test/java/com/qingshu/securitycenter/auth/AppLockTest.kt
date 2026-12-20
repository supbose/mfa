package com.qingshu.securitycenter.auth

import android.content.Context
import android.os.Looper
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.ui.common.UiError
import kotlinx.coroutines.runBlocking
import java.time.Duration

/**
 * 应用锁状态机与回调流验证（P1-5）。
 *
 * [AppLock] 是 object 且直接依赖 [BiometricPrompt]（Robolectric 无 SystemUI，无法产生回调），
 * 借助 AppLock.authenticator 测试注入点用桩替换验证入口，驱动四条回调路径：
 * 成功解锁 / 用户取消保持锁定 / 录入移除关锁放行 / 无任何回调时看门狗超时复位 prompting。
 * 生命周期状态转移（ON_STOP 锁定 / 回前台 tick）与防重入、前置短路一并覆盖。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppLockTest {

    private lateinit var activity: FragmentActivity

    /** 桩的调用计数：断言 requestVerify 是否真的发起了验证。 */
    private var calls = 0

    @Before
    fun setUp() {
        activity = Robolectric.buildActivity(FragmentActivity::class.java).get()
        // object 状态跨测试残留，手动复位；默认注入 no-op 桩（不回调，prompting 保持 true）
        AppLock.enabled = false
        AppLock.locked = false
        AppLock.prompting = false
        AppLock.foregroundTick = 0
        AppLock.initialized = false
        AppLock.suppressBackgroundLock = false
        AppLock.awaitingExternalResult = false
        // 先初始化 prefs 再写开关：setUserEnabled 在 prefs 为 null 时只改内存态，
        // 后续 AppLock.init 会从 SharedPreferences 读回覆盖
        AppLockPrefs.init(activity)
        AppLockPrefs.setUserEnabled(true)
        // 应用锁密码属 object 级状态，跨用例会残留，必须显式清空
        AppLockPrefs.clearPassword()
        calls = 0
        AppLock.authenticator = { _, _, _, _ -> calls++ }
    }

    private fun injectError(code: Int, msg: CharSequence = "桩错误") {
        AppLock.authenticator = { _, _, _, onError -> calls++; onError(code, msg) }
    }

    @Test
    fun `未启用应用锁时requestVerify直接短路`() {
        AppLock.requestVerify(activity) {}
        assertEquals(0, calls)
        assertFalse(AppLock.prompting)
    }

    @Test
    fun `已启用但未锁定时短路`() {
        AppLock.enabled = true
        AppLock.locked = false
        AppLock.requestVerify(activity) {}
        assertEquals(0, calls)
    }

    @Test
    fun `prompting期间防重入`() {
        AppLock.enabled = true
        AppLock.locked = true
        AppLock.requestVerify(activity) {}
        assertEquals(1, calls)
        assertTrue(AppLock.prompting)
        // 弹窗存活期间再次唤起被忽略（防「Client not active」）
        AppLock.requestVerify(activity) {}
        assertEquals(1, calls)
    }

    @Test
    fun `验证成功解除锁定`() {
        AppLock.enabled = true
        AppLock.locked = true
        AppLock.authenticator = { _, onSuccess, _, _ -> calls++; onSuccess() }
        AppLock.requestVerify(activity) {}
        assertEquals(1, calls)
        assertFalse(AppLock.locked)
        assertFalse(AppLock.prompting)
    }

    @Test
    fun `用户取消保持锁定等待重试`() {
        AppLock.enabled = true
        AppLock.locked = true
        injectError(BiometricPrompt.ERROR_USER_CANCELED)
        AppLock.requestVerify(activity) {}
        assertFalse(AppLock.prompting)
        assertTrue(AppLock.locked)
    }

    @Test
    fun `生物识别录入被移除时关闭应用锁放行`() {
        AppLock.enabled = true
        AppLock.locked = true
        injectError(BiometricPrompt.ERROR_NO_BIOMETRICS)
        AppLock.requestVerify(activity) {}
        // 与 canAuthenticate=false 等价：关锁放行
        assertFalse(AppLock.enabled)
        assertFalse(AppLock.locked)
        assertFalse(AppLock.prompting)
    }

    @Test
    fun `其他错误走onOtherError并保持锁定`() {
        AppLock.enabled = true
        AppLock.locked = true
        injectError(BiometricPrompt.ERROR_VENDOR, "底层异常")
        var reported: UiError? = null
        AppLock.requestVerify(activity) { reported = it }
        assertTrue(reported is UiError.Res)
        val err = reported as UiError.Res
        assertEquals(R.string.applock_auth_unavailable_fmt, err.resId)
        assertEquals("底层异常", err.args[0])
        assertTrue(AppLock.locked)
        assertFalse(AppLock.prompting)
    }

    @Test
    fun `看门狗超时复位prompting允许重试`() {
        AppLock.enabled = true
        AppLock.locked = true
        // 桩不产生任何回调：模拟「弹窗被 SystemUI 静默丢弃」
        AppLock.requestVerify(activity) {}
        assertTrue(AppLock.prompting)
        // 推进主循环时钟越过看门狗（15s）
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(AppLock.WATCHDOG_MS + 100))
        assertFalse(AppLock.prompting)
        // 复位后可再次发起（否则用户点按永远无响应）
        AppLock.requestVerify(activity) {}
        assertEquals(2, calls)
    }

    @Test
    fun `prompting死窗超过重试阈值时点击强制重发`() {
        AppLock.enabled = true
        AppLock.locked = true
        // 桩无回调：模拟弹窗被吞的死窗（用户能点到按钮 = 系统弹窗未遮挡应用）
        AppLock.requestVerify(activity) {}
        assertEquals(1, calls)
        // 推进超过死窗阈值但未到看门狗：点击应强制复位并重发，而非静默忽略
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(AppLock.STUCK_RETRY_MS + 100))
        AppLock.requestVerify(activity) {}
        assertEquals(2, calls)
        assertTrue(AppLock.prompting)
        // 重发后新的防重入窗口生效：阈值内点击依旧忽略
        AppLock.requestVerify(activity) {}
        assertEquals(2, calls)
    }

    @Test
    fun `回调先于看门狗到达时不误复位`() {
        AppLock.enabled = true
        AppLock.locked = true
        // 成功回调同步完成（正常路径），看门狗应已被 clearWatchdog 移除
        AppLock.authenticator = { _, onSuccess, _, _ -> calls++; onSuccess() }
        AppLock.requestVerify(activity) {}
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(AppLock.WATCHDOG_MS + 100))
        assertFalse(AppLock.prompting)
        assertFalse(AppLock.locked)
    }

    @Test
    fun `生命周期驱动锁定与tick`() {
        AppLock.enabled = true
        AppLock.locked = false
        AppLock.onAppBackground()
        assertTrue(AppLock.locked)
        AppLock.onAppForeground()
        assertTrue(AppLock.locked)
        assertEquals(1, AppLock.foregroundTick)
    }

    @Test
    fun `未启用时生命周期不动作`() {
        AppLock.enabled = false
        AppLock.onAppBackground()
        assertFalse(AppLock.locked)
        AppLock.onAppForeground()
        assertEquals(0, AppLock.foregroundTick)
    }

    @Test
    fun `init按设备能力进入初始锁定态`() {
        // locked 跟随 canAuthenticate 结果进入初始锁定态（Robolectric 无生物识别硬件，
        // 能力判定具体值依赖 shadow，这里只验证绑定关系：enabled 与 locked 恒一致）
        AppLock.init(ApplicationProvider.getApplicationContext())
        assertEquals(BiometricAuthenticator.canAuthenticate(ApplicationProvider.getApplicationContext()), AppLock.enabled)
        assertEquals(AppLock.enabled, AppLock.locked)
    }

    @Test
    fun `init重复调用不重置已解锁状态`() {
        // 模拟冷启动锁定后验证通过（locked=false），随后 Activity 重建（旋转/切语言）再次 init：
        // locked 初值只在冷启动置位，重建不得把已解锁用户重新锁上
        AppLock.enabled = true
        AppLock.init(activity)
        assertTrue(AppLock.locked)
        AppLock.locked = false
        AppLock.init(activity)
        assertFalse(AppLock.locked)
    }

    @Test
    fun `setUserEnabled关闭时立即解锁`() {
        AppLock.enabled = true
        AppLock.locked = true
        AppLock.setUserEnabled(false)
        assertFalse(AppLock.enabled)
        assertFalse(AppLock.locked)
    }

    @Test
    fun `用户开关关闭时init不进入锁定态`() {
        AppLockPrefs.setUserEnabled(false)
        AppLock.init(activity)
        // enabled = 用户开关 && 设备能力：开关关闭则不启用，覆盖层不出现
        assertFalse(AppLock.enabled)
        assertFalse(AppLock.locked)
    }

    // ───────────── A1：瞬时离开不应误锁 ─────────────
    // 对应文档附录回归清单第 4/5 条（旋转屏幕、切换语言/深浅色不重新锁定），
    // 以及应用主动外跳取结果（导入图片、导入/恢复备份、导出备份、权限弹窗）返回不误锁。

    @Test
    fun `回前台不再强制置锁`() {
        // 根因回归：置锁职责只在 onAppBackground。旧实现回前台无条件置 locked=true，
        // 于是配置变更重建 / 外跳返回时把已解锁用户误锁（A1）。
        AppLock.enabled = true
        AppLock.locked = false
        AppLock.onAppForeground()
        assertFalse(AppLock.locked)
        assertEquals(0, AppLock.foregroundTick)
    }

    @Test
    fun `配置变更期间的伪前后台事件不锁定`() {
        AppLock.enabled = true
        AppLock.locked = false
        // 旋转 / 切换语言：旧 Activity onStop 上报 isChangingConfigurations=true
        AppLock.onActivityStop(changingConfigurations = true)
        AppLock.onAppBackground()
        assertFalse(AppLock.locked)
        AppLock.onAppForeground()
        assertFalse(AppLock.locked)
        assertEquals(0, AppLock.foregroundTick)
    }

    @Test
    fun `重建上报抑制误锁`() {
        // API<33 应用内切语言等手动 recreate：isChangingConfigurations 未必为真，
        // 由 savedInstanceState 非空这条独立信号兜底
        AppLock.enabled = true
        AppLock.locked = false
        AppLock.onActivityCreated(isRecreation = true)
        AppLock.onAppBackground()
        assertFalse(AppLock.locked)
    }

    @Test
    fun `冷启动上报不抑制锁定`() {
        AppLock.enabled = true
        AppLock.locked = false
        AppLock.onActivityCreated(isRecreation = false)
        AppLock.onAppBackground()
        assertTrue(AppLock.locked)
    }

    @Test
    fun `配置变更回到前台后真实后台仍正常锁定`() {
        // 抑制标记必须被 [onActivityResumed] 复位，否则后续真实后台会漏锁（fail-open）
        AppLock.enabled = true
        AppLock.locked = false
        AppLock.onActivityStop(changingConfigurations = true)
        AppLock.onAppBackground()
        assertFalse(AppLock.locked)
        AppLock.onActivityResumed()
        AppLock.onAppBackground()
        assertTrue(AppLock.locked)
    }

    @Test
    fun `锁定态下配置变更重建保持锁定并可重验`() {
        AppLock.enabled = true
        AppLock.locked = true
        AppLock.onActivityStop(changingConfigurations = true)
        AppLock.onAppBackground()
        assertTrue(AppLock.locked)
        AppLock.onAppForeground()
        assertTrue(AppLock.locked)
        assertEquals(1, AppLock.foregroundTick)
    }

    @Test
    fun `外跳取结果期间不锁定`() {
        // 导入图片 / 导入或恢复备份 / 导出备份 / 权限弹窗：跳出去时不应锁定
        AppLock.enabled = true
        AppLock.locked = false
        AppLock.onExternalLaunch()
        AppLock.onActivityStop(changingConfigurations = false)
        AppLock.onAppBackground()
        assertFalse(AppLock.locked)
    }

    @Test
    fun `外跳取到结果返回后不锁定`() {
        AppLock.enabled = true
        AppLock.locked = false
        AppLock.onExternalLaunch()
        AppLock.onAppBackground()      // 去选择器：ON_STOP 被抑制
        AppLock.onExternalResult()     // 选择器返回结果（含用户取消）
        AppLock.onActivityResumed()
        assertFalse(AppLock.locked)
        assertFalse(AppLock.awaitingExternalResult)
    }

    @Test
    fun `外跳未取结果即离开再回来补锁`() {
        // 防绕过：从选择器直接按 Home 离开、再从最近任务切回本应用，属真实离开，必须补锁
        AppLock.enabled = true
        AppLock.locked = false
        AppLock.onExternalLaunch()
        AppLock.onAppBackground()
        assertFalse(AppLock.locked)
        // 未收到结果（未调用 onExternalResult）直接回到前台
        AppLock.onActivityResumed()
        assertTrue(AppLock.locked)
        assertEquals(1, AppLock.foregroundTick)
    }

    @Test
    fun `真实后台返回仍自动验证`() {
        AppLock.enabled = true
        AppLock.locked = false
        AppLock.onActivityStop(changingConfigurations = false)
        AppLock.onAppBackground()
        assertTrue(AppLock.locked)
        AppLock.onAppForeground()
        assertTrue(AppLock.locked)
        assertEquals(1, AppLock.foregroundTick)
    }

    // ───────────── 应用锁密码通道（PIN → 密码改造） ─────────────
    // 解锁由「生物识别 + 设备凭据（系统 PIN）」改为「应用锁密码（App 本地校验）+ 生物识别并存」。

    @Test
    fun `设置密码后可校验且明文不落盘`() = runBlocking {
        AppLock.setPassword("qsc-123456")
        assertTrue(AppLock.passwordSet)
        assertTrue(AppLock.checkPassword("qsc-123456"))
        assertFalse(AppLock.checkPassword("qsc-123457"))
        // 落盘的只有 salt / iterations / hash 派生值，不含密码明文
        val stored = activity
            .getSharedPreferences("applock_prefs", Context.MODE_PRIVATE)
            .all.values
        assertFalse(
            "SharedPreferences 中不应出现密码明文",
            stored.any { it.toString().contains("qsc-123456") }
        )
    }

    @Test
    fun `未设置密码时校验恒为false`() = runBlocking {
        assertFalse(AppLock.passwordSet)
        assertFalse(AppLock.checkPassword("whatever"))
    }

    @Test
    fun `提交正确密码解除锁定`() = runBlocking {
        AppLock.setPassword("qsc-123456")
        AppLock.enabled = true
        AppLock.locked = true
        assertTrue(AppLock.submitPassword("qsc-123456"))
        assertFalse(AppLock.locked)
    }

    @Test
    fun `提交错误密码保持锁定`() = runBlocking {
        AppLock.setPassword("qsc-123456")
        AppLock.enabled = true
        AppLock.locked = true
        assertFalse(AppLock.submitPassword("wrong-pass"))
        assertTrue(AppLock.locked)
    }

    @Test
    fun `未启用时提交密码不生效`() = runBlocking {
        AppLock.setPassword("qsc-123456")
        AppLock.enabled = false
        AppLock.locked = false
        assertFalse(AppLock.submitPassword("qsc-123456"))
        assertFalse(AppLock.locked)
    }

    @Test
    fun `密码通道成功同时复位指纹防重入标记`() = runBlocking {
        AppLock.setPassword("qsc-123456")
        AppLock.enabled = true
        AppLock.locked = true
        AppLock.prompting = true // 模拟指纹弹窗残留
        assertTrue(AppLock.submitPassword("qsc-123456"))
        assertFalse("密码解锁后 prompting 必须复位，否则后续点按指纹永远无响应", AppLock.prompting)
    }

    @Test
    fun `无系统验证能力但已设密码时应用锁仍可用`() = runBlocking {
        AppLock.setPassword("qsc-123456")
        AppLockPrefs.setUserEnabled(true)
        AppLock.init(activity)
        // enabled = 用户开关 && (系统验证可用 或 已设密码)：仅密码即可启用（旧实现只认设备凭据）
        assertTrue(AppLock.enabled)
        assertEquals(AppLock.systemAuthAvailable || AppLock.passwordSet, AppLock.enabled)
    }

    @Test
    fun `未设密码且无系统验证能力时应用锁不启用`() {
        AppLockPrefs.setUserEnabled(true)
        AppLock.clearPassword()
        AppLock.init(activity)
        assertFalse(AppLock.passwordSet)
        // 不变式：没有任何解锁手段时不得启用（否则会把用户锁在外面）
        assertEquals(AppLock.systemAuthAvailable, AppLock.enabled)
    }

    @Test
    fun `修改密码后旧密码立即失效`() = runBlocking {
        AppLock.setPassword("old-pass-1")
        AppLock.setPassword("new-pass-2")
        assertFalse(AppLock.checkPassword("old-pass-1"))
        assertTrue(AppLock.checkPassword("new-pass-2"))
    }

    @Test
    fun `清除密码后按系统验证能力回落`() = runBlocking {
        AppLock.setPassword("qsc-123456")
        AppLock.setUserEnabled(true)
        val systemAuth = AppLock.systemAuthAvailable
        AppLock.clearPassword()
        assertFalse(AppLock.passwordSet)
        // 清除密码后若设备也无系统验证能力 → 无任何可用验证手段 → 自动关闭（不把用户锁在外面）
        assertEquals(systemAuth, AppLock.enabled)
    }

    @Test
    fun `相同盐派生稳定不同盐派生不同`() = runBlocking {
        val salt = AppLockPassword.newSalt()
        val a = AppLockPassword.derive("pwd-123456".toCharArray(), salt)
        val b = AppLockPassword.derive("pwd-123456".toCharArray(), salt)
        assertTrue(AppLockPassword.constantTimeEquals(a, b))
        val c = AppLockPassword.derive("pwd-123456".toCharArray(), AppLockPassword.newSalt())
        assertFalse(AppLockPassword.constantTimeEquals(a, c))
    }
}
