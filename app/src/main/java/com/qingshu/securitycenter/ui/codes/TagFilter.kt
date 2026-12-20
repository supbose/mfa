package com.qingshu.securitycenter.ui.codes

import com.qingshu.securitycenter.totp.TotpEntry

/**
 * 令牌列表的「标签筛选」派生逻辑。
 *
 * 这三个函数刻意做成**纯函数并暴露为 internal**：筛选行在模拟器上很难走查（软键盘会
 * 顶起底部抽屉与对话框，导致自动化点击坐标失效），把逻辑从 composable 里抽出来后，
 * 聚合 / 回落 / 过滤三条规则都能用 JVM 单测直接覆盖（见 `TagFilterTest`）。
 *
 * 三条规则：
 * - 未设置标签（`tag` 空白）的条目归入 [defaultTag] 分组，与卡片上的显示口径一致；
 * - 选中的标签若已不在数据中，回落到「全部」（[resolveActiveTag]）；
 * - 搜索与标签是**与**关系，两个条件同时生效。
 */

/**
 * 聚合标签清单：标签 → 条目数，按标签名排序（保证筛选行顺序稳定，不受列表顺序影响）。
 *
 * 基于**筛选前的全量**条目调用：若按搜索结果聚合，一敲搜索框筛选行就整体重排甚至消失。
 */
internal fun aggregateTags(
    entries: List<TotpEntry>,
    defaultTag: String
): List<Pair<String, Int>> =
    entries
        .groupingBy { it.tag.trim().ifBlank { defaultTag } }
        .eachCount()
        .toList()
        .sortedBy { it.first }

/**
 * 把选中的标签解析为当前有效的筛选值。
 *
 * 选中的标签可能已不存在——用户改掉了最后一条该标签的令牌，或把它删了。此时回落到
 * `null`（全部），否则用户会看到一个空白列表，而界面上没有任何东西解释发生了什么。
 */
internal fun resolveActiveTag(
    selected: String?,
    tags: List<Pair<String, Int>>
): String? = if (selected != null && tags.any { it.first == selected }) selected else null

/**
 * 搜索 + 标签过滤。空搜索词与 `null` 标签都表示「不限制」。
 *
 * 命中范围与搜索框一致：标签、别名、issuer、label 任一包含搜索词（忽略大小写）；
 * 别名纳入命中——改名后用户凭新名字搜索也应能找到该令牌；
 * 未设置标签的条目按 [defaultTag] 参与匹配，和卡片上显示的内容对得上。
 */
internal fun filterEntries(
    entries: List<TotpEntry>,
    query: String,
    tag: String?,
    defaultTag: String
): List<TotpEntry> = entries.filter { e ->
    val displayTag = e.tag.trim().ifBlank { defaultTag }
    val matchesQuery = query.isBlank() ||
        e.label.contains(query, ignoreCase = true) ||
        (e.issuer?.contains(query, ignoreCase = true) ?: false) ||
        e.alias.contains(query, ignoreCase = true) ||
        displayTag.contains(query, ignoreCase = true)
    val matchesTag = tag == null || displayTag == tag
    matchesQuery && matchesTag
}
