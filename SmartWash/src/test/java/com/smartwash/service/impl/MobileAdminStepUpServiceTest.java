package com.smartwash.service.impl;

import com.smartwash.service.JwtBlacklistService;
import com.smartwash.utils.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * step-up 令牌校验测试：确认只有「本用户 + su 标记 + 未拉黑」的短时效令牌被接受，
 * 普通 access令牌 / 他人令牌 / 空值 / 已拉黑一律拒绝（高敏操作的第二道闸门）。
 */
@ExtendWith(MockitoExtension.class)
// 部分用例在黑名单校验前就返回（令牌非法/归属不符），setUp 的黑名单 stub 对它们冗余
@MockitoSettings(strictness = Strictness.LENIENT)
class MobileAdminStepUpServiceTest {

    private static final String USER = "user-13800138000";

    @Mock
    private JwtBlacklistService jwtBlacklistService;

    private MobileAdminStepUpService service;
    private JwtUtil jwtUtil;

    @BeforeEach
    void setUp() {
        // 32 字节 Base64 密钥：满足 JwtUtil 启动期强度下限
        String secret = Base64.getEncoder().encodeToString(
                "01234567890123456789012345678901".getBytes(StandardCharsets.UTF_8));
        jwtUtil = new JwtUtil(secret);
        service = new MobileAdminStepUpService(jwtUtil, jwtBlacklistService);
        when(jwtBlacklistService.isBlacklisted(anyString())).thenReturn(false);
    }

    @Test
    void acceptsValidStepUpTokenOfCurrentUser() {
        String token = jwtUtil.generatorStepUpToken(USER);
        assertTrue(service.isValid(token, USER));
    }

    @Test
    void rejectsTokenOfAnotherUser() {
        String token = jwtUtil.generatorStepUpToken("user-13900139000");
        assertFalse(service.isValid(token, USER));
    }

    @Test
    void rejectsNormalAccessTokenWithoutStepUpClaim() {
        String token = jwtUtil.generatorAccessToken(USER);
        assertFalse(service.isValid(token, USER));
    }

    @Test
    void rejectsBlankTokenOrUser() {
        assertFalse(service.isValid(null, USER));
        assertFalse(service.isValid("", USER));
        assertFalse(service.isValid(jwtUtil.generatorStepUpToken(USER), null));
    }

    @Test
    void rejectsBlacklistedToken() {
        when(jwtBlacklistService.isBlacklisted(anyString())).thenReturn(true);
        String token = jwtUtil.generatorStepUpToken(USER);
        assertFalse(service.isValid(token, USER));
    }

    @Test
    void rejectsGarbageToken() {
        assertFalse(service.isValid("not-a-jwt", USER));
    }
}
