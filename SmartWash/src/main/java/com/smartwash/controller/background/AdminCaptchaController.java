package com.smartwash.controller.background;

import com.smartwash.common.Result;
import com.smartwash.common.audit.Audited;
import com.smartwash.common.ratelimit.RateLimit;
import com.smartwash.service.ICaptchaQueryService;
import com.smartwash.vo.AdminCaptchaVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 演示工具：管理员查询指定手机号当前有效的短信验证码（仅用于开发/演示环境）。
 * 验证码明文仅在此接口返回，严禁在其他接口返回。
 * 路径前缀 /admin/** 已由 SecurityConfig 配置为需要 ROLE_ADMIN。
 *
 * 查询逻辑抽至 {@link ICaptchaQueryService}，与移动端管理小工具（/web/auth/admin/captcha）共用。
 */
@Tag(name = "演示工具")
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/captcha")
public class AdminCaptchaController {

    private final ICaptchaQueryService captchaQueryService;

    /**
     * 查询指定手机号当前有效的验证码。
     * 同一手机号可能同时存在 register 和 reset 两种用途的验证码（理论上不会，防御性处理），全部返回。
     *
     * @param phoneNumber 手机号
     * @return 验证码信息列表
     */
    @Operation(summary = "查询手机号有效验证码（演示用）", description = "从 Redis 查询指定手机号当前有效的短信验证码，仅演示/调试场景使用")
    // 验证码明文属高敏数据：按手机号维度限流（60 秒 10 次，与登录验证码获取同档），
    // SpEL 解析失败时由 RateLimitKeyResolver 降级为登录用户 ID 兜底
    @RateLimit(key = "#phoneNumber", window = 60, limit = 10, message = "查询过于频繁，请稍后再试")
    // 查询动作留痕：验证码明文可被用于绕过注册/重置密码风控，纳入 HMAC 审计链
    @Audited(action = "CAPTCHA_QUERY", targetType = "captcha", targetIdSpEL = "#phoneNumber")
    @GetMapping("/{phoneNumber}")
    public Result<AdminCaptchaVo> queryCaptcha(
            @PathVariable @Parameter(description = "手机号码", required = true, example = "13800138000") String phoneNumber) {
        return Result.ok(captchaQueryService.queryByPhone(phoneNumber));
    }
}
