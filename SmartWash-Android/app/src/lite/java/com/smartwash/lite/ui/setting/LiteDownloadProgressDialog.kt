package com.smartwash.lite.ui.setting

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.smartwash.R
import com.smartwash.common.ui.components.AppButton
import com.smartwash.common.ui.components.AppButtonVariant
import com.smartwash.common.ui.components.DrumMark
import com.smartwash.common.ui.components.dialogEnterMotion
import com.smartwash.common.ui.theme.AppColors
import com.smartwash.common.ui.theme.AppDimens
import com.smartwash.common.ui.theme.AppElevation
import com.smartwash.common.ui.theme.AppTextStyles
import com.smartwash.common.utils.defaultSpring
import com.smartwash.common.utils.motionSpec

/**
 * lite 下载进度弹窗（对齐 full 的 DownloadProgressDialog 形态，供 lite 变体源集使用）。
 *
 * 与 lite 旧实现的差异：
 * - **防误触**：下载中不允许点空白/返回关闭（[dismissOnClickOutside] / [dismissOnBackPress] 均 false），
 *   关闭只能经「后台下载」或「取消下载」两个显式动作；
 * - **后台下载**：最小化后 WorkManager 下载继续，进度转设置页行内 + 系统通知，完成后回弹安装窗。
 *
 * 进度环由 [DrumMark.progress] 承载真实进度（规范 §5），reduced motion 经 [motionSpec] 降级。
 */
@Composable
fun LiteDownloadProgressDialog(
    progress: Int,
    downloadedBytes: Long,
    totalBytes: Long,
    onBackgroundDownload: () -> Unit,
    onCancel: () -> Unit,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress / 100f,
        animationSpec = motionSpec(defaultSpring()),
        label = "liteDownloadProgress",
    )
    Dialog(
        onDismissRequest = { /* 下载中不允许关闭 */ },
        properties = DialogProperties(
            dismissOnClickOutside = false,
            dismissOnBackPress = false,
        ),
    ) {
        Surface(
            modifier = Modifier.dialogEnterMotion(),
            shape = RoundedCornerShape(AppDimens.radiusLg),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = AppElevation.floatLayer,
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                DrumMark(
                    size = 48.dp,
                    progress = animatedProgress,
                    tint = AppColors.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.downloading_update),
                    style = AppTextStyles.CardTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = if (totalBytes > 0) {
                        stringResource(
                            R.string.download_progress_format,
                            formatFileSize(downloadedBytes),
                            formatFileSize(totalBytes),
                        )
                    } else {
                        formatFileSize(downloadedBytes)
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = AppColors.colorScheme.textSecondary,
                )
                Text(
                    text = "${progress}%",
                    style = AppTextStyles.AmountMedium,
                    color = AppColors.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Spacer(modifier = Modifier.height(20.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    AppButton(
                        text = stringResource(R.string.background_download),
                        onClick = onBackgroundDownload,
                        modifier = Modifier.weight(1f),
                        variant = AppButtonVariant.SECONDARY,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    AppButton(
                        text = stringResource(R.string.cancel_download),
                        onClick = onCancel,
                        modifier = Modifier.weight(1f),
                        variant = AppButtonVariant.SECONDARY,
                        contentColor = AppColors.colorScheme.dangerInk,
                    )
                }
            }
        }
    }
}

/** 字节数格式化（B/KB/MB，与 ApkDownloadWorker / full 弹窗同口径） */
private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024
    return when {
        bytes >= mb -> String.format("%.1f MB", bytes / mb)
        bytes >= kb -> String.format("%.1f KB", bytes / kb)
        else -> "$bytes B"
    }
}
