package com.smartwash.feature.admin.api.model

import androidx.annotation.Keep

/**
 * 移动端管理小工具元信息（GET /web/auth/admin/meta 响应载荷）。
 * 仅含当前用户已授权的工具；空列表 = 无任何移动管理权限。
 */
@Keep
data class MobileAdminMetaVo(
    /** 可用工具列表（后端按授权表过滤） */
    val tools: List<MobileAdminToolVo>? = null,
) {
    val safeTools: List<MobileAdminToolVo> get() = tools.orEmpty()
}
