package com.qingshu.securitycenter.ui.codes

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.totp.Base32
import com.qingshu.securitycenter.totp.HashAlgorithm
import com.qingshu.securitycenter.ui.common.UiError
import com.qingshu.securitycenter.ui.common.readPlainText
import com.qingshu.securitycenter.ui.common.resolve
import com.qingshu.securitycenter.ui.icons.AppIcons
import kotlinx.coroutines.launch

/**
 * 添加验证条目底部弹窗（设计稿：ui mockup「添加验证条目重设计」）。
 * 两种模式：手动填写 / 粘贴 otpauth 链接。
 * 回调契约与旧 AddEntryDialog 一致：返回 null 表示成功并关闭，非 null 为错误提示。
 * 小组件（SegmentedRow/TypeCard/ChipRow 等）见 AddEntryWidgets.kt（B8 拆分）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddEntrySheet(
    onDismiss: () -> Unit,
    onAddUri: suspend (String) -> UiError?,
    onAddManual: suspend (String, String, HashAlgorithm, Int, Int, CodesViewModel.EntryType) -> UiError?
) {
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var mode by remember { mutableStateOf(0) } // 0=手动填写 1=粘贴链接
    var error by remember { mutableStateOf<UiError?>(null) }

    // 设计稿 .sheet：顶部圆角 16、抓手 36x4（outlineVariant）；头部行 = 标题 + 关闭钮
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        dragHandle = {
            Box(Modifier.padding(top = 14.dp, bottom = 2.dp)) {
                Box(
                    Modifier
                        .width(36.dp)
                        .height(4.dp)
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.addentry_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.common_close_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            SpacerHeight(6.dp)

            // 分段控件：手动填写 / 粘贴链接
            SegmentedRow(
                options = listOf(stringResource(R.string.addentry_mode_manual), stringResource(R.string.addentry_mode_link)),
                selected = mode,
                onSelect = { mode = it; error = null }
            )
            SpacerHeight(16.dp)

            if (mode == 0) {
                ManualForm(
                    onSubmit = { label, secret, algo, digits, period, type ->
                        scope.launch {
                            error = onAddManual(label, secret, algo, digits, period, type)
                        }
                    }
                )
            } else {
                LinkForm(
                    onSubmit = { uri ->
                        scope.launch {
                            error = onAddUri(uri)
                        }
                    }
                )
            }
            error?.let {
                SpacerHeight(8.dp)
                Text(it.resolve(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** 手动填写表单：基本信息 + 类型卡 + 高级参数折叠。 */
@Composable
private fun ManualForm(
    onSubmit: (String, String, HashAlgorithm, Int, Int, CodesViewModel.EntryType) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var showSecret by remember { mutableStateOf(false) }
    var type by remember { mutableStateOf(CodesViewModel.EntryType.TOTP) }
    var advanced by remember { mutableStateOf(false) }
    var digits by remember { mutableStateOf(6) }
    var period by remember { mutableStateOf(30) }
    var algo by remember { mutableStateOf(HashAlgorithm.SHA1) }
    val clipboard = LocalClipboard.current
    val clipboardScope = rememberCoroutineScope()

    SectionLabel(stringResource(R.string.addentry_section_basic))
    OutlinedTextField(
        value = label,
        onValueChange = { label = it },
        label = { Text(stringResource(R.string.addentry_label_label)) },
        placeholder = { Text(stringResource(R.string.addentry_label_placeholder)) },
        singleLine = true,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth().height(52.dp)
    )
    SpacerHeight(8.dp)

    // 密钥：等宽 + 粘贴/显示 + Base32 实时校验。
    // Base32.decode 逐字符扫描，按 secret 缓存，避免无关重组（如切换显示/折叠高级项）重复解码。
    val secretValid = remember(secret) { secret.isBlank() || runCatching { Base32.decode(secret) }.isSuccess }
    OutlinedTextField(
        value = secret,
        onValueChange = { secret = it },
        label = { Text(stringResource(R.string.addentry_secret_label)) },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
        visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        supportingText = {
            when {
                secret.isBlank() -> Text(stringResource(R.string.addentry_secret_hint_empty), style = MaterialTheme.typography.labelSmall)
                // 用 colorScheme.primary 而非写死绿色：深色模式下固定绿字对比度不可控
                secretValid -> Text(stringResource(R.string.addentry_secret_valid), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                else -> Text(stringResource(R.string.addentry_secret_invalid), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
            }
        },
        trailingIcon = {
            Row {
                IconButton(onClick = {
                    clipboardScope.launch { clipboard.readPlainText()?.let { secret = it.trim() } }
                }) {
                    Icon(AppIcons.Filled.ContentPaste, contentDescription = stringResource(R.string.common_paste_cd), tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = { showSecret = !showSecret }) {
                    Icon(
                        if (showSecret) AppIcons.Filled.VisibilityOff else AppIcons.Filled.Visibility,
                        contentDescription = if (showSecret) stringResource(R.string.addentry_hide_secret) else stringResource(R.string.addentry_show_secret),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        isError = !secretValid,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth()
    )
    SpacerHeight(14.dp)

    SectionLabel(stringResource(R.string.addentry_section_type))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TypeCard("TOTP", stringResource(R.string.addentry_type_totp_desc), type == CodesViewModel.EntryType.TOTP, Modifier.weight(1f)) { type = CodesViewModel.EntryType.TOTP }
        TypeCard("HOTP", stringResource(R.string.addentry_type_hotp_desc), type == CodesViewModel.EntryType.HOTP, Modifier.weight(1f)) { type = CodesViewModel.EntryType.HOTP }
        TypeCard("Steam", stringResource(R.string.addentry_type_steam_desc), type == CodesViewModel.EntryType.STEAM, Modifier.weight(1f)) { type = CodesViewModel.EntryType.STEAM }
    }
    if (type == CodesViewModel.EntryType.HOTP) {
        SpacerHeight(6.dp)
        Text(
            stringResource(R.string.addentry_hotp_note),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    SpacerHeight(14.dp)

    // 高级参数折叠：位数 / 周期 / 算法——设计稿为居中纯入口（.adv：主色文字 + chevron）
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { advanced = !advanced }
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(R.string.addentry_advanced),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        SpacerWidth(4.dp)
        Text(
            if (advanced) stringResource(R.string.addentry_collapse) else stringResource(R.string.addentry_expand),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    AnimatedVisibility(visible = advanced) {
        Column {
            ChipRow(stringResource(R.string.addentry_digits_label), listOf(6, 8), digits) { digits = it }
            if (type != CodesViewModel.EntryType.HOTP) {
                SpacerHeight(6.dp)
                ChipRow(stringResource(R.string.addentry_period_label), listOf(30, 60), period) { period = it }
            }
            SpacerHeight(6.dp)
            ChipRow(
                stringResource(R.string.addentry_algo_label),
                HashAlgorithm.values().toList(),
                algo,
                labelOf = { it.name }
            ) { algo = it }
        }
    }
    SpacerHeight(16.dp)

    Button(
        onClick = {
            onSubmit(label.trim(), secret.trim(), algo, digits, period, type)
        },
        enabled = label.isNotBlank() && secret.isNotBlank() && secretValid,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp)
    ) {
        Text(stringResource(R.string.addentry_add_btn))
    }
}

/** 粘贴 otpauth 链接表单：输入 + 剪贴板粘贴 + 解析预览。 */
@Composable
private fun LinkForm(
    onSubmit: (String) -> Unit
) {
    var uri by remember { mutableStateOf("") }
    val clipboard = LocalClipboard.current
    val clipboardScope = rememberCoroutineScope()
    // describeUri 做正则匹配 + URLDecoder，下方预览与按钮 enabled 各需要一次结果。
    // 按 uri 缓存，避免每次重组（击键）跑两遍解析。
    val uriResult = remember(uri) { describeUri(uri) }

    OutlinedTextField(
        value = uri,
        onValueChange = { uri = it },
        label = { Text(stringResource(R.string.addentry_uri_label)) },
        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        trailingIcon = {
            IconButton(onClick = {
                clipboardScope.launch { clipboard.readPlainText()?.let { uri = it.trim() } }
            }) {
                Icon(AppIcons.Filled.ContentPaste, contentDescription = stringResource(R.string.common_paste_cd), tint = MaterialTheme.colorScheme.primary)
            }
        },
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth().height(52.dp)
    )

    // 解析预览：空不显示；合法绿条，非法红条
    uriResult?.let { r ->
        SpacerHeight(8.dp)
        val (ok, msg) = when (r) {
            is UriParseResult.Invalid -> false to stringResource(r.reasonRes)
            is UriParseResult.Valid -> true to stringResource(R.string.addentry_uri_valid, r.type, r.label)
        }
        Text(
            text = if (ok) "✓ $msg" else "✕ $msg",
            style = MaterialTheme.typography.labelSmall,
            // 合法态走 primary / primaryContainer，与失败态的 error / errorContainer
            // 对称 —— 都来自 colorScheme，深浅模式自动正确。
            color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (ok) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                    RoundedCornerShape(8.dp)
                )
                .padding(horizontal = 10.dp, vertical = 8.dp)
        )
    }
    SpacerHeight(8.dp)
    Text(
        stringResource(R.string.addentry_scan_hint),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    SpacerHeight(16.dp)

    Button(
        onClick = { onSubmit(uri.trim()) },
        enabled = uriResult is UriParseResult.Valid,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp)
    ) {
        Text(stringResource(R.string.addentry_import_btn))
    }
}

/** otpauth URI 解析结果：合法返回类型与 label；非法返回原因词条 resId。 */
internal sealed interface UriParseResult {
    data class Invalid(@param:StringRes val reasonRes: Int) : UriParseResult
    data class Valid(val type: String, val label: String) : UriParseResult
}

// 预编译：describeUri 随 URI 输入框每次击键调用，此前每次都重新编译这两条正则。
private val URI_SHAPE_REGEX =
    Regex("^otpauth://(totp|hotp|steam)/([^?\\s]+)(\\?.*)?$", RegexOption.IGNORE_CASE)
private val SECRET_PARAM_REGEX = Regex("secret=([^&\\s]+)", RegexOption.IGNORE_CASE)

/** 解析 otpauth URI 供预览展示：null=未输入。 */
internal fun describeUri(uri: String): UriParseResult? {
    val u = uri.trim()
    if (u.isEmpty()) return null
    val m = URI_SHAPE_REGEX.find(u)
        ?: return UriParseResult.Invalid(R.string.addentry_uri_unrecognized)
    val type = m.groupValues[1].uppercase()
    val label = runCatching { java.net.URLDecoder.decode(m.groupValues[2], "UTF-8") }.getOrDefault(m.groupValues[2])
    val hasSecret = SECRET_PARAM_REGEX.containsMatchIn(m.groupValues[3])
    return if (!hasSecret) UriParseResult.Invalid(R.string.addentry_uri_missing_secret)
    else UriParseResult.Valid(type, label)
}
