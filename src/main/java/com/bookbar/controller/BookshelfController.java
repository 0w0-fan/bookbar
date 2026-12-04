package com.bookbar.controller;

import com.bookbar.common.LoginUserHelper;
import com.bookbar.common.Result;
import com.bookbar.service.BookshelfService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

/**
 * 书架：页面 + 接口。
 *
 * <p>接口 #12–#15。除 GET /bookshelf 是页面外，其余返回 JSON。
 * 未登录时由 Spring Security 拦截：页面请求 302 跳登录，
 * Ajax 请求同样被拦（本实现返回 302，验收允许 401 或 302）。
 */
@Controller
public class BookshelfController {

    @Resource
    private BookshelfService bookshelfService;
    @Resource
    private LoginUserHelper loginUserHelper;

    /** 接口 #12：GET /bookshelf 我的书架（登录）。 */
    @GetMapping("/bookshelf")
    public String list(Authentication authentication, Model model) {
        Integer userId = loginUserHelper.getCurrentUserId(authentication);
        model.addAttribute("books", bookshelfService.list(userId));
        return "bookshelf/index";
    }

    /** 接口 #13：POST /api/bookshelf 加入书架（登录，幂等）。 */
    @PostMapping("/api/bookshelf")
    @ResponseBody
    public Result<Void> add(@RequestParam("bookId") Integer bookId,
                            Authentication authentication) {
        Integer userId = loginUserHelper.getCurrentUserId(authentication);
        if (userId == null) {
            return Result.error(401, "请先登录");
        }
        bookshelfService.add(userId, bookId);
        return Result.success("已加入书架", null);
    }

    /** 接口 #14：DELETE /api/bookshelf/{bookId} 移出书架（登录）。 */
    @DeleteMapping("/api/bookshelf/{bookId}")
    @ResponseBody
    public Result<Void> remove(@PathVariable("bookId") Integer bookId,
                               Authentication authentication) {
        Integer userId = loginUserHelper.getCurrentUserId(authentication);
        if (userId == null) {
            return Result.error(401, "请先登录");
        }
        bookshelfService.remove(userId, bookId);
        return Result.success("已移出书架", null);
    }

    /** 接口 #15：GET /api/bookshelf/check?bookId= 是否已收藏（登录，返回 true/false）。 */
    @GetMapping("/api/bookshelf/check")
    @ResponseBody
    public Result<Boolean> check(@RequestParam("bookId") Integer bookId,
                                 Authentication authentication) {
        Integer userId = loginUserHelper.getCurrentUserId(authentication);
        if (userId == null) {
            return Result.error(401, "请先登录");
        }
        return Result.success(bookshelfService.contains(userId, bookId));
    }
}
