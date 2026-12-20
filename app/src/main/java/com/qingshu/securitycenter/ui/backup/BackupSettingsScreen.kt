@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.qingshu.securitycenter.ui.backup

import android.app.Application
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.qingshu.securitycenter.AppContainer
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.ui.common.UiError
import kotlinx.coroutines.launch
import com.qingshu.securitycenter.backup.BACKUP_PROVIDERS
import com.qingshu.securitycenter.backup.BackupConfig
import com.qingshu.securitycenter.backup.BackupProvidersViewModel
import com.qingshu.securitycenter.backup.BackupProvidersVmFactory
import com.qingshu.securitycenter.backup.providerLabel
import com.qingshu.securitycenter.settings.LocalOnlyPrefs
import com.qingshu.securitycenter.ui.common.text
import com.qingshu.securitycenter.ui.icons.AppIcons
import com.qingshu.securitycenter.ui.navigation.Routes
import com.qingshu.securitycenter.ui.theme.BrandTopAppBar

/**
 * 备份首页：**已添加的备份仓库列表** + **本机 .qsc 文件备份**。
 *
 * 同一服务商可以添加多个仓库，每一行是一个独立仓库（自定义名称 + 仓库路径），
 * 行尾的删除按钮可以直接移除该仓库（只清本机配置，不动远端备份文件）。
 * 流程：这里添加仓库（选 GitHub / Gitee）→ [ProviderConfigScreen] 设置名称、仓库、令牌与密码 →
 * [ProviderBackupScreen] 查看并管理该仓库的备份列表。
 */
@Composable
fun BackupSettingsScreen(navController: NavController, container: AppContainer) {
    val ctx = LocalContext.current
    val vm: BackupProvidersViewModel = viewModel(
        factory = BackupProvidersVmFactory(
            ctx.applicationContext as Application,
            container.backupManager,
        )
    )
    var showPicker by remember { mutableStateOf(false) }
    var pendingRemove by remember { mutableStateOf<BackupConfig?>(null) }
    // security-crypto 迁移：检测到旧格式加密文件时显示一次性 banner。
    // 点「我知道了」删除旧文件（旧密文本机已无法解开），banner 随即消失。
    var showMigrationBanner by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { showMigrationBanner = container.backupSecrets.hasLegacyData() }
    val msg by vm.message.collectAsState()
    // 「纯本地模式」下云端备份默认被关闭，需用户在此页单独放行（就近原则）
    val localOnly by LocalOnlyPrefs.enabled.collectAsState()
    val cloudAllowed by LocalOnlyPrefs.allowCloudBackup.collectAsState()

    // 从 JSON 文件导入仓库配置（格式见 docs/back-demo.json）
    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> vm.importFromUri(uri) }

    // 导出当前所有已授权仓库配置为 JSON 文件（加密信封或明文裸数组）
    var showExportDialog by remember { mutableStateOf(false) }
    var pendingExportText by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val pendingDecrypt by vm.pendingDecrypt.collectAsState()
    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val text = pendingExportText
        pendingExportText = null
        if (uri == null || text == null) return@rememberLauncherForActivityResult
        // 写文件 + 结果提示都在 VM（IO + 进度框），这里只回调 SAF 结果
        scope.launch { vm.writeExportTo(uri, text) }
    }

    // 进入本屏时刷新一次（授权、启用、仓库都可能已变）
    LaunchedEffect(Unit) { vm.refresh() }

    // 回到本屏（含从单仓库页 / 配置页 pop 回来）时再次刷新：开启「自动同步」开关、
    // 授权、仓库名等已在子页变更，仅进入时的一次 refresh 在 pop 返回时未必重跑，
    // 会导致列表里「自动同步/手动」标签与授权状态要彻底退出重进才更新。
    // 用 Lifecycle ON_RESUME 兜底：无论导航如何重建，每次回到该屏都重读最新配置。
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) vm.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        // 首次进入若已处于 RESUMED（ON_RESUME 事件在注册前已触发），也立即刷新一次
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            vm.refresh()
        }
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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
                title = stringResource(R.string.settings_backup_title),
                onBack = { navController.popBackStack() },
                actions = {
                    // 云备份帮助入口 → 独立帮助页（使用守则 + JSON 示例 + 字段说明）
                    IconButton(onClick = { navController.navigate(Routes.BACKUP_HELP) }) {
                        Icon(
                            AppIcons.Filled.HelpOutline,
                            contentDescription = stringResource(R.string.backup_help_cd)
                        )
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
            // ---- 说明 ----
            SectionCard {
                Text(
                    stringResource(R.string.backup_intro),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 20.sp
                )
            }

            // ---- 一次性升级提示（旧加密格式迁移）----
            if (showMigrationBanner) {
                Card(
                    Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.backup_migration_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            stringResource(R.string.backup_migration_text),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            lineHeight = 18.sp
                        )
                        TextButton(
                            onClick = {
                                container.backupSecrets.clearLegacyData()
                                showMigrationBanner = false
                            }
                        ) {
                            Text(stringResource(R.string.backup_migration_dismiss))
                        }
                    }
                }
            }

            // ---- 纯本地模式：云端备份放行（唯一可在模式下恢复联网的功能）----
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.backup_cloud_allow_title),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(
                                when {
                                    localOnly && cloudAllowed -> R.string.backup_cloud_allow_allowed
                                    localOnly -> R.string.backup_cloud_allow_blocked
                                    else -> R.string.backup_cloud_allow_hint
                                }
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = cloudAllowed,
                        onCheckedChange = { LocalOnlyPrefs.setAllowCloudBackup(it) }
                    )
                }
            }

            // ---- 已添加的仓库 ----
            if (vm.configs.isEmpty()) {
                EmptyProvidersCard(onAdd = { showPicker = true })
            } else {
                vm.configs.forEach { cfg ->
                    RepoRow(
                        config = cfg,
                        authorized = vm.isAuthorized(cfg.provider),
                        onClick = { navController.navigate(Routes.detailRoute(cfg.id)) },
                        onDelete = { pendingRemove = cfg },
                    )
                }
                OutlinedButton(
                    onClick = { showPicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(AppIcons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.backup_repo_add))
                }
            }

            // ---- 本机文件备份（不依赖云端仓库）----
            LocalBackupCard(container)
        }
    }

    pendingRemove?.let { cfg ->
        ConfirmDialog(
            title = stringResource(R.string.backup_repo_delete_title, cfg.displayName),
            text = stringResource(R.string.backup_repo_delete_text),
            confirmText = stringResource(R.string.common_delete),
            destructive = true,
            onConfirm = {
                pendingRemove = null
                vm.remove(cfg)
            },
            onDismiss = { pendingRemove = null }
        )
    }

    if (showPicker) {
        ProviderPickerDialog(
            countOf = { vm.countOf(it) },
            onPick = { provider ->
                showPicker = false
                // 每次添加都是一个新的仓库配置（同一服务商可添加多个）
                navController.navigate(Routes.configRoute(vm.add(provider)))
            },
            onImportJson = {
                showPicker = false
                importJsonLauncher.launch(
                    // json 之外放宽到 text/* / octet-stream：不同厂商对 .json 的 MIME 注册不一致
                    arrayOf("application/json", "text/plain", "text/*", "application/octet-stream")
                )
            },
            onExportJson = {
                showPicker = false
                showExportDialog = true
            },
            onDismiss = { showPicker = false }
        )
    }

    if (showExportDialog) {
        ExportDialog(
            onConfirm = { pass ->
                showExportDialog = false
                // 生成文本走 IO + 进度框；生成完再打开 SAF 保存选择器
                scope.launch {
                    val text = vm.buildExportTextTracked(pass)
                    if (text == null) {
                        vm.setMessage(UiError.Res(R.string.backup_export_none))
                    } else {
                        pendingExportText = text
                        exportJsonLauncher.launch("qingshu-backup-config.json")
                    }
                }
            },
            onDismiss = { showExportDialog = false }
        )
    }

    if (pendingDecrypt != null) {
        DecryptDialog(
            onConfirm = { pass -> vm.importDecrypted(pass) },
            onDismiss = { vm.clearPendingDecrypt() }
        )
    }

    // 导入 / 导出任务进度（模态，进行中不可关闭；结束由 VM 置空并经 Toast 提示结果）
    BackupProgressDialog(vm.progress)
}

/** 导出配置文件对话框：默认口令加密，可切换为明文（带警告）。 */
@Composable
private fun ExportDialog(
    onConfirm: (passphrase: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var passphrase by remember { mutableStateOf("") }
    var plain by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_export_json_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.backup_export_json_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!plain) {
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text(stringResource(R.string.backup_export_passphrase_hint)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        stringResource(R.string.backup_export_plain_warn),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.backup_export_plain_switch),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = plain, onCheckedChange = { plain = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = plain || passphrase.isNotBlank(),
                onClick = { onConfirm(if (plain) null else passphrase) }
            ) { Text(stringResource(R.string.backup_export_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

/** 导入加密文件时索要口令的对话框。 */
@Composable
private fun DecryptDialog(
    onConfirm: (passphrase: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var passphrase by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_import_decrypt_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.backup_import_decrypt_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text(stringResource(R.string.backup_export_passphrase_hint)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = passphrase.isNotBlank(),
                onClick = { onConfirm(passphrase) }
            ) { Text(stringResource(R.string.backup_export_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

@Composable
private fun EmptyProvidersCard(onAdd: () -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                AppIcons.Filled.Cloud,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.backup_empty_title), style = MaterialTheme.typography.titleSmall)
        }
        Text(
            stringResource(R.string.backup_empty_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
            Icon(AppIcons.Filled.Add, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.backup_repo_add))
        }
    }
}

/** 单个仓库条目：服务商 logo / 自定义名称 / 仓库路径 / 状态 + 删除按钮。 */
@Composable
private fun RepoRow(
    config: BackupConfig,
    authorized: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProviderLogo(config.provider, size = 24.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(config.displayName, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(3.dp))
                Text(
                    "${providerLabel(config.provider)} · " +
                        config.repo.ifBlank { stringResource(R.string.backup_repo_unset) },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusChip(
                        stringResource(
                            if (authorized) R.string.backup_state_authorized
                            else R.string.backup_state_unauthorized
                        ),
                        authorized
                    )
                    StatusChip(
                        stringResource(
                            if (config.enabled) R.string.backup_state_autosync
                            else R.string.backup_state_manual
                        ),
                        config.enabled
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    AppIcons.Filled.Delete,
                    contentDescription = stringResource(R.string.backup_repo_delete_cd),
                    tint = MaterialTheme.colorScheme.error
                )
            }
            Icon(
                AppIcons.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 选择要添加的服务商；每次选择都会新建一个仓库配置。底部提供 JSON 文件批量导入入口。 */
@Composable
private fun ProviderPickerDialog(
    countOf: (String) -> Int,
    onPick: (provider: String) -> Unit,
    onImportJson: () -> Unit,
    onExportJson: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_repo_add)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.backup_add_intro),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                BACKUP_PROVIDERS.forEach { p ->
                    val count = countOf(p)
                    Card(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onPick(p) },
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProviderLogo(p, size = 22.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                providerLabel(p),
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            if (count > 0) {
                                Text(
                                    stringResource(R.string.backup_repo_count_badge, count),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // ---- JSON 批量导入入口 ----
                Text(
                    stringResource(R.string.backup_import_json_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Card(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onImportJson() },
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            AppIcons.Filled.UploadFile,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.backup_import_json_title),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                stringResource(R.string.backup_import_json_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                // ---- JSON 配置导出入口（位于导入下方）----
                Card(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onExportJson() },
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            AppIcons.Filled.FileDownload,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(R.string.backup_export_json_title),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                stringResource(R.string.backup_export_json_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}
