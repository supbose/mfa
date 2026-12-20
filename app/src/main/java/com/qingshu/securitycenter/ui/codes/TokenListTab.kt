package com.qingshu.securitycenter.ui.codes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.totp.TotpEntry
import com.qingshu.securitycenter.totp.TotpType
import com.qingshu.securitycenter.ui.common.Chip
import com.qingshu.securitycenter.ui.icons.AppIcons
import com.qingshu.securitycenter.ui.theme.brandHeaderBorder
import com.qingshu.securitycenter.ui.theme.brandHeaderColors
import com.qingshu.securitycenter.ui.theme.isAppThemeDark

/**
 * issuer 头像配色：明暗各一套（底色 / 字色），两套同序同长。
 *
 * 早先只有浅色一套，深色屏上就出现六块恒定浅底，与整屏深色割裂。这里不做
 * 「按主题实时混合」，而是给定两套手工配好的固定值 —— 头像底色承担的是
 * 「区分不同 issuer」的辨识功能，必须跨明暗保持稳定，不能随主题漂移。
 */
private val AVATAR_COLORS_LIGHT = listOf(
    Color(0xFFE6F1FB) to Color(0xFF185FA5),
    Color(0xFFE1F5EE) to Color(0xFF0F6E56),
    Color(0xFFFAEEDA) to Color(0xFF854F0B),
    Color(0xFFEEEDFE) to Color(0xFF534AB7),
    Color(0xFFFAECE7) to Color(0xFF993C1D),
    Color(0xFFFBEAF0) to Color(0xFF993556)
)

private val AVATAR_COLORS_DARK = listOf(
    Color(0xFF123A5E) to Color(0xFF9CC7F5),
    Color(0xFF0E3B30) to Color(0xFF8FD9C0),
    Color(0xFF4A3208) to Color(0xFFF0CE7A),
    Color(0xFF2C2A5E) to Color(0xFFC3BDF5),
    Color(0xFF4A2313) to Color(0xFFF2B79A),
    Color(0xFF4A1D2B) to Color(0xFFF3B4C6)
)

@Composable
private fun avatarColor(key: String): Pair<Color, Color> {
    // 与全项目主题源统一走应用内设置（isAppThemeDark），而非系统深浅：
    // 应用内强制深色/浅色、系统仍为另一档时，头像配色必须与整屏 colorScheme 同源，
    // 否则六块头像会与列表主体割裂。
    val palette = if (isAppThemeDark()) AVATAR_COLORS_DARK else AVATAR_COLORS_LIGHT
    return palette[kotlin.math.abs(key.hashCode()) % palette.size]
}

/** 从 label 拆出 issuer / account（约定 "issuer:account"，无冒号则整体为 issuer）。 */
internal fun splitLabel(entry: TotpEntry): Pair<String, String?> {
    if (!entry.issuer.isNullOrBlank()) return entry.issuer!! to entry.label
    return if (':' in entry.label) {
        entry.label.substringBefore(':') to entry.label.substringAfter(':')
    } else {
        entry.label to null
    }
}

/**
 * 令牌卡片三行文字，每行有值才渲染、无值不占位（见 [CodeCard]）：
 * - [title]    大字：改名后为自定义名 alias，未改名为 issuer；
 * - [original] 小字·原名称：仅改名后显示（未改名时大字已是原名称，避免重复）；
 * - [account]  小字·账号：有值且与 issuer 不同才显示。
 * 头像首字与配色取 [title]，见 [CodeCard]。
 */
internal data class CardText(
    val title: String,
    val original: String?,
    val account: String?
)

internal fun cardText(entry: TotpEntry): CardText {
    val (issuer, account) = splitLabel(entry)
    val alias = entry.alias.trim()
    val accLine = account?.takeIf { it.isNotBlank() && it != issuer }
    return if (alias.isNotBlank()) {
        CardText(title = alias, original = issuer.takeIf { it.isNotBlank() }, account = accLine)
    } else {
        CardText(title = issuer, original = null, account = accLine)
    }
}

/** 品牌头部：标题 + 添加入口 + 搜索框（头部配色随深浅模式变化，见 BrandHeader.kt）。 */
@Composable
internal fun BrandHeader(
    query: String,
    onQueryChange: (String) -> Unit,
    onAdd: () -> Unit
) {
    val header = brandHeaderColors()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(header.container)
            .brandHeaderBorder(header.border)
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.app_name_short),
                color = header.content,
                fontSize = 20.sp,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onAdd) {
                Icon(AppIcons.Filled.Add, contentDescription = stringResource(R.string.codes_add_cd), tint = header.content)
            }
        }
        // 搜索框：设计稿规格高 42、圆角 8、底色内容色 16% 透明、占位 13sp/72%。
        // 用 BasicTextField 而非 M3 TextField——后者内置 56dp 最小高度与浮动标签结构，
        // 压不进 42dp；单行场景自绘容器即可，视觉与设计稿逐项一致
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = LocalTextStyle.current.copy(fontSize = 13.sp, color = header.content),
            cursorBrush = SolidColor(header.content),
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .background(header.content.copy(alpha = 0.16f), RoundedCornerShape(8.dp)),
            decorationBox = { inner ->
                Box(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (query.isEmpty()) {
                        Text(
                            stringResource(R.string.codes_search_placeholder),
                            color = header.contentMuted,
                            fontSize = 13.sp
                        )
                    }
                    inner()
                }
            }
        )
    }
}

/**
 * 品牌标题条（「我的」tab 用）：应用名 + 右侧帮助入口——与令牌页顶部「+」按钮同一位置。
 * 配色与 [BrandHeader] 一致——状态栏图标恒为浅色，标题条必须保持品牌深色底。
 *
 * 注意：modifier 链（statusBarsPadding → horizontal 16dp → bottom 14dp）必须与
 * [BrandHeader] 标题行逐项一致，否则切 tab 时应用名与右上角图标会出现垂直错位。
 */
@Composable
internal fun BrandTitleBar(onHelp: () -> Unit) {
    val header = brandHeaderColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(header.container)
            .brandHeaderBorder(header.border)
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 14.dp),
        // 缺了这行图标与标题会各自顶对齐（图标 48dp 框比文字行框中心低约 9px），
        // 必须与 BrandHeader 的标题行同样居中
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(R.string.app_name_short),
            color = header.content,
            fontSize = 20.sp,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onHelp) {
            Icon(
                AppIcons.Filled.HelpOutline,
                contentDescription = stringResource(R.string.nav_help),
                tint = header.content
            )
        }
    }
}

/**
 * 令牌列表（含标签筛选行与空状态引导）。tick 由 CodesViewModel 每秒推进，驱动倒计时重绘。
 *
 * [entries] 是**已经过搜索与标签筛选**的结果；[allCount] 是筛选前的总条数，仅用于区分
 * 「一枚令牌都没有」与「筛选没命中」两种空态——前者要引导添加，后者只需给一个退出筛选的出口。
 */
@Composable
internal fun TokenList(
    entries: List<TotpEntry>,
    tags: List<Pair<String, Int>>,
    selectedTag: String?,
    onSelectTag: (String?) -> Unit,
    allCount: Int,
    onClearFilters: () -> Unit,
    padding: PaddingValues,
    vm: CodesViewModel,
    onCopy: (TotpEntry, String) -> Unit,
    onConsume: (TotpEntry) -> Unit,
    onEdit: (TotpEntry) -> Unit,
    onScanAdd: () -> Unit,
    onManualAdd: () -> Unit
) {
    // tick 的重绘已收敛到 CodeCard 内部的叶子组件：CountdownRing 每秒重组（环本就在动，
    // 这是必要代价），CodeText / ExpiryHint 按值订阅（只在码变化 / 临期翻转时重组）；
    // 列表骨架与卡片静态部分都不订阅 tick。
    // padding 走 contentPadding 而非 Modifier：视口占满全屏，卡片滚动能穿过
    // 底部半透明导航栏（悬浮覆盖层），余量只在内容尾部留出
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = padding
    ) {
        item { Spacer(Modifier.height(10.dp)) }
        // 标签筛选行：只有一种标签时无从筛起，显示它只会挤占列表空间
        if (tags.size >= 2) {
            item { TagFilterRow(tags = tags, selected = selectedTag, onSelect = onSelectTag, allCount = allCount) }
        }
        if (entries.isEmpty()) {
            item {
                if (allCount == 0) EmptyState(onScanAdd, onManualAdd)
                else FilterEmptyState(onClearFilters)
            }
        }
        items(entries, key = { it.id }) { entry ->
            CodeCard(
                entry = entry,
                vm = vm,
                onEdit = { onEdit(entry) },
                onConsume = { onConsume(entry) },
                onCopy = onCopy
            )
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

/**
 * 标签筛选行：横向滚动的筛选 chip（「全部」+ 各标签及条目数）。
 *
 * 三条取舍：
 * - **纯内存派生**：标签清单由调用方从 [TotpEntry.tag] 聚合得到，不新增 DAO 查询——
 *   表行数只有几十，为它加索引或加查询都不划算；
 * - **不改变排序**：置顶由 DAO 的 `ORDER BY pinned DESC, id ASC` 承担，任何筛选下
 *   置顶项都仍排在最前，筛选只做 filter；
 * - **与搜索解耦**：标签清单基于筛选前的全量 entries。若按搜索结果聚合，一敲搜索框
 *   筛选行就整体重排甚至消失，视觉上很跳。
 */
@Composable
private fun TagFilterRow(
    tags: List<Pair<String, Int>>,
    selected: String?,
    onSelect: (String?) -> Unit,
    allCount: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 「全部」chip 带筛选前总条数（设计稿：「✓ 全部 6」）
        FilterPill(
            label = stringResource(R.string.codes_filter_all),
            count = allCount,
            selected = selected == null,
            onClick = { onSelect(null) }
        )
        tags.forEach { (tag, count) ->
            FilterPill(
                label = tag,
                count = count,
                selected = selected == tag,
                onClick = { onSelect(tag) }
            )
        }
    }
}

/**
 * 筛选胶囊（设计稿 .fc 规格）：高 28、横 12、字号 12、1dp outline 描边；
 * 选中态 secondaryContainer 底 + 无描边 + 半粗字重 + 前置 ✓。
 */
@Composable
private fun FilterPill(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .height(28.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (selected) Color.Transparent else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(999.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (selected) {
            Icon(
                AppIcons.Filled.Check,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
        Text(
            "$label $count",
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * 筛选无命中时的空态。
 *
 * 与 [EmptyState] 的区别：此时令牌是有的，只是被搜索词 / 标签筛掉了，
 * 所以给的是「清除筛选」这个出口，而不是「扫码添加」——引导去添加会让人误以为数据丢了。
 */
@Composable
private fun FilterEmptyState(onClearFilters: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            stringResource(R.string.codes_filter_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick = onClearFilters) {
            Text(stringResource(R.string.codes_filter_clear), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CodeCard(
    entry: TotpEntry,
    vm: CodesViewModel,
    onEdit: () -> Unit,
    onConsume: () -> Unit,
    onCopy: (TotpEntry, String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    // 三行文字规则见 [cardText]：每个字段有值才渲染、无值不占位。
    val text = cardText(entry)
    // 头像配色取大字 title；图标优先（手动 key > issuer 自动匹配），无图标回退首字。
    val (avatarBg, avatarFg) = avatarColor(text.title)
    val iconGlyph = resolveIconKey(entry)?.let { glyphForKey(it) }

    Card(
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                // 点按进编辑（改名 / 图标 / 标签 / 置顶 / 删除）；长按复制验证码。
                onClick = onEdit,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onCopy(entry, vm.currentCode(entry))
                }
            )
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // 头像：有图标用图标（品牌/手动），无图标回退大字 title 首字；配色同源
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(avatarBg, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (iconGlyph != null) {
                        TokenIconContent(iconGlyph, tint = avatarFg, modifier = Modifier.size(24.dp))
                    } else {
                        Text(text.title.take(1).uppercase(), color = avatarFg, fontSize = 16.sp)
                    }
                }
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(
                        text.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!text.original.isNullOrBlank()) {
                        Text(
                            text.original,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!text.account.isNullOrBlank()) {
                        Text(
                            text.account,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (entry.type == TotpType.HOTP) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            stringResource(R.string.codes_hotp_counter),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            entry.counter.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    // 倒计时环常驻显示（剩余秒数逐秒递减），见 [CountdownRing]
                    CountdownRing(entry = entry, vm = vm)
                }
            }

            // 验证码：CodeText 按值订阅（码 30s 一变、临期只在剩 10s 时翻转），
            // 本卡其余部分（头像 / issuer / 标签 / HOTP 计数）不随 tick 重组
            CodeText(entry = entry, vm = vm)

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // 置顶标记：仅在置顶时出现。排序已由 DAO 的 ORDER BY 承担，
                // 此处仅作视觉确认（告诉用户"它为什么在最上面"）。读 entry.pinned 不订阅 tick。
                if (entry.pinned) {
                    Chip(
                        stringResource(R.string.codes_pinned),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                // 标签：未设置时显示本地化默认标签
                Chip(
                    entry.tag.trim().ifBlank { stringResource(R.string.codes_tag_default) },
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
                if (entry.type != TotpType.TOTP) {
                    Chip(
                        if (entry.type == TotpType.STEAM) "Steam" else entry.type.name,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                if (entry.type == TotpType.HOTP) {
                    TextButton(onClick = onConsume, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text(stringResource(R.string.codes_use_code), style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    // ExpiryHint 按值订阅（只在临期边界翻转），本卡其余部分不重组
                    ExpiryHint(entry = entry, vm = vm, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * 倒计时细环 + 剩余秒数（**常驻显示**，30 → 1 逐秒递减）；<10s 转红。
 *
 * 环是卡片上唯一「每秒都真的在变」的元素，所以它每秒重组一次是**必须的代价**
 * （弧在扫掠、数字在跳），不属于浪费——省掉它就等于省掉倒计时本身。
 * 重组范围收敛在本环内部：卡片的静态部分（头像 / issuer / 标签）与按值订阅的
 * [CodeText] / [ExpiryHint] 都不受牵连。
 */
@Composable
private fun CountdownRing(entry: TotpEntry, vm: CodesViewModel) {
    val tick = vm.tick // 订阅每秒 tick：环与秒数随之刷新
    val remaining = vm.remainingSeconds(entry)
    val expiring = remaining <= EXPIRING_THRESHOLD_SEC
    val color = if (expiring) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val track = if (expiring) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(36.dp)) {
        Canvas(Modifier.size(36.dp)) {
            val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = track,
                startAngle = 0f, sweepAngle = 360f, useCenter = false,
                style = stroke
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * (remaining.toFloat() / entry.period.coerceAtLeast(1)),
                useCenter = false,
                style = stroke
            )
        }
        Text(
            remaining.toString(),
            fontSize = 10.sp,
            color = color
        )
    }
}

/**
 * 验证码文本（3+3 / 8 位则 4+4 分组等宽）。
 *
 * **按值订阅**：用 [derivedStateOf] 包住 tick，只有「码文本或临期状态」真的变化时才重组。
 * 码 30 秒一变、临期只在剩 10 秒时翻转 ⇒ 一个周期约重组 2 次，而不是跟着 tick 走 30 次。
 * lambda 仍每秒重算一次（[derivedStateOf] 必须重算才知道值变没变），但这次计算很轻
 * （TOTP 走码缓存是查表、剩余秒数是两次取余），且发生在组合之外——省掉的是重组、36sp
 * 等宽文本的重新布局，以及 `chunked` / `joinToString` 的字符串分配。
 *
 * 两个必须踩对的点，否则优化完全无效：
 * 1. `vm.tick` 必须读在 lambda **内部**——写在 composable 体里就等于直接订阅 tick；
 * 2. `remember` 必须带 [entry] 作 key——LazyColumn 复用组合槽，条目换了要换新的派生状态。
 *
 * HOTP 不进码缓存，此处每秒仍重算一次 HMAC（与优化前同频），但结果不变时不触发文本
 * 重组与布局，已是更好的形态。
 */
@Composable
private fun CodeText(entry: TotpEntry, vm: CodesViewModel) {
    val display by remember(entry) {
        derivedStateOf { vm.codeDisplay(entry, vm.tick) }
    }
    Text(
        display.code.chunked(if (display.code.length % 4 == 0) 4 else 3).joinToString(" "),
        fontFamily = FontFamily.Monospace,
        fontSize = 36.sp,
        letterSpacing = 3.sp,
        textAlign = TextAlign.Center,
        color = if (display.expiring) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 8.dp)
    )
}

/**
 * 底部提示：剩 <=10s 显示「即将过期」，否则「长按复制」（点按是进编辑）。
 * 按值订阅：显示值一个周期只翻转两次，故本组件每周期重组 2 次而非 30 次。
 */
@Composable
private fun ExpiryHint(entry: TotpEntry, vm: CodesViewModel, modifier: Modifier = Modifier) {
    val expiring by remember(entry) {
        derivedStateOf { vm.isExpiring(entry, vm.tick) }
    }
    Text(
        if (expiring) stringResource(R.string.codes_expiring) else stringResource(R.string.codes_tap_copy),
        style = MaterialTheme.typography.labelSmall,
        color = if (expiring) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
    )
}

@Composable
private fun EmptyState(onScanAdd: () -> Unit, onManualAdd: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 品牌标识：112dp 圆角方形（36dp 圆角）+ 右下钥匙角标，对齐设计稿 .empty .logo。
        // 角标 32dp 圆、primary 底，3dp 页面底色（surfaceVariant）描边外凸 6/2dp 与标识切开
        Box {
            Box(
                modifier = Modifier
                    .size(112.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(36.dp)),
                contentAlignment = Alignment.Center
            ) {
                // 令牌图标（与底部导航「令牌」页签同款），不用品牌 logo
                Icon(
                    AppIcons.Filled.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(56.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 6.dp, y = 2.dp)
                    .size(32.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                    .padding(3.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_key),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            stringResource(R.string.codes_empty_title),
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.codes_empty_desc),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )
        Spacer(Modifier.height(22.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 扫码为主推（hot：primaryContainer 底 + primary 描边），手动输入次之
            EmptyChoiceCard(
                title = stringResource(R.string.codes_scan_add),
                subtitle = stringResource(R.string.codes_scan_add_sub),
                hot = true,
                onClick = onScanAdd,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    AppIcons.Filled.QrCodeScanner,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }
            EmptyChoiceCard(
                title = stringResource(R.string.codes_manual_add),
                subtitle = stringResource(R.string.codes_manual_add_sub),
                hot = false,
                onClick = onManualAdd,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_key),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/**
 * 空态双入口选择卡：46dp 圆形图标位 + 标题 + 副文案，16dp 圆角。
 * [hot] = 主推样式：primaryContainer 底 + primary 描边 + onPrimaryContainer 文字；
 * 常规样式：surface 底 + 1.5dp outlineVariant 描边。图标位底色恒为 primaryContainer——
 * 主推卡上与卡底同色自然融入（设计稿即此效果），常规卡上呈现为青色圆。
 */
@Composable
private fun EmptyChoiceCard(
    title: String,
    subtitle: String,
    hot: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    val bg = if (hot) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
    val borderColor = if (hot) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    val contentColor = if (hot) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    Column(
        modifier = modifier
            .background(bg, RoundedCornerShape(16.dp))
            .border(1.5.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(top = 18.dp, start = 10.dp, end = 10.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Spacer(Modifier.height(10.dp))
        Text(title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = contentColor)
        Spacer(Modifier.height(3.dp))
        Text(
            subtitle,
            fontSize = 11.sp,
            color = if (hot) contentColor else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
