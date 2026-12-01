package com.smartwash.feature.admin.ui.admin

import android.app.Activity
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import com.smartwash.common.ui.components.AppButton
import com.smartwash.common.ui.components.AppPasswordTextField
import com.smartwash.common.ui.components.AppTextField
import com.smartwash.common.ui.components.EmptyState
import com.smartwash.common.ui.components.GroupCard
import com.smartwash.common.ui.components.PageHeader
import com.smartwash.common.ui.theme.AppColors
import com.smartwash.common.ui.theme.AppDimens
import com.smartwash.common.ui.theme.AppTextStyles
import com.smartwash.common.utils.model.RequestState
import com.smartwash.common.utils.pressable
import com.smartwash.feature.admin.R
import com.smartwash.feature.admin.api.model.CaptchaInfoVo
import kotlinx.coroutines.delay

/**
 * 验证码查询页（full 专属，高敏）。
 *
 * 两步：先 [CaptchaQueryViewModel.stepUp] 密码二次验证（令牌 5 分钟有效），再查询。
 * 查询失败即清空令牌回到验证卡（安全优先：任何失败都要求重新验证）。
 * 页面常驻 FLAG_SECURE，禁止截屏/录屏。
 */
@Composable
fun CaptchaQueryPage(
    navController: NavHostController,
    viewModel: CaptchaQueryViewModel = hiltViewModel(),
) {
    val stepUpToken by viewModel.stepUpToken.collectAsState()
    val stepUpState by viewModel.stepUpState.collectAsState()
    val queryState by viewModel.queryState.collectAsState()
    val result by viewModel.result.collectAsState()

    val context = LocalContext.current
    var password by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var revealed by remember { mutableStateOf(false) }

    // FLAG_SECURE：验证码明文页禁截屏（安全红线；离开页面解除）
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }

    // 查询结果到达：重置揭示态并启动本地倒计时（每秒 tick 驱动剩余时间重算）
    var tick by remember { mutableIntStateOf(0) }
    var queriedAt by remember { mutableStateOf(0L) }
    LaunchedEffect(queryState) {
        if (queryState is RequestState.Success) {
            revealed = false
            queriedAt = System.currentTimeMillis()
            // 只在最早过期前计时，全部过期即停表（避免每秒空转）
            val maxRemain = result?.safeCaptchas?.maxOfOrNull { it.safeRemainSeconds } ?: 0L
            var elapsed = 0L
            while (elapsed < maxRemain) {
                delay(1000)
                elapsed++
                tick++
            }
        }
    }

    // 失败反馈：Toast 由状态驱动（禁组合期副作用）
    LaunchedEffect(queryState) {
        if (queryState is RequestState.Error) {
            Toast.makeText(
                context,
                (queryState as RequestState.Error).getMessage(context),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.colorScheme.background)
    ) {
        PageHeader(
            title = stringResource(R.string.admin_captcha_title),
            onBack = { navController.navigateUp() },
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = AppDimens.pagePadding,
                    vertical = AppDimens.spaceLg,
                ),
            verticalArrangement = Arrangement.spacedBy(AppDimens.cardSpacing),
        ) {
            if (stepUpToken.isNullOrBlank()) {
                StepUpCard(
                    password = password,
                    onPasswordChange = { password = it },
                    loading = stepUpState is RequestState.Loading,
                    onConfirm = { viewModel.stepUp(password) },
                )
            } else {
                QueryCard(
                    phone = phone,
                    onPhoneChange = {
                        phone = it
                        viewModel.resetQuery()
                    },
                    loading = queryState is RequestState.Loading,
                    onQuery = { viewModel.query(phone.trim()) },
                )
                val data = result
                when {
                    queryState is RequestState.Success && data != null && data.safeCaptchas.isNotEmpty() -> {
                        CaptchaResultCard(
                            captchas = data.safeCaptchas,
                            revealed = revealed,
                            onToggleReveal = { revealed = !revealed },
                            tick = tick,
                            queriedAt = queriedAt,
                        )
                    }
                    queryState is RequestState.Success -> {
                        EmptyState(
                            message = stringResource(R.string.admin_captcha_empty),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

/** 二次验证卡：密码校验当前登录用户，成功后持 5 分钟 step-up 令牌 */
@Composable
private fun StepUpCard(
    password: String,
    onPasswordChange: (String) -> Unit,
    loading: Boolean,
    onConfirm: () -> Unit,
) {
    GroupCard {
        Text(
            text = stringResource(R.string.admin_step_up_title),
            style = AppTextStyles.CardTitle,
            color = AppColors.colorScheme.textPrimary,
        )
        Spacer(modifier = Modifier.height(AppDimens.spaceXs))
        Text(
            text = stringResource(R.string.admin_step_up_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = AppColors.colorScheme.textSecondary,
        )
        Spacer(modifier = Modifier.height(AppDimens.spaceMd))
        AppPasswordTextField(
            value = password,
            onValueChange = onPasswordChange,
            placeholder = stringResource(R.string.admin_step_up_password),
        )
        Spacer(modifier = Modifier.height(AppDimens.spaceMd))
        AppButton(
            text = stringResource(R.string.admin_step_up_action),
            onClick = onConfirm,
            loading = loading,
            enabled = password.isNotBlank(),
        )
    }
}

/** 查询卡：手机号输入 + 查询按钮 */
@Composable
private fun QueryCard(
    phone: String,
    onPhoneChange: (String) -> Unit,
    loading: Boolean,
    onQuery: () -> Unit,
) {
    GroupCard {
        Text(
            text = stringResource(R.string.admin_captcha_title),
            style = AppTextStyles.CardTitle,
            color = AppColors.colorScheme.textPrimary,
        )
        Spacer(modifier = Modifier.height(AppDimens.spaceXs))
        Text(
            text = stringResource(R.string.admin_captcha_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = AppColors.colorScheme.textSecondary,
        )
        Spacer(modifier = Modifier.height(AppDimens.spaceMd))
        AppTextField(
            value = phone,
            onValueChange = onPhoneChange,
            placeholder = stringResource(R.string.admin_captcha_phone_hint),
            leadingIcon = null,
        )
        Spacer(modifier = Modifier.height(AppDimens.spaceMd))
        AppButton(
            text = stringResource(R.string.admin_captcha_query),
            onClick = onQuery,
            loading = loading,
            enabled = phone.isNotBlank(),
        )
    }
}

/** 结果卡：用途 + 验证码（默认掩码，点击揭示）+ 剩余有效时间（本地倒计时） */
@Composable
private fun CaptchaResultCard(
    captchas: List<CaptchaInfoVo>,
    revealed: Boolean,
    onToggleReveal: () -> Unit,
    tick: Int,
    queriedAt: Long,
) {
    GroupCard {
        captchas.forEachIndexed { index, info ->
            if (index > 0) {
                HorizontalDivider(thickness = 0.5.dp, color = AppColors.colorScheme.divider)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = AppDimens.spaceSm),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = info.safePurposeDesc,
                        style = AppTextStyles.CardTitle,
                        color = AppColors.colorScheme.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = remainText(info, tick, queriedAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.colorScheme.textTertiary,
                    )
                }
                Spacer(modifier = Modifier.height(AppDimens.spaceXs))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressable(onClick = onToggleReveal),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (revealed) info.safeCode else stringResource(R.string.admin_captcha_mask),
                        style = AppTextStyles.AmountMedium,
                        color = AppColors.colorScheme.textGreen,
                        letterSpacing = 2.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = stringResource(
                            if (revealed) R.string.admin_captcha_hide else R.string.admin_captcha_reveal
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppColors.colorScheme.primary,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(AppDimens.spaceXs))
        Text(
            text = stringResource(R.string.admin_captcha_security_tip),
            style = MaterialTheme.typography.bodySmall,
            color = AppColors.colorScheme.textTertiary,
            textAlign = TextAlign.Start,
        )
    }
}

/** 剩余有效时间：查询瞬间快照 − 本地经过时间，最小 0；过期显示「已过期」 */
@Composable
private fun remainText(info: CaptchaInfoVo, tick: Int, queriedAt: Long): String {
    // 读取 tick 建立依赖：每秒重算
    val tickValue = tick
    if (queriedAt <= 0L) return stringResource(R.string.admin_captcha_expired)
    val elapsed = ((System.currentTimeMillis() - queriedAt) / 1000).toInt()
    val remain = (info.safeRemainSeconds - elapsed).coerceAtLeast(0L)
    if (remain <= 0) return stringResource(R.string.admin_captcha_expired)
    val min = (remain / 60).toInt()
    val sec = (remain % 60).toInt()
    return if (min > 0) {
        stringResource(R.string.admin_captcha_remain_min, min, sec)
    } else {
        stringResource(R.string.admin_captcha_remain_sec, sec)
    }
}
