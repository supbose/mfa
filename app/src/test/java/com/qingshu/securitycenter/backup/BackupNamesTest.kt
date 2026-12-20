package com.qingshu.securitycenter.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 备份文件名 <-> 时间戳（BackupManager 顶层纯函数）：P0-2 要求的边界验证。
 * backupFileName / backupNameTime 共用系统默认时区，round-trip 在任意时区自洽，
 * 因此不固定时区。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupNamesTest {

    @Test
    fun `文件名与时间戳往返`() {
        // 命名只精确到秒：毫秒被截断，round-trip 断言按秒对齐
        val t = System.currentTimeMillis() / 1000 * 1000
        val name = backupFileName(t)
        assertTrue(name.endsWith(".qsc"))
        assertEquals(t, backupNameTime(name))
    }

    @Test
    fun `月份与秒数不做两位补零`() {
        // NAME_TIME_PATTERN 使用单字符 MMMM 格式（如 2026-9-13-…-4），解析正则同为 1-2 位
        val cal = java.util.Calendar.getInstance()
        cal.clear()
        cal.set(2026, java.util.Calendar.SEPTEMBER, 13, 16, 12, 4)
        val name = backupFileName(cal.timeInMillis)
        assertEquals("2026-9-13-16-12-4.qsc", name)
        assertEquals(cal.timeInMillis, backupNameTime(name))
    }

    @Test
    fun `非法文件名返回null`() {
        assertNull(backupNameTime("backup-2026.qsc"))
        assertNull(backupNameTime("2026-9-13.qsc")) // 段数不足
        assertNull(backupNameTime("abc.qsc"))
        assertNull(backupNameTime(".qsc"))
    }

    @Test
    fun `isBackupName大小写不敏感`() {
        assertTrue(isBackupName("2026-9-13-16-12-4.qsc"))
        assertTrue(isBackupName("2026-9-13-16-12-4.QSC"))
        assertTrue(!isBackupName("backup.json"))
        assertTrue(!isBackupName("2026-9-13-16-12-4.qsc.bak"))
    }

    @Test
    fun `排序新备份在前且不可解析的排最后`() {
        val sorted = sortBackupNames(
            listOf(
                "zzz.qsc", // 不可解析
                "2026-9-13-16-12-4.qsc",
                "2027-1-1-0-0-0.qsc", // 最新
                "aaa.qsc", // 不可解析，与 zzz.qsc 按字典序
                "2026-9-13-16-12-5.qsc",
            )
        )
        assertEquals(
            listOf(
                "2027-1-1-0-0-0.qsc",
                "2026-9-13-16-12-5.qsc",
                "2026-9-13-16-12-4.qsc",
                "aaa.qsc",
                "zzz.qsc",
            ),
            sorted,
        )
    }
}
