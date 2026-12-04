package com.bookbar.service.impl;

import com.bookbar.pojo.SysUser;
import com.bookbar.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;

/**
 * Spring Security 的认证数据源：从 sys_user 表读取用户。
 *
 * <p>两个关键点（任务文档 8.2）：
 * <ol>
 *   <li>数据库 role 字段存 <b>ADMIN</b>、<b>VIP</b>、<b>USER</b> 裸值，不带 ROLE_ 前缀；</li>
 *   <li>这里必须拼成 <b>ROLE_ADMIN</b> 等，因为 {@code hasRole("ADMIN")} 会自动补前缀，
 *       而 {@code UserDetails} 里存的是完整权限名，两边不补齐就永远匹配不上。</li>
 * </ol>
 *
 * <p>禁用账号（status=0）被包装为 disabled=true，登录时 Spring Security 会拒绝。
 */
@Service
public class UserDetailsServiceImpl implements UserDetailsService {

    private static final Logger log = LoggerFactory.getLogger(UserDetailsServiceImpl.class);

    @Resource
    private UserService userService;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        SysUser sysUser = userService.findByUsername(username);
        if (sysUser == null) {
            // 不区分「用户不存在」与「密码错误」，避免用户名枚举
            throw new UsernameNotFoundException("用户名或密码错误");
        }

        List<GrantedAuthority> authorities = new ArrayList<>();
        String role = sysUser.getRole() == null ? "USER" : sysUser.getRole().trim().toUpperCase();
        authorities.add(new SimpleGrantedAuthority("ROLE_" + role));

        boolean enabled = sysUser.getStatus() != null && sysUser.getStatus() == 1;

        log.debug("加载用户：username={}, role=ROLE_{}, enabled={}",
                sysUser.getUsername(), role, enabled);

        return User.withUsername(sysUser.getUsername())
                .password(sysUser.getPassword())
                .authorities(authorities)
                .disabled(!enabled)
                .accountLocked(false)
                .accountExpired(false)
                .credentialsExpired(false)
                .build();
    }
}
