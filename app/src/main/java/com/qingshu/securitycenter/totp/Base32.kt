package com.qingshu.securitycenter.totp

/**
 * 手写 RFC4648 Base32 编解码（字母表 A-Z2-7）。
 * 容忍大小写与空白/填充符，用于解析 TOTP 密钥。
 */
object Base32 {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    // 预编译：decode 会被每条令牌每秒调用一次，此前每次都 toRegex() 重新编译正则。
    private val WHITESPACE = Regex("\\s")

    private val LOOKUP = IntArray(128) { -1 }.apply {
        for (i in ALPHABET.indices) {
            this[ALPHABET[i].code] = i
            this[ALPHABET[i].lowercase().first().code] = i
        }
    }

    fun decode(input: String): ByteArray {
        val cleaned = input.uppercase().replace("=", "").replace(WHITESPACE, "")
        if (cleaned.isEmpty()) return ByteArray(0)
        var buffer = 0
        var bitsLeft = 0
        val out = ByteArray(cleaned.length * 5 / 8)
        var outPos = 0
        for (c in cleaned) {
            val v = LOOKUP[c.code]
            if (v < 0) throw IllegalArgumentException("非法 Base32 字符: $c")
            buffer = (buffer shl 5) or v
            bitsLeft += 5
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                out[outPos++] = (buffer ushr bitsLeft).toByte()
            }
        }
        return out.copyOf(outPos)
    }

    /**
     * 安全解码：遇到非法字符返回 null，不抛异常。
     *
     * 存在意义：[decode] 抛 [IllegalArgumentException]，而列表渲染对每条令牌每秒都会
     * 调用一次解码（见 TotpGenerator.generate）。单条脏密钥（备份恢复、历史遗留数据
     * 绕过写入端校验入库）就会让整个页面崩溃，因此渲染路径必须走本函数降级。
     * 写入端校验仍应使用 [decode] 的抛异常语义（AddEntrySheet 据此判定密钥是否合法）。
     */
    fun decodeOrNull(input: String): ByteArray? =
        runCatching { decode(input) }.getOrNull()

    fun encode(data: ByteArray): String {
        if (data.isEmpty()) return ""
        val out = StringBuilder()
        var buffer = 0
        var bitsLeft = 0
        for (b in data) {
            buffer = (buffer shl 8) or (b.toInt() and 0xff)
            bitsLeft += 8
            while (bitsLeft >= 5) {
                bitsLeft -= 5
                out.append(ALPHABET[(buffer ushr bitsLeft) and 0x1f])
            }
        }
        if (bitsLeft > 0) {
            out.append(ALPHABET[(buffer shl (5 - bitsLeft)) and 0x1f])
        }
        return out.toString()
    }
}
