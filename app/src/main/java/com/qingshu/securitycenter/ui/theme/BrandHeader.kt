@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.qingshu.securitycenter.ui.theme

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.ui.icons.AppIcons

/**
 * 品牌头部（含顶部刘海 / 状态栏区域）的一套配色。
 *
 * ## 刘海区域是怎么来的
 * 应用用 `enableEdgeToEdge()` 开启全屏沉浸，窗口一直绘制到状态栏 / 刘海底下。
 * 各页面的头部——[BrandTopAppBar]、令牌页 `BrandHeader`、登录注册页 `AuthScaffold`、
 * 应用锁覆盖层——都把自身背景铺满到屏幕顶端（`TopAppBar` 自带系统栏内边距，
 * 或 `background(...)` 后接 `statusBarsPadding()`），因此**刘海区域显示的就是这块头部背景色**。
 * 代码里没有单独的「刘海装饰」控件，刘海样式 = 头部背景色 + [border] 分隔线 + 系统栏图标明暗。
 *
 * ## 为什么深浅模式取不同的色
 * Material 3 的 `primary` 在深色模式下是**亮色调**（tone 80），直接沿用会让刘海到标题栏
 * 变成一整条亮带（浅底深字），与下方深色正文割裂——看起来像「没跟随暗黑模式」。
 * 因此深色模式改用 `primaryContainer`（tone 30）：底色变深、仍保留品牌色相，
 * 配合 [Theme.kt] 中状态栏图标转为浅色，整体才和暗色主题一致。
 */
data class BrandHeaderColors(
    /** 头部（= 刘海区域）背景色。 */
    val container: Color,
    /** 头部上的文字 / 图标色。 */
    val content: Color,
    /** 次级文字色（副标题、输入框占位符）。 */
    val contentMuted: Color,
    /** 头部底边分隔线颜色，`Color.Transparent` 表示不画。 */
    val border: Color,
)

/** 按当前深浅模式取一套头部配色，随主题种子色/明暗模式自动变化。 */
@Composable
fun brandHeaderColors(): BrandHeaderColors =
    if (isAppThemeDark()) {
        BrandHeaderColors(
            container = MaterialTheme.colorScheme.primaryContainer,
            content = MaterialTheme.colorScheme.onPrimaryContainer,
            contentMuted = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.72f),
            border = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
        )
    } else {
        BrandHeaderColors(
            container = MaterialTheme.colorScheme.primary,
            content = MaterialTheme.colorScheme.onPrimary,
            contentMuted = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f),
            border = Color.Transparent,
        )
    }

/**
 * 在头部底边画一条 1dp 分隔线。
 *
 * 挂在 `background(...)` 之后、`statusBarsPadding()` / `padding(...)` 之前，
 * 这样 1dp 线正好落在整个头部（含状态栏内边距）的最底边。
 * 浅色模式头部是深主色、正文是浅底，天然分得清，传 `Color.Transparent` 即不画；
 * 深色模式头部与正文同为深色，靠这条线把刘海带与正文切开。
 */
fun Modifier.brandHeaderBorder(color: Color): Modifier = drawWithContent {
    drawContent()
    if (color.alpha > 0f) {
        val stroke = 1.dp.toPx()
        drawLine(
            color = color,
            start = Offset(0f, size.height - stroke / 2f),
            end = Offset(size.width, size.height - stroke / 2f),
            strokeWidth = stroke,
        )
    }
}

/**
 * 页面统一的品牌头部（云备份系列、扫一扫等）。
 *
 * `TopAppBar` 自带系统栏内边距，所以整条——包括刘海区域——都是 [BrandHeaderColors.container] 色。
 */
@Composable
fun BrandTopAppBar(
    title: String,
    onBack: (() -> Unit)?,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val header = brandHeaderColors()
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(AppIcons.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back_cd))
                }
            }
        },
        actions = actions,
        modifier = Modifier.brandHeaderBorder(header.border),
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = header.container,
            titleContentColor = header.content,
            navigationIconContentColor = header.content,
            actionIconContentColor = header.content,
        ),
    )
}
