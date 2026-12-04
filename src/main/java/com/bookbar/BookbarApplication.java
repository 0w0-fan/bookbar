package com.bookbar;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 书吧 · 轻量级在线阅读平台 启动类。
 *
 * <p>Spring Boot 2.7.6 + JDK 21（编译目标 1.8，见任务文档 8.1）。
 */
@SpringBootApplication
@MapperScan("com.bookbar.mapper")
public class BookbarApplication {

    public static void main(String[] args) {
        SpringApplication.run(BookbarApplication.class, args);
    }
}
