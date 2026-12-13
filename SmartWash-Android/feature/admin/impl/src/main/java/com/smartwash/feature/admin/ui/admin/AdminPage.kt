package com.smartwash.feature.admin.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import com.smartwash.common.ui.components.AppButton
import com.smartwash.common.ui.components.AppButtonVariant
import com.smartwash.common.ui.components.EmptyState
import com.smartwash.common.ui.components.GroupCard
import com.smartwash.common.ui.components.ListRow
import com.smartwash.common.ui.components.LoadingState
import com.smartwash.common.ui.components.PageHeader
import com.smartwash.common.ui.theme.AppColors
import com.smartwash.common.ui.theme.AppDimens
import com.smartwash.common.ui.theme.AppTextStyles
import com.smartwash.common.utils.model.RequestState
import com.smartwash.feature.admin.R
import com.smartwash.feature.admin.api.AdminRoute
import com.smartwash.feature.admin.api.MOBILE_ADMIN_PERM_CAPTCHA_VIEW
import com.smartwash.feature.admin.api.model.MobileAdminToolVo

/**
 * 管理小工具主页（full 专属）：按后端下发的授权工具清单渲染入口。
 *
 * 仅 full 变体可见（impl 经 app `fullImplementation` 引入）；lite 不编译本模块。
 * 无权限时给明确空态，不出现任何后台能力入口。
 */
@Composable
fun AdminPage(
    navController: NavHostController,
    viewModel: AdminViewModel = hiltViewModel(),
) {
    val loadState by viewModel.loadState.collectAsState()
    val tools by viewModel.tools.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(Unit) { viewModel.load() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.colorScheme.background)
    ) {
        PageHeader(
            title = stringResource(R.string.admin_title),
            onBack = { navController.navigateUp() },
        )
        // Idle 视同 Loading：首帧即骨架，避免「空态闪一下再转骨架」
        val loading = loadState is RequestState.Idle || loadState is RequestState.Loading
        when {
            loading -> LoadingState(
                modifier = Modifier.padding(
                    horizontal = AppDimens.pagePadding,
                    vertical = AppDimens.spaceLg,
                )
            )
            loadState is RequestState.Error -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyState(
                        message = (loadState as RequestState.Error).getMessage(context),
                        action = {
                            AppButton(
                                text = stringResource(R.string.admin_action_retry),
                                onClick = { viewModel.load() },
                                variant = AppButtonVariant.SECONDARY,
                                small = true,
                            )
                        },
                    )
                }
            }
            tools.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyState(message = stringResource(R.string.admin_empty_no_permission))
                }
            }
            else -> Column(
                modifier = Modifier.padding(
                    horizontal = AppDimens.pagePadding,
                    vertical = AppDimens.spaceLg,
                )
            ) {
                GroupCard {
                    tools.forEach { tool ->
                        AdminToolRow(tool = tool) {
                            // 当前仅「验证码查询」一项；后续工具在此按 code 分发
                            if (tool.safeCode == MOBILE_ADMIN_PERM_CAPTCHA_VIEW) {
                                navController.navigate(AdminRoute.CaptchaQuery)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 工具行：图标容器（青=安全类）+ 标题 + 副文案 + 箭头（规范 §3.2 / §3.4） */
@Composable
private fun AdminToolRow(
    tool: MobileAdminToolVo,
    onClick: () -> Unit,
) {
    ListRow(
        onClick = onClick,
        leading = {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(AppDimens.radiusMd))
                    .background(AppColors.colorScheme.iconContainerTeal),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = AppColors.colorScheme.iconForegroundTeal,
                    modifier = Modifier.size(20.dp),
                )
            }
        },
        headline = {
            Text(
                text = tool.safeDescription,
                style = AppTextStyles.CardTitle,
                color = AppColors.colorScheme.textPrimary,
            )
        },
        supporting = {
            Text(
                text = stringResource(R.string.admin_tool_captcha_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.colorScheme.textSecondary,
            )
        },
        trailing = {
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = AppColors.colorScheme.textTertiary,
            )
        },
    )
}
