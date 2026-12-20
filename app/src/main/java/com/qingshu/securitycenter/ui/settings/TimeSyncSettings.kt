package com.qingshu.securitycenter.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.network.NetFeature
import com.qingshu.securitycenter.network.NetworkGate
import com.qingshu.securitycenter.network.OfflineBlockedException
import com.qingshu.securitycenter.ui.common.SettingsCard
import com.qingshu.securitycenter.ui.icons.AppIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME

/**
 * 「我的」页 时间同步：校对手机时间与网络标准时间。
 *
 * TOTP 令牌基于时间计算，手机时钟偏差超过 1 分钟就会验证失败且不易察觉——
 * 这里把两边时间并排展示，让用户能直观发现偏差。
 *
 * 标准时间来源：候选站点的 HTTP `Date` 响应头（秒级精度，足够判断分钟级偏差）。
 * 多源依次探测容灾；纯本地模式下经 [NetworkGate] 拦截。
 */
@Composable
fun TimeSyncSettingsCard() {
    var show by remember { mutableStateOf(false) }
    SettingsCard(
        title = stringResource(R.string.settings_time_sync_title),
        subtitle = stringResource(R.string.settings_time_sync_subtitle),
        onClick = { show = true },
        leading = {
            Icon(
                AppIcons.Filled.Schedule,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(23.dp)
            )
        }
    )
    if (show) {
        TimeSyncDialog(onDismiss = { show = false })
    }
}

@Composable
private fun TimeSyncDialog(onDismiss: () -> Unit) {
    // 手机时间：弹窗存续期每秒走字
    var phoneMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            phoneMillis = System.currentTimeMillis()
            delay(1_000)
        }
    }
    // 标准时间：存「抓取时刻的 设备↔标准 偏移量」，之后随本地秒针一起走字
    // （显示 = 手机时间 + 偏移），两个时间同拍推进；null=获取中 / 失败
    var offsetMillis by remember { mutableStateOf<Long?>(null) }
    var errorRes by remember { mutableIntStateOf(0) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(attempt) {
        errorRes = 0
        offsetMillis = null
        try {
            offsetMillis = fetchStandardTime().toEpochMilli() - System.currentTimeMillis()
        } catch (e: OfflineBlockedException) {
            errorRes = NetworkGate.blockMessageRes(NetFeature.TIME_SYNC)
        } catch (e: Exception) {
            errorRes = R.string.time_sync_failed
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                TimeRow(
                    icon = AppIcons.Filled.Public,
                    title = stringResource(R.string.time_sync_phone_title),
                    time = formatTime(phoneMillis)
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                TimeRow(
                    icon = AppIcons.Filled.Schedule,
                    title = stringResource(R.string.time_sync_standard_title),
                    time = when {
                        offsetMillis != null -> formatTime(phoneMillis + offsetMillis!!)
                        errorRes != 0 -> stringResource(errorRes)
                        else -> stringResource(R.string.time_sync_loading)
                    },
                    isError = errorRes != 0
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Text(
                    stringResource(R.string.time_sync_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 20.sp,
                    modifier = Modifier.padding(vertical = 14.dp)
                )
                if (errorRes != 0) {
                    TextButton(
                        onClick = { attempt++ },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                    ) {
                        Text(stringResource(R.string.time_sync_retry))
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeRow(icon: ImageVector, title: String, time: String, isError: Boolean = false) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(34.dp)
        )
        Spacer(Modifier.width(18.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                time,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/** 秒级显示格式：`yyyy-MM-dd HH:mm:ss`（设备时区）。 */
private val TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

private fun formatTime(millis: Long): String =
    TIME_FORMAT.withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(millis))

/** 标准时间候选源（HTTPS，按序探测）。GitHub 在部分网络不可达，不入选。 */
private val TIME_SOURCES = listOf("https://gitee.com", "https://www.baidu.com", "https://cnb.cool")

/** 拉取标准时间：依次探测候选源，返回首个可用 `Date` 头；全失败抛最后一个 [IOException]。 */
private suspend fun fetchStandardTime(): Instant {
    var last: IOException = IOException("no time source reachable")
    for (url in TIME_SOURCES) {
        try {
            return fetchDateHeader(url)
        } catch (e: OfflineBlockedException) {
            throw e // 纯本地模式拦截：直接上抛，不当成「源不可用」
        } catch (e: IOException) {
            last = e
        }
    }
    throw last
}

private suspend fun fetchDateHeader(url: String): Instant = withContext(Dispatchers.IO) {
    NetworkGate.require(NetFeature.TIME_SYNC)
    var conn: HttpURLConnection? = null
    try {
        conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "HEAD"
            connectTimeout = 4_000
            readTimeout = 4_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "qingshu-security-center")
        }
        val code = conn.responseCode
        val date = conn.getHeaderField("Date") ?: throw IOException("HTTP $code 无 Date 头")
        // RFC_1123 解析失败包成 IOException，交给上层换下一个源
        try {
            ZonedDateTime.parse(date, RFC_1123_DATE_TIME).toInstant()
        } catch (e: Exception) {
            throw IOException("Date 头解析失败: $date", e)
        }
    } finally {
        conn?.disconnect()
    }
}
