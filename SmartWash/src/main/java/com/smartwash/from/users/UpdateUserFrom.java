package com.smartwash.from.users;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class UpdateUserFrom {
    @NotNull(message = "请选择学生")
    private Long userId;

    private Long schoolId;

    private String phoneNumber;

    private String studentId;

    private String campusCard;

    private String password;

    /**
     * 移动端管理权限 code 列表（全量替换语义）。
     * null = 本次不改动授权；空列表 = 清空全部授权。
     * 仅超级管理员可提交（Controller 层门禁），非法值由服务层白名单校验拒绝。
     */
    private List<String> mobilePerms;
}
