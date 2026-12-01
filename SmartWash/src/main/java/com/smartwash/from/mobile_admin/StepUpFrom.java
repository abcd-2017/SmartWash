package com.smartwash.from.mobile_admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 移动端管理小工具二次验证（step-up）请求。
 * 密码校验当前会话用户身份（服务端从 token sub 取手机号，端上无需再传手机号）。
 */
@Data
public class StepUpFrom {

    @NotBlank(message = "密码不能为空")
    @Size(message = "密码长度在6-16位", min = 6, max = 16)
    private String password;
}
