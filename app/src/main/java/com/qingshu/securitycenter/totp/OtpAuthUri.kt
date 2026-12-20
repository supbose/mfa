package com.qingshu.securitycenter.totp

import android.net.Uri

/** 解析 otpauth:// URI（Google Authenticator / Authy / Steam 等通用格式）。 */
object OtpAuthUri {
    fun parse(uri: String): TotpEntry? {
        val u = Uri.parse(uri)
        if (u.scheme != "otpauth") return null
        val typeRaw = u.host?.lowercase() ?: return null
        val type = when (typeRaw) {
            "totp" -> TotpType.TOTP
            "hotp" -> TotpType.HOTP
            "steam" -> TotpType.STEAM
            else -> TotpType.TOTP
        }
        val rawPath = u.path?.removePrefix("/") ?: return null
        val (issuerFromPath, account) = if (rawPath.contains(":")) {
            val idx = rawPath.indexOf(":")
            rawPath.substring(0, idx) to rawPath.substring(idx + 1)
        } else null to rawPath

        val q = parseQuery(u.encodedQuery ?: return null)
        val secret = q["secret"] ?: return null
        val issuer = q["issuer"] ?: issuerFromPath
        val algorithm = when ((q["algorithm"] ?: "SHA1").uppercase()) {
            "SHA256" -> HashAlgorithm.SHA256
            "SHA512" -> HashAlgorithm.SHA512
            else -> HashAlgorithm.SHA1
        }
        val digits = q["digits"]?.toIntOrNull() ?: 6
        val period = q["period"]?.toIntOrNull() ?: 30
        val counter = q["counter"]?.toLongOrNull() ?: 0
        return TotpEntry(
            type = type,
            label = account,
            issuer = issuer,
            secret = secret,
            algorithm = algorithm,
            digits = digits.coerceIn(6, 8),
            period = period,
            counter = counter
        )
    }

    private fun parseQuery(query: String): Map<String, String> =
        query.split("&").mapNotNull { pair ->
            val kv = pair.split("=", limit = 2)
            if (kv.size == 2) kv[0] to Uri.decode(kv[1]) else null
        }.toMap()
}
