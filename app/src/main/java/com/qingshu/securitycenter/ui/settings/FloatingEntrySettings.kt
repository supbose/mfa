package com.qingshu.securitycenter.ui.settings

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.floating.FloatingEntryController
import com.qingshu.securitycenter.ui.common.SettingsGroupCard
import com.qingshu.securitycenter.ui.common.SettingsSubSwitchRow
import com.qingshu.securitycenter.ui.icons.AppIcons

/**
 * 设置页「悬浮入口」开关卡片（自包含，不改动 [SettingsPage] 签名）。
 *
 * 开启流程（设计规格 §2.2）：
 *  1) API≥33 且未授权 `POST_NOTIFICATIONS` → 运行时申请（前台服务常驻通知所需）。
 *  2) 无 `SYSTEM_ALERT_WINDOW` → 弹引导弹窗，确认后跳
 *     [Settings.ACTION_MANAGE_OVERLAY_PERMISSION] 由用户手动授予。
 *  3) 已授权 → 直接经 [FloatingEntryController.setEnabled] 启动前台服务（用户前台手势触发，
 *     规避 Android 10+ 后台启动限制）。
 * 从权限设置页返回后复检：已授权则服务带徽标启动；仍拒绝则以「仅通知」降级启动并提示。
 * 关闭 → [FloatingEntryController.setEnabled](false) 停止服务。
 */
@Composable
fun FloatingEntrySettingsCard() {
    val ctx = LocalContext.current
    var enabled by remember { mutableStateOf(FloatingEntryController.isEnabled(ctx)) }
    var showRationale by remember { mutableStateOf(false) }

    // 通知权限结果：仅引用更早声明的 showRationale/enabled/ctx，不回调 requestEnable（避免循环引用）。
    // 拿到权限后继续开启流程：缺悬浮窗权限则弹引导，否则直接启动服务。
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        if (!FloatingEntryController.hasOverlayPermission(ctx)) {
            showRationale = true
        } else {
            FloatingEntryController.setEnabled(ctx, true)
            enabled = true
        }
    }

    // 开启逻辑（声明于 notifLauncher 之后，可安全引用它）。用 when 分支替代 return，规避 lambda 标签限制。
    val requestEnable: () -> Unit = {
        when {
            // 1) 通知权限（API 33+，前台服务常驻通知前提）。
            Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED ->
                notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            // 2) 悬浮窗权限缺失 → 弹引导。
            !FloatingEntryController.hasOverlayPermission(ctx) ->
                showRationale = true
            // 3) 直接启动。
            else -> {
                FloatingEntryController.setEnabled(ctx, true)
                enabled = true
            }
        }
    }

    // 悬浮窗权限结果：返回后复检并（重新）启动服务；已授权带徽标，否则降级仅通知。
    val overlayLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        FloatingEntryController.setEnabled(ctx, true)
        enabled = true
        if (!FloatingEntryController.hasOverlayPermission(ctx)) {
            Toast.makeText(ctx, R.string.floating_entry_enabled_degraded, Toast.LENGTH_SHORT).show()
        }
    }

    // 组卡：主开关（悬浮球服务）+ 子行（屏幕悬浮徽标，仅服务开启时有意义）
    SettingsGroupCard(
        title = stringResource(R.string.settings_floating_ball_title),
        subtitle = stringResource(
            if (enabled) R.string.floating_entry_settings_subtitle_on
            else R.string.floating_entry_settings_subtitle_off
        ),
        checked = enabled,
        onCheckedChange = { on ->
            if (on) requestEnable() else {
                FloatingEntryController.setEnabled(ctx, false)
                enabled = false
            }
        },
        leading = {
            Icon(
                AppIcons.Filled.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(23.dp)
            )
        },
        subContent = if (enabled) {
            {
                var badgeOn by remember { mutableStateOf(FloatingEntryController.isBadgeEnabled(ctx)) }
                SettingsSubSwitchRow(
                    title = stringResource(R.string.floating_badge_title),
                    subtitle = stringResource(R.string.floating_badge_subtitle),
                    checked = badgeOn,
                    onCheckedChange = { on ->
                        FloatingEntryController.setBadgeEnabled(ctx, on)
                        badgeOn = on
                    }
                )
            }
        } else {
            null
        }
    )

    if (showRationale) {
        AlertDialog(
            onDismissRequest = { showRationale = false },
            title = { Text(stringResource(R.string.floating_entry_perm_title)) },
            text = {
                Column(
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .heightIn(max = 320.dp)
                ) {
                    Text(stringResource(R.string.floating_entry_perm_desc))
                    Spacer(Modifier.size(12.dp))
                    Text(
                        stringResource(R.string.floating_entry_perm_brand_hint),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.size(4.dp))
                    Text(
                        FloatingEntryController.overlayPermissionGuide(ctx),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showRationale = false
                    overlayLauncher.launch(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${ctx.packageName}")
                        )
                    )
                }) { Text(stringResource(R.string.floating_entry_perm_go)) }
            },
            dismissButton = {
                TextButton(onClick = { showRationale = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }
}
