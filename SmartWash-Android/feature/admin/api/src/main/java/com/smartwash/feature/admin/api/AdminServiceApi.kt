package com.smartwash.feature.admin.api

import com.smartwash.common.network.annotation.RequireAuthorization
import com.smartwash.common.utils.model.ApiResult
import com.smartwash.feature.admin.api.model.CaptchaVo
import com.smartwash.feature.admin.api.model.MobileAdminMetaVo
import com.smartwash.feature.admin.api.model.StepUpRequest
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

/** 工具/权限 code：验证码查询（与后端 MobileAdminPerm.CAPTCHA_VIEW 对齐） */
const val MOBILE_ADMIN_PERM_CAPTCHA_VIEW = "captcha:view"

/**
 * admin 域网络接口（契约源：后端 controller/web/MobileAdminController）。
 *
 * 全部路径在 /web/auth/admin 前缀下：由 SecurityConfig 的 /web/auth 通配要求 ROLE_USER，
 * @RequireAuthorization 注入 Bearer。与普通后台 /admin 前缀（ROLE_ADMIN）分离——
 * 移动端管理小工具只放行细分权限（PERM_XXX），不放开整片后台。
 */
interface AdminServiceApi {

    /** 当前用户可用管理工具清单（后端按授权表过滤） */
    @GET("/web/auth/admin/meta")
    @RequireAuthorization
    suspend fun meta(): ApiResult<MobileAdminMetaVo>

    /**
     * 二次验证（step-up）：校验当前登录用户密码，返回 5 分钟有效的高敏操作令牌。
     * 端上在查看验证码前调用，令牌放入 [queryCaptcha] 的 X-Step-Up-Token 头。
     */
    @POST("/web/auth/admin/step-up")
    @RequireAuthorization
    suspend fun stepUp(@Body request: StepUpRequest): ApiResult<String>

    /**
     * 查询指定手机号当前有效的验证码（高敏）。
     *
     * @param phoneNumber 手机号（可选 +86 前缀）
     * @param stepUpToken 二次验证令牌（None 表示尚未验证）
     */
    @GET("/web/auth/admin/captcha/{phoneNumber}")
    @RequireAuthorization
    suspend fun queryCaptcha(
        @Path("phoneNumber") phoneNumber: String,
        @Header("X-Step-Up-Token") stepUpToken: String?,
    ): ApiResult<CaptchaVo>
}
