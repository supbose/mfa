package com.qingshu.securitycenter.backup

import com.qingshu.securitycenter.totp.HashAlgorithm
import com.qingshu.securitycenter.totp.TotpEntry
import com.qingshu.securitycenter.totp.TotpType
import org.json.JSONArray
import org.json.JSONObject

/** 备份包格式版本，便于未来升级时兼容旧备份。 */
const val BACKUP_FORMAT_VERSION = 1

/**
 * 单个令牌的可移植快照：与本地 [TotpEntry] 解耦，剔除设备私有字段（id、createdAt），
 * 仅保留跨设备可重建 TOTP 所需的字段。
 */
data class BackupToken(
    val type: String,
    val label: String,
    val issuer: String? = null,
    val secret: String,
    val algorithm: String = "SHA1",
    val digits: Int = 6,
    val period: Int = 30,
    val counter: Long = 0,
    /** 用户自定义标签；空串 = 未定义标签。旧版本备份无此字段，解析时缺省为空。 */
    val tag: String = "",
    /**
     * 置顶标记。旧版本备份无此字段，解析时缺省为 false（未置顶）。
     * 纳入备份是为了跨机恢复时保留用户的置顶偏好（在 A 机置顶的项，恢复到 B 机仍在顶部）。
     */
    val pinned: Boolean = false,
    /**
     * 用户自定义显示名。旧版本备份无此字段，解析时缺省为空（未改名）。
     * 不升 BACKUP_FORMAT_VERSION：可选字段，留空不写出，旧解析端自然忽略。
     */
    val alias: String = "",
    /**
     * 头像图标 key。旧版本备份无此字段，解析时缺省为空（自动匹配模式）。
     * 不升 BACKUP_FORMAT_VERSION：可选字段，留空不写出，旧解析端自然忽略。
     */
    val icon: String = "",
)

/** 备份明文载荷（加密前的结构）。 */
data class BackupPayload(
    val format: Int = BACKUP_FORMAT_VERSION,
    val app: String = "qingshu-securitycenter",
    val tokens: List<BackupToken>,
)

/**
 * 加密信封：除 [ct] 外均非密，可明文落库（[ct] 为 AES-GCM 密文）。
 * salt / iv 随信封一起保存，解密时复用。
 */
data class BackupEnvelope(
    val v: Int = 1,
    val kdf: String = "PBKDF2-SHA256",
    val iter: Int,
    val salt: String,
    val iv: String,
    val ct: String,
)

/** 本地 [TotpEntry] → 可移植备份令牌。 */
fun TotpEntry.toBackupToken(): BackupToken = BackupToken(
    type = type.name,
    label = label,
    issuer = issuer,
    secret = secret,
    algorithm = algorithm.name,
    digits = digits,
    period = period,
    counter = counter,
    tag = tag,
    pinned = pinned,
    alias = alias,
    icon = icon,
)

/**
 * 备份令牌 → 本地 [TotpEntry]（id 由 Room 自增，createdAt 置 0）。
 *
 * 未知枚举值（type / algorithm，来自更新版本的 App 写入的备份）返回 null，
 * 由调用方跳过该条并汇总提示——绝不让单条坏数据毁掉整份备份的恢复。
 */
fun BackupToken.toTotpEntry(): TotpEntry? {
    val t = TotpType.entries.firstOrNull { it.name == type } ?: return null
    val a = HashAlgorithm.entries.firstOrNull { it.name == algorithm } ?: return null
    return TotpEntry(
        type = t,
        label = label,
        issuer = issuer,
        secret = secret,
        algorithm = a,
        digits = digits,
        period = period,
        counter = counter,
        tag = tag,
        pinned = pinned,
        alias = alias,
        icon = icon,
    )
}

private fun BackupToken.toJson(): JSONObject = JSONObject().apply {
    put("type", type)
    put("label", label)
    if (!issuer.isNullOrBlank()) put("issuer", issuer)
    put("secret", secret)
    put("algorithm", algorithm)
    put("digits", digits)
    put("period", period)
    put("counter", counter)
    if (tag.isNotBlank()) put("tag", tag)
    // 仅在置顶时写出：未置顶是绝大多数情况，省略字段可让旧版本解析器自然回退到 false
    if (pinned) put("pinned", true)
    // 仅在改名时写出：未改名是绝大多数情况，省略字段可让旧版本解析器自然回退到空串
    if (alias.isNotBlank()) put("alias", alias)
    // 仅在设了图标时写出：自动匹配是绝大多数情况，省略字段可让旧版本解析器自然回退到空串
    if (icon.isNotBlank()) put("icon", icon)
}

/** 序列化明文载荷为 JSON 字符串。 */
fun BackupPayload.toJson(): String {
    val arr = JSONArray()
    tokens.forEach { arr.put(it.toJson()) }
    return JSONObject().apply {
        put("format", format)
        put("app", app)
        put("tokens", arr)
    }.toString()
}

/** 从 JSON 解析明文载荷（容忍缺字段，向前兼容旧备份）。 */
fun parseBackupPayload(text: String): BackupPayload {
    val obj = JSONObject(text)
    val arr = obj.optJSONArray("tokens") ?: JSONArray()
    val tokens = mutableListOf<BackupToken>()
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        tokens += BackupToken(
            type = o.optString("type", TotpType.TOTP.name),
            label = o.optString("label"),
            issuer = o.optString("issuer", "").ifBlank { null },
            secret = o.optString("secret"),
            algorithm = o.optString("algorithm", HashAlgorithm.SHA1.name),
            digits = o.optInt("digits", 6),
            period = o.optInt("period", 30),
            counter = o.optLong("counter", 0),
            tag = o.optString("tag", ""),
            pinned = o.optBoolean("pinned", false),
            alias = o.optString("alias", ""),
            icon = o.optString("icon", ""),
        )
    }
    return BackupPayload(
        format = obj.optInt("format", BACKUP_FORMAT_VERSION),
        app = obj.optString("app", "qingshu-securitycenter"),
        tokens = tokens,
    )
}

/** 序列化信封为 JSON 字符串。 */
fun BackupEnvelope.toJson(): String = JSONObject().apply {
    put("v", v)
    put("kdf", kdf)
    put("iter", iter)
    put("salt", salt)
    put("iv", iv)
    put("ct", ct)
}.toString()

/** 从 JSON 解析信封。 */
fun parseBackupEnvelope(text: String): BackupEnvelope {
    val o = JSONObject(text)
    return BackupEnvelope(
        v = o.optInt("v", 1),
        kdf = o.optString("kdf", "PBKDF2-SHA256"),
        // 缺省值引用 BackupCrypto.ITERATIONS，不另写字面量（见该常量注释）
        iter = o.optInt("iter", BackupCrypto.ITERATIONS),
        salt = o.optString("salt"),
        iv = o.optString("iv"),
        ct = o.optString("ct"),
    )
}
