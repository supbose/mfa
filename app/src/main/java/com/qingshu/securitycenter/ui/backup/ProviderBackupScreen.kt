@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.qingshu.securitycenter.ui.backup

import android.app.Application
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.qingshu.securitycenter.AppContainer
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.backup.BackupViewModel
import com.qingshu.securitycenter.backup.BackupVmFactory
import com.qingshu.securitycenter.backup.DEFAULT_KEEP_BACKUPS
import com.qingshu.securitycenter.backup.PasswordOp
import com.qingshu.securitycenter.backup.isBackupName
import com.qingshu.securitycenter.backup.providerLabel
import com.qingshu.securitycenter.ui.common.text
import com.qingshu.securitycenter.ui.icons.AppIcons
import com.qingshu.securitycenter.ui.navigation.Routes
import com.qingshu.securitycenter.ui.theme.BrandTopAppBar

/**
 * 仓库备份列表页：展示该仓库备份目录下的远端文件，并提供立即备份 / 恢复 / 删除。
 *
 * 备份密码默认使用本机保存的那份（配置页设置），只有本机没有或解不开时才弹框输入。
 */
@Composable
fun ProviderBackupScreen(
    navController: NavController,
    container: AppContainer,
    configId: String,
) {
    val ctx = LocalContext.current
    val vm: BackupViewModel = viewModel(
        key = "backup-repo-$configId",
        factory = BackupVmFactory(
            ctx.applicationContext as Application,
            container.backupManager,
            container.totpRepository,
            configId,
        )
    )
    val msg by vm.message.collectAsState()

    var pendingDelete by remember { mutableStateOf<String?>(null) }
    var showPruneConfirm by remember { mutableStateOf(false) }

    // 从配置页返回时重读配置（名称/仓库/目录/启用可能已改）并刷新授权与远端列表。
    // 本屏无编辑表单，整体回填安全；不重读会显示进页时的旧快照。
    LaunchedEffect(Unit) {
        vm.reload()
        vm.refreshBackups()
    }

    LaunchedEffect(msg) {
        msg?.let {
            Toast.makeText(ctx, it.text(ctx), Toast.LENGTH_LONG).show()
            vm.clearMessage()
        }
    }

    Scaffold(
        topBar = {
            BrandTopAppBar(
                title = vm.title,
                onBack = { navController.popBackStack() },
                actions = {
                    IconButton(onClick = { navController.navigate(Routes.configRoute(configId)) }) {
                        Icon(AppIcons.Filled.Settings, contentDescription = stringResource(R.string.backup_config_cd))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // ---- 状态 ----
            SectionCard(title = stringResource(R.string.backup_section_location)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProviderLogo(vm.provider, size = 22.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(vm.title, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.width(8.dp))
                    StatusChip(providerLabel(vm.provider), highlighted = false)
                }
                InfoRow(stringResource(R.string.backup_info_repo), vm.repoName.ifBlank { stringResource(R.string.backup_state_unset) })
                InfoRow(stringResource(R.string.backup_info_branch), vm.branch)
                InfoRow(stringResource(R.string.backup_info_dir), vm.dir)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusChip(
                        stringResource(if (vm.authorized) R.string.backup_state_authorized else R.string.backup_state_unauthorized),
                        vm.authorized
                    )
                    StatusChip(
                        stringResource(if (vm.enabled) R.string.backup_state_autosync else R.string.backup_state_manual),
                        vm.enabled
                    )
                    StatusChip(
                        stringResource(if (vm.passwordSaved) R.string.backup_state_pwd_saved else R.string.backup_state_pwd_ask),
                        vm.passwordSaved
                    )
                }
                if (!vm.ready) {
                    Text(
                        stringResource(if (!vm.authorized) R.string.backup_need_auth else R.string.backup_need_config),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    Button(
                        onClick = { navController.navigate(Routes.configRoute(configId)) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.backup_goto_config)) }
                }
            }

            // ---- 操作 ----
            SectionCard(title = stringResource(R.string.backup_section_actions)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 本机已存密码时直接执行，不再弹框
                    Button(
                        onClick = vm::requestBackup,
                        enabled = vm.ready && !vm.busy,
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.backup_action_backup_now)) }
                    OutlinedButton(
                        onClick = vm::requestRestore,
                        enabled = vm.ready && !vm.busy,
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.backup_action_restore_latest)) }
                }
                OutlinedButton(
                    onClick = vm::refreshBackups,
                    enabled = vm.ready && !vm.busy && !vm.loadingList,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(AppIcons.Filled.Refresh, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.backup_refresh_list))
                }
                // 保留策略（P1-3）：备份文件只增不减，提供手动清理入口（备份成功后也会自动裁剪）
                OutlinedButton(
                    onClick = { showPruneConfirm = true },
                    enabled = vm.ready && !vm.busy && !vm.loadingList,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.backup_prune_action, DEFAULT_KEEP_BACKUPS))
                }
                if (vm.busy) BusyRow(stringResource(R.string.common_busy))
                else if (vm.loadingList) BusyRow(stringResource(R.string.backup_list_loading_remote))
            }

            // ---- 备份文件列表 ----
            SectionCard(title = stringResource(R.string.backup_section_list)) {
                when {
                    vm.loadingList && vm.remoteKeys.isEmpty() ->
                        Text(
                            stringResource(R.string.backup_list_reading),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                    vm.remoteKeys.isEmpty() ->
                        Text(
                            stringResource(R.string.backup_list_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 20.sp
                        )

                    else -> vm.remoteKeys.forEach { key ->
                        RemoteFileRow(
                            key = key,
                            onRestore = { vm.restoreBackup(key) },
                            onDelete = { pendingDelete = key },
                            enabled = !vm.busy
                        )
                    }
                }
            }

            Text(
                stringResource(R.string.backup_list_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )
        }
    }

    vm.manualPasswordOp?.let { op ->
        PasswordDialog(
            title = stringResource(
                if (op == PasswordOp.BACKUP) R.string.backup_password_title
                else R.string.backup_pwd_dialog_restore
            ),
            note = vm.manualPasswordHintRes?.let { stringResource(it) } ?: "",
            withConfirm = op == PasswordOp.BACKUP,
            onConfirm = { pwd ->
                vm.dismissPasswordPrompt()
                if (op == PasswordOp.BACKUP) vm.doBackup(pwd) else vm.submitRestorePassword(pwd)
            },
            onDismiss = vm::dismissPasswordPrompt
        )
    }

    pendingDelete?.let { key ->
        ConfirmDialog(
            title = stringResource(R.string.backup_delete_cloud_title),
            text = stringResource(R.string.backup_delete_cloud_text, key),
            confirmText = stringResource(R.string.common_delete),
            destructive = true,
            onConfirm = {
                pendingDelete = null
                vm.removeBackup(key)
            },
            onDismiss = { pendingDelete = null }
        )
    }

    if (showPruneConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.backup_prune_confirm_title),
            text = stringResource(R.string.backup_prune_confirm_text, DEFAULT_KEEP_BACKUPS),
            confirmText = stringResource(R.string.backup_prune_confirm_ok),
            destructive = true,
            onConfirm = {
                showPruneConfirm = false
                vm.pruneBackups()
            },
            onDismiss = { showPruneConfirm = false }
        )
    }

    // 云端备份 / 恢复进度（模态，进行中不可关闭；结束由 VM 置空并经 Toast 提示结果）
    BackupProgressDialog(vm.progress)
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(64.dp)
        )
        Text(value, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
    }
}

/** 单个远端备份文件行：恢复 / 删除。 */
@Composable
private fun RemoteFileRow(
    key: String,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
    enabled: Boolean,
) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                AppIcons.Filled.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(key, style = MaterialTheme.typography.bodyMedium)
                Text(
                    backupTimeLabel(key),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onRestore, enabled = enabled) {
                Icon(
                    AppIcons.Filled.Restore,
                    contentDescription = stringResource(R.string.backup_restore_this_cd),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onDelete, enabled = enabled) {
                Icon(
                    AppIcons.Filled.Delete,
                    contentDescription = stringResource(R.string.common_delete),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

/**
 * 备份文件名的时间解析正则：`2026-9-13-16-12-4.qsc` → 六个时间分量。
 *
 * 必须是**文件级常量**——写在 [backupTimeLabel] 体内会在每次重组时重新编译，
 * 而该函数对列表中的每一行都会调用一次。
 */
private val BACKUP_NAME_TIME_REGEX =
    Regex("""^(\d{4})-(\d{1,2})-(\d{1,2})-(\d{1,2})-(\d{1,2})-(\d{1,2})\.qsc$""")

/** 把 `2026-9-13-16-12-4.qsc` 这样的文件名翻译成「2026-9-13 16:12:04 备份」。 */
@Composable
private fun backupTimeLabel(key: String): String {
    val m = BACKUP_NAME_TIME_REGEX.find(key) ?: return stringResource(
        if (isBackupName(key)) R.string.backup_file_type_qsc else R.string.backup_file_type_other
    )
    val (y, mo, d, h, mi, s) = m.destructured
    return stringResource(
        R.string.backup_file_name_fmt,
        y,
        mo.padStart(2, '0'),
        d.padStart(2, '0'),
        h.padStart(2, '0'),
        mi.padStart(2, '0'),
        s.padStart(2, '0'),
    )
}
