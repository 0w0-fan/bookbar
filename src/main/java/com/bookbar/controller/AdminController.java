package com.bookbar.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 后台管理控制器（阶段 3 占位版）。
 *
 * <p>此处只提供 {@code GET /admin/books} 用于验证「未登录跳登录 / 普通用户 403 /
 * 管理员 200」三条权限判据；真正的后台书籍管理在阶段 5 实现。
 */
@Controller
public class AdminController {

    /** 接口 #21：GET /admin/books 书籍列表（ADMIN）。 */
    @GetMapping("/admin/books")
    public String bookList() {
        return "admin/books";
    }
}
