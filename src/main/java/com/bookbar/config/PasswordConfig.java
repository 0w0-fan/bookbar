package com.bookbar.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 密码编码器配置。
 *
 * <p><b>为什么单独一个类</b>：PasswordEncoder 最初写在 SecurityConfig 里，
 * 导致循环依赖 —— SecurityConfig → UserDetailsServiceImpl → UserServiceImpl
 * → PasswordEncoder(SecurityConfig)，启动直接失败：
 * <pre>
 * The dependencies of some of the beans in the application context form a cycle:
 *    securityConfig ↑↓ userDetailsServiceImpl ↑↓ userServiceImpl
 * </pre>
 * 把与安全过滤器链无关的 Bean 拆出来，依赖方向就变成单向，无需开启
 * {@code spring.main.allow-circular-references}（那是掩盖问题，不是解决）。
 */
@Configuration
public class PasswordConfig {

    /** BCrypt：cost 默认 10，产出 60 字符哈希，自带随机盐，单向不可逆。 */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
