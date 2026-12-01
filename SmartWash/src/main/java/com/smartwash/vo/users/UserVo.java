package com.smartwash.vo.users;

import com.smartwash.entity.Schools;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class UserVo {
    private Long userId;

    private Schools schools;

    private String phoneNumber;

    private String studentId;

    private String campusCard;

    private BigDecimal balance;

    private String avatar;

    private LocalDateTime createdAt;

    /** 已授权的移动端管理权限 code 列表（编辑回显用，未授权为空列表） */
    private List<String> mobilePerms;
}

