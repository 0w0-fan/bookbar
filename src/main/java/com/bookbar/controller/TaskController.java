package com.bookbar.controller;

import com.bookbar.service.TaskService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.annotation.Resource;

/**
 * 后台任务管理页。
 *
 * <p>用来证明异步能力真的生效：
 * <ol>
 *   <li>点「重算热度」，页面<b>立刻</b>跳回来，不转圈——说明任务没在请求线程里跑；</li>
 *   <li>任务记录里出现一条 RUNNING → SUCCESS，耗时若干 ms；</li>
 *   <li>日志里线程名是 {@code bookbar-async-N} 而不是 {@code nio-8081-exec-N}。</li>
 * </ol>
 */
@Controller
@RequestMapping("/admin/tasks")
public class TaskController {

    @Resource private TaskService taskService;

    /** 接口 #41：GET /admin/tasks 任务面板。 */
    @GetMapping
    public String tasks(Model model) {
        model.addAttribute("logs", taskService.recentLogs());
        model.addAttribute("busy", taskService.isBusy());
        return "admin/tasks";
    }

    /** 接口 #42：POST /admin/tasks/heat 手动触发热度重算（异步）。 */
    @PostMapping("/heat")
    public String triggerHeat(RedirectAttributes ra) {
        boolean submitted = taskService.recalcHeatAsync("MANUAL");
        ra.addFlashAttribute(submitted ? "msg" : "error",
                submitted ? "已提交异步任务：重算热度（页面立即返回，任务在后台线程执行）"
                          : "该任务正在运行，本次未重复提交");
        return "redirect:/admin/tasks";
    }

    /** 接口 #43：POST /admin/tasks/stats 手动触发章节统计校准（异步）。 */
    @PostMapping("/stats")
    public String triggerStats(RedirectAttributes ra) {
        boolean submitted = taskService.syncChapterStatsAsync("MANUAL");
        ra.addFlashAttribute(submitted ? "msg" : "error",
                submitted ? "已提交异步任务：校准章节统计"
                          : "该任务正在运行，本次未重复提交");
        return "redirect:/admin/tasks";
    }
}
