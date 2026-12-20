package com.qingshu.securitycenter.ui.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.qingshu.securitycenter.R

/**
 * 语言选择对话框：跟随系统 / 简体中文 / English，三选一即时生效并持久化。
 *
 * 落点为平台 per-app locale（AppCompatDelegate.setApplicationLocales）：
 * - API 26-32：由 Manifest 的 autoStoreLocales 声明自动持久化，并重建 Activity 应用新语言；
 * - API 33+：直接写入系统 LocaleManager，系统设置「应用语言」入口同步可见。
 * 重建后 rememberNavController / rememberSaveable 恢复当前页面、输入与滚动状态。
 *
 * 「跟随系统」= 清空应用级 locale 覆盖，交回资源匹配（系统 en → values-en，
 * 系统中文/其他语言 → 默认中文）。
 */
/**
 * 应用支持的语言清单：`tag → 显示名资源`，tag 为 null 表示「跟随系统」。
 *
 * 这是**唯一事实源**：选择弹窗的条目、设置页当前语言的显示名，都从这张表取。
 * 加语言只需在这里加一行。
 */
private val LANGUAGE_OPTIONS: List<Pair<String?, Int>> = listOf(
    null to R.string.settings_language_system,
    "zh-CN" to R.string.language_name_zh,
    "en" to R.string.language_name_en
)

/**
 * 当前 locale tag → 显示名资源。
 *
 * 用**精确匹配**而非 `tags.startsWith("zh")` 这种前缀粗判：后者会把 zh-TW / zh-HK
 * （繁体）也标成「简体中文」，而繁体并不在本应用的支持清单里。查不到的未知 tag
 * 一律回落英文 —— 宁可显示成 English，也不要把一种语言错标成另一种。
 */
internal fun languageLabelRes(tags: String): Int {
    if (tags.isEmpty()) return R.string.settings_language_system
    return LANGUAGE_OPTIONS
        .firstOrNull { (tag, _) -> tag != null && tags.equals(tag, ignoreCase = true) }
        ?.second
        ?: R.string.language_name_en
}

@Composable
fun LanguageSettingsDialog(
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit
) {
    val currentTags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_language_title)) },
        text = {
            Column {
                LANGUAGE_OPTIONS.forEach { (tag, labelRes) ->
                    val selected = if (tag == null) currentTags.isEmpty() else currentTags.startsWith(tag)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                onSelect(tag)
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = {
                                onDismiss()
                                onSelect(tag)
                            }
                        )
                        Text(stringResource(labelRes), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_done)) }
        }
    )
}
