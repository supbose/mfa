package com.qingshu.securitycenter.totp

/** 统一入口：依据条目类型生成当前码与剩余秒数。纯本地、离线优先。 */
object TotpGenerator {
    fun generate(entry: TotpEntry, atTimeMillis: Long = System.currentTimeMillis()): String {
        // 渲染路径绝不因单条脏数据崩溃：本函数每秒对列表中每条令牌调用一次，
        // 若用 Base32.decode 抛异常，一条非法密钥（备份恢复、历史遗留数据绕过
        // 写入端校验）就会让整个页面崩溃。解码失败降级为空码，该条目显示为空白。
        val secret = Base32.decodeOrNull(entry.secret) ?: return ""
        return when (entry.type) {
            TotpType.TOTP -> Totp.totp(secret, entry.period, entry.digits, entry.algorithm, atTimeMillis)
            TotpType.HOTP -> Hotp.hotp(secret, entry.counter, entry.digits, entry.algorithm)
            // Steam 协议码长固定 5（26 字符字母表），忽略条目里存储的 digits
            TotpType.STEAM -> SteamTotp.generate(secret, digits = 5, atTimeMillis = atTimeMillis)
        }
    }

    /**
     * 当前码的剩余有效秒数。
     *
     * 用 `when` 而非 `if/else` 穷尽三种类型：将来新增 `TotpType` 时这里会**编译期报错**，
     * 不会静默落到某个默认分支上。
     */
    fun remainingSeconds(entry: TotpEntry, atTimeMillis: Long = System.currentTimeMillis()): Int =
        when (entry.type) {
            // HOTP 由计数器驱动，没有时间周期，倒计时对它没有意义。
            // 必须在这里短路：手工添加的 HOTP 其 period 被固定为 0，走下面的
            // `% period` 会抛 ArithmeticException，而列表对每个条目每秒都会调用本函数。
            TotpType.HOTP -> 0

            // 引用 SteamTotp.PERIOD 而非写死 30：周期常量只有一处定义，改一处即可生效。
            TotpType.STEAM -> SteamTotp.PERIOD - ((atTimeMillis / 1000) % SteamTotp.PERIOD).toInt()

            TotpType.TOTP -> Totp.remainingSeconds(entry.period, atTimeMillis)
        }
}
