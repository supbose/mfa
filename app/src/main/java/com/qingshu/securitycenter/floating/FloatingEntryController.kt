package com.qingshu.securitycenter.floating

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.provider.Settings
import com.qingshu.securitycenter.R

/**
 * 悬浮入口总开关与生命周期编排。
 *
 * - 用户在前台**主动开启**开关时才 [setEnabled](true) → 启动前台服务；
 *   以此规避 Android 10+「后台启动前台服务」限制（见设计规格 §2.2）。
 * - 关闭或应用退出时 [setEnabled](false) → 停止服务。
 * - 服务常驻后由自身 START_STICKY 保活；无 `SYSTEM_ALERT_WINDOW` 权限时自动降级为
 *   「仅常驻通知」（逻辑在 [FloatingEntryService]，本控制器无需分支）。
 */
object FloatingEntryController {

    private const val PREFS = "floating_entry"
    private const val KEY_ENABLED = "enabled"

    /** 悬浮徽标（屏幕上的悬浮球）是否显示；默认关闭 —— 仅保留状态栏常驻通知。 */
    private const val KEY_BADGE = "badge_visible"

    private fun prefs(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** 悬浮入口是否开启（持久化偏好，默认关闭 → 无行为变化）。 */
    fun isEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_ENABLED, false)

    /** 是否已获得系统悬浮窗权限（决定是否走"徽标"还是"纯通知"降级）。 */
    fun hasOverlayPermission(ctx: Context): Boolean = Settings.canDrawOverlays(ctx)

    /** 用户切换开关：写持久化偏好并同步服务启停。 */
    fun setEnabled(ctx: Context, enabled: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (enabled) FloatingEntryService.start(ctx) else FloatingEntryService.stop(ctx)
    }

    /** 悬浮徽标（悬浮球）是否显示；默认关闭 = 服务仅保留状态栏常驻通知。 */
    fun isBadgeEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean(KEY_BADGE, false)

    /**
     * 切换悬浮徽标显示：写偏好后让运行中的服务重走一次 [FloatingEntryService.onStartCommand]
     * （其中按偏好重挂 / 摘除徽标窗口）。服务未运行（总开关关闭）时仅写偏好，待总开关开启后生效。
     */
    fun setBadgeEnabled(ctx: Context, visible: Boolean) {
        prefs(ctx).edit().putBoolean(KEY_BADGE, visible).apply()
        if (isEnabled(ctx)) FloatingEntryService.start(ctx)
    }

    /** 应用启动时按持久化偏好对齐服务状态（默认关闭=不启动）。 */
    fun sync(ctx: Context) {
        if (isEnabled(ctx)) FloatingEntryService.start(ctx) else FloatingEntryService.stop(ctx)
    }

    /**
     * 当前设备厂商的悬浮窗授权路径指引（多行文本）。
     *
     * 各厂商 ROM 把「悬浮窗」权限放在不同入口，给出参考路径可显著提升用户授权成功率。
     * 纯查表实现、无副作用、无网络/IO，可在 Compose 内直接调用。
     */
    fun overlayPermissionGuide(ctx: Context): String {
        val combined = "${Build.MANUFACTURER?.lowercase() ?: ""} ${Build.BRAND?.lowercase() ?: ""}"
        val resId = when {
            combined.contains("xiaomi") || combined.contains("redmi") || combined.contains("poco") ->
                R.string.floating_vendor_xiaomi
            combined.contains("huawei") || combined.contains("honor") ->
                R.string.floating_vendor_huawei
            combined.contains("oppo") || combined.contains("oneplus") || combined.contains("realme") ->
                R.string.floating_vendor_oppo
            combined.contains("vivo") || combined.contains("iqoo") ->
                R.string.floating_vendor_vivo
            combined.contains("samsung") ->
                R.string.floating_vendor_samsung
            combined.contains("meizu") ->
                R.string.floating_vendor_meizu
            else -> R.string.floating_vendor_generic
        }
        return ctx.getString(resId)
    }
}
