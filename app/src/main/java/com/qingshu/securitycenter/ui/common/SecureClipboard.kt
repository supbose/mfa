package com.qingshu.securitycenter.ui.common

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle

/** 复制后多久自动清空剪贴板（P1-4：TOTP 码长期停留在系统剪贴板可被其它应用读取）。 */
private const val AUTO_CLEAR_DELAY_MS = 30_000L

private val clipboardHandler = Handler(Looper.getMainLooper())
private var pendingClear: Runnable? = null

/**
 * 复制敏感内容（TOTP 验证码 / 设备授权码）并延时自动清理：
 * - 写入 [ClipDescription.EXTRA_IS_SENSITIVE]：Android 13+ 系统不保存到剪贴板历史、
 *   不在通知预览中显示内容；该常量为编译期内联字符串，低版本写入被忽略、无害；
 * - 30 秒后若剪贴板内容仍为本条内容才清空——用户期间复制了新内容则不动。
 *
 * 局限：清空靠主线程 Handler，进程被杀则不会执行（低频，可接受；系统级剪贴板
 * 自动过期本就是最佳努力行为，如 iOS 的 60 秒过期）。
 */
fun copySensitive(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val clip = ClipData.newPlainText(null, text).apply {
        description.extras = PersistableBundle().apply {
            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
    }
    cm.setPrimaryClip(clip)
    scheduleAutoClear(context, text)
}

private fun scheduleAutoClear(context: Context, text: String) {
    // 同一时刻只保留一个待清理任务：连续复制时取消上一次调度
    pendingClear?.let { clipboardHandler.removeCallbacks(it) }
    val task = Runnable {
        pendingClear = null
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val current = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
        if (current != text) return@Runnable
        // clearPrimaryClip 自 API 28；26/27 用空内容覆盖等效（内容不再可读）
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            cm.clearPrimaryClip()
        } else {
            cm.setPrimaryClip(ClipData.newPlainText(null, ""))
        }
    }
    pendingClear = task
    clipboardHandler.postDelayed(task, AUTO_CLEAR_DELAY_MS)
}
