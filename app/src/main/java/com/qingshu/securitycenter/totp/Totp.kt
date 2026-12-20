package com.qingshu.securitycenter.totp

/**
 * RFC6238 TOTP 实现（基于 HOTP，time-counter = epochSeconds / period）。
 *
 * `period` 来自条目数据（手工录入、二维码解析、**备份导入**），语义上不可信——
 * 手工添加 HOTP 时会被固定写成 0（事件型码本无时间周期，见 `CodesViewModel.addManual`）。
 * 0 或负数会让下面的除法与取模抛 `ArithmeticException`，所以防御必须落在**本层**：
 * 依赖每个调用方记得 `coerceAtLeast(1)`，只要漏一处就是整页崩溃。
 */
object Totp {

    private fun safePeriod(period: Int): Int = period.coerceAtLeast(1)

    fun counterAt(atTimeMillis: Long, period: Int): Long = atTimeMillis / 1000 / safePeriod(period)

    fun totp(
        secret: ByteArray,
        period: Int,
        digits: Int,
        algorithm: HashAlgorithm,
        atTimeMillis: Long = System.currentTimeMillis()
    ): String = Hotp.hotp(secret, counterAt(atTimeMillis, period), digits, algorithm)

    /**
     * 当前码距离刷新还剩多少秒。
     *
     * `period <= 0` 时按 1 秒周期保守处理：倒计时显示会失真，但绝不崩——
     * 崩溃会让整个主页列表挂掉，远比一个不准的倒数环严重。
     */
    fun remainingSeconds(period: Int, atTimeMillis: Long = System.currentTimeMillis()): Int {
        val safe = safePeriod(period)
        val secs = (atTimeMillis / 1000) % safe
        return (safe - secs).toInt()
    }
}
