package com.smartwash.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartwash.common.MobileAdminPerm;
import com.smartwash.entity.UserMobilePermission;
import com.smartwash.exception.CustomExceptions;
import com.smartwash.mapper.UserMobilePermissionMapper;
import com.smartwash.service.IUserMobilePermissionService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserMobilePermissionServiceImpl extends ServiceImpl<UserMobilePermissionMapper, UserMobilePermission>
        implements IUserMobilePermissionService {

    @Override
    public List<String> listPermCodes(Long userId) {
        if (userId == null) {
            return List.of();
        }
        List<UserMobilePermission> records = list(
                new LambdaQueryWrapper<UserMobilePermission>()
                        .eq(UserMobilePermission::getUserId, userId)
                        .orderByAsc(UserMobilePermission::getGrantedAt));
        return records.stream().map(UserMobilePermission::getPerm).toList();
    }

    @Override
    public List<UserMobilePermission> listByUserIds(List<Long> userIds) {
        if (CollectionUtils.isEmpty(userIds)) {
            return List.of();
        }
        return list(new LambdaQueryWrapper<UserMobilePermission>()
                .in(UserMobilePermission::getUserId, userIds));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void replacePerms(Long userId, List<String> permCodes, Long grantedBy) {
        if (userId == null) {
            throw new CustomExceptions("用户不存在");
        }
        // 白名单校验：非法权限标识直接拒绝，避免脏数据进入授权表
        if (permCodes != null) {
            for (String code : permCodes) {
                if (MobileAdminPerm.fromCode(code).isEmpty()) {
                    log.warn("移动管理授权被拒绝：非法权限标识, userId: {}, perm: {}", userId, code);
                    throw new CustomExceptions("非法的权限标识：" + code);
                }
            }
        }
        // 全量替换：先清空既有授权，再写入本次提交（空列表即全部回收）
        remove(new LambdaQueryWrapper<UserMobilePermission>()
                .eq(UserMobilePermission::getUserId, userId));
        if (CollectionUtils.isEmpty(permCodes)) {
            log.info("移动管理授权已清空, userId: {}, grantedBy: {}", userId, grantedBy);
            return;
        }
        // 去重后批量写入，唯一索引兜底并发
        List<String> distinct = permCodes.stream().filter(StringUtils::hasText).distinct().toList();
        List<UserMobilePermission> records = new ArrayList<>(distinct.size());
        for (String code : distinct) {
            records.add(new UserMobilePermission()
                    .setUserId(userId)
                    .setPerm(code)
                    .setGrantedBy(grantedBy));
        }
        saveBatch(records);
        log.info("移动管理授权已更新, userId: {}, perms: {}, grantedBy: {}", userId, distinct, grantedBy);
    }
}
