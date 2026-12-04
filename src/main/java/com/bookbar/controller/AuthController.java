package com.bookbar.controller;

import com.bookbar.pojo.SysUser;
import com.bookbar.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import javax.annotation.Resource;

/**
 * 认证相关页面控制器。
 *
 * <p>注意：{@code POST /login} 不在这里实现——它由 Spring Security 的
 * {@code UsernamePasswordAuthenticationFilter} 接管（见 SecurityConfig.loginProcessingUrl）。
 * 本类只负责「渲染登录页」与「处理注册」。
 */
@Controller
public class AuthController {

    @Resource
    private UserService userService;

    /** 接口 #1：GET /login 登录页（公开）。已登录用户直接回首页。 */
    @GetMapping("/login")
    public String loginPage() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated()
                && !"anonymousUser".equals(auth.getPrincipal())) {
            return "redirect:/";
        }
        return "auth/login";
    }

    /** 接口 #3：GET /register 注册页（公开）。 */
    @GetMapping("/register")
    public String registerPage() {
        return "auth/register";
    }

    /** 接口 #4：POST /register 提交注册。 */
    @PostMapping("/register")
    public String register(@RequestParam("username") String username,
                           @RequestParam("password") String password,
                           @RequestParam("confirmPassword") String confirmPassword,
                           @RequestParam(value = "nickname", required = false) String nickname,
                           @RequestParam(value = "email", required = false) String email,
                           Model model) {
        try {
            if (!password.equals(confirmPassword)) {
                throw new IllegalArgumentException("两次输入的密码不一致");
            }
            SysUser user = userService.register(username, password, nickname, email);
            // PRG 模式：注册成功后重定向到登录页，避免刷新重复提交
            return "redirect:/login?registered=" + user.getUsername();
        } catch (IllegalArgumentException e) {
            // 注册失败时回填已填内容（密码不回填，属于敏感信息）
            model.addAttribute("error", e.getMessage());
            model.addAttribute("username", username);
            model.addAttribute("nickname", nickname);
            model.addAttribute("email", email);
            return "auth/register";
        }
    }
}
