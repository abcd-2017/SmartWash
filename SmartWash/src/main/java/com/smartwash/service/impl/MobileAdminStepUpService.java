package com.smartwash.service.impl;

import com.smartwash.service.JwtBlacklistService;
import com.smartwash.utils.JwtUtil;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 移动端管理小工具二次验证（step-up）校验。
 *
 * <p>高敏操作（查看短信验证码）要求端上先经密码重验换取 5 分钟有效的 step-up 令牌，
 * 并在请求头 {@code X-Step-Up-Token} 携带。本校验确认该令牌：
 * 签名/过期合法、typ=access、带 su=true 标记、subject 与当前会话用户一致、未被拉黑。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MobileAdminStepUpService {

    private final JwtUtil jwtUtil;
    private final JwtBlacklistService jwtBlacklistService;

    /**
     * 校验 step-up 令牌是否对当前会话用户有效。
     *
     * @param stepUpToken     请求头携带的 step-up 令牌（可空）
     * @param sessionUsername 当前会话用户名（user-{手机号}）
     * @return 有效返回 true；缺失/非法/过期/不属于当前用户均返回 false
     */
    public boolean isValid(String stepUpToken, String sessionUsername) {
        if (!StringUtils.hasText(stepUpToken) || !StringUtils.hasText(sessionUsername)) {
            return false;
        }
        try {
            Claims claims = jwtUtil.getPayloadFromToken(stepUpToken);
            if (!JwtUtil.TOKEN_TYPE_ACCESS.equals(jwtUtil.getTokenType(claims))) {
                return false;
            }
            if (!Boolean.TRUE.equals(claims.get(JwtUtil.CLAIM_STEPUP, Boolean.class))) {
                return false;
            }
            if (!sessionUsername.equals(claims.getSubject())) {
                log.warn("step-up 令牌归属不一致, tokenSub: {}", claims.getSubject());
                return false;
            }
            String jti = claims.get("jti", String.class);
            if (jti != null && jwtBlacklistService.isBlacklisted(jti)) {
                return false;
            }
            return true;
        } catch (Exception e) {
            log.warn("step-up 令牌校验失败: {}", e.getMessage());
            return false;
        }
    }
}
