package com.bookbar.common;

import com.bookbar.pojo.SysUser;
import com.bookbar.service.UserService;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

/**
 * 当前登录用户辅助组件。
 *
 * <p>把「从 SecurityContext 拿用户名 → 查库拿 id」这段重复逻辑收在一处，
 * 避免每个 Controller 各写一遍（也避免有人图省事从请求参数取 userId —— 那是越权漏洞）。
 */
@Component
public class LoginUserHelper {

    @Resource
    private UserService userService;

    /** 是否已登录（匿名不算）。 */
    public boolean isLoggedIn(Authentication authentication) {
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    /** 当前登录用户，未登录返回 null。 */
    public SysUser getCurrentUser(Authentication authentication) {
        if (!isLoggedIn(authentication)) {
            return null;
        }
        return userService.findByUsername(authentication.getName());
    }

    /** 当前登录用户 id，未登录返回 null。 */
    public Integer getCurrentUserId(Authentication authentication) {
        SysUser user = getCurrentUser(authentication);
        return user == null ? null : user.getId();
    }

    /** 是否管理员。 */
    public boolean isAdmin(Authentication authentication) {
        if (!isLoggedIn(authentication)) {
            return false;
        }
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            if ("ROLE_ADMIN".equals(authority.getAuthority())) {
                return true;
            }
        }
        return false;
    }
}
