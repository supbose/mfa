package com.qingshu.securitycenter.ui.common

import android.content.ClipData
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.toClipEntry

/**
 * Compose 新版 [Clipboard] 的纯文本读写薄封装。
 *
 * 旧的 `LocalClipboardManager` 已被官方废弃（`Use LocalClipboard instead which supports
 * suspend functions`），它的 `getText()` / `setText()` 是同步的；新版 [Clipboard.getClipEntry] /
 * [Clipboard.setClipEntry] 是 suspend，所以调用点要在协程里执行
 * （`rememberCoroutineScope().launch { ... }`）。
 *
 * 与 [copySensitive] 的分工：本文件只做**普通**文本读写；敏感内容（验证码 / 设备授权码）
 * 必须走 [copySensitive]——它会打上 `EXTRA_IS_SENSITIVE` 并在 30 秒后自动清空。
 */

/** 读取剪贴板纯文本；剪贴板为空、或首项不带文本时返回 null。 */
suspend fun Clipboard.readPlainText(): String? {
    val data = getClipEntry()?.clipData ?: return null
    if (data.itemCount == 0) return null
    return data.getItemAt(0).text?.toString()
}

/**
 * 写入纯文本。
 *
 * label 取内容前 256 字符，与旧 `setText(AnnotatedString)` 的实现保持一致；label 只影响
 * 系统剪贴板 UI 的显示文案，不影响粘贴结果。
 */
suspend fun Clipboard.writePlainText(text: String) {
    setClipEntry(ClipData.newPlainText(text.take(256), text).toClipEntry())
}
