package com.qingshu.securitycenter.ui.update

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qingshu.qup.DownloadProgress
import com.qingshu.securitycenter.BuildConfig
import com.qingshu.securitycenter.R
import com.qingshu.securitycenter.ui.common.BottomSheetOverlay
import com.qingshu.securitycenter.ui.icons.AppIcons

/**
 * 所有检查地址不可达时的「前往官方下载页」引导（B8 从 UpdateOverlay.kt 拆出）。
 */
@Composable
internal fun FallbackPromptOverlay(vm: UpdateViewModel) {
    BottomSheetOverlay(onDismiss = { vm.dismissFallback() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.primary, shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AppIcons.Filled.SystemUpdate,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                stringResource(R.string.update_fallback_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.update_fallback_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp
            )
            Spacer(Modifier.height(20.dp))
            // 可点击入口：调用系统能力在手机浏览器中打开官方下载页
            // 高度用 heightIn(min=48dp)：英文 "Go to official download page" 较长，
            // 系统字体放大/窄屏折行时固定 48dp 会裁掉第二行，改为最小高度自适应。
            Button(
                onClick = { vm.openOfficialSite() },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    stringResource(R.string.update_fallback_action),
                    color = MaterialTheme.colorScheme.onPrimary,
                    style = MaterialTheme.typography.titleSmall
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                BuildConfig.OFFICIAL_SITE_URL,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(14.dp))
            TextButton(
                onClick = { vm.dismissFallback() },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
            ) {
                Text(
                    stringResource(R.string.update_later_retry),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

/**
 * 独立下载进度弹窗（B8 从 UpdateOverlay.kt 拆出）。
 * 仅当没有升级抽屉时显示（例如强制升级由 ValidatorApp 自动下载），避免与抽屉内进度重复。
 */
@Composable
internal fun DownloadProgressOverlay(progress: DownloadProgress) {
    // 进度弹窗保持模态（onDismiss = null），防止误触底层界面
    BottomSheetOverlay(onDismiss = null) {
        // 顶部主题色区域 + 火箭
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .background(MaterialTheme.colorScheme.onPrimary, shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AppIcons.Filled.SystemUpdate,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        // 内容区
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 百分比大数字：总长度未知时不显示误导性的 0%，由下方明细与状态文字说明
            val percentValue = downloadPercentText(progress)
            if (percentValue != null) {
                Text(
                    "$percentValue%",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.primary,
                    // 定宽居中：9%→10%→100% 位数变化时数字不左右跳
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(120.dp)
                )
                Spacer(Modifier.height(16.dp))
            }
            // 进度条：直连真实字节比例 / 未知长度循环动画
            DownloadProgressBar(progress)
            Spacer(Modifier.height(10.dp))
            // 实时明细：已下/总大小 · 速度 · 预计剩余
            DownloadProgressDetail(progress)
            Spacer(Modifier.height(6.dp))
            // 状态文字
            val statusText = if (progress.isComplete) {
                stringResource(R.string.update_status_download_done)
            } else {
                downloadStatusText(progress)
            }
            Text(
                statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}
