package com.smartwash.lite.ui.setting

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.smartwash.common.network.exception.NetworkException
import com.smartwash.common.utils.AppLogger
import com.smartwash.feature.update.api.model.AppVersionVo
import com.smartwash.feature.update.repository.AppUpdateRepository
import com.smartwash.feature.update.service.ApkDownloadWorker
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import javax.inject.Inject

/**
 * lite 手动检查更新状态（对齐 full 的 UpdateState 子集，无「自动更新」与事件总线）。
 *
 * 状态机：Idle → Checking →（LatestVersion | UpdateAvailable）→ Preparing →
 * Downloading → Downloaded → Installing；任一步失败 → Error。
 */
sealed interface LiteUpdateState {
    data object Idle : LiteUpdateState
    data object Checking : LiteUpdateState
    data object LatestVersion : LiteUpdateState
    data class UpdateAvailable(val version: AppVersionVo) : LiteUpdateState
    data object Preparing : LiteUpdateState
    data class Downloading(
        val progress: Int,
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = 0L,
    ) : LiteUpdateState
    data class Downloaded(val file: File) : LiteUpdateState
    data object Installing : LiteUpdateState
    data class Error(val message: String) : LiteUpdateState
}

/**
 * lite 变体「检查更新」ViewModel（flavor 源集专属）。
 *
 * 复用 `:feature:update:core` 的 [AppUpdateRepository]（版本比较 + 预签名地址）与
 * [ApkDownloadWorker]（下载链路），**不依赖 :feature:update:impl**（无启动静默检查、
 * 无 UpdateEventBus/UpdateViewModel）——lite 只在设置页手动触发。
 *
 * 与 full 的差异：
 * - 无「自动更新」开关（lite 不注册 UpdateInitTask，无静默检查）；
 * - 无「不再提醒此版本」（手动检查如实提示）；
 * - 有「后台下载」：下载中可最小化，进度转设置页行内 + 系统通知，完成后回弹安装窗；
 * - 在途任务复用：同版本下载进行中再次触发不重复入队，再次点「检查更新」直接恢复进度。
 */
@HiltViewModel
class LiteUpdateViewModel @Inject constructor(
    private val repository: AppUpdateRepository,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val _state = MutableStateFlow<LiteUpdateState>(LiteUpdateState.Idle)
    val state: StateFlow<LiteUpdateState> = _state.asStateFlow()

    /**
     * 后台下载标记：为 true 时进度窗隐藏、下载继续（进度体现在设置页行内与系统通知），
     * 完成/失败/取消时复位让完成/错误窗正常回弹。
     */
    private val _backgroundDownload = MutableStateFlow(false)
    val backgroundDownload: StateFlow<Boolean> = _backgroundDownload.asStateFlow()

    /** 当前版本名（设置页副标题与检查失败提示用） */
    val currentVersionName: String = repository.getCurrentVersionName()

    /** 防重复检查（手动点击连点守卫） */
    private var checking = false

    /** 已入队的下载任务 id（进度监听用；下载中不可重复入队） */
    private var downloadWorkId: String? = null

    /** 缓存本次检查到的版本（下载调度用） */
    private var latestVersion: AppVersionVo? = null

    /**
     * 手动检查更新：拉最新版本 → 有新版进 [LiteUpdateState.UpdateAvailable]，
     * 否则 [LiteUpdateState.LatestVersion]。失败进 [LiteUpdateState.Error]（页面 Toast）。
     *
     * 若已有同版本下载在途（含用户「后台下载」后），直接恢复进度，不重新检查/重下。
     */
    fun checkForUpdate(workManager: WorkManager) {
        if (checking) return
        if (resumeInFlightDownload(workManager)) return
        checking = true
        _state.value = LiteUpdateState.Checking
        viewModelScope.launch {
            try {
                val version = repository.getLatestVersion()
                latestVersion = version
                _state.value = if (repository.shouldUpdate(version.versionCode)) {
                    LiteUpdateState.UpdateAvailable(version)
                } else {
                    LiteUpdateState.LatestVersion
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: NetworkException) {
                AppLogger.warn(TAG, "lite 检查更新失败: ${e.message}")
                _state.value = LiteUpdateState.Error(e.message ?: "检查更新失败")
            } catch (e: Exception) {
                AppLogger.warn(TAG, "lite 检查更新失败", e)
                _state.value = LiteUpdateState.Error("检查更新失败")
            } finally {
                checking = false
            }
        }
    }

    /**
     * 开始下载：先取预签名地址，再入队 [ApkDownloadWorker] 并监听进度。
     * 本地已有完整安装包时直接进 [LiteUpdateState.Downloaded]（不重复下载）。
     */
    fun startDownload(workManager: WorkManager) {
        val version = latestVersion ?: run {
            AppLogger.warn(TAG, "startDownload 在未持有最新版本信息时被调用，忽略")
            return
        }
        if (_state.value is LiteUpdateState.Downloading) return
        _state.value = LiteUpdateState.Preparing
        viewModelScope.launch {
            try {
                val apkFile = ApkDownloadWorker.apkFile(context, version.versionCode)
                if (isApkUsable(apkFile, version)) {
                    AppLogger.info(TAG, "命中本地已下载的安装包，跳过重复下载：${apkFile.absolutePath}")
                    _state.value = LiteUpdateState.Downloaded(apkFile)
                    return@launch
                }
                val url = repository.getPresignedDownloadUrl()
                enqueueDownload(workManager, url, version)
            } catch (e: CancellationException) {
                throw e
            } catch (e: NetworkException) {
                AppLogger.error(TAG, "获取 APK 预签名下载地址失败", e)
                _state.value = LiteUpdateState.Error(e.message ?: "获取下载地址失败")
            } catch (e: Exception) {
                AppLogger.error(TAG, "获取 APK 预签名下载地址失败", e)
                _state.value = LiteUpdateState.Error("获取下载地址失败")
            }
        }
    }

    /** 最小化下载弹窗转后台下载（下载不中断，进度由设置页行内与系统通知承接） */
    fun minimizeDownload() {
        _backgroundDownload.value = true
    }

    /** 下载完成回调（复位后台标记，完成窗正常回弹） */
    fun onDownloadComplete(file: File) {
        _backgroundDownload.value = false
        _state.value = LiteUpdateState.Downloaded(file)
    }

    /** 下载失败回调（复位后台标记，错误窗含重试正常回弹） */
    fun onDownloadFailed(message: String) {
        _backgroundDownload.value = false
        _state.value = LiteUpdateState.Error(message)
    }

    /** 入队下载并挂进度监听（WorkManager 唯一任务名按 versionCode，同版本复用） */
    private fun enqueueDownload(workManager: WorkManager, downloadUrl: String, version: AppVersionVo) {
        val uniqueName = uniqueWorkName(version.versionCode)

        // 复用：同版本任务在进行中 → 复用其 workId 挂监听，不重复入队
        inFlightWorkId(workManager, uniqueName)?.let { workId ->
            AppLogger.info(TAG, "同版本下载任务已存在（state 在进行中），复用不重下：$uniqueName")
            downloadWorkId = workId
            // 已有监听在跑（如后台下载期间）则不重复挂，避免同一 workId 双通道更新状态
            if (downloadWorkId != workId) {
                observeProgress(workManager, UUID.fromString(workId))
            }
            return
        }

        val request = OneTimeWorkRequestBuilder<ApkDownloadWorker>()
            .setInputData(
                workDataOf(
                    ApkDownloadWorker.KEY_APK_URL to downloadUrl,
                    ApkDownloadWorker.KEY_SHA256 to version.sha256,
                    ApkDownloadWorker.KEY_VERSION_NAME to version.versionName,
                    ApkDownloadWorker.KEY_VERSION_CODE to version.versionCode,
                )
            )
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
            )
            .build()
        workManager.enqueueUniqueWork(uniqueName, ExistingWorkPolicy.REPLACE, request)
        downloadWorkId = request.id.toString()
        observeProgress(workManager, request.id)
    }

    /**
     * 恢复在途下载：同版本任务在进行中时直接挂监听并回到 [LiteUpdateState.Downloading]，
     * 同时清除后台标记让进度窗重新可见。无在途任务返回 false（调用方继续正常检查）。
     */
    private fun resumeInFlightDownload(workManager: WorkManager): Boolean {
        val version = latestVersion ?: return false
        val workId = inFlightWorkId(workManager, uniqueWorkName(version.versionCode)) ?: return false
        AppLogger.info(TAG, "检测到在途下载任务，恢复进度：workId=$workId")
        downloadWorkId = workId
        _backgroundDownload.value = false
        // 保留后台期间已收到的进度，避免恢复瞬间闪回 0%
        val current = _state.value as? LiteUpdateState.Downloading
        _state.value = LiteUpdateState.Downloading(
            current?.progress ?: 0,
            current?.downloadedBytes ?: 0L,
            current?.totalBytes ?: 0L,
        )
        if (downloadWorkId != workId) {
            observeProgress(workManager, UUID.fromString(workId))
        }
        return true
    }

    /** 同版本唯一任务名（与 [enqueueDownload] 入队、full 的 scheduleApkDownload 同口径） */
    private fun uniqueWorkName(versionCode: Int): String = "apk_download_$versionCode"

    /** 同版本任务是否在进行中（排队/运行/阻塞）；终态或不存在返回 null */
    private fun inFlightWorkId(workManager: WorkManager, uniqueName: String): String? {
        val info = runCatching {
            workManager.getWorkInfosForUniqueWork(uniqueName).get().firstOrNull()
        }.getOrNull() ?: return null
        return when (info.state) {
            WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING, WorkInfo.State.BLOCKED ->
                info.id.toString()
            else -> null
        }
    }

    /** 监听下载进度：RUNNING → Downloading；SUCCEEDED → Downloaded；FAILED → Error；CANCELLED → Idle */
    private fun observeProgress(workManager: WorkManager, workId: UUID) {
        viewModelScope.launch {
            workManager.getWorkInfoByIdFlow(workId).collect { workInfo ->
                when (workInfo?.state) {
                    WorkInfo.State.RUNNING -> {
                        val progress = workInfo.progress.getInt(ApkDownloadWorker.KEY_PROGRESS, 0)
                        val downloaded = workInfo.progress.getLong(ApkDownloadWorker.KEY_DOWNLOADED_BYTES, 0L)
                        val total = workInfo.progress.getLong(ApkDownloadWorker.KEY_TOTAL_BYTES, 0L)
                        _state.value = LiteUpdateState.Downloading(progress, downloaded, total)
                    }

                    WorkInfo.State.SUCCEEDED -> {
                        val apkPath = workInfo.outputData.getString(ApkDownloadWorker.KEY_APK_PATH)
                        if (apkPath != null) {
                            onDownloadComplete(File(apkPath))
                        } else {
                            onDownloadFailed("下载完成但安装包路径缺失")
                        }
                        downloadWorkId = null
                    }

                    WorkInfo.State.FAILED -> {
                        val error = workInfo.outputData.getString(ApkDownloadWorker.KEY_ERROR)
                        onDownloadFailed(error ?: "下载失败，请重试")
                        downloadWorkId = null
                    }

                    WorkInfo.State.CANCELLED -> {
                        _backgroundDownload.value = false
                        _state.value = LiteUpdateState.Idle
                        downloadWorkId = null
                    }

                    else -> {}
                }
            }
        }
    }

    /** 安装开始（页面调 ApkInstaller 后回调，用于关掉进度态） */
    fun onInstallStarted() {
        _state.value = LiteUpdateState.Installing
    }

    /**
     * 取消下载：撤销 WorkManager 任务并复位。进度窗的「取消下载」走这里；
     * 「后台下载」只最小化、不撤销（下载继续，见 [minimizeDownload]）。
     */
    fun cancelDownload(workManager: WorkManager) {
        downloadWorkId?.let { id ->
            runCatching { workManager.cancelWorkById(UUID.fromString(id)) }
                .onFailure { AppLogger.warn(TAG, "取消下载任务失败：$id", it) }
        }
        downloadWorkId = null
        _backgroundDownload.value = false
        reset()
    }

    /** 复位到 Idle（关闭弹窗/提示后） */
    fun reset() {
        _backgroundDownload.value = false
        _state.value = LiteUpdateState.Idle
    }

    /** 本地安装包是否可复用：存在且非空，大小与服务端声明一致（未给 fileSize 时只要非空） */
    private fun isApkUsable(file: File, version: AppVersionVo): Boolean {
        if (!file.exists() || file.length() <= 0) return false
        return version.fileSize <= 0 || file.length() == version.fileSize
    }

    private companion object {
        const val TAG = "LiteUpdateViewModel"
    }
}
