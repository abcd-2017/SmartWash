package com.smartwash.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.smartwash.entity.UserMobilePermission;

import java.util.List;

/**
 * 用户移动端管理权限授权服务。
 */
public interface IUserMobilePermissionService extends IService<UserMobilePermission> {

    /**
     * 查询用户已授权的权限 code 列表（按授权时间升序）。
     *
     * @param userId 用户 ID
     * @return 权限 code 列表，无授权时返回空列表
     */
    List<String> listPermCodes(Long userId);

    /**
     * 批量查询一组用户的授权记录（用户列表回显，避免 N+1）。
     *
     * @param userIds 用户 ID 集合
     * @return 授权记录列表
     */
    List<UserMobilePermission> listByUserIds(List<Long> userIds);

    /**
     * 全量替换某用户的授权（授权管理入口）。
     * 先清空该用户既有授权，再写入本次提交的权限；传入空列表即全部回收。
     * 仅允许白名单内的权限标识，非法值直接拒绝。
     *
     * @param userId    用户 ID
     * @param permCodes 权限 code 列表（可为空）
     * @param grantedBy 授权管理员 ID
     */
    void replacePerms(Long userId, List<String> permCodes, Long grantedBy);
}
