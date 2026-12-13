package com.smartwash.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.smartwash.common.DefaultConstant;
import com.smartwash.common.MobileAdminPerm;
import com.smartwash.entity.AdminUsers;
import com.smartwash.entity.UserMobilePermission;
import com.smartwash.entity.Users;
import com.smartwash.mapper.AdminUsersMapper;
import com.smartwash.mapper.UserMobilePermissionMapper;
import com.smartwash.mapper.UsersMapper;
import com.smartwash.utils.LoginUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {
    private final UsersMapper usersMapper;
    private final AdminUsersMapper adminUsersMapper;
    private final UserMobilePermissionMapper userMobilePermissionMapper;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        String[] split = username.split("-", 2);
        if (split[0].equals(DefaultConstant.ADMIN_USER_LOGIN_TYPE)) {
            AdminUsers adminUsers = adminUsersMapper.selectOne(new LambdaQueryWrapper<AdminUsers>().eq(AdminUsers::getUsername, split[1]));
            if (adminUsers == null) {
                log.warn("管理员认证失败：用户名不存在, username: {}", split[1]);
                throw new UsernameNotFoundException("Admin User not found");
            }
            // 每请求都会触发，高频日志降为 debug 防刷屏（评审报告后端 #37）
            log.debug("管理员认证成功, username: {}", split[1]);
            return new LoginUser(adminUsers.getAdminId(), adminUsers.getUsername(), adminUsers.getPasswordHash(),
                    null, split[0], List.of(new SimpleGrantedAuthority(String.format("ROLE_%s", split[0]))));
        } else if (split[0].equals(DefaultConstant.USER_LOGIN_TYPE)) {
            Users user = usersMapper.getUserByPhoneNumber(split[1]);
            if (user == null) {
                log.warn("用户认证失败：手机号未注册, phone: {}", split[1].replaceAll("(\\d{3})\\d{4}(\\d{4})", "$1****$2"));
                throw new UsernameNotFoundException("User not found");
            }
            // 每请求都会触发，高频日志降为 debug 防刷屏（评审报告后端 #37）
            log.debug("用户认证成功, phone: {}", split[1].replaceAll("(\\d{3})\\d{4}(\\d{4})", "$1****$2"));
            return new LoginUser(user.getUserId(), null, user.getPassword(),
                    user.getPhoneNumber(), split[0], resolveUserAuthorities(user.getUserId(), split[0]));
        } else {
            log.warn("认证格式错误: {}", username);
            throw new UsernameNotFoundException("User not found");
        }
    }

    /**
     * 普通用户 authorities：ROLE_user + 已授权的移动端管理权限（PERM_XXX）。
     * 每请求回查授权表，故授权/撤销即时生效，无需等 access token 过期。
     */
    private List<SimpleGrantedAuthority> resolveUserAuthorities(Long userId, String loginType) {
        List<SimpleGrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority(String.format("ROLE_%s", loginType)));
        List<UserMobilePermission> records = userMobilePermissionMapper.selectList(
                new LambdaQueryWrapper<UserMobilePermission>()
                        .eq(UserMobilePermission::getUserId, userId));
        for (UserMobilePermission record : records) {
            String authority = MobileAdminPerm.authorityOf(record.getPerm());
            if (authority != null) {
                authorities.add(new SimpleGrantedAuthority(authority));
            } else {
                // 授权表存在白名单外脏数据：跳过该条，不影响其余权限
                log.warn("忽略非法移动管理权限标识, userId: {}, perm: {}", userId, record.getPerm());
            }
        }
        return authorities;
    }
}
