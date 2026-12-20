package com.qingshu.securitycenter.ui.common

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.qingshu.securitycenter.ui.update.withAppLocale

/**
 * UI 层错误/消息模型：状态里存模型而非字符串，语言切换后随重组立即生效。
 * - [Res]：本地化词条（可带格式化参数），UI 层经 [resolve] 或 [text] 解析；
 * - [Text]：服务端原文等无法本地化的字符串，原样透出。
 */
sealed interface UiError {
    /** vararg 主构造不能是 data class（Kotlin 禁止），普通 class 足够：无相等比较场景，toString 供日志。 */
    class Res(@param:StringRes val resId: Int, vararg val args: Any) : UiError {
        override fun toString(): String = "Res(resId=$resId, args=${args.toList()})"
    }
    data class Text(val message: String) : UiError
}

/** 解析为展示字符串（Composable 上下文）。 */
@Composable
fun UiError.resolve(): String = when (this) {
    is UiError.Res -> stringResource(resId, *args)
    is UiError.Text -> message
}

/** 解析为展示字符串（非 Composable 上下文，如 ViewModel 的一次性 Toast）。 */
fun UiError.text(ctx: Context): String = when (this) {
    // ViewModel / Service 持有的是 Application context，切语言后 resources 仍是旧 locale；
    // 在统一出口包装一次，避免每个调用点各修一遍。
    is UiError.Res -> ctx.withAppLocale().getString(resId, *args)
    is UiError.Text -> message
}
