package com.qingshu.securitycenter.ui.update

/**
 * 备用下载源解析（纯函数，JVM 单测锁定）。
 *
 * 隐藏入口：升级抽屉顶部「安全更新可用」图标长按 3 秒，在这些备用地址间循环切换并
 * 立即下载。地址由构建期 `QSC_ALT_DOWNLOAD_URLS` 注入（key.yml 可配），空列表时入口
 * 完全不存在。解析在这里做，是为了让「两种形态 + 循环边界」能在 JVM 上直接跑测试，
 * 不必起模拟器走长按手势。
 */
internal object AltDownloadSource {

    /** 默认源下标：-1 表示用 version.json 原地址，0..size-1 对应备用列表。 */
    const val DEFAULT_INDEX = -1

    /**
     * 从 downloadUrl 里提取纯文件名。
     * 兼容相对文件名（`app-1.7.33.apk`）与完整 URL（`https://x/down/app-1.7.apk?t=1`）。
     */
    fun fileNameOf(downloadUrl: String): String {
        val pathOnly = downloadUrl.trim().substringBefore("?").substringBefore("#")
        return pathOnly.substringAfterLast('/')
    }

    /**
     * 把单个备用地址规范化为**完整 APK 下载地址**。两种形态：
     * - 完整文件 URL（含 `://` 且路径不以 `/` 结尾）→ 去掉首尾空白后原样返回；
     * - 基地址（裸域名，或含 `://` 且以 `/` 结尾）→ 不含 `://` 时补 `https://`，
     *   去掉尾部所有 `/`，再拼一个 `/` + 文件名。
     *
     * 判定从「`.apk` 结尾」改为「不以 `/` 结尾」，是因为网盘 CDN 的直链常常无后缀：
     * 如 `https://x/1827033908/66478534`，`.apk.bak` 只出现在 Content-Disposition
     * 响应头里、URL 本身没有后缀。按旧规则会被当基地址拼成 `/66478534/app-x.apk` → 404。
     *
     * ⚠️ 代价：**基地址必须写尾斜杠**（`https://backup.example.com/down/`）。
     * 写 `https://backup.example.com/down` 会被当成指向具体文件而原样使用。
     * 裸域名（`backup.example.com/down`）仍然按基地址处理。
     */
    fun normalize(alt: String, downloadUrl: String): String {
        val raw = alt.trim()
        val pathOnly = raw.substringBefore("?").substringBefore("#")
        val hasScheme = raw.contains("://")
        if (hasScheme && !pathOnly.endsWith("/")) return raw

        val fileName = fileNameOf(downloadUrl)
        val withScheme = if (hasScheme) raw else "https://$raw"
        val base = withScheme.trimEnd('/')
        return if (fileName.isEmpty()) base else "$base/$fileName"
    }

    /**
     * 循环切换到的下一个下标：默认(-1) → 0 → 1 → … → size-1 → 默认(-1)。
     * 空列表恒返回 [DEFAULT_INDEX]（入口关闭，调用方不应走到这里，防御性兜底）。
     */
    fun nextIndex(current: Int, size: Int): Int = when {
        size <= 0 -> DEFAULT_INDEX
        current >= size - 1 -> DEFAULT_INDEX
        else -> current + 1
    }
}
