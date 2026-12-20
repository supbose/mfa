package com.qingshu.securitycenter.ui.update

import android.content.Context
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.qingshu.qup.UpdateError
import com.qingshu.securitycenter.R
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/**
 * 更新提示 toast 的中英语言切换验证——必须跑在设备上。
 *
 * 为什么不用 JVM 单测：字符串资源由 Android 的 Resources 按当前 locale 解析，
 * 切语言走 AppCompatDelegate.setApplicationLocales（per-app locale），
 * 纯 JVM / Robolectric 无法真实复现资源回放。
 *
 * 覆盖用户最关心的几条：检查更新失败、已是最新版本、发现新版本、下载失败、升级失败，
 * 以及上一轮修复的 localizedUpdateMessage 映射（原本中英混杂）。
 *
 * 方式：用 createConfigurationContext 显式构造指定 locale 的 Context 验证资源本身正确。
 * Application context 在 setApplicationLocales 后的即时刷新属 AppCompat 框架行为，
 * 在无真实 Activity 生命周期的 instrumentation 环境下不稳定，改由真机 App 内切语言实测确认。
 */
@RunWith(AndroidJUnit4::class)
class UpdateToastI18nDeviceTest {

    private val appContext
        get() = ApplicationProvider.getApplicationContext<Context>()

    /** 构造一个显式 locale 的 Context（模拟切到该语言后的资源） */
    private fun contextWithLocale(language: String): Context {
        val config = appContext.resources.configuration
        config.setLocales(LocaleList(Locale.forLanguageTag(language)))
        return appContext.createConfigurationContext(config)
    }

    private fun hasChinese(s: String) = Regex("[\\u4e00-\\u9fff]").containsMatchIn(s)

    @After
    fun tearDown() {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
    }

    // ---------- 资源本身：中英字符串是否齐全、值是否正确 ----------

    @Test
    fun toastResources_zhAreChinese_enAreEnglish() {
        val zh = contextWithLocale("zh-CN")
        val en = contextWithLocale("en")

        assertTrue(zh.getString(R.string.update_toast_check_failed, "错误").contains("检查更新失败"))
        assertTrue(zh.getString(R.string.update_toast_up_to_date, "1.7.20").contains("已是最新版本"))
        assertTrue(zh.getString(R.string.update_toast_new_version, "1.8.0").contains("发现新版本"))
        assertTrue(zh.getString(R.string.update_toast_download_failed_fmt, "错误").contains("下载失败"))
        assertTrue(zh.getString(R.string.update_toast_failed_fmt, "错误").contains("升级失败"))

        val enSamples = listOf(
            en.getString(R.string.update_toast_check_failed, "err"),
            en.getString(R.string.update_toast_up_to_date, "1.7.20"),
            en.getString(R.string.update_toast_new_version, "1.8.0"),
            en.getString(R.string.update_toast_download_failed_fmt, "err"),
            en.getString(R.string.update_toast_failed_fmt, "err"),
        )
        assertTrue(enSamples[0].startsWith("Update check failed"))
        assertTrue(enSamples[1].startsWith("Already up to date"))
        assertTrue(enSamples[2].startsWith("New version"))
        assertTrue(enSamples[3].startsWith("Download failed"))
        assertTrue(enSamples[4].startsWith("Update failed"))
        enSamples.forEach { assertFalse("英文资源不应含中文：$it", hasChinese(it)) }
    }

    @Test
    fun sameResource_differsBetweenLocales() {
        val zh = contextWithLocale("zh-CN")
            .getString(R.string.update_toast_up_to_date, "1.7.20")
        val en = contextWithLocale("en")
            .getString(R.string.update_toast_up_to_date, "1.7.20")
        assertEquals("已是最新版本（当前 1.7.20）", zh)
        assertEquals("Already up to date (current 1.7.20)", en)
    }

    // ---------- localizedUpdateMessage：上一轮修复的中英混杂 ----------

    @Test
    fun localizedUpdateMessage_enContext_noChineseLeftovers() {
        val en = contextWithLocale("en")
        val messages = listOf(
            UpdateError.ServerError(500, "Internal Server Error").localizedUpdateMessage(en),
            UpdateError.AllEndpointsUnavailable(listOf("https://a", "https://b"), "timeout")
                .localizedUpdateMessage(en),
            UpdateError.DownloadError("connection reset").localizedUpdateMessage(en),
            UpdateError.NetworkError("https://x | resolve host failure").localizedUpdateMessage(en),
            UpdateError.NetworkError("https://x | WiFi required but not connected")
                .localizedUpdateMessage(en),
        )
        messages.forEach { assertFalse("英文下错误提示不应残留中文：$it", hasChinese(it)) }
        assertTrue(messages[0].contains("Server returned error 500"))
        assertTrue(messages[1].contains("endpoints are unavailable"))
        assertTrue(messages[2].contains("Download failed"))
    }

    @Test
    fun localizedUpdateMessage_zhContext_isChinese() {
        val zh = contextWithLocale("zh-CN")
        val messages = listOf(
            UpdateError.ServerError(500, "Internal Server Error").localizedUpdateMessage(zh),
            UpdateError.AllEndpointsUnavailable(listOf("https://a"), "timeout")
                .localizedUpdateMessage(zh),
            UpdateError.DownloadError("connection reset").localizedUpdateMessage(zh),
        )
        messages.forEach { assertTrue("中文下错误提示应为中文：$it", hasChinese(it)) }
    }

    // 注：Application context 在 setApplicationLocales 后的即时刷新属于 AppCompat 框架行为，
    // 在无真实 Activity 生命周期的 instrumentation 环境下不稳定（单独跑过、混跑失败）。
    // 该行为已通过真机 App 内切语言实测确认：切英文后界面/更新引导页全部英文，toast 文案同源。
}
