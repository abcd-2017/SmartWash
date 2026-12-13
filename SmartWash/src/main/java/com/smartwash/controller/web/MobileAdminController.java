package com.smartwash.controller.web;

import com.smartwash.common.DefaultConstant;
import com.smartwash.common.MobileAdminPerm;
import com.smartwash.common.Result;
import com.smartwash.common.audit.Audited;
import com.smartwash.common.ratelimit.RateLimit;
import com.smartwash.exception.CustomExceptions;
import com.smartwash.from.mobile_admin.StepUpFrom;
import com.smartwash.service.ICaptchaQueryService;
import com.smartwash.service.IUserMobilePermissionService;
import com.smartwash.service.impl.MobileAdminStepUpService;
import com.smartwash.utils.JwtUtil;
import com.smartwash.utils.LoginUser;
import com.smartwash.utils.SecurityUtil;
import com.smartwash.vo.AdminCaptchaVo;
import com.smartwash.vo.mobile_admin.MobileAdminMetaVo;
import com.smartwash.vo.mobile_admin.MobileAdminMetaVo.Tool;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 移动端管理小工具（用户端鉴权）。
 *
 * <p>路径前缀 /web/auth/admin/**：由 SecurityConfig 的 /web/auth/** 通配要求 ROLE_USER，
 * JWT 过滤器亦覆盖该前缀。与普通后台 /admin/**（ROLE_ADMIN）刻意分离——
 * 普通用户账号即使被授予移动管理权限，也不会因此获得整片后台接口的访问权。
 *
 * <p>细粒度权限（PERM_XXX）在方法内校验：授权表每请求回查，撤销即时生效；
 * 高敏工具（验证码查询）额外要求 step-up 二次验证。
 */
@Tag(name = "移动端管理工具", description = "用户端管理小工具（需 ROLE_USER + 细分权限）")
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/web/auth/admin")
public class MobileAdminController {

    private final ICaptchaQueryService captchaQueryService;
    private final IUserMobilePermissionService userMobilePermissionService;
    private final MobileAdminStepUpService stepUpService;
    private final SecurityUtil securityUtil;
    private final JwtUtil jwtUtil;
    private final AuthenticationManager authenticationManager;

    @Operation(summary = "当前用户可用管理工具", description = "按授权表过滤后下发可用工具清单（含是否需二次验证）")
    @GetMapping("/meta")
    public Result<MobileAdminMetaVo> meta() {
        LoginUser current = currentUser();
        List<String> granted = userMobilePermissionService.listPermCodes(current.getUserId());
        List<Tool> tools = MobileAdminPerm.all().stream()
                .filter(perm -> granted.contains(perm.getCode()))
                .map(perm -> new Tool(perm.getCode(), perm.getDescription(), perm.isStepUpRequired()))
                .toList();
        return Result.ok(new MobileAdminMetaVo(tools));
    }

    /**
     * 二次验证（step-up）：校验当前登录用户密码，签发 5 分钟有效的高敏操作令牌。
     * 端上在查看验证码等高危操作时先调用本接口，再把令牌放入 X-Step-Up-Token 头。
     */
    @Operation(summary = "二次验证（step-up）", description = "校验当前登录用户密码，签发 5 分钟有效的高敏操作令牌")
    // 按当前登录用户维度限流，防密码爆破
    @RateLimit(window = 60, limit = 10, message = "验证请求过于频繁，请稍后再试")
    @PostMapping("/step-up")
    public Result<String> stepUp(@RequestBody @Valid StepUpFrom from) {
        String subject = currentSubject();
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(subject, from.getPassword()));
        } catch (AuthenticationException e) {
            log.warn("移动管理二次验证失败, subject: {}", subject);
            return Result.failMsg("密码错误");
        }
        // 仅签发 step-up 访问令牌（5 分钟），不轮换会话双 token，不影响端上正常登录态
        String stepUpToken = jwtUtil.generatorStepUpToken(subject);
        log.info("移动管理二次验证成功, subject: {}", subject);
        return Result.ok(stepUpToken);
    }

    /**
     * 查询指定手机号当前有效的验证码（移动端）。
     * 需 PERM_CAPTCHA_VIEW 权限 + step-up 二次验证（请求头 X-Step-Up-Token）。
     */
    @Operation(summary = "查询手机号有效验证码（移动端）", description = "需移动管理授权与二次验证；从 Redis 查询当前有效短信验证码")
    @RateLimit(key = "#phoneNumber", window = 60, limit = 10, message = "查询过于频繁，请稍后再试")
    @Audited(action = "MOBILE_CAPTCHA_QUERY", targetType = "captcha", targetIdSpEL = "#phoneNumber")
    @GetMapping("/captcha/{phoneNumber}")
    public Result<AdminCaptchaVo> queryCaptcha(
            @PathVariable @Parameter(description = "手机号码", required = true, example = "13800138000") String phoneNumber,
            @RequestHeader(value = "X-Step-Up-Token", required = false) String stepUpToken) {
        LoginUser current = currentUser();
        ensurePermission(current, MobileAdminPerm.CAPTCHA_VIEW);
        if (!stepUpService.isValid(stepUpToken, currentSubject())) {
            // 403 语义：身份重验缺失/失效，端上引导重新验证（非登录失效，不清 token）
            throw new CustomExceptions(403, "查看验证码需要先验证身份，请重新验证");
        }
        return Result.ok(captchaQueryService.queryByPhone(phoneNumber));
    }

    private LoginUser currentUser() {
        return (LoginUser) securityUtil.getCurrentUser();
    }

    /**
     * 当前登录主体的 JWT sub（admin-{用户名} / user-{手机号}）。
     * 注意 LoginUser.username 仅管理员有值，普通用户的手机号在 phoneNumber 字段，
     * 直接取 getUsername() 会得到 null 导致认证/step-up 校验失效。
     */
    private String currentSubject() {
        LoginUser current = currentUser();
        if (current == null) {
            return null;
        }
        if (DefaultConstant.ADMIN_USER_LOGIN_TYPE.equals(current.getUserType())) {
            return DefaultConstant.ADMIN_USER_LOGIN_TYPE + "-" + current.getUsername();
        }
        return DefaultConstant.USER_LOGIN_TYPE + "-" + current.getPhoneNumber();
    }

    /** 细分权限校验：缺失一律 403（HTTP 语义业务码，端上据此提示无权限/重新验证） */
    private void ensurePermission(LoginUser user, MobileAdminPerm perm) {
        if (user == null || user.getAuthorities() == null) {
            throw new CustomExceptions(403, "无权限访问");
        }
        boolean granted = user.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals(perm.getAuthority()));
        if (!granted) {
            log.warn("移动管理操作被拒绝：缺少权限, username: {}, perm: {}", user.getUsername(), perm.getCode());
            throw new CustomExceptions(403, "无权限访问");
        }
    }
}
