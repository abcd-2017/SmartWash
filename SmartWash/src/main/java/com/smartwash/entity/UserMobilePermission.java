package com.smartwash.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 用户移动端管理权限授权记录。
 *
 * @see com.smartwash.common.MobileAdminPerm 权限标识白名单
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("user_mobile_permissions")
public class UserMobilePermission implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 用户 ID（users.user_id） */
    private Long userId;

    /** 权限标识（如 captcha:view） */
    private String perm;

    /** 授权管理员 ID（admin_users.admin_id） */
    private Long grantedBy;

    /** 授权时间 */
    private LocalDateTime grantedAt;
}
