package com.qingshu.securitycenter.totp

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Steam 自定义 TOTP：26 字符字母表（无 0/1/I/L/O/U/S/V/Z），周期固定 30s。 */
object SteamTotp {
    private const val ALPHABET = "23456789BCDFGHJKMNPQRTVWXY"
    /** Steam 周期固定 30s。公开供出码缓存计算时间步，避免调用方另写魔法数导致两处漂移。 */
    const val PERIOD = 30

    fun generate(
        secret: ByteArray,
        digits: Int = 5,
        atTimeMillis: Long = System.currentTimeMillis(),
        serverTimeOffsetSeconds: Long = 0
    ): String {
        val time = (atTimeMillis / 1000 + serverTimeOffsetSeconds) / PERIOD
        val msg = ByteArray(8)
        var c = time
        for (i in 7 downTo 0) {
            msg[i] = (c and 0xff).toByte()
            c = c ushr 8
        }
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(secret, "HmacSHA1"))
        val hash = mac.doFinal(msg)
        val offset = hash[hash.lastIndex].toInt() and 0x0f
        var full = 0
        for (i in 0..3) full = (full shl 8) or (hash[offset + i].toInt() and 0xff)
        // 4 字节拼成的 Int 最高位可能为 1（负数），负数 % 26 会得到负索引导致越界；
        // 与 Steam 参考实现一致，先屏蔽符号位（取 31 位）再逐位取字母。
        var f = full and 0x7FFFFFFF
        val sb = StringBuilder()
        for (i in 0 until digits) {
            sb.append(ALPHABET[f % ALPHABET.length])
            f /= ALPHABET.length
        }
        return sb.toString()
    }
}
