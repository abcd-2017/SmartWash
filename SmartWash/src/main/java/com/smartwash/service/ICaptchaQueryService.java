package com.smartwash.service;

import com.smartwash.vo.AdminCaptchaVo;

/**
 * 短信验证码查询服务（演示/运营工具）。
 *
 * <p>从 Redis 读取指定手机号当前有效的验证码明文，供管理端与移动端管理小工具复用。
 * 验证码明文仅允许在此链路返回，严禁在其他接口返回。
 */
public interface ICaptchaQueryService {

    /**
     * 查询指定手机号当前有效的验证码（register / reset 两种用途）。
     *
     * @param phoneNumber 手机号（可选 +86 前缀）
     * @return 查询结果（无有效验证码时 captchas 为空列表）
     */
    AdminCaptchaVo queryByPhone(String phoneNumber);
}
