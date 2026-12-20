package com.qingshu.securitycenter.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.ui.icons.AppIcons

/** 外观设置：主题色色板 + 深浅模式单选。即时生效并持久化。 */
@Composable
fun ThemeSettingsDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_appearance_title)) },
        text = {
            Column {
                Text(stringResource(R.string.theme_color), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(10.dp))
                // 18 个预设按每行 6 个排布（基础 6 色 + 十二季节色）
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ThemePrefs.presets.chunked(6).forEach { rowPresets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            rowPresets.forEach { preset ->
                                val selected = ThemePrefs.seed == preset.color
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(preset.color)
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.outline
                                            },
                                            shape = CircleShape
                                        )
                                        .clickable { ThemePrefs.setSeed(preset.color) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            AppIcons.Filled.Check,
                                            contentDescription = stringResource(preset.labelRes),
                                            // 对勾随种子色亮度取黑/白：色板里有柳绿
                                            // (0xFFA3C65C)、桂金 (0xFFD2A24C) 这类浅色种子，
                                            // 固定白勾压在上面几乎看不见。
                                            tint = if (preset.color.luminance() > 0.5f) {
                                                Color.Black
                                            } else {
                                                Color.White
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text(stringResource(R.string.theme_mode_title), style = MaterialTheme.typography.labelLarge)
                ThemeMode.entries.forEach { m ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { ThemePrefs.setMode(m) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = ThemePrefs.mode == m,
                            onClick = { ThemePrefs.setMode(m) }
                        )
                        Text(stringResource(m.labelRes))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_done)) }
        }
    )
}
