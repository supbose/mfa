@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.qingshu.securitycenter.ui.backup

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.backup.BackupProgress
import com.qingshu.securitycenter.backup.providerLabel
import com.qingshu.securitycenter.ui.common.copySensitive
import com.qingshu.securitycenter.ui.common.writePlainText
import com.qingshu.securitycenter.ui.icons.AppIcons
import com.qingshu.securitycenter.ui.theme.isAppThemeDark
import kotlinx.coroutines.launch

// 页面头部统一用 ui/theme/BrandHeader.kt 的 BrandTopAppBar：
// 它会按深浅模式切换头部（含刘海区域）配色，这里不再单独实现。

/** 统一样式的分组卡片。 */
@Composable
fun SectionCard(
    title: String? = null,
    content: @Composable () -> Unit,
) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleSmall)
            content()
        }
    }
}

/**
 * 服务商品牌 logo（GitHub / Gitee 官方图形）。
 *
 * 深色模式下黑底或暗红会糊在一起，因此按当前深浅模式换一套描边色：
 * GitHub 浅色用官方黑（#181717）、深色用近白；Gitee 浅色用官方红（#C71D23）、深色用亮红。
 */
@Composable
fun ProviderLogo(provider: String, size: Dp = 22.dp) {
    val dark = isAppThemeDark()
    val tint = when (provider) {
        "gitee" -> if (dark) Color(0xFFFF7A7F) else Color(0xFFC71D23)
        else -> if (dark) Color(0xFFF2F2F2) else Color(0xFF181717)
    }
    Image(
        painter = painterResource(
            if (provider == "gitee") R.drawable.ic_brand_gitee else R.drawable.ic_brand_github
        ),
        contentDescription = providerLabel(provider),
        colorFilter = ColorFilter.tint(tint),
        modifier = Modifier.size(size),
    )
}

/**
 * 备份密码说明卡片（配置页）。
 *
 * 密码默认加密保存在本机（EncryptedSharedPreferences），添加仓库时设置一次即可，
 * 之后备份/恢复自动使用；换机或清除后才会再次询问。
 */
@Composable
fun BackupPasswordInfoCard(
    saved: Boolean,
    onSet: () -> Unit,
    onClear: () -> Unit,
) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                AppIcons.Filled.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.backup_password_title), style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.weight(1f))
            StatusChip(
                stringResource(if (saved) R.string.backup_pwd_state_saved else R.string.backup_pwd_state_unset),
                saved
            )
        }
        Text(
            stringResource(R.string.backup_pwd_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 20.sp
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onSet, modifier = Modifier.weight(1f)) {
                Text(stringResource(if (saved) R.string.backup_pwd_change else R.string.backup_pwd_set))
            }
            if (saved) {
                OutlinedButton(onClick = onClear, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.backup_pwd_clear), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

/** 正在处理中的行内提示。文案由调用方经 stringResource 传入。 */
@Composable
fun BusyRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}

/**
 * 导入/导出模态进度对话框：progress 非空时显示，进行中不可关闭。
 *
 * 阶段文案与进度来自 ViewModel 的 [BackupProgress] 状态；完成/失败时 ViewModel 置空关闭，
 * 结果经既有 message → Toast 通道提示，这里不重复弹结果。
 */
@Composable
fun BackupProgressDialog(progress: BackupProgress?) {
    if (progress == null) return
    AlertDialog(
        // 模态：导入/导出进行中吞掉点击，禁止误触关闭导致用户以为已中断
        onDismissRequest = {},
        title = { Text(stringResource(R.string.backup_progress_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(progress.labelRes), style = MaterialTheme.typography.bodyMedium)
                val f = progress.fraction
                if (f == null) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(progress = { f.coerceIn(0f, 1f) }, Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = { },
    )
}

/** 令牌输入（PAT）区域。 */
@Composable
fun PatInput(
    provider: String,
    onAuthorize: (String) -> Unit,
    busy: Boolean,
) {
    var pat by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            stringResource(
                if (provider == "gitee") R.string.backup_pat_hint_gitee else R.string.backup_pat_hint_github
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = pat,
            onValueChange = { pat = it },
            placeholder = { Text(stringResource(R.string.backup_pat_placeholder)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = { onAuthorize(pat) }, enabled = !busy) {
            Text(stringResource(R.string.backup_pat_save))
        }
    }
}

/** GitHub 设备授权引导框。 */
@Composable
fun DeviceFlowDialog(
    uri: String,
    userCode: String,
    polling: Boolean,
    onCancel: () -> Unit,
) {
    val clipboard = LocalClipboard.current
    val clipboardScope = rememberCoroutineScope()
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.backup_browser_auth_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.backup_auth_step1))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        uri,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { clipboardScope.launch { clipboard.writePlainText(uri) } }) {
                        Icon(AppIcons.Filled.ContentCopy, contentDescription = stringResource(R.string.backup_copy_url_cd))
                    }
                }
                Text(stringResource(R.string.backup_auth_step2))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        userCode,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    // 设备授权码可劫持授权流程，与验证码同样按敏感内容处理（30s 自动清空）
                    IconButton(onClick = { copySensitive(ctx, userCode) }) {
                        Icon(AppIcons.Filled.ContentCopy, contentDescription = stringResource(R.string.backup_copy_code_cd))
                    }
                }
                if (polling) BusyRow(stringResource(R.string.backup_auth_waiting))
            }
        },
        confirmButton = { },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.common_cancel)) } }
    )
}

/**
 * 备份 / 恢复密码输入框。
 *
 * 注意：确认后把密码数组交给调用方，由调用方负责使用与擦除——这里不做 `fill('\u0000')`，
 * 否则需要「先拿密码、等用户选完文件再写」的流程（本机导出）会拿到一串空字符。
 * 换一个用途（标题变化）时输入框自动清空，避免把上一次的密码留在框里。
 */
@Composable
fun PasswordDialog(
    title: String,
    onConfirm: (CharArray) -> Unit,
    onDismiss: () -> Unit,
    note: String = "",
    withConfirm: Boolean = true,
) {
    var pwd by remember(title) { mutableStateOf("") }
    var confirm by remember(title) { mutableStateOf("") }
    val matched = !withConfirm || pwd == confirm
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (note.isNotBlank()) {
                    Text(
                        note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )
                }
                OutlinedTextField(
                    value = pwd,
                    onValueChange = { pwd = it },
                    label = { Text(stringResource(R.string.common_password)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (withConfirm) {
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { confirm = it },
                        label = { Text(stringResource(R.string.backup_pwd_reenter)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        isError = confirm.isNotEmpty() && confirm != pwd,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (confirm.isNotEmpty() && confirm != pwd) {
                        Text(
                            stringResource(R.string.backup_pwd_mismatch),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = pwd.isNotEmpty() && matched,
                onClick = { onConfirm(pwd.toCharArray()) }
            ) { Text(stringResource(R.string.common_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}

/** 通用确认框。title / text / confirmText 由调用方经 stringResource 传入。 */
@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmText: String,
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    confirmText,
                    color = if (destructive) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}

/** 小号状态标签。 */
@Composable
fun StatusChip(text: String, highlighted: Boolean) {
    Card(
        shape = RoundedCornerShape(6.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (highlighted) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}
