package com.smartwash.feature.admin.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartwash.common.network.R
import com.smartwash.common.utils.AppLogger
import com.smartwash.common.utils.model.RequestState
import com.smartwash.feature.admin.api.model.CaptchaVo
import com.smartwash.feature.admin.R as AdminR
import com.smartwash.feature.admin.repository.AdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 验证码查询页 ViewModel。
 *
 * 两步语义：
 * 1. [stepUp] 校验当前登录用户密码，成功后持有 5 分钟有效的 step-up 令牌（进程内，不落盘）；
 * 2. [query] 携带令牌查询验证码（令牌缺失直接本地拦截，不出网络请求）。
 *
 * 查询结果与状态分离：[queryState] 表达加载/成功/失败，[result] 承载成功数据。
 */
@HiltViewModel
class CaptchaQueryViewModel @Inject constructor(
    private val repository: AdminRepository,
) : ViewModel() {

    /** step-up 令牌（内存持有，null = 尚未通过二次验证） */
    private val _stepUpToken = MutableStateFlow<String?>(null)
    val stepUpToken: StateFlow<String?> = _stepUpToken.asStateFlow()

    private val _stepUpState = MutableStateFlow<RequestState>(RequestState.Idle)
    val stepUpState: StateFlow<RequestState> = _stepUpState.asStateFlow()

    private val _queryState = MutableStateFlow<RequestState>(RequestState.Idle)
    val queryState: StateFlow<RequestState> = _queryState.asStateFlow()

    private val _result = MutableStateFlow<CaptchaVo?>(null)
    val result: StateFlow<CaptchaVo?> = _result.asStateFlow()

    /** 二次验证：密码错误由后端返回业务失败，经拦截器转译后进 Error 态 */
    fun stepUp(password: String) {
        if (_stepUpState.value is RequestState.Loading) return
        viewModelScope.launch {
            _stepUpState.value = RequestState.Loading
            try {
                _stepUpToken.value = repository.stepUp(password)
                _stepUpState.value = RequestState.Success
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.error(TAG, "CaptchaQueryViewModel.stepUp 失败", e)
                _stepUpState.value = RequestState.Error(R.string.error_network_fail, e.message)
            }
        }
    }

    fun query(phoneNumber: String) {
        val token = _stepUpToken.value
        if (token.isNullOrBlank()) {
            // 本地拦截：未二次验证不出网络请求，避免无谓 403
            _queryState.value = RequestState.Error(AdminR.string.admin_step_up_required)
            return
        }
        if (_queryState.value is RequestState.Loading) return
        viewModelScope.launch {
            _queryState.value = RequestState.Loading
            try {
                _result.value = repository.queryCaptcha(phoneNumber, token)
                _queryState.value = RequestState.Success
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.error(TAG, "CaptchaQueryViewModel.query 失败", e)
                // 安全优先：查询失败即作废 step-up 令牌，页面回到二次验证卡重新验证
                // （覆盖令牌过期/被撤销，也覆盖网络失败——宁可多验一次也不放行）
                _stepUpToken.value = null
                _queryState.value = RequestState.Error(R.string.error_network_fail, e.message)
            }
        }
    }

    /** 清空查询结果与状态（切换手机号/重新查询前） */
    fun resetQuery() {
        _result.value = null
        _queryState.value = RequestState.Idle
    }

    private companion object {
        const val TAG = "CaptchaQueryViewModel"
    }
}
