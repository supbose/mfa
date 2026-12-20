package com.qingshu.securitycenter.auth

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.qingshu.securitycenter.ui.theme.ThemePrefs
import com.qingshu.securitycenter.ui.theme.ValidatorTheme

/**
 * 应用锁覆盖层 hit-test 行为验证（优化文档 A5）。
 *
 * 穿透回归保障：覆盖层根节点的 pointerInput 触摸独占（消费整轮手势）若被误删，
 * 点击覆盖层空白区域会穿透到下层页面内容。用按坐标注入的触摸（performTouchInput
 * 走真实 hit-test；performClick 经语义树注入会绕过命中测试，验不出来）验证
 * 下层哨兵不可达。覆盖层宿主为 ComponentActivity（非 FragmentActivity）时
 * requestVerify 走 fail-closed 不发起验证，正好避开 BiometricPrompt 依赖。
 */
@RunWith(RobolectricTestRunner::class)
// 宿主为 androidx.activity.ComponentActivity（debug source set 的 manifest 注册，
// testDebugUnitTest 基于 debug variant 合并 manifest，release 构建不受影响）。
// 非 FragmentActivity 宿主使 AppLockOverlay 的 as? 判空走 fail-closed，无需处理 BiometricPrompt。
@Config(sdk = [36])
class AppLockOverlayTest {

    /**
     * v2（[androidx.compose.ui.test.junit4.v2]）用 StandardTestDispatcher 排队执行，而 v1 用
     * UnconfinedTestDispatcher 立即执行——依赖「立即执行」的断言迁移后会失败。
     * 本测试可安全用 v2：覆盖层内唯一的 [LaunchedEffect]（自动系统验证）以
     * `activity != null` 为前置，而宿主是 [ComponentActivity] 而非 FragmentActivity，
     * 该守卫恒 false，效应体内不启动任何协程。断言只涉及 hit-test 与语义树，无时序依赖。
     */
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun setUp() {
        ThemePrefs.init(ApplicationProvider.getApplicationContext())
        // object 状态跨测试残留复位
        AppLock.enabled = true
        AppLock.locked = true
        AppLock.prompting = false
        AppLock.initialized = true
        AppLockPrefs.init(ApplicationProvider.getApplicationContext())
        AppLockPrefs.setUserEnabled(true)
        // 覆盖层内容随「是否已设应用锁密码」变化：显式清空，保证只渲染与设备能力无关的骨架，
        // 避免跨用例残留导致 Compose 文本域参与 hit-test 而不稳定
        AppLockPrefs.clearPassword()
    }

    @Test
    fun `锁定覆盖层中心触摸不穿透到下层`() {
        var hit = false
        rule.setContent {
            ValidatorTheme {
                Box(Modifier.fillMaxSize()) {
                    // 下层哨兵：铺满全屏可点击，覆盖层若穿透则 hit=true
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable { hit = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("sentinel")
                    }
                    AppLockOverlay()
                }
            }
        }
        rule.waitForIdle()
        assertTrue(AppLock.locked) // 前提自检：覆盖层处于锁定态
        // 对屏幕中心按坐标注入一次点击（覆盖层主体区域，非解锁按钮位置）
        rule.onRoot().performTouchInput { click(center) }
        rule.waitForIdle()
        assertFalse("覆盖层空白区触摸不应穿透到下层", hit)
        // 哨兵在语义树中仍存在（被遮挡 ≠ 被移除）
        rule.onNodeWithText("sentinel").assertExists()
    }
}
