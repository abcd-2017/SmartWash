package com.smartwash.lite.ui.setting

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.testing.SynchronousExecutor
import com.smartwash.common.utils.model.ApiResult
import com.smartwash.feature.update.api.model.AppVersionVo
import com.smartwash.feature.update.api.network.AppUpdateApi
import com.smartwash.feature.update.repository.AppUpdateRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * lite 更新状态机 JVM 单测（Robolectric 供 Context；Main 调度器注入测试调度器）。
 *
 * 锚点契约（lite 对齐 full 的进度保留能力）：
 * - 「后台下载」标记：minimizeDownload 置真；下载完成/失败/复位清零；
 * - 在途下载复用：同版本任务在进行中时再次下载不重复入队，复用既有 workId；
 * - 恢复下载：下载中关闭（后台）后再次点「检查更新」，直接恢复进度并清除后台标记。
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LiteUpdateViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    /** AppUpdateApi 手写桩：版本与预签名地址可编程 */
    private class FakeAppUpdateApi : AppUpdateApi {
        var latest: AppVersionVo = AppVersionVo(1008, "1.1008.0", "https://cdn.example.com/app-1008.apk")
        var presignedUrl: String = "https://minio.example.com/android-lite/app-1008.apk?sig=abc"

        override suspend fun getLatestVersion(channel: String): ApiResult<AppVersionVo> =
            ApiResult(200, "成功", latest)

        override suspend fun getPresignedDownloadUrl(channel: String): ApiResult<String> =
            ApiResult(200, "成功", presignedUrl)
    }

    /** 占位 Worker：仅用于制造「同版本任务在途」的 WorkInfo */
    class NoopWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
        override fun doWork(): Result = Result.success()
    }

    private fun version(code: Int) = AppVersionVo(
        versionCode = code,
        versionName = "1.$code.0",
        apkUrl = "https://cdn.example.com/app-$code.apk",
    )

    private lateinit var api: FakeAppUpdateApi
    private lateinit var workManager: WorkManager

    private fun newViewModel(context: Context): LiteUpdateViewModel {
        val repository = AppUpdateRepository(api, channel = "lite", context = context)
        return LiteUpdateViewModel(repository, context)
    }

    @Before
    fun setUp() {
        api = FakeAppUpdateApi()
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
        workManager = WorkManager.getInstance(context)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // ==================== 后台下载标记 ====================

    @Test
    fun `minimizeDownload 置后台下载标记`() {
        val vm = newViewModel(ApplicationProvider.getApplicationContext())
        vm.minimizeDownload()
        assertTrue(vm.backgroundDownload.value)
    }

    @Test
    fun `下载完成复位后台下载标记`() = runTest {
        val vm = newViewModel(ApplicationProvider.getApplicationContext())
        vm.minimizeDownload()
        vm.onDownloadComplete(File.createTempFile("apk", ".apk"))
        assertFalse(vm.backgroundDownload.value)
        assertTrue(vm.state.value is LiteUpdateState.Downloaded)
    }

    @Test
    fun `下载失败复位后台下载标记`() = runTest {
        val vm = newViewModel(ApplicationProvider.getApplicationContext())
        vm.minimizeDownload()
        vm.onDownloadFailed("boom")
        assertFalse(vm.backgroundDownload.value)
        assertTrue(vm.state.value is LiteUpdateState.Error)
    }

    @Test
    fun `复位清空后台下载标记`() {
        val vm = newViewModel(ApplicationProvider.getApplicationContext())
        vm.minimizeDownload()
        vm.reset()
        assertFalse(vm.backgroundDownload.value)
    }

    // ==================== 在途任务复用 / 恢复 ====================

    @Test
    fun `同版本在途任务复用不重复入队`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = newViewModel(context)
        enqueueInFlight("apk_download_1008")

        vm.checkForUpdate(workManager)
        advanceUntilIdle()
        assertTrue(vm.state.value is LiteUpdateState.UpdateAvailable)

        vm.startDownload(workManager)
        advanceUntilIdle()

        val infos = workManager.getWorkInfosForUniqueWork("apk_download_1008").get()
        assertEquals(1, infos.size) // 复用既有任务，未新增
    }

    @Test
    fun `后台下载后再次检查恢复进度并清除后台标记`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vm = newViewModel(context)
        enqueueInFlight("apk_download_1008")

        vm.checkForUpdate(workManager)
        advanceUntilIdle()
        vm.startDownload(workManager)
        advanceUntilIdle()

        vm.minimizeDownload()
        assertTrue(vm.backgroundDownload.value)

        vm.checkForUpdate(workManager)
        advanceUntilIdle()

        assertFalse(vm.backgroundDownload.value) // 恢复可见进度
        assertTrue(vm.state.value is LiteUpdateState.Downloading)
    }

    /** 入队一个同版本、延迟执行的占位任务，模拟「下载进行中」 */
    private fun enqueueInFlight(uniqueName: String) {
        val request = OneTimeWorkRequestBuilder<NoopWorker>()
            .setInitialDelay(1, TimeUnit.HOURS)
            .build()
        workManager.enqueueUniqueWork(uniqueName, ExistingWorkPolicy.KEEP, request)
    }
}
