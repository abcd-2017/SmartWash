package com.smartwash.feature.admin.ui

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.smartwash.feature.admin.api.AdminRoute
import com.smartwash.feature.admin.ui.admin.AdminPage
import com.smartwash.feature.admin.ui.admin.CaptchaQueryPage

/**
 * admin 域路由聚合：管理小工具主页 + 验证码查询页（full 专属）。
 * 经 AdminGraphModule（@IntoSet）汇入壳层 NavHost，无需改 MainActivity。
 */
fun NavGraphBuilder.adminGraph(navController: NavHostController) {
    composable<AdminRoute.Home> { AdminPage(navController) }
    composable<AdminRoute.CaptchaQuery> { CaptchaQueryPage(navController) }
}
