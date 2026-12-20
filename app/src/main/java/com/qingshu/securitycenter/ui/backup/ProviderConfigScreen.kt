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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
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
import com.qingshu.securitycenter.backup.providerLabel
import com.qingshu.securitycenter.ui.common.text
import com.qingshu.securitycenter.ui.icons.AppIcons
import com.qingshu.securitycenter.ui.navigation.Routes
import com.qingshu.securitycenter.ui.theme.BrandTopAppBar

/** 密码框的用途：仅设置（用户主动点「设置密码」）/ 保存前的首次设置（保存后自动进入备份列表）。 */
private enum class PasswordTarget { SET, SAVE }

/**
 * 备份仓库配置页：名称 / 仓库 / 分支 / 目录 + 授权 + 备份密码 + 启用开关。
 *
 * 保存后进入该仓库对应的 **备份列表页**（[ProviderBackupScreen]）。
 */
@Composable
fun ProviderConfigScreen(
    navController: NavController,
    container: AppContainer,
    configId: String,
) {
    val ctx = LocalContext.current
    val vm: BackupViewModel = viewModel(
        key = "backup-config-$configId",
        factory = BackupVmFactory(
            ctx.applicationContext as Application,
            container.backupManager,
            container.totpRepository,
            configId,
        )
    )
    val msg by vm.message.collectAsState()
    var showRemove by remember { mutableStateOf(false) }
    var passwordTarget by remember { mutableStateOf<PasswordTarget?>(null) }

    LaunchedEffect(msg) {
        msg?.let {
            Toast.makeText(ctx, it.text(ctx), Toast.LENGTH_SHORT).show()
            vm.clearMessage()
        }
    }

    fun goToBackupList() {
        navController.navigate(Routes.detailRoute(configId)) {
            popUpTo(Routes.configRoute(configId)) { inclusive = true }
        }
    }

    /** 保存后先做一次仓库预检（令牌读写权限 / 分支是否存在），通过才进入备份列表。 */
    fun saveThenVerify() {
        vm.verifyRepo { ok -> if (ok) goToBackupList() }
    }

    Scaffold(
        topBar = {
            BrandTopAppBar(
                title = stringResource(R.string.backup_config_title, vm.title),
                onBack = { navController.popBackStack() }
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
            // ---- 仓库配置 ----
            SectionCard(title = stringResource(R.string.backup_section_repo)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProviderLogo(vm.provider, size = 22.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.backup_to_provider, providerLabel(vm.provider)),
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                TextField(
                    value = vm.displayName,
                    onValueChange = vm::onName,
                    label = { Text(stringResource(R.string.backup_field_name)) },
                    placeholder = { Text(stringResource(R.string.backup_field_name_ph)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                TextField(
                    value = vm.repoName,
                    onValueChange = vm::onRepo,
                    label = { Text(stringResource(R.string.backup_field_repo)) },
                    placeholder = { Text(stringResource(R.string.backup_field_repo_ph)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                TextField(
                    value = vm.branch,
                    onValueChange = vm::onBranch,
                    label = { Text(stringResource(R.string.backup_info_branch)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                TextField(
                    value = vm.dir,
                    onValueChange = vm::onDir,
                    label = { Text(stringResource(R.string.backup_field_dir)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    stringResource(R.string.backup_multi_repo_hint, providerLabel(vm.provider)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // ---- 授权 ----
            SectionCard(title = stringResource(R.string.backup_section_auth)) {
                if (vm.authorized) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            AppIcons.Filled.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(
                                R.string.backup_auth_as,
                                vm.authorizedAs.ifBlank { providerLabel(vm.provider) }
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = vm::revoke) {
                            Text(stringResource(R.string.backup_revoke), color = MaterialTheme.colorScheme.error)
                        }
                    }
                } else {
                    if (vm.provider == "github" && vm.githubClientId.isNotBlank()) {
                        Button(onClick = vm::startDeviceFlow, enabled = !vm.busy) {
                            Icon(AppIcons.Filled.Cloud, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.backup_browser_auth))
                        }
                        Text(
                            stringResource(R.string.backup_browser_auth_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    PatInput(
                        provider = vm.provider,
                        onAuthorize = vm::authorizePat,
                        busy = vm.busy
                    )
                    Text(
                        stringResource(R.string.backup_token_validate_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp
                    )
                }
            }

            // ---- 备份密码 ----
            BackupPasswordInfoCard(
                saved = vm.passwordSaved,
                onSet = { passwordTarget = PasswordTarget.SET },
                onClear = vm::clearSavedPassword,
            )

            // ---- 启用 ----
            SectionCard {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.backup_enable_title), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(if (vm.ready) R.string.backup_enable_ready else R.string.backup_enable_not_ready),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = vm.enabled,
                        onCheckedChange = vm::applyEnabled,
                        enabled = vm.ready
                    )
                }
            }

            // ---- 保存 ----
            Button(
                onClick = {
                    if (!vm.save()) return@Button
                    // 还没设置备份密码时，在离开配置页前先设置一次
                    if (!vm.passwordSaved) passwordTarget = PasswordTarget.SAVE else saveThenVerify()
                },
                enabled = !vm.busy,
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.backup_save_and_view)) }
            if (vm.busy) BusyRow(stringResource(R.string.backup_validating))

            OutlinedButton(
                onClick = { showRemove = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.backup_remove_repo), color = MaterialTheme.colorScheme.error)
            }

            Text(
                stringResource(R.string.backup_remove_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp
            )
        }
    }

    passwordTarget?.let { target ->
        PasswordDialog(
            title = stringResource(
                if (vm.passwordSaved) R.string.backup_pwd_dialog_change else R.string.backup_pwd_dialog_set
            ),
            note = stringResource(R.string.backup_pwd_note_local),
            onConfirm = { pwd ->
                passwordTarget = null
                vm.setPassword(pwd)
                if (target == PasswordTarget.SAVE) saveThenVerify()
            },
            onDismiss = { passwordTarget = null }
        )
    }

    if (showRemove) {
        ConfirmDialog(
            title = stringResource(R.string.backup_remove_title, vm.title),
            text = stringResource(R.string.backup_remove_text),
            confirmText = stringResource(R.string.backup_remove_confirm),
            destructive = true,
            onConfirm = {
                showRemove = false
                vm.removeConfig()
                navController.popBackStack(Routes.BACKUP, false)
            },
            onDismiss = { showRemove = false }
        )
    }

    if (vm.showDeviceFlow) {
        DeviceFlowDialog(
            uri = vm.deviceUri,
            userCode = vm.deviceUserCode,
            polling = vm.polling,
            onCancel = vm::cancelDeviceFlow
        )
    }
}
