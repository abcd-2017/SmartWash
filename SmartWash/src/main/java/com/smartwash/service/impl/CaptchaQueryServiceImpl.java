package com.smartwash.service.impl;

import com.smartwash.service.ICaptchaQueryService;
import com.smartwash.vo.AdminCaptchaVo;
import com.smartwash.vo.AdminCaptchaVo.CaptchaInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import com.smartwash.exception.CustomExceptions;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 短信验证码查询实现：从 Redis 读取 {@code captcha:{purpose}:{phone}}。
 * 由管理端 AdminCaptchaController 与移动端 MobileAdminController 共用，避免逻辑重复。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CaptchaQueryServiceImpl implements ICaptchaQueryService {

    /** 手机号格式正则：可选 +86 前缀，1 开头，第二位 3-9，共 11 位 */
    private static final String PHONE_REGEX = "^(\\+86)?1[3-9]\\d{9}$";

    private static final String PURPOSE_REGISTER = "register";
    private static final String PURPOSE_RESET = "reset";

    /** 验证码 Redis key 前缀，格式：captcha:{purpose}:{phone} */
    private static final String CAPTCHA_KEY_PREFIX = "captcha:";

    private final StringRedisTemplate redisTemplate;

    @Override
    public AdminCaptchaVo queryByPhone(String phoneNumber) {
        if (phoneNumber == null || !phoneNumber.matches(PHONE_REGEX)) {
            log.warn("查询验证码：手机号格式错误, phone: {}", maskPhone(phoneNumber));
            throw new CustomExceptions("手机号格式错误");
        }

        List<CaptchaInfo> captchas = new ArrayList<>();
        CaptchaInfo registerInfo = queryCaptchaByPurpose(PURPOSE_REGISTER, phoneNumber);
        if (registerInfo != null) {
            captchas.add(registerInfo);
        }
        CaptchaInfo resetInfo = queryCaptchaByPurpose(PURPOSE_RESET, phoneNumber);
        if (resetInfo != null) {
            captchas.add(resetInfo);
        }

        if (captchas.isEmpty()) {
            // 「无有效验证码」是正常业务状态而非失败：返回成功 + 空列表，由前端渲染空态
            log.info("查询验证码：未找到有效验证码, phone: {}", maskPhone(phoneNumber));
        } else {
            log.info("查询验证码：找到 {} 个有效验证码, phone: {}", captchas.size(), maskPhone(phoneNumber));
        }
        AdminCaptchaVo vo = new AdminCaptchaVo();
        vo.setPhone(phoneNumber);
        vo.setCaptchas(captchas);
        return vo;
    }

    /**
     * 按用途查询单个验证码及其剩余有效时间。
     *
     * @return 查到则返回 CaptchaInfo，否则返回 null
     */
    private CaptchaInfo queryCaptchaByPurpose(String purpose, String phone) {
        String key = buildCaptchaKey(purpose, phone);
        String code = redisTemplate.opsForValue().get(key);
        if (code == null || code.isEmpty()) {
            return null;
        }
        Long expireSeconds = redisTemplate.getExpire(key, TimeUnit.SECONDS);
        long remainSeconds = (expireSeconds != null && expireSeconds > 0) ? expireSeconds : 0L;

        CaptchaInfo info = new CaptchaInfo();
        info.setPurpose(purpose);
        info.setPurposeDesc(purposeDesc(purpose));
        info.setCode(code);
        info.setRemainSeconds(remainSeconds);
        return info;
    }

    private String buildCaptchaKey(String purpose, String phone) {
        return CAPTCHA_KEY_PREFIX + purpose + ":" + phone;
    }

    private String purposeDesc(String purpose) {
        return switch (purpose) {
            case PURPOSE_REGISTER -> "注册";
            case PURPOSE_RESET -> "重置密码";
            default -> purpose;
        };
    }

    /** 手机号脱敏用于日志输出，避免敏感信息明文落日志 */
    private String maskPhone(String phone) {
        if (phone == null) {
            return "";
        }
        return phone.replaceAll("(\\d{3})\\d{4}(\\d{4})", "$1****$2");
    }
}
