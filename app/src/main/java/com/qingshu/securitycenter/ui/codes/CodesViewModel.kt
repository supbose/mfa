package com.qingshu.securitycenter.ui.codes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.data.repository.TotpRepository
import com.qingshu.securitycenter.totp.HashAlgorithm
import com.qingshu.securitycenter.totp.TotpEntry
import com.qingshu.securitycenter.totp.TotpType
import com.qingshu.securitycenter.ui.common.UiError
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** 倒计时环与秒数的刷新间隔（毫秒）。 */
private const val TICK_INTERVAL_MS = 1_000L

/**
 * 临期阈值（秒）：剩余秒数 ≤ 该值时倒计时变色提示即将刷新。
 *
 * 此前字面量 `10` 在本文件的派生状态与 [TokenListTab] 的渲染里各写了一份（共 3 处），
 * 且与周边注释反复出现的周期「30」混排，极易被误读成周期本身 —— 改阈值时
 * 要么漏改、要么误改周期。收敛为具名常量。
 */
const val EXPIRING_THRESHOLD_SEC = 10

class CodesViewModel(private val repo: TotpRepository) : ViewModel() {
    val entries: StateFlow<List<TotpEntry>> = repo.entries

    /** 数据库打开失败提示（非 null 时主页弹窗告知，见 [TotpRepository.fatalError]）。 */
    val fatalError: StateFlow<UiError?> = repo.fatalError
    fun dismissFatalError() = repo.dismissFatalError()

    /** 每秒自增，用于驱动出码与倒计时重绘。 */
    var tick by mutableStateOf(0)
        private set

    init {
        viewModelScope.launch { repo.refresh() }
        viewModelScope.launch {
            // 用进程生命周期把 tick 限定在前台：App 退到后台后 repeatOnLifecycle 会取消
            // 内部协程，每秒唤醒随之停止；回到前台自动重启。
            //
            // 不这么做的话，用户锁屏或切走后这个 while(true) 仍每秒唤醒一次 CPU，
            // 而此时界面根本不可见，倒计时画给谁看都不知道 —— 纯耗电。
            // 用 ProcessLifecycleOwner（进程级）而非某个 Activity 的 lifecycle：
            // 主页可能横穿多个 Activity，进程级语义才对得上「App 是否可见」。
            ProcessLifecycleOwner.get().lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    delay(TICK_INTERVAL_MS)
                    tick++
                }
            }
        }
    }

    fun currentCode(e: TotpEntry): String = repo.currentCode(e)
    fun remainingSeconds(e: TotpEntry): Int = repo.remainingSeconds(e)

    /** 列表里一条令牌的显示快照：当前验证码文本 + 是否临期（≤10s）。 */
    data class CodeDisplay(val code: String, val expiring: Boolean)

    /**
     * 取某条令牌的显示快照。
     *
     * [tick] 是**依赖源**而非计算输入：调用方把它读在
     * [androidx.compose.runtime.derivedStateOf] 的 lambda 内，使派生状态每秒失效并重算；
     * 只有返回值真的发生变化时，读取它的组合范围才会重组。传任意值（如 0）结果相同，便于测试。
     *
     * 之所以要这一层中间层：tick 每秒都在变，但「码文本」30 秒才变一次、「临期」只在剩
     * 10 秒时翻转一次——直接订阅 tick 会让这两个叶子每个周期各白重组 28~29 次。
     */
    @Suppress("UNUSED_PARAMETER")
    fun codeDisplay(e: TotpEntry, tick: Int): CodeDisplay {
        val remaining = repo.remainingSeconds(e)
        return CodeDisplay(
            code = repo.currentCode(e),
            // HOTP 无时间周期概念，不参与临期变色
            expiring = e.type != TotpType.HOTP && remaining <= EXPIRING_THRESHOLD_SEC
        )
    }

    /**
     * 是否进入临期区间（剩余 ≤10s）。
     *
     * 调用方是 TOTP/STEAM 的倒计时环与底部提示，二者本就只在非 HOTP 分支渲染，
     * 故此处不做 HOTP 特判。同 [codeDisplay]，[tick] 仅作依赖源。
     */
    @Suppress("UNUSED_PARAMETER")
    fun isExpiring(e: TotpEntry, tick: Int): Boolean = repo.remainingSeconds(e) <= EXPIRING_THRESHOLD_SEC

    /** 取用 HOTP 码：返回当前码并把计数器 +1 持久化（TOTP/STEAM 原样返回）。 */
    suspend fun consumeHotp(e: TotpEntry): String = repo.consumeHotp(e)

    suspend fun addFromUri(uri: String): UiError? =
        when (repo.addFromUri(uri)) {
            TotpRepository.AddUriResult.ADDED -> null
            TotpRepository.AddUriResult.DUPLICATE -> UiError.Res(R.string.scan_added_duplicate)
            TotpRepository.AddUriResult.INVALID -> UiError.Res(R.string.scan_invalid_uri)
        }

    suspend fun addManual(
        label: String,
        secret: String,
        algorithm: HashAlgorithm,
        digits: Int,
        period: Int,
        type: EntryType
    ): UiError? {
        val totpType = type.toTotpType()
        val entry = TotpEntry(
            id = 0,
            type = totpType,
            label = label,
            issuer = null,
            secret = secret,
            algorithm = algorithm,
            digits = digits,
            // HOTP 为事件型码，无时间周期概念，period 不参与计算，固定置 0 以免歧义；
            // TOTP/STEAM 使用用户填写的周期（STEAM 实际固定 30，这里仅作入库展示值）。
            period = if (totpType == TotpType.HOTP) 0 else period
        )
        return try {
            // -1 = secret 唯一索引冲突（该验证器已存在）；此前手动输入无去重，可
            // 与扫码 / 恢复产生重复，现由数据库唯一索引统一兜底。
            if (repo.addEntry(entry) == -1L) UiError.Res(R.string.scan_added_duplicate) else null
        } catch (e: Exception) {
            e.message?.let { UiError.Text(it) } ?: UiError.Res(R.string.scan_add_failed)
        }
    }

    fun remove(id: Long) {
        viewModelScope.launch { repo.removeEntry(id) }
    }

    /** 保存令牌标签；空串 = 未定义标签。 */
    fun setTag(id: Long, tag: String) {
        viewModelScope.launch { repo.updateTag(id, tag) }
    }

    /** 设置 / 取消令牌置顶（置顶项在列表中排在最前）。 */
    fun setPinned(id: Long, pinned: Boolean) {
        viewModelScope.launch { repo.updatePinned(id, pinned) }
    }

    /** 保存令牌自定义显示名；空串 = 未改名，卡片回退到 issuer / label。 */
    fun setAlias(id: Long, alias: String) {
        viewModelScope.launch { repo.updateAlias(id, alias) }
    }

    /** 保存令牌头像图标 key；空串 = 自动匹配，按 issuer 匹配品牌图标。 */
    fun setIcon(id: Long, icon: String) {
        viewModelScope.launch { repo.updateIcon(id, icon) }
    }

    enum class EntryType(val label: String) { TOTP("TOTP"), HOTP("HOTP"), STEAM("Steam") }
    fun EntryType.toTotpType(): TotpType = TotpType.valueOf(name)
}
