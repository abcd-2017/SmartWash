package com.smartwash.feature.admin.api

import com.smartwash.common.utils.navigation.SmartWashRoute
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * admin 域类型安全路由（模块内单一事实来源）。
 * 深链 host "admin" 的落点 = AdminRoute.Home。
 */
sealed interface AdminRoute : SmartWashRoute {

    /** 管理小工具主页（按授权下发工具列表） */
    @Serializable
    @SerialName("AdminHome")
    data object Home : AdminRoute

    /** 验证码查询页（高敏，需 step-up 二次验证） */
    @Serializable
    @SerialName("AdminCaptchaQuery")
    data object CaptchaQuery : AdminRoute
}
