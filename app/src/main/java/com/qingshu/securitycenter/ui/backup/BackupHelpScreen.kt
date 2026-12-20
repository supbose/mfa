@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.qingshu.securitycenter.ui.backup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.ui.theme.BrandTopAppBar

/**
 * 云备份帮助页：使用守则 + JSON 配置文件示例（等宽字体）+ 字段说明。
 * 内容全部来自字符串资源（中英双语），JSON 示例与语言无关，直接内置。
 */
@Composable
fun BackupHelpScreen(navController: NavController) {
    Scaffold(
        topBar = {
            BrandTopAppBar(
                title = stringResource(R.string.backup_help_title),
                onBack = { navController.popBackStack() }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                stringResource(R.string.backup_help_rules_title),
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                stringResource(R.string.backup_help_rules_content),
                style = MaterialTheme.typography.bodySmall,
                lineHeight = 18.sp
            )
            Text(
                stringResource(R.string.backup_help_json_title),
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                HELP_JSON_SAMPLE,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )
            Text(
                stringResource(R.string.backup_help_fields_title),
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                stringResource(R.string.backup_help_fields_content),
                style = MaterialTheme.typography.bodySmall,
                lineHeight = 18.sp
            )
        }
    }
}

/** 帮助页里的 JSON 配置示例（与语言无关，与 RepoImport 解析格式一致）。 */
private const val HELP_JSON_SAMPLE = """[
  {
    "name": "青数官方仓库",
    "type": "github",
    "repo": "owner/repo",
    "token": "ghp_xxxxxxxxxxxx",
    "branch": "main",
    "dir": "/qingshu-backup"
  }
]"""
