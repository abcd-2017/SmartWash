package com.smartwash.feature.admin.api.model

import androidx.annotation.Keep

/**
 * 验证码查询结果（GET /web/auth/admin/captcha/{phone} 响应载荷，与后端 AdminCaptchaVo 对应）。
 */
@Keep
data class CaptchaVo(
    /** 查询的手机号（后端回显） */
    val phone: String? = null,
    /** 当前有效验证码列表（register / reset，可能为空） */
    val captchas: List<CaptchaInfoVo>? = null,
) {
    val safePhone: String get() = phone.orEmpty()
    val safeCaptchas: List<CaptchaInfoVo> get() = captchas.orEmpty()

    /** 无有效验证码是正常业务状态（非失败）：列表为空即无码 */
    val isEmpty: Boolean get() = safeCaptchas.isEmpty()
}

/**
 * 单个验证码信息（与后端 AdminCaptchaVo.CaptchaInfo 对应）。
 */
@Keep
data class CaptchaInfoVo(
    /** 用途标识：register / reset */
    val purpose: String? = null,
    /** 用途中文描述（后端下发，直接展示） */
    val purposeDesc: String? = null,
    /** 验证码明文（高敏，仅此接口返回） */
    val code: String? = null,
    /** 查询瞬间的剩余有效秒数（快照；端上按经过时间递减） */
    val remainSeconds: Long? = null,
) {
    val safePurpose: String get() = purpose.orEmpty()
    val safePurposeDesc: String get() = purposeDesc.orEmpty()
    val safeCode: String get() = code.orEmpty()
    val safeRemainSeconds: Long get() = remainSeconds ?: 0L
}
