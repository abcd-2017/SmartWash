package com.smartwash.feature.admin.api.model

import androidx.annotation.Keep

/**
 * 移动端管理小工具（GET /web/auth/admin/meta 下发项，与后端 MobileAdminMetaVo.Tool 对应）。
 *
 * Gson 容错约定（api 模块统一）：字段可空 + 默认 null，消费方一律经 safe 系取兜底值。
 */
@Keep
data class MobileAdminToolVo(
    /** 工具标识（权限 code，如 captcha:view） */
    val code: String? = null,
    /** 工具名称（后端下发，直接展示） */
    val description: String? = null,
    /** 是否需二次验证（step-up）后才可使用 */
    val stepUpRequired: Boolean? = null,
) {
    val safeCode: String get() = code.orEmpty()
    val safeDescription: String get() = description.orEmpty()

    /** 缺省按「需二次验证」处理：高敏工具漏配 stepUpRequired 时倾向更严格 */
    val isStepUpRequired: Boolean get() = stepUpRequired != false
}
