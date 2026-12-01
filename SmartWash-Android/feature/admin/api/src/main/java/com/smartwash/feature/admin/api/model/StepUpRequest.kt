package com.smartwash.feature.admin.api.model

import androidx.annotation.Keep

/**
 * 二次验证（step-up）请求体（POST /web/auth/admin/step-up）。
 * 服务端从登录态取用户，端上只需提交密码。
 *
 * 字段名与后端 StepUpFrom 属性名一致（Gson 按字段名映射，api 模块不引 Gson 注解）。
 */
@Keep
data class StepUpRequest(
    val password: String,
)
