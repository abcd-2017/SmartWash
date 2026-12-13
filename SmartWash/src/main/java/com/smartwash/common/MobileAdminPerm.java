package com.smartwash.common;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * 移动端管理权限枚举（最小权限模型）。
 *
 * <p>普通用户账号经超管在后台授权后，可在移动端使用指定的管理小工具。权限按业务能力细分，
 * 不复用 {@code roles}（那是管理端 admin_users 的角色语义），避免「一个开关放开整片 /admin/**」。
 *
 * <p>authority 命名规则：{@code PERM_} + perm 大写（{@code :} 转 {@code _}），
 * 如 {@code captcha:view} → {@code PERM_CAPTCHA_VIEW}，由 CustomUserDetailsService
 * 每请求回查授权表注入 Spring Security authorities。
 *
 * <p>{@link #isStepUpRequired()}：查看短信验证码等同于账号接管能力，需二次验证身份
 * （step-up）后才放行；低敏工具不需要。
 */
public enum MobileAdminPerm {

    /** 查询指定手机号当前有效的短信验证码（高敏，需 step-up） */
    CAPTCHA_VIEW("captcha:view", "验证码查询", true);

    private final String code;
    private final String description;
    private final boolean stepUpRequired;

    MobileAdminPerm(String code, String description, boolean stepUpRequired) {
        this.code = code;
        this.description = description;
        this.stepUpRequired = stepUpRequired;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    public boolean isStepUpRequired() {
        return stepUpRequired;
    }

    /** Spring Security authority（PERM_ + 大写，":" 转 "_"） */
    public String getAuthority() {
        return "PERM_" + code.toUpperCase().replace(":", "_");
    }

    /** 按 code 解析；非法值返回 empty（授权写入前用于白名单校验） */
    public static Optional<MobileAdminPerm> fromCode(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        return Arrays.stream(values())
                .filter(p -> p.code.equals(code))
                .findFirst();
    }

    /** 全部权限 code（授权接口白名单用） */
    public static List<String> allCodes() {
        return Arrays.stream(values()).map(MobileAdminPerm::getCode).toList();
    }

    /** 全部权限（元信息下发用） */
    public static List<MobileAdminPerm> all() {
        return List.of(values());
    }

    /** code → authority；非法 code 返回 null */
    public static String authorityOf(String code) {
        return fromCode(code).map(MobileAdminPerm::getAuthority).orElse(null);
    }
}
