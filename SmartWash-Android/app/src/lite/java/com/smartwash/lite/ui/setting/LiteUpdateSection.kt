package com.smartwash.lite.ui.setting

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.work.WorkManager
import com.smartwash.R
import com.smartwash.common.ui.components.AppConfirmDialog
import com.smartwash.common.ui.components.ButtonSpinner
import com.smartwash.common.ui.theme.AppColors
import com.smartwash.common.ui.theme.AppDimens
import com.smartwash.common.ui.theme.IconBox
import com.smartwash.common.utils.HapticEffect
import com.smartwash.common.utils.currentView
import com.smartwash.common.utils.performHaptic
import com.smartwash.common.utils.pressable
import com.smartwash.feature.update.service.ApkInstaller

/**
 * lite 设置页「检查更新」区块（flavor 源集专属）：行 + 更新流程弹窗。
 *
 * 与 full 的差异：无「自动更新」开关、无启动静默检查、无事件总线——一切由用户点击触发。
 * 行内反馈检查中（副标题原位换 [ButtonSpinner]）/下载中（副标题显示进度）；发现新版本弹说明窗
 * （版本 + 更新内容）；下载中弹进度窗（**防误触**，仅「后台下载」/「取消下载」两个显式动作）；
 * 完成弹「安装包已就位」确认窗；失败弹错误窗（可重试）。
 *
 * 进度保留：下载中「后台下载」只最小化、不撤任务（进度转设置页行内 + 系统通知）；
 * 再次点「检查更新」若在途任务存在则直接恢复进度，不重新检查/重下。
 *
 * 视觉全部取自清氧令牌（[AppColors] / [AppDimens]）；行高 64dp 与 lite 设置页其他行同口径。
 */
@Composable
fun LiteUpdateSection(
    workManager: WorkManager,
    updateViewModel: LiteUpdateViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val view = currentView()
    val state by updateViewModel.state.collectAsState()
    val backgroundDownload by updateViewModel.backgroundDownload.collectAsState()

    var showUpdateDialog by remember { mutableStateOf(false) }
    var showDownloadDialog by remember { mutableStateOf(false) }
    var showInstallDialog by remember { mutableStateOf(false) }
    var showErrorDialog by remember { mutableStateOf(false) }

    // 通知权限：点「立即更新」时若无则申请；未授权也能下载（进度走设置页行内兜底）
    val hasNotificationPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            showUpdateDialog = false
            updateViewModel.startDownload(workManager)
        }
        // 拒绝：不下载，保持说明窗供用户重试或稍后
    }

    // 状态驱动的弹窗切换（副作用出组合期，禁止组合期直接弹）
    LaunchedEffect(state) {
        when (state) {
            is LiteUpdateState.UpdateAvailable -> showUpdateDialog = true
            // 后台下载时隐藏进度窗（进度由行内 + 通知承接），恢复时重新显示
            is LiteUpdateState.Downloading -> showDownloadDialog = !backgroundDownload
            is LiteUpdateState.Downloaded -> {
                showDownloadDialog = false
                showInstallDialog = true
            }
            is LiteUpdateState.Error -> {
                showDownloadDialog = false
                showErrorDialog = true
            }
            else -> {}
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(
                onClick = {
                    view.performHaptic(HapticEffect.SELECTION)
                    updateViewModel.checkForUpdate(workManager)
                },
            )
            .height(64.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBox(
            icon = Icons.Filled.Refresh,
            size = 32.dp,
            iconSize = 20.dp,
            containerColor = AppColors.colorScheme.iconContainerGreen,
            iconTint = AppColors.colorScheme.iconForegroundGreen,
        )
        Spacer(modifier = Modifier.width(AppDimens.spaceSm))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.lite_setting_check_update),
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.colorScheme.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // 副标题：检查中 spinner / 下载中行内进度 / 其余当前版本（对齐 full 检查反馈）
            when (val s = state) {
                is LiteUpdateState.Checking -> ButtonSpinner(
                    size = 16.dp,
                    strokeWidth = 2.dp,
                    color = AppColors.colorScheme.textSecondary,
                    modifier = Modifier.padding(top = 2.dp),
                )
                is LiteUpdateState.Downloading -> Text(
                    text = if (s.totalBytes > 0) {
                        "${s.progress}% · ${formatFileSize(s.downloadedBytes)} / ${formatFileSize(s.totalBytes)}"
                    } else {
                        "${s.progress}% · ${formatFileSize(s.downloadedBytes)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.colorScheme.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
                else -> Text(
                    text = stringResource(R.string.lite_setting_check_update_desc, updateViewModel.currentVersionName),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppColors.colorScheme.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = AppColors.colorScheme.textTertiary
        )
    }

    // 已是最新：轻提示（不落弹窗，避免打断）
    if (state is LiteUpdateState.LatestVersion) {
        LaunchedEffect(state) {
            Toast.makeText(
                context,
                context.getString(R.string.already_latest),
                Toast.LENGTH_SHORT,
            ).show()
            updateViewModel.reset()
        }
    }

    if (showUpdateDialog) {
        val version = (state as? LiteUpdateState.UpdateAvailable)?.version
        // 双按钮确认窗：仅「立即更新」点击才启动下载（原 AppInfoDialog 单按钮 +
        // LaunchedEffect(version) 弹窗出现即下载，用户未确认就开始下载）
        AppConfirmDialog(
            title = stringResource(R.string.new_version_available),
            message = version?.let {
                stringResource(R.string.update_version_format, it.versionName, it.releaseDate) +
                    (if (it.changelog.isNotBlank()) "\n\n" + it.changelog else "")
            }.orEmpty(),
            confirmText = stringResource(R.string.update_now),
            cancelText = stringResource(R.string.update_later),
            onConfirm = {
                if (hasNotificationPermission) {
                    showUpdateDialog = false
                    updateViewModel.startDownload(workManager)
                } else {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onDismiss = {
                showUpdateDialog = false
                updateViewModel.reset()
            },
        )
    }

    if (showDownloadDialog) {
        val downloading = state as? LiteUpdateState.Downloading
        // 防误触进度窗：下载中不可点空白/返回关闭；「后台下载」继续下载，「取消下载」撤销任务
        LiteDownloadProgressDialog(
            progress = downloading?.progress ?: 0,
            downloadedBytes = downloading?.downloadedBytes ?: 0L,
            totalBytes = downloading?.totalBytes ?: 0L,
            onBackgroundDownload = {
                showDownloadDialog = false
                updateViewModel.minimizeDownload()
            },
            onCancel = {
                showDownloadDialog = false
                updateViewModel.cancelDownload(workManager)
            },
        )
    }

    if (showInstallDialog) {
        val file = (state as? LiteUpdateState.Downloaded)?.file
        AppConfirmDialog(
            title = stringResource(R.string.download_complete),
            message = stringResource(R.string.download_complete_message),
            confirmText = stringResource(R.string.install_now),
            cancelText = stringResource(R.string.install_later),
            onConfirm = {
                showInstallDialog = false
                file?.let { apkFile ->
                    view.performHaptic(HapticEffect.MEDIUM)
                    // 无安装权限时 ApkInstaller 跳系统设置页引导；返回后仍可重点安装
                    ApkInstaller.requestInstall(context, apkFile)
                    updateViewModel.onInstallStarted()
                }
                updateViewModel.reset()
            },
            onDismiss = {
                showInstallDialog = false
                updateViewModel.reset()
            },
        )
    }

    if (showErrorDialog) {
        val message = (state as? LiteUpdateState.Error)?.message.orEmpty()
        AppConfirmDialog(
            title = stringResource(R.string.download_failed),
            message = message,
            confirmText = stringResource(R.string.retry),
            cancelText = stringResource(R.string.cancel),
            onConfirm = {
                showErrorDialog = false
                updateViewModel.startDownload(workManager)
            },
            onDismiss = {
                showErrorDialog = false
                updateViewModel.reset()
            },
        )
    }
}

/** 字节数格式化（B/KB/MB，与 ApkDownloadWorker 同口径） */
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
