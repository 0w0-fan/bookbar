package com.bookbar.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 首页控制器（阶段 0 骨架版，阶段 4 将替换为带推荐/最新/热门数据的正式首页）。
 */
@Controller
public class IndexController {

    /** 接口 #6：GET / 首页（公开）。 */
    @GetMapping("/")
    public String index(Model model) {
        model.addAttribute("jdkVersion", System.getProperty("java.version"));
        model.addAttribute("buildTime", "阶段 0 骨架");
        return "index";
    }
}
