package com.qingshu.securitycenter.settings

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 「纯本地模式」偏好：应用层逻辑断网的总开关 + 云端备份放行子开关。
 *
 * ## 语义
 * - [enabled] 为 `true`：应用自身不再发起任何网络请求（版本检查、下载、登录/扫码、云备份…）；
 * - [allowCloudBackup]：仅当 [enabled] 为 `true` 时才有意义，表示用户**单独放行**了云端备份；
 * - 二者默认均为 `false`（默认不改变既有行为，云备份放行每次进入模式都要重新手动开启）。
 *
 * ## 现实边界
 * Android 普通应用无法切断设备或其它应用网络，本模式只做到**应用层拦截**，
 * 因此 UI 文案统一表述为「应用不再联网」，而非「设备断网」。
 *
 * ## 状态暴露
 * 用 [StateFlow] 而非 `mutableStateOf`，因为消费方既有 Compose 页面（`collectAsState()`），
 * 也有非 Compose 的网络层 / Worker（同步读取 [enabledNow] / [allowCloudBackupNow]）。
 *
 * 进程内单例，[init] 必须在任何读取之前调用（[com.qingshu.securitycenter.ValidatorApp.onCreate]）。
 * 未调用 [init] 时全部按默认值 `false`（放行），不会误伤联网。
 */
object LocalOnlyPrefs {

    private const val FILE = "local_only_prefs"
    private const val KEY_ENABLED = "local_only_mode"
    private const val KEY_ALLOW_CLOUD = "allow_cloud_backup"

    private var prefs: SharedPreferences? = null

    private val _enabled = MutableStateFlow(false)
    private val _allowCloudBackup = MutableStateFlow(false)

    /** 纯本地模式是否开启（Compose 可观察）。 */
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    /** 是否已单独放行云端备份（Compose 可观察）。 */
    val allowCloudBackup: StateFlow<Boolean> = _allowCloudBackup.asStateFlow()

    /** 同步快照：供网络热路径（拦截器 / 策略回调）读取，避免 collect 开销。 */
    val enabledNow: Boolean get() = _enabled.value

    /** 同步快照：是否已放行云端备份。 */
    val allowCloudBackupNow: Boolean get() = _allowCloudBackup.value

    /**
     * 云端备份「拦截 → 放行」翻转回调。由备份模块注入：当云端备份从被拦截翻转为放行时，
     * 给已开启自动备份、但因闸门挡下而从未备份的仓库补一次触发。
     *
     * 仅在 [setEnabled] / [setAllowCloudBackup] 发生 blocked→allowed 翻转时触发；
     * [init] 读取持久化初值不会触发，避免启动即误调度一次后台任务。
     */
    var onCloudBackupAllowed: (() -> Unit)? = null
        private set

    /** 注入回调（备份模块在 Application.onCreate 注册）。 */
    fun setOnCloudBackupAllowedListener(block: () -> Unit) {
        onCloudBackupAllowed = block
    }

    fun init(context: Context) {
        val p = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        prefs = p
        _enabled.value = p.getBoolean(KEY_ENABLED, false)
        _allowCloudBackup.value = p.getBoolean(KEY_ALLOW_CLOUD, false)
    }

    /** 当前云端备份是否被放行（与 [com.qingshu.securitycenter.network.NetworkGate.allow] 对 CLOUD_BACKUP 的判定一致）。 */
    private fun cloudBackupAllowedNow(): Boolean = !_enabled.value || _allowCloudBackup.value

    /** 若云端备份由「拦截」翻转为「放行」，触发回调。 */
    private fun notifyIfCloudBecameAllowed(wasAllowed: Boolean) {
        if (!wasAllowed && cloudBackupAllowedNow()) onCloudBackupAllowed?.invoke()
    }

    /** 写入纯本地模式开关（仅改状态与持久化，调度等副作用由宿主自行处理）。 */
    fun setEnabled(on: Boolean) {
        val wasAllowed = cloudBackupAllowedNow()
        _enabled.value = on
        prefs?.edit()?.putBoolean(KEY_ENABLED, on)?.apply()
        notifyIfCloudBecameAllowed(wasAllowed)
    }

    /** 写入「云端备份放行」子开关。 */
    fun setAllowCloudBackup(on: Boolean) {
        val wasAllowed = cloudBackupAllowedNow()
        _allowCloudBackup.value = on
        prefs?.edit()?.putBoolean(KEY_ALLOW_CLOUD, on)?.apply()
        notifyIfCloudBecameAllowed(wasAllowed)
    }
}
