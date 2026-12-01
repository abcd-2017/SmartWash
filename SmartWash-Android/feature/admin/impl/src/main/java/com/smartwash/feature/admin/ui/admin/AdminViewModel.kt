package com.smartwash.feature.admin.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartwash.common.network.R
import com.smartwash.common.utils.AppLogger
import com.smartwash.common.utils.model.RequestState
import com.smartwash.feature.admin.api.model.MobileAdminToolVo
import com.smartwash.feature.admin.repository.AdminRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 管理小工具主页 ViewModel：拉取当前用户可用工具清单（后端按授权表过滤）。
 * 异步状态统一 [RequestState] + StateFlow。
 */
@HiltViewModel
class AdminViewModel @Inject constructor(
    private val repository: AdminRepository,
) : ViewModel() {

    private val _loadState = MutableStateFlow<RequestState>(RequestState.Idle)
    val loadState: StateFlow<RequestState> = _loadState.asStateFlow()

    private val _tools = MutableStateFlow<List<MobileAdminToolVo>>(emptyList())
    val tools: StateFlow<List<MobileAdminToolVo>> = _tools.asStateFlow()

    fun load() {
        if (_loadState.value is RequestState.Loading) return
        viewModelScope.launch {
            _loadState.value = RequestState.Loading
            try {
                _tools.value = repository.meta().safeTools
                _loadState.value = RequestState.Success
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.error(TAG, "AdminViewModel.load 失败", e)
                _loadState.value = RequestState.Error(R.string.error_network_fail, e.message)
            }
        }
    }

    private companion object {
        const val TAG = "AdminViewModel"
    }
}
