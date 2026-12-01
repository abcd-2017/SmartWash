package com.smartwash.feature.admin.repository

import com.smartwash.common.network.R
import com.smartwash.common.network.exception.NetworkException
import com.smartwash.common.utils.AppLogger
import com.smartwash.feature.admin.api.AdminServiceApi
import com.smartwash.feature.admin.api.model.CaptchaVo
import com.smartwash.feature.admin.api.model.MobileAdminMetaVo
import com.smartwash.feature.admin.api.model.StepUpRequest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * admin 域仓库：移动端管理小工具网络链路的唯一出口（ViewModel 不直接持有 API，MVVM 硬规则）。
 *
 * data 为 null 统一按失败处理上抛 [NetworkException]（对齐 points/coupon 仓库模式）。
 */
interface AdminRepository {

    /** 当前用户可用管理工具清单 */
    suspend fun meta(): MobileAdminMetaVo

    /** 二次验证（step-up）：校验密码，返回 5 分钟有效的高敏操作令牌 */
    suspend fun stepUp(password: String): String

    /** 查询指定手机号当前有效的验证码（高敏，需 step-up 令牌） */
    suspend fun queryCaptcha(phoneNumber: String, stepUpToken: String): CaptchaVo
}

@Singleton
class AdminRepositoryImpl @Inject constructor(
    private val api: AdminServiceApi,
) : AdminRepository {

    override suspend fun meta(): MobileAdminMetaVo =
        api.meta().data
            ?: run {
                AppLogger.warn(TAG, "meta 响应 data 为空，按失败处理上抛")
                throw NetworkException("管理小工具数据为空", R.string.error_network_fail)
            }

    override suspend fun stepUp(password: String): String =
        api.stepUp(StepUpRequest(password)).data
            ?: run {
                AppLogger.warn(TAG, "stepUp 响应 data 为空，按失败处理上抛")
                throw NetworkException("验证结果为空", R.string.error_network_fail)
            }

    override suspend fun queryCaptcha(phoneNumber: String, stepUpToken: String): CaptchaVo =
        api.queryCaptcha(phoneNumber, stepUpToken).data
            ?: run {
                AppLogger.warn(TAG, "queryCaptcha 响应 data 为空，按失败处理上抛")
                throw NetworkException("验证码数据为空", R.string.error_network_fail)
            }

    private companion object {
        const val TAG = "AdminRepository"
    }
}
