package com.bookbar.controller;

import com.bookbar.common.LoginUserHelper;
import com.bookbar.common.Result;
import com.bookbar.pojo.ReadingProgress;
import com.bookbar.service.ReadingProgressService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.HashMap;
import java.util.Map;

/** 阅读进度接口（#16、#17，均需登录）。 */
@RestController
@RequestMapping("/api/progress")
public class ReadingProgressController {

    @Resource
    private ReadingProgressService progressService;
    @Resource
    private LoginUserHelper loginUserHelper;

    /** 接口 #16：POST /api/progress 保存进度（upsert）。 */
    @PostMapping
    public Result<Void> save(@RequestParam("bookId") Integer bookId,
                             @RequestParam(value = "chapterId", required = false) Integer chapterId,
                             @RequestParam(value = "percent", defaultValue = "0") double percent,
                             Authentication authentication) {
        Integer userId = loginUserHelper.getCurrentUserId(authentication);
        if (userId == null) {
            return Result.error(401, "请先登录");
        }
        progressService.save(userId, bookId, chapterId, percent);
        return Result.success("进度已保存", null);
    }

    /** 接口 #17：GET /api/progress/{bookId} 取该书记忆的章节。 */
    @GetMapping("/{bookId}")
    public Result<Map<String, Object>> get(@PathVariable("bookId") Integer bookId,
                                           Authentication authentication) {
        Integer userId = loginUserHelper.getCurrentUserId(authentication);
        if (userId == null) {
            return Result.error(401, "请先登录");
        }
        ReadingProgress progress = progressService.get(userId, bookId);
        if (progress == null) {
            return Result.success("暂无进度", null);
        }
        Map<String, Object> data = new HashMap<>();
        data.put("chapterId", progress.getChapterId());
        data.put("percent", progress.getPercent());
        data.put("updateTime", progress.getUpdateTime());
        return Result.success(data);
    }
}
