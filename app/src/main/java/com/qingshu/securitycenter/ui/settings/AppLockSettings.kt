package com.qingshu.securitycenter.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.auth.AppLock
import com.qingshu.securitycenter.auth.AppLockPassword
import com.qingshu.securitycenter.auth.BiometricAuthenticator
import com.qingshu.securitycenter.ui.common.SettingsGroupCard
import com.qingshu.securitycenter.ui.common.SettingsSubActionRow
import com.qingshu.securitycenter.ui.icons.AppIcons
import kotlinx.coroutines.launch

/**
 * 应用锁设置区块：开关 + 应用锁密码入口 + 两个对话框（设置/修改密码、关闭前校验）。
 *
 * 语义约定（与 [AppLock] 对齐）——**已开启则所有可用手段都保留**，不做取舍：
 * - **开启**：设备具备系统验证能力（生物识别 或 设备凭据）时直接生效，不强制设密码
 *   （系统验证框本身即可解锁，与旧版行为一致）；设备两者皆无时才要求先设应用锁密码
 *   （否则没有任何解锁手段）。密码是可选增强：设置后与系统验证**并存**，任一通过即解锁。
 * - **关闭**：已设密码时必须输入密码（对话框内亦可改用系统验证）；未设密码的老用户
 *   直接走系统验证确认。防止他人拿到已解锁手机直接关锁。
 * - **修改密码**：需当前密码，或改用系统验证（忘记密码时的兜底通道）。
 *
 * 关闭应用锁开关后没有立即重新锁定：置锁职责在 [AppLock.onAppBackground]，下次真实后台才锁。
 */
@Composable
fun AppLockSettingsSection() {
    val ctx = LocalContext.current
    val activity = ctx as? FragmentActivity

    var dialog by remember { mutableStateOf<AppLockPwdMode?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    SettingsGroupCard(
        title = stringResource(R.string.settings_applock_title),
        subtitle = stringResource(R.string.settings_applock_desc),
        checked = AppLock.enabled,
        leading = {
            Icon(AppIcons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(23.dp))
        },
        onCheckedChange = { want ->
            when {
                // 关闭且已设密码：校验密码（对话框内亦可用系统验证兜底）
                !want && AppLock.passwordSet -> {
                    error = null
                    dialog = AppLockPwdMode.VERIFY
                }
                // 关闭且未设密码（仅系统验证通道的老用户）：直接走系统验证确认
                !want -> authenticateBySystem(activity) { AppLock.setUserEnabled(false) }
                // 开启且设备具备系统验证能力：直接生效，不强制设密码
                AppLock.systemAuthAvailable -> AppLock.setUserEnabled(true)
                // 开启且设备无任何系统验证能力：应用锁密码是唯一解锁手段，必须先设置
                else -> {
                    error = null
                    dialog = AppLockPwdMode.SET
                }
            }
        },
        subContent = {
            SettingsSubActionRow(
                title = stringResource(R.string.settings_applock_pwd_title),
                subtitle = stringResource(
                    when {
                        AppLock.passwordSet -> R.string.settings_applock_pwd_set
                        // 设备无系统验证（无指纹且无锁屏凭据）时，密码是唯一的解锁手段
                        !AppLock.systemAuthAvailable -> R.string.settings_applock_pwd_unset_required
                        else -> R.string.settings_applock_pwd_unset
                    }
                ),
                onClick = {
                    error = null
                    dialog = if (AppLock.passwordSet) AppLockPwdMode.CHANGE else AppLockPwdMode.SET
                }
            )
        }
    )

    val mode = dialog ?: return
    AppLockPasswordDialog(
        mode = mode,
        error = error,
        showBiometricAlt = mode != AppLockPwdMode.SET && AppLock.systemAuthAvailable,
        onDismiss = {
            dialog = null
            error = null
        },
        onSubmit = { current, next ->
            when (mode) {
                AppLockPwdMode.SET -> {
                    // 首次设置密码即视为开启应用锁（设备有系统验证时两者并存，任一通过即解锁）
                    AppLock.setPassword(next)
                    AppLock.setUserEnabled(true)
                    dialog = null
                }
                AppLockPwdMode.CHANGE -> {
                    if (AppLock.checkPassword(current)) {
                        AppLock.setPassword(next)
                        dialog = null
                    } else {
                        error = ctx.getString(R.string.applock_pwd_current_wrong)
                    }
                }
                AppLockPwdMode.VERIFY -> {
                    if (AppLock.checkPassword(current)) {
                        AppLock.setUserEnabled(false)
                        dialog = null
                    } else {
                        error = ctx.getString(R.string.applock_pwd_current_wrong)
                    }
                }
            }
        },
        onBiometricAlt = {
            authenticateBySystem(activity) {
                // 系统验证兜底（忘记密码时）：改密码 → 直接进「设置新密码」；关锁 → 直接关闭
                if (mode == AppLockPwdMode.VERIFY) {
                    AppLock.setUserEnabled(false)
                    dialog = null
                } else {
                    error = null
                    dialog = AppLockPwdMode.SET
                }
            }
        }
    )
}

/** 应用锁密码对话框形态：设置（首次）／修改（需当前密码）／校验（关闭应用锁前确认）。 */
enum class AppLockPwdMode { SET, CHANGE, VERIFY }

/**
 * 应用锁密码对话框（受控组件）：字段状态自持，校验结果由父层经 [error] 回灌，
 * 使「当前密码错误」这类需要对比对结果的提示能与其余输入态解耦。
 */
@Composable
private fun AppLockPasswordDialog(
    mode: AppLockPwdMode,
    error: String?,
    showBiometricAlt: Boolean,
    onDismiss: () -> Unit,
    onSubmit: suspend (current: String, next: String) -> Unit,
    onBiometricAlt: () -> Unit,
) {
    // 按 mode 记忆：从「修改」切到「设置」（指纹兜底路径）时输入框自动清空，不残留上一轮内容
    var current by remember(mode) { mutableStateOf("") }
    var next by remember(mode) { mutableStateOf("") }
    var confirm by remember(mode) { mutableStateOf("") }

    // 提交期间的占位置：PBKDF2 派生单次数百毫秒，不禁用「确定」的话连点会叠加多次派生，
    // 用户看到的是对话框迟迟不关且改不动任何东西。true 期间所有输入都应保持不可提交。
    var busy by remember(mode) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val tooShort = next.isNotEmpty() && next.length < AppLockPassword.MIN_LENGTH
    val mismatch = confirm.isNotEmpty() && confirm != next
    val canSubmit = !busy && when (mode) {
        AppLockPwdMode.SET -> next.length >= AppLockPassword.MIN_LENGTH && confirm == next
        AppLockPwdMode.CHANGE ->
            current.isNotEmpty() && next.length >= AppLockPassword.MIN_LENGTH && confirm == next
        AppLockPwdMode.VERIFY -> current.isNotEmpty()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    when (mode) {
                        AppLockPwdMode.SET -> R.string.applock_pwd_dialog_set
                        AppLockPwdMode.CHANGE -> R.string.applock_pwd_dialog_change
                        AppLockPwdMode.VERIFY -> R.string.applock_pwd_dialog_verify
                    }
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (mode != AppLockPwdMode.SET) {
                    OutlinedTextField(
                        value = current,
                        onValueChange = { current = it },
                        label = { Text(stringResource(R.string.applock_pwd_current)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (mode != AppLockPwdMode.VERIFY) {
                    OutlinedTextField(
                        value = next,
                        onValueChange = { next = it },
                        label = { Text(stringResource(R.string.applock_pwd_new)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { confirm = it },
                        label = { Text(stringResource(R.string.applock_pwd_reenter)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        isError = mismatch,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (mismatch) {
                        Text(
                            stringResource(R.string.applock_pwd_mismatch),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else if (tooShort) {
                        Text(
                            stringResource(R.string.applock_pwd_too_short, AppLockPassword.MIN_LENGTH),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                if (error != null) {
                    Text(
                        error,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (showBiometricAlt) {
                    TextButton(onClick = onBiometricAlt) {
                        Text(stringResource(R.string.applock_pwd_use_system_auth))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSubmit,
                onClick = {
                    busy = true
                    scope.launch {
                        // finally 而非 catch：派生失败也要解开按钮，否则对话框彻底卡死；
                        // 异常照常传播，不在这一层吞掉。
                        try {
                            onSubmit(current, next)
                        } finally {
                            busy = false
                        }
                    }
                }
            ) {
                Text(stringResource(R.string.common_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

/** 系统验证（生物识别 或 设备凭据）：宿主非 FragmentActivity 或设备无能力时静默 no-op
 *  （fail-closed）。用设置页专用标题（[R.string.applock_verify_title]）而非锁定覆盖层的
 *  「应用已锁定」——设置页场景并未处于锁定态。 */
private fun authenticateBySystem(activity: FragmentActivity?, onSuccess: () -> Unit) {
    val a = activity ?: return
    BiometricAuthenticator(a).authenticate(
        title = a.getString(R.string.applock_verify_title),
        subtitle = a.getString(R.string.applock_verify_subtitle),
        onSuccess = onSuccess,
        onFailed = { },
        onError = { _, _ -> }
    )
}
