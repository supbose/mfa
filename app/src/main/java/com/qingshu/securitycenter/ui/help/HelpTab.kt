package com.qingshu.securitycenter.ui.help

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.ui.common.SettingsSectionHeader
import com.qingshu.securitycenter.ui.theme.BrandTopAppBar

/**
 * 帮助页（独立路由页）：从「我的 → 关于 → 帮助」进入。
 * 原为底部导航「帮助」tab，导航栏中间让位给扫描入口后迁至此处；内容复用 [HelpTab]。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(navController: NavController) {
    Scaffold(
        topBar = {
            BrandTopAppBar(
                title = stringResource(R.string.nav_help),
                onBack = { navController.popBackStack() }
            )
        }
    ) { padding ->
        HelpTab(Modifier.padding(padding))
    }
}

/** 一条功能说明：问题（标题）+ 答案（用途/操作/场景/注意 四段，\n 分行）。 */
private data class Faq(val q: Int, val a: Int)

/** 帮助页分组：组标题 + 该组的功能条目。 */
private data class FaqSection(val title: Int, val faqs: List<Faq>)

// 按使用场景分组：令牌日常 → 备份恢复链路 → 安全边界 → 扩展功能。
// 新增功能时在对应分组追加一条 Faq 并在 strings.xml 补中英文案即可。
private val sections = listOf(
    FaqSection(
        R.string.help_sec_tokens,
        listOf(
            Faq(R.string.help_faq_add_token_q, R.string.help_faq_add_token_a),
            Faq(R.string.help_faq_code_refresh_q, R.string.help_faq_code_refresh_a),
            Faq(R.string.help_faq_manage_token_q, R.string.help_faq_manage_token_a),
        )
    ),
    FaqSection(
        R.string.help_sec_backup,
        listOf(
            Faq(R.string.help_faq_local_backup_q, R.string.help_faq_local_backup_a),
            Faq(R.string.help_faq_cloud_backup_q, R.string.help_faq_cloud_backup_a),
            Faq(R.string.help_faq_backup_restore_q, R.string.help_faq_backup_restore_a),
            Faq(R.string.help_faq_verify_backup_q, R.string.help_faq_verify_backup_a),
            Faq(R.string.help_faq_forgot_password_q, R.string.help_faq_forgot_password_a),
        )
    ),
    FaqSection(
        R.string.help_sec_security,
        listOf(
            Faq(R.string.help_faq_backup_security_q, R.string.help_faq_backup_security_a),
            Faq(R.string.help_faq_app_lock_q, R.string.help_faq_app_lock_a),
            Faq(R.string.help_faq_local_only_q, R.string.help_faq_local_only_a),
        )
    ),
    FaqSection(
        R.string.help_sec_more,
        listOf(
            Faq(R.string.help_faq_scan_login_q, R.string.help_faq_scan_login_a),
            Faq(R.string.help_faq_time_sync_q, R.string.help_faq_time_sync_a),
            Faq(R.string.help_faq_floating_q, R.string.help_faq_floating_a),
        )
    ),
)

/** 帮助页：功能使用指南（分组标题 + 功能卡片列表，每张卡片为 用途/操作/场景/注意 四段）。文案统一在 strings.xml 词表（Issue 23）。 */
@Composable
fun HelpTab(modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { Spacer(Modifier.height(10.dp)) }
        sections.forEach { section ->
            item(key = section.title) {
                SettingsSectionHeader(stringResource(section.title))
            }
            items(section.faqs.size) { i ->
                val (q, a) = section.faqs[i]
                Card(
                    shape = RoundedCornerShape(10.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(
                            stringResource(q),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            stringResource(a),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 20.sp
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
