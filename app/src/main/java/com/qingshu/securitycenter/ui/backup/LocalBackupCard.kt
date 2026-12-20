@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.qingshu.securitycenter.ui.backup

import android.app.Application
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.qingshu.securitycenter.AppContainer
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.backup.LocalBackupViewModel
import com.qingshu.securitycenter.backup.LocalBackupVmFactory
import com.qingshu.securitycenter.backup.LocalPasswordOp
import com.qingshu.securitycenter.ui.common.text
import com.qingshu.securitycenter.ui.icons.AppIcons

/**
 * `.qsc` 备份文件在系统文件选择器里使用的 MIME。
 *
 * Android 的 SAF 不支持按扩展名过滤，只能按 MIME：`.qsc` 不是系统已知扩展名，
 * 系统会把它归为 `application/octet-stream`，因此用这个 MIME 打开选择器时，
 * 效果就是「默认只列出 .qsc 这类未知类型的备份文件」，png / txt / json 会被置灰。
 */
private const val MIME_QSC = "application/octet-stream"

/**
 * 本机 `.qsc` 文件备份卡片：**不依赖任何云端仓库**，直接把令牌导出成一个加密文件，
 * 或从本机文件恢复。
 *
 * 与云端备份共用同一套加密信封，因此云端仓库里下载下来的 `.qsc` 也能在这里恢复。
 */
@Composable
fun LocalBackupCard(container: AppContainer) {
    val ctx = LocalContext.current
    val vm: LocalBackupViewModel = viewModel(
        factory = LocalBackupVmFactory(
            ctx.applicationContext as Application,
            container.backupManager,
            container.totpRepository,
        )
    )
    val msg by vm.message.collectAsState()

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(MIME_QSC)
    ) { uri -> vm.onExportTarget(uri) }

    val pickLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> vm.onImportFile(uri) }

    LaunchedEffect(msg) {
        msg?.let {
            Toast.makeText(ctx, it.text(ctx), Toast.LENGTH_LONG).show()
            vm.clearMessage()
        }
    }

    // 密码就绪后（本机已存 / 刚在密码框里设置）再打开系统「保存文件」选择器
    LaunchedEffect(vm.exportRequest) {
        vm.exportRequest?.let { saveLauncher.launch(it) }
    }

    // 计数器递增时打开「选择文件」选择器（默认只列 .qsc 这一类未知类型文件）
    LaunchedEffect(vm.importRequest) {
        if (vm.importRequest > 0) pickLauncher.launch(arrayOf(MIME_QSC))
    }

    SectionCard(title = stringResource(R.string.backup_local_title)) {
        Text(
            stringResource(R.string.backup_local_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            lineHeight = 20.sp
        )
        Button(
            onClick = vm::requestExport,
            enabled = !vm.busy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(AppIcons.Filled.FileDownload, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.backup_local_export))
        }
        OutlinedButton(
            onClick = vm::requestImport,
            enabled = !vm.busy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(AppIcons.Filled.FileOpen, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.backup_local_restore))
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusChip(
                stringResource(
                    if (vm.passwordSaved) R.string.backup_local_state_saved
                    else R.string.backup_local_state_unset
                ),
                vm.passwordSaved
            )
            Spacer(Modifier.weight(1f))
            if (vm.passwordSaved) {
                TextButton(onClick = vm::clearSavedPassword) {
                    Text(stringResource(R.string.backup_pwd_clear), color = MaterialTheme.colorScheme.error)
                }
            }
        }
        if (vm.busy) BusyRow(stringResource(R.string.backup_local_busy))
    }

    vm.passwordOp?.let { op ->
        PasswordDialog(
            title = stringResource(
                if (op == LocalPasswordOp.EXPORT) R.string.backup_local_pwd_export
                else R.string.backup_local_pwd_restore
            ),
            note = vm.passwordHintRes?.let { stringResource(it) } ?: "",
            withConfirm = op == LocalPasswordOp.EXPORT,
            onConfirm = vm::submitPassword,
            onDismiss = vm::dismissPasswordPrompt,
        )
    }

    // 本机导入/导出进度（模态，结束由 VM 置空并经 Toast 提示结果）
    BackupProgressDialog(vm.progress)
}
