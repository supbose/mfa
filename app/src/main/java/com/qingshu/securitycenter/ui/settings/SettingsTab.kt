package com.qingshu.securitycenter.ui.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingshu.securitycenter.BuildConfig
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.ui.common.SettingsCard
import com.qingshu.securitycenter.ui.common.SettingsSectionHeader
import com.qingshu.securitycenter.ui.common.SettingsSwitchCard
import com.qingshu.securitycenter.ui.common.combinedClickableCompat
import com.qingshu.securitycenter.ui.icons.AppIcons
import com.qingshu.securitycenter.ui.settings.FloatingEntrySettingsCard
import kotlin.math.ceil
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 隐藏入口：长按「关于」卡片进入应用配置查看页所需持续时长。 */
private const val CONFIG_HOLD_TOTAL_MS = 10_000L

/** 长按进度刷新步长（进度条 + 倒计时文案的更新粒度）。 */
private const val CONFIG_HOLD_STEP_MS = 50L

/**
 * 长按预备死区：按下后须「持续按住满此时长且位移未超容差」才进入长按进行中，
 * 进度条从这一刻才开始显示与推进。取 700ms 的依据：
 *  - 高于系统长按阈值（ViewConfiguration.getLongPressTimeout，约 400ms）+ 余量，
 *    快速点按 / 误触不会进入进度状态；
 *  - 低于 1s 的交互反馈感知上限（Nielsen 响应时间分级：>1s 即失去「流畅感」），
 *    再往上（>1000ms）按住后迟迟无反馈，功能会显得「没按上」。
 * 可按手感在 500–1000ms 间调整。
 */
private const val CONFIG_HOLD_ARM_MS = 700L

/**
 * 长按进行中的位移容差倍数（相对系统 touchSlop）：按住期间允许手指轻微漂移，
 * 超过 touchSlop × 倍数才判定为滑动并取消。取 3 倍（约 24dp）的依据：
 * 10 秒持续按住对手部稳定度要求高，须容忍生理性颤动；而真实滑动位移远超此值。
 * 死区阶段（未 arm）仍用 1 倍 touchSlop —— 与系统「点按 vs 滑动」判定一致，快滑即取消。
 */
private const val CONFIG_HOLD_MOVE_SLOP_FACTOR = 3f

/** 设置页（底部“我的”Tab）：按 账号 / 安全与隐私 / 数据与同步 / 偏好 / 关于 分组。 */
@Composable
fun SettingsPage(
    modifier: Modifier = Modifier,
    loggedIn: Boolean,
    checkingUpdate: Boolean,
    // 存在新版本时「检查更新」行描红框提示
    hasUpdate: Boolean = false,
    localOnly: Boolean,
    cloudBackupAllowed: Boolean,
    onAppearance: () -> Unit,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onBackup: () -> Unit,
    onCheckUpdate: () -> Unit,
    onLicenses: () -> Unit,
    // 隐藏入口：「关于」卡片长按 10 秒 → 应用配置查看页（普通点击仍走 onLicenses）
    onOpenConfigViewer: () -> Unit,
    onToggleLocalOnly: (Boolean) -> Unit,
    // 底部滚动余量（导航条 + 悬浮底栏高度）：走尾部 Spacer 而非 modifier padding，
    // 让设置卡片能滚动到半透明底栏后面
    contentBottomPadding: Dp = 0.dp
) {
    var showLanguage by remember { mutableStateOf(false) }
    // 待应用的 locale 列表（null=无待应用；非空=要应用，其中空列表等价于「跟随系统」）。
    // 选完后先关弹窗，再由下方 LaunchedEffect 应用，避开「setApplicationLocales 触发的
    // Activity 重建」与「弹窗关闭重组」竞态——否则 Dialog 窗口会在整个重建期间冻结停留。
    // 用 LocaleListCompat? 而非 String? 作值：让「跟随系统」(空列表) 与「无待应用」(null)
    // 区分开，否则从具体语言切回「跟随系统」时 key 变为 null 会令 LaunchedEffect 直接 return。
    var pendingLocale by remember { mutableStateOf<LocaleListCompat?>(null) }
    LaunchedEffect(pendingLocale) {
        if (pendingLocale == null) return@LaunchedEffect
        AppCompatDelegate.setApplicationLocales(pendingLocale!!)
        pendingLocale = null
    }
    // 当前语言显示名：空 = 跟随系统；语言名用原生语言渲染（与系统设置一致）
    val currentLanguageName = stringResource(
        languageLabelRes(AppCompatDelegate.getApplicationLocales().toLanguageTags())
    )
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        // 纯本地模式常驻横幅：模式开启期间始终置顶，避免用户忘记自己关掉了联网
        if (localOnly) {
            Card(
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        AppIcons.Filled.WifiOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.settings_local_only_banner_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            stringResource(
                                if (cloudBackupAllowed) R.string.settings_local_only_banner_desc_allowed
                                else R.string.settings_local_only_banner_desc_blocked
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }

        // —— 账号 ——（纯本地模式下账号功能整体被拦截，入口一并隐藏）
        if (!localOnly) {
            SettingsSectionHeader(stringResource(R.string.settings_group_account))
            if (loggedIn) {
                Card(
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(stringResource(R.string.settings_account_title), style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(R.string.settings_account_signed_in_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 20.sp
                        )
                    }
                }
            } else {
                SettingsCard(
                    title = stringResource(R.string.settings_login_title),
                    subtitle = stringResource(R.string.settings_login_desc),
                    onClick = onLogin,
                    leading = {
                        Icon(AppIcons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(23.dp))
                    }
                )
            }
            if (loggedIn) {
                SettingsCard(
                    title = stringResource(R.string.settings_logout_title),
                    subtitle = stringResource(R.string.settings_logout_subtitle),
                    onClick = onLogout,
                    leading = {
                        Icon(AppIcons.Filled.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(23.dp))
                    }
                )
            }
        }

        // —— 安全与隐私 ——
        SettingsSectionHeader(stringResource(R.string.settings_group_security))
        SettingsSwitchCard(
            title = stringResource(R.string.settings_local_only_title),
            subtitle = if (localOnly) {
                stringResource(
                    if (cloudBackupAllowed) R.string.settings_local_only_subtitle_on_allowed
                    else R.string.settings_local_only_subtitle_on_blocked
                )
            } else {
                stringResource(R.string.settings_local_only_subtitle_off)
            },
            checked = localOnly,
            onCheckedChange = onToggleLocalOnly,
            leading = {
                Icon(
                    AppIcons.Filled.WifiOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(23.dp)
                )
            }
        )
        AppLockSettingsSection()
        FloatingEntrySettingsCard()

        // —— 数据与同步 ——
        SettingsSectionHeader(stringResource(R.string.settings_group_data))
        SettingsCard(
            title = stringResource(R.string.settings_backup_title),
            subtitle = stringResource(R.string.settings_backup_subtitle),
            onClick = onBackup,
            leading = {
                Icon(AppIcons.Filled.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(23.dp))
            }
        )
        TimeSyncSettingsCard()

        // —— 偏好（外观与语言）——
        SettingsSectionHeader(stringResource(R.string.settings_group_prefs))
        SettingsCard(
            title = stringResource(R.string.settings_appearance_title),
            subtitle = stringResource(R.string.settings_appearance_subtitle),
            onClick = onAppearance,
            leading = {
                Icon(AppIcons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(23.dp))
            }
        )
        SettingsCard(
            title = stringResource(R.string.settings_language_title),
            subtitle = currentLanguageName,
            onClick = { showLanguage = true },
            leading = {
                Icon(AppIcons.Filled.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(23.dp))
            }
        )

        // —— 关于 ——
        SettingsSectionHeader(stringResource(R.string.settings_group_about))
        SettingsCard(
            title = stringResource(R.string.settings_update_title),
            subtitle = when {
                localOnly -> stringResource(R.string.settings_update_subtitle_local_only)
                checkingUpdate -> stringResource(R.string.settings_update_subtitle_checking)
                else -> stringResource(R.string.settings_update_subtitle_idle)
            },
            onClick = onCheckUpdate,
            borderColor = if (hasUpdate && !localOnly) MaterialTheme.colorScheme.error else null,
            badgeText = if (hasUpdate && !localOnly) stringResource(R.string.settings_update_badge_new) else null,
            leading = {
                Icon(
                    AppIcons.Filled.SystemUpdate,
                    contentDescription = null,
                    tint = if (checkingUpdate || localOnly) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(23.dp)
                )
            }
        )
        // 隐藏入口手势状态：holdProgress ∈ 0..1，>0 时卡片底部显示进度条与倒计时。
        // 整个手势由 BuildConfig.QSC_ENABLE_CONFIG_VIEWER 总闸控制（默认关闭，
        // key.yml 注入 QSC_ENABLE_CONFIG_VIEWER=true 才编译启用）：
        // 关闭时不挂任何手势监听，About 卡片即普通点击跳开源许可页，无隐藏入口痕迹。
        val configViewerEnabled = BuildConfig.QSC_ENABLE_CONFIG_VIEWER
        val haptic = LocalHapticFeedback.current
        val scope = rememberCoroutineScope()
        var holdProgress by remember { mutableFloatStateOf(0f) }
        Card(
            shape = RoundedCornerShape(10.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
            modifier = Modifier
                .fillMaxWidth()
                // 10 秒长按 = 打开应用配置查看页。手势三阶段（手写 awaitEachGesture，
                // combinedClickable / detectTapGestures 表达不了「死区 + 位移取消 + 持续按住」）：
                //  ① 死区（按下 ~700ms）：位移超 1×touchSlop（=滑动/滚动）或提前抬起即取消；
                //     快速抬起（< 系统长按阈值 ~400ms）视为普通点击跳开源许可页；
                //  ② armed（满 700ms）：进度条出现 + 震动确认，之后位移超 3×touchSlop 仍取消；
                //  ③ 满 10 秒：打开配置查看页。全程不消费事件，与外层列表滚动零冲突。
                .then(
                    if (configViewerEnabled) {
                        Modifier.pointerInput(onLicenses, onOpenConfigViewer) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                holdProgress = 0f
                                var armed = false
                                val downPos = down.position
                                val downTime = down.uptimeMillis
                                // arm 与进度推进是「时间驱动」（协程 delay），不能挂在指针事件上：
                                // 完全静止按住时触摸屏不上报任何事件，事件驱动会永远等不到 arm。
                                val holdJob = scope.launch {
                                    delay(CONFIG_HOLD_ARM_MS)
                                    armed = true
                                    // 首次震动与进度条同时出现，作为「已进入长按」的确认反馈
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    var elapsed = 0L
                                    while (elapsed < CONFIG_HOLD_TOTAL_MS) {
                                        delay(CONFIG_HOLD_STEP_MS)
                                        elapsed += CONFIG_HOLD_STEP_MS
                                        holdProgress = elapsed.toFloat() / CONFIG_HOLD_TOTAL_MS
                                        // 每 2 秒一次震动，提示长按仍在有效进行
                                        if (elapsed % 2_000L == 0L) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                    }
                                    holdProgress = 0f
                                    onOpenConfigViewer()
                                }
                                try {
                                    // 事件循环只负责「取消判定」：滑动 / 提前抬起 / 被父级消费
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        // 手势已被滚动等父级消费接管 → 立即放弃，不与之争抢
                                        if (event.changes.any { it.isConsumed }) break
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                            ?: break
                                        if (!change.pressed) {
                                            // 死区内快速抬起 = 普通点击；armed 后抬起 = 未满 10 秒静默取消
                                            if (!armed && change.uptimeMillis - downTime <
                                                viewConfiguration.longPressTimeoutMillis
                                            ) {
                                                holdJob.cancel()
                                                onLicenses()
                                            }
                                            break
                                        }
                                        val moved = (change.position - downPos).getDistance()
                                        val slop = if (armed) {
                                            viewConfiguration.touchSlop * CONFIG_HOLD_MOVE_SLOP_FACTOR
                                        } else {
                                            viewConfiguration.touchSlop
                                        }
                                        // 滑动/滚动：取消长按并隐藏进度（不消费事件，让外层滚动接管）
                                        if (moved > slop) break
                                    }
                                } finally {
                                    // 所有取消路径（抬起/滑动/被接管/离开组合）统一收尾：
                                    // 停掉进度任务并归零，保证进度条不会残留在卡片上。
                                    // 成功路径下 holdJob 已跑完，cancel 为空操作。
                                    holdJob.cancel()
                                    holdProgress = 0f
                                }
                            }
                        }
                    } else {
                        // 开关关闭：回退到原始行为 —— 普通点击跳转开源许可页。
                        // 不能给空 Modifier：卡片本体没有任何 onClick，
                        // 空分支会让「关于」整卡（含许可入口）完全不可点。
                        Modifier.combinedClickableCompat(onClick = onLicenses)
                    }
                )
        ) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_about_title), style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(
                                R.string.settings_about_desc,
                                stringResource(R.string.app_name),
                                stringResource(R.string.app_name_legacy),
                                BuildConfig.VERSION_NAME
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 20.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(R.string.settings_about_licenses),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Icon(
                        AppIcons.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                // 长按进度反馈：进度条 + 剩余秒数（不足时卡片恢复原样，不影响点按；
                // 开关关闭时手势整体不存在，此处恒不显示）
                if (configViewerEnabled && holdProgress > 0f) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { holdProgress },
                        modifier = Modifier.fillMaxWidth(),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(
                            R.string.config_viewer_hold_hint,
                            ceil((1f - holdProgress) * (CONFIG_HOLD_TOTAL_MS / 1000f)).toInt()
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
        // 底部留白：最后一张卡片不贴住导航栏；再加上悬浮底栏高度的滚动余量，
        // 让卡片能滚到半透明底栏后面（余量由调用方传入）
        Spacer(Modifier.height(16.dp))
        Spacer(Modifier.height(contentBottomPadding))
    }
    if (showLanguage) {
        LanguageSettingsDialog(
            onDismiss = { showLanguage = false },
            onSelect = { tag ->
                pendingLocale = tag?.let { LocaleListCompat.forLanguageTags(it) }
                    ?: LocaleListCompat.getEmptyLocaleList()
            }
        )
    }
}
