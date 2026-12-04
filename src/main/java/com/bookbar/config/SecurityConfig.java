package com.bookbar.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Spring Security 配置（阶段 0 骨架版：仅放行，供骨架验收）。
 *
 * <p>阶段 3 将在此补全：登录页、UserDetailsService、ADMIN 角色控制。
 * <p>按任务文档 8.2：Spring Security 5.7 已废弃 WebSecurityConfigurerAdapter，
 * 一律用 SecurityFilterChain Bean 声明式配置。
 */
@Configuration
public class SecurityConfig {

    /** BCrypt 密码编码器（cost 默认 10，产出 60 字符哈希）。 */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                // 前后端同源表单提交，暂关 CSRF；阶段 3 按需开启
                .csrf().disable()
                .authorizeRequests()
                .antMatchers("/css/**", "/js/**", "/images/**", "/error").permitAll()
                .anyRequest().permitAll()
                .and()
                .formLogin().disable()
                .httpBasic().disable();
        return http.build();
    }
}
