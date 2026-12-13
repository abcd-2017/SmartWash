package com.smartwash.common;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 移动端管理权限枚举契约测试：authority 命名、白名单校验、step-up 标记。
 * 授权接口与 CustomUserDetailsService 均依赖本枚举，改名/漏配会直接导致越权或拒绝服务。
 */
class MobileAdminPermTest {

    @Test
    void captchaViewAuthorityFollowsNamingRule() {
        assertEquals("PERM_CAPTCHA_VIEW", MobileAdminPerm.CAPTCHA_VIEW.getAuthority());
    }

    @Test
    void captchaViewRequiresStepUp() {
        assertTrue(MobileAdminPerm.CAPTCHA_VIEW.isStepUpRequired());
    }

    @Test
    void fromCodeResolvesWhitelist() {
        assertEquals(Optional.of(MobileAdminPerm.CAPTCHA_VIEW), MobileAdminPerm.fromCode("captcha:view"));
    }

    @Test
    void fromCodeRejectsUnknownOrBlank() {
        assertTrue(MobileAdminPerm.fromCode("order:delete").isEmpty());
        assertTrue(MobileAdminPerm.fromCode(" ").isEmpty());
        assertTrue(MobileAdminPerm.fromCode(null).isEmpty());
    }

    @Test
    void allCodesIsStableWhitelist() {
        assertEquals(List.of("captcha:view"), MobileAdminPerm.allCodes());
    }

    @Test
    void authorityOfUnknownCodeIsNull() {
        assertEquals(null, MobileAdminPerm.authorityOf("unknown:perm"));
        assertFalse(MobileAdminPerm.fromCode("unknown:perm").isPresent());
    }
}
