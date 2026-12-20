package com.qingshu.securitycenter.ui.update

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * [AltDownloadSource] 纯函数测试：两种地址形态 + 循环边界 + 文件名提取。
 * 这些规则决定用户在升级抽屉长按切到的是不是一个能真的下载 APK 的地址，
 * 必须在 JVM 上锁死，不能靠真机手动试。
 */
class AltDownloadSourceTest {

    private val fileName = "app-1.7.33.apk"
    private val relativeUrl = "app-1.7.33.apk"
    private val fullUrl = "https://qsc.cdn.qcsm.ltd/down/app-1.7.33.apk"

    @Test
    fun `fileNameOf 相对文件名原样返回`() {
        assertEquals("app-1.7.33.apk", AltDownloadSource.fileNameOf(relativeUrl))
    }

    @Test
    fun `fileNameOf 完整 URL 取最后一段`() {
        assertEquals("app-1.7.33.apk", AltDownloadSource.fileNameOf(fullUrl))
    }

    @Test
    fun `fileNameOf 带 query 与 fragment 的完整 URL 只取文件名`() {
        assertEquals(
            "app-1.7.33.apk",
            AltDownloadSource.fileNameOf("https://x/down/app-1.7.33.apk?token=abc#frag")
        )
    }

    @Test
    fun `形态一 完整 APK URL 原样返回`() {
        val url = "https://backup.example.com/app-1.7.33.apk"
        assertEquals(url, AltDownloadSource.normalize(url, relativeUrl))
    }

    @Test
    fun `形态一 完整 URL 带 query 仍原样返回`() {
        val url = "https://backup.example.com/app-1.7.33.apk?token=xyz"
        assertEquals(url, AltDownloadSource.normalize(url, relativeUrl))
    }

    @Test
    fun `形态一 大小写 APK 后缀也识别为完整 URL`() {
        val url = "https://backup.example.com/APP-1.7.33.APK"
        assertEquals(url, AltDownloadSource.normalize(url, relativeUrl))
    }

    @Test
    fun `形态二 裸域名补 https 并拼文件名`() {
        assertEquals(
            "https://backup.example.com/down/app-1.7.33.apk",
            AltDownloadSource.normalize("backup.example.com/down", relativeUrl)
        )
    }

    @Test
    fun `形态二 带 scheme 的基地址也拼文件名而非当完整 URL`() {
        // 关键回归：含 :// 但不以 .apk 结尾必须当基地址，否则会去下载目录
        assertEquals(
            "https://backup.example.com/down/app-1.7.33.apk",
            AltDownloadSource.normalize("https://backup.example.com/down/", relativeUrl)
        )
    }

    @Test
    fun `形态一 网盘无后缀直链原样返回`() {
        // 123clouddisk 实测：URL 无 .apk 后缀，.apk.bak 只在 Content-Disposition 响应头里。
        val url = "https://1827033908.cdn.123clouddisk.com/1827033908/66478534"
        assertEquals(url, AltDownloadSource.normalize(url, relativeUrl))
        // 带空 fragment（用户 key.yml 里的写法）也原样保留，OkHttp 会忽略 fragment。
        assertEquals(
            "$url#",
            AltDownloadSource.normalize("$url#", relativeUrl)
        )
    }

    @Test
    fun `形态一 网盘中文路径百分号编码原样返回`() {
        // 123clouddisk 分享直链：路径含 %E8%87%AA... 编码；OkHttp 按原字符串请求即可。
        val url = "https://1827033908.cdn.123clouddisk.com/1827033908/" +
            "%E8%87%AA%E7%94%A8%E7%A9%BA%E9%97%B4/qcsm-service/qsc/app.apk"
        assertEquals(url, AltDownloadSource.normalize(url, relativeUrl))
    }

    @Test
    fun `形态二 斜杠收敛 裸域名带不带尾斜杠结果一致`() {
        val a = AltDownloadSource.normalize("backup.example.com/down", relativeUrl)
        val b = AltDownloadSource.normalize("backup.example.com/down///", relativeUrl)
        val c = AltDownloadSource.normalize("backup.example.com/down/", relativeUrl)
        assertEquals(a, b)
        assertEquals(a, c)
    }

    @Test
    fun `形态二 带 scheme 的基地址必须以斜杠结尾 否则按具体文件原样用`() {
        // 文档约束：带 scheme 的基地址写尾斜杠；无尾斜杠视为完整文件 URL。
        val base = "https://backup.example.com/down"
        assertEquals(base, AltDownloadSource.normalize(base, relativeUrl))
        assertEquals(
            "https://backup.example.com/down/app-1.7.33.apk",
            AltDownloadSource.normalize("$base/", relativeUrl)
        )
    }

    @Test
    fun `形态二 用完整 URL 的 downloadUrl 提取文件名`() {
        assertEquals(
            "https://backup.example.com/down/app-1.7.33.apk",
            AltDownloadSource.normalize("backup.example.com/down", fullUrl)
        )
    }

    @Test
    fun `normalize 去首尾空白`() {
        assertEquals(
            "https://backup.example.com/app-1.7.33.apk",
            AltDownloadSource.normalize("  https://backup.example.com/app-1.7.33.apk  ", relativeUrl)
        )
    }

    @Test
    fun `nextIndex 默认到第一个备用`() {
        assertEquals(0, AltDownloadSource.nextIndex(AltDownloadSource.DEFAULT_INDEX, 3))
    }

    @Test
    fun `nextIndex 依次前进并在末尾回到默认`() {
        assertEquals(1, AltDownloadSource.nextIndex(0, 3))
        assertEquals(2, AltDownloadSource.nextIndex(1, 3))
        assertEquals(AltDownloadSource.DEFAULT_INDEX, AltDownloadSource.nextIndex(2, 3))
    }

    @Test
    fun `nextIndex 单个备用在 0 与默认间来回`() {
        assertEquals(0, AltDownloadSource.nextIndex(AltDownloadSource.DEFAULT_INDEX, 1))
        assertEquals(AltDownloadSource.DEFAULT_INDEX, AltDownloadSource.nextIndex(0, 1))
    }

    @Test
    fun `nextIndex 空列表恒默认`() {
        assertEquals(AltDownloadSource.DEFAULT_INDEX, AltDownloadSource.nextIndex(0, 0))
        assertEquals(AltDownloadSource.DEFAULT_INDEX, AltDownloadSource.nextIndex(5, -1))
    }
}
