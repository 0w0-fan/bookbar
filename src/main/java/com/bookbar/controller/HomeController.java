package com.bookbar.controller;

import com.bookbar.service.BookService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import javax.annotation.Resource;

/** 首页控制器。 */
@Controller
public class HomeController {

    private static final int SECTION_SIZE = 8;

    @Resource
    private BookService bookService;

    /** 接口 #6：GET / 首页（公开）。三栏：推荐 / 最新 / 热门。 */
    @GetMapping("/")
    public String index(Model model) {
        model.addAttribute("recommended", bookService.findRecommended(SECTION_SIZE));
        model.addAttribute("latest", bookService.findLatest(SECTION_SIZE));
        model.addAttribute("hot", bookService.findHot(SECTION_SIZE));
        model.addAttribute("categories", bookService.listCategories());
        return "index";
    }
}
