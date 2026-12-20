@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.qingshu.securitycenter.ui.about

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.ui.theme.BrandTopAppBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 「开源许可」页：完整列出本项目 release 包实际使用的全部第三方组件及其开源协议。
 *
 * 清单数据在 [ThirdPartyLicenses]（由构建期脚本从 Gradle 依赖图生成），
 * 本文件只负责呈现与分组标题/专有协议名的本地化映射，不硬编码任何组件信息。
 *
 * 「查看完整协议」不弹窗：以同一页的整屏滚动视图呈现（[showFull] 切换内容），
 * 不采用模态 Dialog 弹出大段协议文本——既便于阅读，也符合「完整协议不弹窗」的约定。
 */
@Composable
fun LicensesScreen(navController: NavController) {
    val context = LocalContext.current
    // 随 APK 内置的完整协议文本；读取失败则降级为空字符串（页内仍有组件清单）。
    // 走 IO 域读取：内容虽随包内置，但仍是磁盘 I/O，不应占用组合线程拖慢本页首帧。
    // 本页默认只列组件清单，完整文本要用户点「查看完整协议」才展示，异步加载足够及时。
    val fullText by produceState(initialValue = "") {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open("THIRD_PARTY_LICENSES.txt").bufferedReader().use { it.readText() }
            }.getOrDefault("")
        }
    }
    var showFull by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            BrandTopAppBar(
                title = stringResource(if (showFull) R.string.licenses_view_full else R.string.licenses_title),
                onBack = { if (showFull) showFull = false else navController.popBackStack() }
            )
        }
    ) { padding ->
        if (showFull) {
            // 整屏滚动展示完整协议文本（非模态弹窗）
            Box(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(padding)
                    .padding(16.dp)
            ) {
                Text(
                    fullText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "summary") {
                    Card(
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(
                                stringResource(R.string.licenses_total_count, ThirdPartyLicenses.totalCount),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                licenseSummary(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                lineHeight = 18.sp
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                stringResource(R.string.licenses_intro),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }

                item(key = "view-full") {
                    Button(
                        onClick = { showFull = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.licenses_view_full))
                    }
                }

                ThirdPartyLicenses.sections.forEach { section ->
                    item(key = "section-${section.title}") {
                        SectionCard(section)
                    }
                }

                item(key = "outro") {
                    Text(
                        stringResource(R.string.licenses_full_text_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

/** 一个分组（如「AndroidX / Jetpack」）一张卡片，内部逐条列出组件。 */
@Composable
private fun SectionCard(section: LicenseSection) {
    Card(
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    localizedSectionTitle(section.title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "${section.entries.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            section.entries.forEachIndexed { index, entry ->
                if (index > 0) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                } else {
                    Spacer(Modifier.height(6.dp))
                }
                LicenseRow(entry)
            }
        }
    }
}

/** 单个组件一行：库名 + 协议徽章，坐标与版本另起一行（避免窄屏下折行错位）。 */
@Composable
private fun LicenseRow(entry: LicenseEntry) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                entry.name,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            LicenseBadge(entry.license, entry.proprietary)
        }
        Spacer(Modifier.height(2.dp))
        Text(
            "${entry.group} · ${entry.version}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** 协议徽章；专有组件用错误色系区分，避免被误读成开源协议。 */
@Composable
private fun LicenseBadge(license: String, proprietary: Boolean) {
    val bg = if (proprietary) MaterialTheme.colorScheme.errorContainer
    else MaterialTheme.colorScheme.secondaryContainer
    val fg = if (proprietary) MaterialTheme.colorScheme.onErrorContainer
    else MaterialTheme.colorScheme.onSecondaryContainer
    Text(
        localizedLicense(license),
        style = MaterialTheme.typography.labelSmall,
        color = fg,
        maxLines = 2,
        modifier = Modifier
            .background(bg, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

/**
 * 协议分布概览，例如 `Apache-2.0 127 · ML Kit 服务条款（专有） 6 · MIT 3`（专有名本地化）。
 */
@Composable
private fun licenseSummary(): String {
    val counts = ThirdPartyLicenses.sections
        .flatMap { it.entries }
        .groupingBy { it.license }
        .eachCount()
        .entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
    // for 而非 joinToString/lambda：localizedLicense 是组合调用，只能出现在组合上下文
    val parts = mutableListOf<String>()
    for (entry in counts.take(4)) {
        parts += "${localizedLicense(entry.key)} ${entry.value}"
    }
    val head = parts.joinToString(" · ")
    return if (counts.size > 4) stringResource(R.string.licenses_summary_more, head, counts.size) else head
}

/**
 * 分组标题 / 专有协议名的显示层本地化：这些文案源自脚本生成的 [ThirdPartyLicenses]
 * （中文原文，勿手改生成文件），按原文字符串映射到词条；未命中（纯英文专名等）原样展示。
 */
@Composable
private fun localizedSectionTitle(title: String): String = when (title) {
    "Kotlin 语言与官方库" -> stringResource(R.string.license_group_kotlin)
    "Compose 多平台运行时（JetBrains）" -> stringResource(R.string.license_group_compose_mp)
    "网络与序列化（Square）" -> stringResource(R.string.license_group_square)
    "Google 服务与 ML Kit" -> stringResource(R.string.license_group_google)
    "主题与配色" -> stringResource(R.string.license_group_theme)
    "数据库加密" -> stringResource(R.string.license_group_db)
    "其他开源库" -> stringResource(R.string.license_group_misc)
    else -> title
}

@Composable
private fun localizedLicense(license: String): String = when (license) {
    "ML Kit 服务条款（专有）" -> stringResource(R.string.license_mlkit_tos)
    "Android SDK License（专有）" -> stringResource(R.string.license_android_sdk_tos)
    else -> license
}
