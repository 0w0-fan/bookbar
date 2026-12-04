package com.bookbar.config;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * 给所有页面注入公共模型：登录用户名与角色。
 *
 * <p><b>为什么要在 Java 里算，而不是在模板里写表达式</b>：
 * 模板里原本写的是 {@code ${#strings.replace(roles.toString(), 'ROLE_', '')}}，
 * 其中 {@code roles} 是 {@code Collections$UnmodifiableRandomAccessList}。
 * Thymeleaf 的 SpEL 会**反射调用** {@code toString()}，而 JDK 21 的模块系统默认
 * 不允许反射进入 {@code java.util}，于是页面 500：
 * <pre>
 * InaccessibleObjectException: Unable to make public java.lang.String
 * java.util.Collections$UnmodifiableCollection.toString() accessible:
 * module java.base does not "opens java.util" to unnamed module
 * </pre>
 * 这属于 Spring Boot 2.7.6 与 JDK 21 的已知不兼容（任务文档 8.1）。
 * 解决办法有两种：启动加 {@code --add-opens java.base/java.util=ALL-UNNAMED}，
 * 或干脆不在模板里做方法调用。这里选后者 —— 否则答辩现场
 * {@code java -jar} 必须记得多带参数，漏一次页面就 500。
 */
@ControllerAdvice
public class GlobalModelAdvice {

    @ModelAttribute
    public void addLoginInfo(Model model, Authentication authentication) {
        boolean loggedIn = authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
        if (!loggedIn) {
            return;
        }
        model.addAttribute("loginName", authentication.getName());

        // 取第一个角色并去掉 ROLE_ 前缀，供页面徽标显示
        String role = "USER";
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            String name = authority.getAuthority();
            if (name != null && name.startsWith("ROLE_")) {
                role = name.substring("ROLE_".length());
                break;
            }
        }
        model.addAttribute("loginRole", role);
    }
}
