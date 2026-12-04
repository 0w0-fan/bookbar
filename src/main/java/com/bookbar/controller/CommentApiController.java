package com.bookbar.controller;

import com.bookbar.common.LoginUserHelper;
import com.bookbar.common.Result;
import com.bookbar.service.CommentService;
import com.bookbar.vo.CommentVO;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.List;

/** 书评接口（#18–#20）。列表公开，发表与删除需登录。 */
@RestController
public class CommentApiController {

    @Resource
    private CommentService commentService;
    @Resource
    private LoginUserHelper loginUserHelper;

    /** 接口 #18：GET /books/{id}/comments 书评列表（公开，JSON）。 */
    @GetMapping("/books/{id}/comments")
    public Result<List<CommentVO>> list(@PathVariable("id") Integer bookId) {
        return Result.success(commentService.listByBook(bookId));
    }

    /** 接口 #19：POST /api/books/{id}/comments 发表书评（登录）。 */
    @PostMapping("/api/books/{id}/comments")
    public Result<CommentVO> publish(@PathVariable("id") Integer bookId,
                                     @RequestParam("content") String content,
                                     Authentication authentication) {
        Integer userId = loginUserHelper.getCurrentUserId(authentication);
        if (userId == null) {
            return Result.error(401, "请先登录");
        }
        try {
            return Result.success("发表成功", commentService.publish(userId, bookId, content));
        } catch (IllegalArgumentException e) {
            return Result.error(400, e.getMessage());
        }
    }

    /** 接口 #20：DELETE /api/comments/{id} 删除书评（本人或 ADMIN）。 */
    @DeleteMapping("/api/comments/{id}")
    public Result<Void> delete(@PathVariable("id") Integer commentId,
                               Authentication authentication) {
        Integer userId = loginUserHelper.getCurrentUserId(authentication);
        if (userId == null) {
            return Result.error(401, "请先登录");
        }
        boolean isAdmin = loginUserHelper.isAdmin(authentication);
        boolean ok = commentService.delete(commentId, userId, isAdmin);
        return ok ? Result.success("已删除", null)
                  : Result.error(403, "只能删除自己的书评");
    }
}
