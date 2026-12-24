package com.qingshu.securitycenter.ui.codes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.qingshu.securitycenter.AppContainer
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.data.repository.TotpRepository
import com.qingshu.securitycenter.totp.TotpEntry
import com.qingshu.securitycenter.totp.TotpType
import com.qingshu.securitycenter.ui.backup.ConfirmDialog
import com.qingshu.securitycenter.ui.theme.BrandTopAppBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 令牌编辑页（独立全屏页面）。
 *
 * 原为令牌页内的 AlertDialog，改为导航路由后拥有自己的返回栈：系统返回键 /
 * 顶栏返回箭头都能退出，与项目里其它子页面一致。布局分两卡：
 * - 信息卡（secondaryContainer 底）：头像 + 名称 / 原名称 / 账号三行 + 大号实时代码与进度条；
 * - 设置卡（surfaceVariant 底）：名称 / 头像 / 标签 / 置顶编辑项。
 * 写入口径与原弹窗完全相同（本地暂存 → 保存时逐项比对再写；真正改动的字段会触发云端自动同步）。
 * 删除仍走二次确认；令牌删除不可撤销（云备份保留历史文件，但本机条目无法找回）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TokenEditScreen(navController: NavController, container: AppContainer, tokenId: Long) {
    val repo = container.totpRepository
    val scope = rememberCoroutineScope()
    val entries by repo.entries.collectAsState()
    val entry = entries.firstOrNull { it.id == tokenId }
    val defaultTag = stringResource(R.string.codes_tag_default)

    // 与列表页同口径：本地暂存，点「保存」才统一提交；返回 / 删除则丢弃
    var aliasText by remember(tokenId) { mutableStateOf("") }
    var iconKey by remember(tokenId) { mutableStateOf("") }
    var tagText by remember(tokenId) { mutableStateOf("") }
    var pinnedState by remember(tokenId) { mutableStateOf(false) }
    var showIconPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    // 条目异步加载：repo 的 entries 在入页前已 refresh，但独立页面可能从深层链接直达，
    // 故到位后再回填一次初值（tokenId 变化时才重置，避免编辑中被刷新覆盖）。
    LaunchedEffect(entry?.id) {
        entry?.let {
            aliasText = it.alias
            iconKey = it.icon
            tagText = it.tag.trim()
            pinnedState = it.pinned
        }
    }

    Scaffold(
        topBar = {
            BrandTopAppBar(
                title = stringResource(R.string.codes_edit_title),
                onBack = { navController.popBackStack() }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 2.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { showDeleteConfirm = true }) {
                        Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error)
                    }
                    Button(
                        onClick = {
                            val e = entry ?: return@Button
                            scope.launch {
                                // 仅在值真的变了时才写，避免无谓 refresh；改动的字段会触发云端自动同步。
                                if (aliasText.trim() != e.alias.trim()) repo.updateAlias(e.id, aliasText)
                                if (!iconKey.equals(e.icon, ignoreCase = true)) repo.updateIcon(e.id, iconKey)
                                if (tagText.trim() != e.tag.trim()) repo.updateTag(e.id, tagText)
                                if (pinnedState != e.pinned) repo.updatePinned(e.id, pinnedState)
                                navController.popBackStack()
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(stringResource(R.string.codes_actions_save)) }
                }
            }
        }
    ) { pad ->
        val current = entry
        if (current == null) {
            // 条目已不存在（别处删除 / 无效 id）：给出出口而不是空白页
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    stringResource(R.string.codes_edit_not_found),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                TextButton(onClick = { navController.popBackStack() }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            // ===== 信息卡：身份行 + 代码行分层（D+F 组合） =====
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    val (issuer, account) = splitLabel(current)
                    val alias = aliasText.trim()
                    // 标题跟随正在编辑的别名：改名时信息卡即时反映，所见即所得
                    val title = alias.ifBlank { issuer }
                    val original = issuer.takeIf { it.isNotBlank() && alias.isNotBlank() && issuer != alias }
                    val accountLine = account?.takeIf { it.isNotBlank() && it != issuer }
                    val previewGlyph = glyphForKey(iconKey)
                        ?: autoIconKey(issuer)?.let { glyphForKey(it) }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable { showIconPicker = true },
                            contentAlignment = Alignment.Center
                        ) {
                            if (previewGlyph != null) {
                                TokenIconContent(
                                    previewGlyph,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(26.dp)
                                )
                            } else {
                                Text(
                                    title.take(1),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleMedium)
                            if (original != null) {
                                Text(
                                    original,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.72f)
                                )
                            }
                            if (accountLine != null) {
                                Text(
                                    accountLine,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.72f)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.14f))
                    )
                    Spacer(Modifier.height(14.dp))
                    EditCodePanel(entry = current, repo = repo)
                }
            }

            Spacer(Modifier.height(14.dp))

            // ===== 设置卡：编辑项独立分组 =====
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            ) {
                Column(Modifier.padding(14.dp)) {
                    OutlinedTextField(
                        value = aliasText,
                        onValueChange = { aliasText = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.codes_alias_label)) },
                        supportingText = { Text(stringResource(R.string.codes_alias_empty_hint)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    // 头像：点按整行弹出完整图标面板（选择状态在信息卡头像上回显）
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable { showIconPicker = true }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            stringResource(R.string.codes_icon_section),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            stringResource(R.string.codes_icon_auto).takeIf { iconKey.isBlank() }
                                ?: iconKey,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = tagText,
                        onValueChange = { tagText = it },
                        singleLine = true,
                        label = { Text(stringResource(R.string.codes_tag_label)) },
                        supportingText = { Text(stringResource(R.string.codes_tag_empty_hint, defaultTag)) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    // 已有标签快捷选取：从全量令牌聚合（排除「未定义」占位组），点一下即填入。
                    val existingTags = aggregateTags(entries, defaultTag).map { it.first }.filter { it != defaultTag }
                    if (existingTags.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(R.string.codes_tag_existing),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            existingTags.forEach { t ->
                                val selected = tagText == t
                                Text(
                                    t,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.secondaryContainer
                                            else MaterialTheme.colorScheme.surface
                                        )
                                        .clickable { tagText = t }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            stringResource(R.string.codes_pin_label),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = pinnedState, onCheckedChange = { pinnedState = it })
                    }
                }
            }

            // 显式告知备份边界：删除令牌不影响云端历史备份
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.token_delete_backup_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showIconPicker) {
        IconPickerSheet(
            selectedKey = iconKey,
            onSelect = { iconKey = it; showIconPicker = false },
            onDismiss = { showIconPicker = false }
        )
    }

    if (showDeleteConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.codes_delete_confirm_title, entry?.displayName.orEmpty()),
            text = stringResource(R.string.codes_delete_confirm_text),
            confirmText = stringResource(R.string.common_delete),
            destructive = true,
            onConfirm = {
                showDeleteConfirm = false
                val e = entry ?: return@ConfirmDialog
                scope.launch {
                    repo.removeEntry(e.id)
                    navController.popBackStack()
                }
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

/**
 * 信息卡里的实时代码 + 进度条。
 *
 * 编辑页无 ViewModel，此处起一个轻量每秒 tick（页面在前台才走 LaunchedEffect，
 * 退出即取消）。码文本与临期用 [derivedStateOf] 按值订阅：tick 读在 lambda 内部，
 * 只有码或剩余秒数真的变了才重组这一块，不必让整张编辑表单跟着跳。
 * 口径与列表页 [CodeText] / [CountdownRing] 一致（分组、临期阈值）。
 */
@Composable
private fun EditCodePanel(entry: TotpEntry, repo: TotpRepository) {
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            tick++
        }
    }
    data class Snapshot(val code: String, val remaining: Int, val expiring: Boolean)
    val display by remember(entry) {
        derivedStateOf {
            @Suppress("UNUSED_VARIABLE") val ignored = tick
            val remaining = repo.remainingSeconds(entry)
            Snapshot(
                code = repo.currentCode(entry),
                remaining = remaining,
                expiring = entry.type != TotpType.HOTP && remaining <= EXPIRING_THRESHOLD_SEC
            )
        }
    }
    val onContainer = MaterialTheme.colorScheme.onSecondaryContainer
    val accent = if (display.expiring) MaterialTheme.colorScheme.error else onContainer
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            display.code.chunked(if (display.code.length % 4 == 0) 4 else 3).joinToString(" "),
            fontFamily = FontFamily.Monospace,
            fontSize = 28.sp,
            letterSpacing = 3.sp,
            textAlign = TextAlign.Start,
            color = accent,
            modifier = Modifier.weight(1f)
        )
        Text(
            stringResource(R.string.codes_refresh_in_fmt, display.remaining),
            style = MaterialTheme.typography.labelSmall,
            color = onContainer.copy(alpha = 0.72f)
        )
    }
    Spacer(Modifier.height(12.dp))
    val fraction = (display.remaining.toFloat() / entry.period.coerceAtLeast(1)).coerceIn(0f, 1f)
    Box(
        Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(onContainer.copy(alpha = 0.2f))
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .height(4.dp)
                .background(accent)
        )
    }
}

/** 头像图标选择面板：首项「自动」（空串，按 issuer 匹配品牌图标），其后是手动图标库。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IconPickerSheet(selectedKey: String, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        dragHandle = {
            Box(Modifier.padding(top = 14.dp, bottom = 2.dp)) {
                Box(
                    Modifier
                        .size(width = 36.dp, height = 4.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(2.dp))
                )
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                stringResource(R.string.codes_icon_section),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(14.dp))
            val autoSelected = selectedKey.isBlank()
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (autoSelected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .clickable { onSelect("") }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.codes_icon_auto),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (autoSelected) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.codes_icon_search)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            val keyword = query.trim()
            val filtered = TOKEN_ICON_CHOICES.filter { choice ->
                keyword.isEmpty() ||
                    choice.key.contains(keyword, ignoreCase = true) ||
                    stringResource(choice.labelRes).contains(keyword, ignoreCase = true)
            }
            if (filtered.isEmpty()) {
                Text(
                    stringResource(R.string.codes_icon_no_match),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }
            filtered.chunked(3).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { choice ->
                        val selected = selectedKey.equals(choice.key, ignoreCase = true)
                        val tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(76.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .clickable { onSelect(choice.key) }
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            glyphForKey(choice.key)?.let {
                                TokenIconContent(it, tint = tint, modifier = Modifier.size(24.dp))
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                stringResource(choice.labelRes),
                                style = MaterialTheme.typography.labelSmall,
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
