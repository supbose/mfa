package com.qingshu.securitycenter.totp

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** RFC4226 HOTP 实现（HMAC 动态截断）。 */
object Hotp {

    /**
     * 10^0 .. 10^9 的定点查表。
     *
     * 原实现是 `Math.pow(10.0, digits).toInt()`：每次出码都走一遍双精度浮点乘方再截断。
     * 本函数在列表每秒重组时被逐条目调用，纯属无谓开销；更糟的是浮点到 Int 的截断
     * 在边界值上存在理论误差风险（10^9 尚在 Int 范围内，但结果依赖浮点表示的精确性）。
     * digits 的合法业务取值（5~8，Steam 为 5）全部落在表内，查表既快又是整数精确值。
     * 越界时回退浮点实现，保证不抛异常（digits 由用户输入，不能假设合法）。
     */
    private val POW10 = intArrayOf(
        1, 10, 100, 1_000, 10_000, 100_000, 1_000_000, 10_000_000, 100_000_000, 1_000_000_000
    )

    private fun pow10(digits: Int): Int =
        if (digits >= 0 && digits < POW10.size) POW10[digits]
        else Math.pow(10.0, digits.toDouble()).toInt()

    private fun hmac(algorithm: HashAlgorithm, key: ByteArray, data: ByteArray): ByteArray {
        val algoName = when (algorithm) {
            HashAlgorithm.SHA1 -> "HmacSHA1"
            HashAlgorithm.SHA256 -> "HmacSHA256"
            HashAlgorithm.SHA512 -> "HmacSHA512"
        }
        val mac = Mac.getInstance(algoName)
        mac.init(SecretKeySpec(key, algoName))
        return mac.doFinal(data)
    }

    fun hotp(secret: ByteArray, counter: Long, digits: Int, algorithm: HashAlgorithm): String {
        val msg = ByteArray(8)
        var c = counter
        for (i in 7 downTo 0) {
            msg[i] = (c and 0xff).toByte()
            c = c ushr 8
        }
        val hash = hmac(algorithm, secret, msg)
        val offset = hash[hash.lastIndex].toInt() and 0x0f
        val binary = ((hash[offset].toInt() and 0x7f) shl 24) or
                ((hash[offset + 1].toInt() and 0xff) shl 16) or
                ((hash[offset + 2].toInt() and 0xff) shl 8) or
                (hash[offset + 3].toInt() and 0xff)
        val mod = pow10(digits)
        return (binary % mod).toString().padStart(digits, '0')
    }
}
