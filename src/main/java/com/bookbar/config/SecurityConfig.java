package com.bookbar.config;

import com.bookbar.service.impl.UserDetailsServiceImpl;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;
import org.springframework.security.config.annotation.method.configuration.EnableGlobalMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

import javax.annotation.Resource;

/**
 * Spring Security 配置。
 *
 * <p><b>为什么不用 WebSecurityConfigurerAdapter</b>（任务文档 8.2）：
 * Spring Security 5.7 起该类已废弃，官方推荐用 {@link SecurityFilterChain} Bean 的
 * 声明式写法。继续用旧写法会出现「配置类编译警告 + 过滤器链静默不生效 → 所有接口裸奔」，
 * 而裸奔不会报错，最难排查。
 *
 * <p><b>角色前缀规则</b>：数据库 role 存 ADMIN / VIP / USER 裸值；
 * {@code hasRole("ADMIN")} 会自动补 ROLE_ 前缀去匹配，
 * 而 UserDetails 里存的是 {@code ROLE_ADMIN}，两边由 UserDetailsServiceImpl 负责对齐。
 *
 * <p><b>CSRF</b>：保持开启（Spring Security 默认）。
 * 任务书表 6 R07 允许关闭但须说明理由；此处选择开启，理由：
 * 表单用 Thymeleaf {@code th:action} 会自动注入隐藏域，成本极低，
 * 且 B 档技术要求明确列出 CSRF，开启比解释「为何关闭」更稳妥。
 *
 * <p>PasswordEncoder 不在这里定义，见 {@link PasswordConfig}（避免循环依赖）。
 */
@Configuration
@EnableWebSecurity
@EnableGlobalMethodSecurity(prePostEnabled = true)   // 供后续 @PreAuthorize 使用
public class SecurityConfig {

    @Resource
    private UserDetailsServiceImpl userDetailsService;

    /**
     * 角色继承：ADMIN ⊃ VIP ⊃ USER。
     *
     * <p>效果：管理员天然具备 VIP 与普通读者的权限，不必在数据库里给一个人挂多个角色；
     * 反过来 USER 不会继承到 ADMIN，所以普通用户访问后台仍然是 403。
     */
    @Bean
    public RoleHierarchy roleHierarchy() {
        RoleHierarchyImpl hierarchy = new RoleHierarchyImpl();
        hierarchy.setHierarchy("ROLE_ADMIN > ROLE_VIP\nROLE_VIP > ROLE_USER");
        return hierarchy;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .authorizeRequests()
                    // ---------- 静态资源 ----------
                    // 必须放行，否则页面没有样式（任务文档阶段 3 关键坑③）
                    .antMatchers("/css/**", "/js/**", "/images/**",
                                 "/favicon.ico", "/error").permitAll()
                    // ---------- 公开页面 ----------
                    .antMatchers("/", "/search", "/books", "/books/**").permitAll()
                    .antMatchers("/login", "/register").permitAll()
                    // ---------- 后台：仅 ADMIN ----------
                    .antMatchers("/admin/**").hasRole("ADMIN")
                    // ---------- 其余（书架、进度、书评等）需登录 ----------
                    .anyRequest().authenticated()
                .and()
                    // ---------- 表单登录 ----------
                    .formLogin()
                    .loginPage("/login")                 // 自定义登录页
                    .loginProcessingUrl("/login")        // POST /login 交给 Security 处理
                    .usernameParameter("username")
                    .passwordParameter("password")
                    .defaultSuccessUrl("/", false)       // 回到登录前想访问的页面；没有则回首页
                    .failureUrl("/login?error")          // 失败不暴露具体原因
                    .permitAll()
                .and()
                    // ---------- 登出 ----------
                    .logout()
                    .logoutUrl("/logout")
                    .logoutSuccessUrl("/login?logout")
                    .invalidateHttpSession(true)
                    .deleteCookies("JSESSIONID")
                    .permitAll()
                .and()
                    // 显式开启 CSRF，答辩可讲；Thymeleaf 表单会自动带隐藏域
                    .csrf()
                .and()
                    // 未登录访问受保护资源时，不要用 403，而是跳转登录页
                    .exceptionHandling()
                    .authenticationEntryPoint(new org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint("/login"));

        http.userDetailsService(userDetailsService);
        return http.build();
    }
}
