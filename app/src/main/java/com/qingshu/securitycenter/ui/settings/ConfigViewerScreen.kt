package com.qingshu.securitycenter.ui.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.qingshu.securitycenter.BuildConfig
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.auth.AppLock
import com.qingshu.securitycenter.auth.AppLockPrefs
import com.qingshu.securitycenter.backup.BackupPrefs
import com.qingshu.securitycenter.settings.LocalOnlyPrefs
import com.qingshu.securitycenter.ui.common.SettingsSectionHeader
import com.qingshu.securitycenter.ui.theme.BrandTopAppBar
import com.qingshu.securitycenter.ui.theme.ThemePrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 应用配置查看页（隐藏入口：「我的 → 关于」长按 10 秒进入）。
 *
 * 完整列出构建期（BuildConfig）与运行时（各 Prefs）配置项的参数键名、中文名与当前值，
 * 仅用于排障与部署核对，不做任何编辑入口。设计约定：
 * - 只列 APK 内真实有值的项：构建期/CI 参数（签名口令、令牌、CI 变量、Python 解释器等）
 *   不进 APK、运行时读不到，一律不上本页；被合并的地址参数以最终生效值展示。
 * - 每条同时显示参数键名（BuildConfig 字段名 / Prefs 键名），便于对照 docs/参数配置参考.md 逐项核对。
 * - 敏感字段（口令 / 密钥 / 令牌 / 盐 / 哈希等）一律不收集，且渲染前再按字段名
 *   过一遍掩码规则双保险；应用锁只展示布尔开关，绝不触碰口令哈希本身。
 * - 云备份仓库只显示数量，不展开仓库配置内容（内含令牌）。
 */
/** 单条配置项：参数键名 + 中文名 + 当前值。 */
private data class ConfigItem(val key: String, val name: String, val value: String)

/** 配置分组：标题 + 组内条目。 */
private data class ConfigSection(val title: String, val items: List<ConfigItem>)

/** 敏感字段名判定：命中则值强制掩码（双保险，正常收集路径本就不含敏感字段）。 */
private val SENSITIVE_NAME = Regex(
    "(?i)(pass(word)?|secret|token|salt|hash|passphrase|keystore|pin|api[_-]?key)"
)

@Composable
fun ConfigViewerScreen(navController: NavController) {
    val context = LocalContext.current

    // 云备份仓库计数：BackupPrefs 是整体 JSON 读（SharedPreferences + 磁盘 I/O），
    // 走 IO 域取数，避免拖慢本页首帧；只取数量，不展开仓库内容（内含令牌）。
    val backupCounts by produceState(initialValue = 0 to 0) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val all = BackupPrefs(context).all()
                all.size to all.count { it.enabled }
            }.getOrDefault(0 to 0)
        }
    }

    val onStr = stringResource(R.string.config_viewer_on)
    val offStr = stringResource(R.string.config_viewer_off)
    val maskStr = stringResource(R.string.config_viewer_masked)
    val notSetStr = stringResource(R.string.config_viewer_not_set)
    // 布尔开关（开启/关闭）不可能是秘密，不做掩码——
    // 否则「已设置锁屏密码 = 关闭」这类状态项会被字段名正则误伤。
    val booleanValues = setOf(onStr, offStr)
    val langSystemStr = stringResource(R.string.config_viewer_lang_system)
    val themeModeLabel = stringResource(ThemePrefs.mode.labelRes)
    val language = AppCompatDelegate.getApplicationLocales()
        .toLanguageTags()
        .ifEmpty { langSystemStr }

    fun bool(v: Boolean): String = if (v) onStr else offStr

    /** 收集一条配置项：空值显式标注「未配置」（空白行像渲染遗漏）；字段名命中敏感规则且值非布尔开关时，以掩码替代值。 */
    fun cfg(key: String, name: String, value: String): ConfigItem =
        ConfigItem(
            key,
            name,
            when {
                value.isBlank() -> notSetStr
                SENSITIVE_NAME.containsMatchIn(name) && value !in booleanValues -> maskStr
                else -> value
            }
        )

    val sections = listOf(
        ConfigSection(
            stringResource(R.string.config_viewer_section_app),
            listOf(
                cfg("VERSION_NAME", stringResource(R.string.config_item_version), BuildConfig.VERSION_NAME),
                cfg("VERSION_CODE", stringResource(R.string.config_item_version_code), BuildConfig.VERSION_CODE.toString()),
                cfg("APPLICATION_ID", stringResource(R.string.config_item_package), BuildConfig.APPLICATION_ID),
                cfg("BUILD_TYPE", stringResource(R.string.config_item_build_type), BuildConfig.BUILD_TYPE),
                cfg("DEBUG", stringResource(R.string.config_item_debug), bool(BuildConfig.DEBUG)),
                cfg(
                    "QSC_ENABLE_CONFIG_VIEWER",
                    stringResource(R.string.config_item_config_viewer),
                    bool(BuildConfig.QSC_ENABLE_CONFIG_VIEWER)
                ),
            )
        ),
        ConfigSection(
            stringResource(R.string.config_viewer_section_network),
            listOf(
                cfg("BASE_URL", stringResource(R.string.config_item_base_url), BuildConfig.BASE_URL),
                cfg("REQUIRE_HTTPS", stringResource(R.string.config_item_require_https), bool(BuildConfig.REQUIRE_HTTPS)),
                cfg("GITHUB_API_URL", stringResource(R.string.config_item_github_api), BuildConfig.GITHUB_API_URL),
                cfg("GITEE_API_URL", stringResource(R.string.config_item_gitee_api), BuildConfig.GITEE_API_URL),
            )
        ),
        ConfigSection(
            stringResource(R.string.config_viewer_section_update),
            listOf(
                cfg(
                    "UPDATE_SERVER_URLS",
                    stringResource(R.string.config_item_update_urls),
                    BuildConfig.UPDATE_SERVER_URLS.joinToString("\n")
                ),
                cfg("OFFICIAL_SITE_URL", stringResource(R.string.config_item_official_site), BuildConfig.OFFICIAL_SITE_URL),
                cfg("CDN_BASE_URL", stringResource(R.string.config_item_cdn_base), BuildConfig.CDN_BASE_URL),
                cfg("CDN_BASE_URL_FALLBACK", stringResource(R.string.config_item_cdn_fallback), BuildConfig.CDN_BASE_URL_FALLBACK),
                cfg(
                    "UPDATE_CHECK_INTERVAL_HOURS",
                    stringResource(R.string.config_item_check_interval),
                    BuildConfig.UPDATE_CHECK_INTERVAL_HOURS.toString()
                ),
                cfg("UPDATE_ENABLE_FORCE", stringResource(R.string.config_item_force_update), bool(BuildConfig.UPDATE_ENABLE_FORCE)),
                cfg(
                    "UPDATE_ENABLE_BACKGROUND_CHECK",
                    stringResource(R.string.config_item_bg_check),
                    bool(BuildConfig.UPDATE_ENABLE_BACKGROUND_CHECK)
                ),
                cfg("UPDATE_WIFI_ONLY_DOWNLOAD", stringResource(R.string.config_item_wifi_only), bool(BuildConfig.UPDATE_WIFI_ONLY_DOWNLOAD)),
                cfg("DOWNLOAD_THREADS", stringResource(R.string.config_item_download_threads), BuildConfig.DOWNLOAD_THREADS.toString()),
                cfg(
                    "DOWNLOAD_ENABLE_RESUME",
                    stringResource(R.string.config_item_download_resume),
                    bool(BuildConfig.DOWNLOAD_ENABLE_RESUME)
                ),
                cfg(
                    "ALT_DOWNLOAD_URLS",
                    stringResource(R.string.config_item_alt_downloads),
                    BuildConfig.ALT_DOWNLOAD_URLS.joinToString("\n")
                ),
            )
        ),
        ConfigSection(
            stringResource(R.string.config_viewer_section_security),
            listOf(
                cfg("UPDATE_REQUIRE_CHECKSUM", stringResource(R.string.config_item_checksum), bool(BuildConfig.UPDATE_REQUIRE_CHECKSUM)),
                cfg(
                    "UPDATE_VERIFY_APK_IDENTITY",
                    stringResource(R.string.config_item_identity),
                    bool(BuildConfig.UPDATE_VERIFY_APK_IDENTITY)
                ),
                cfg(
                    "UPDATE_VERIFY_APK_SIGNATURE",
                    stringResource(R.string.config_item_signature),
                    bool(BuildConfig.UPDATE_VERIFY_APK_SIGNATURE)
                ),
                cfg(
                    "ALLOW_SCREENSHOT",
                    stringResource(R.string.config_item_allow_screenshot),
                    bool(BuildConfig.ALLOW_SCREENSHOT)
                ),
            )
        ),
        ConfigSection(
            stringResource(R.string.config_viewer_section_runtime),
            listOf(
                cfg("ThemePrefs.mode", stringResource(R.string.config_item_theme_mode), themeModeLabel),
                cfg("ThemePrefs.seed", stringResource(R.string.config_item_theme_seed), "0x%08X".format(ThemePrefs.seed.toArgb())),
                cfg("app.locale", stringResource(R.string.config_item_language), language),
                cfg("LocalOnlyPrefs.enabled", stringResource(R.string.config_item_local_only), bool(LocalOnlyPrefs.enabledNow)),
                cfg("LocalOnlyPrefs.allowCloudBackup", stringResource(R.string.config_item_allow_cloud), bool(LocalOnlyPrefs.allowCloudBackupNow)),
                cfg("AppLockPrefs.userEnabled", stringResource(R.string.config_item_app_lock), bool(AppLockPrefs.userEnabled)),
                cfg("AppLockPrefs.passwordSet", stringResource(R.string.config_item_password_set), bool(AppLockPrefs.passwordSet)),
                cfg(
                    "AppLock.systemAuthAvailable",
                    stringResource(R.string.config_item_system_auth),
                    bool(AppLock.systemAuthAvailable)
                ),
            )
        ),
        ConfigSection(
            stringResource(R.string.config_viewer_section_backup),
            listOf(
                cfg("BackupPrefs.all().size", stringResource(R.string.config_item_backup_repos), backupCounts.first.toString()),
                cfg("BackupPrefs.enabled", stringResource(R.string.config_item_backup_enabled), backupCounts.second.toString()),
            )
        ),
    )

    Scaffold(
        topBar = {
            BrandTopAppBar(
                title = stringResource(R.string.config_viewer_title),
                onBack = { navController.popBackStack() }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            sections.forEach { section ->
                item { SettingsSectionHeader(section.title) }
                section.items.forEach { entry ->
                    item { ConfigItemRow(entry) }
                }
                item { Spacer(Modifier.height(6.dp)) }
            }
            // 底部留白：最后一条不贴住导航栏
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

/** 单条配置行卡片：与设置页卡片同风格（10dp 圆角 / surface 底 / 零阴影）。 */
@Composable
private fun ConfigItemRow(item: ConfigItem) {
    Card(
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(item.name, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(2.dp))
            Text(
                item.key,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                item.value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
