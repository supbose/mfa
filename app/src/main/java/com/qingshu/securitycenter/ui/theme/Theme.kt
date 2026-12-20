package com.qingshu.securitycenter.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.materialkolor.dynamicColorScheme

/** 当前生效的深浅模式：应用内设置优先，[ThemeMode.SYSTEM] 时跟随系统。 */
@Composable
fun isAppThemeDark(): Boolean = when (ThemePrefs.mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

/**
 * 应用主题入口：由 MaterialKolor 从种子色生成整套 Material 3 配色。
 * - 种子色/深浅模式来自 ThemePrefs（持久化到 SharedPreferences）；
 * - ThemeMode.SYSTEM 跟随系统深浅设置。
 * - edge-to-edge 下系统栏图标明暗在这里显式指定，不依赖 enableEdgeToEdge 的自动判定
 *   （它按「系统」深浅判定，应用内强制深色而系统仍为浅色时会判定反，图标直接看不见）。
 */
@Composable
fun ValidatorTheme(content: @Composable () -> Unit) {
    val dark = isAppThemeDark()
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val insets = WindowCompat.getInsetsController(window, view)
            // 顶部：所有页面头部都是深色底（浅色模式=深主色，深色模式=深 primaryContainer，
            // 见 BrandHeader.kt），因此状态栏/刘海上的图标恒用浅色。
            insets.isAppearanceLightStatusBars = false
            // 底部：NavigationBar 用 colorScheme.surface，浅色下近白底 → 深图标；深色反之。
            insets.isAppearanceLightNavigationBars = !dark
        }
    }
    // 注：dynamicColorScheme 本身是 @Composable 且内部按种子色 / 深浅 remember 缓存，
    // 重建开销仅在 seed / dark 变化时发生；外层再包 remember 既编译非法（Composable 不能进
    // remember 计算 lambda）也冗余，故此处直接调用（性能复查 M2 经核实无需改动）。
    val scheme = dynamicColorScheme(
        seedColor = ThemePrefs.seed,
        isDark = dark,
        isAmoled = false
    )
    MaterialTheme(colorScheme = scheme, content = content)
}
