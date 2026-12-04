package com.bookbar.service.impl;

import com.bookbar.mapper.BookMapper;
import com.bookbar.pojo.TaskLog;
import com.bookbar.service.TaskService;
import com.bookbar.task.AsyncTaskRunner;
import com.bookbar.task.TaskRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.List;

/**
 * 后台任务服务实现。
 *
 * <p>职责划分：
 * <ul>
 *   <li>本类：<b>定时任务</b>（{@code @Scheduled}）+ 对外查询接口；</li>
 *   <li>{@link AsyncTaskRunner}：<b>异步任务</b>（{@code @Async}），必须独立 Bean；</li>
 *   <li>{@link TaskRegistry}：运行状态与日志，两边共享。</li>
 * </ul>
 */
@Service
public class TaskServiceImpl implements TaskService {

    private static final Logger log = LoggerFactory.getLogger(TaskServiceImpl.class);

    @Resource private BookMapper bookMapper;
    @Resource private TaskRegistry registry;
    @Resource private AsyncTaskRunner asyncRunner;

    // ==================== 手动触发（转交独立 Bean，代理才生效）====================

    @Override
    public boolean recalcHeatAsync(String trigger) {
        if (!registry.tryAcquireHeat()) {
            log.debug("热度重算已在运行，本次跳过（trigger={}）", trigger);
            return false;
        }
        // 走 AsyncTaskRunner 的代理 → 任务进线程池 → 本方法立刻返回
        asyncRunner.recalcHeat();
        return true;
    }

    @Override
    public boolean syncChapterStatsAsync(String trigger) {
        if (!registry.tryAcquireStats()) {
            return false;
        }
        asyncRunner.syncChapterStats();
        return true;
    }

    // ==================== 定时任务 ====================

    /**
     * 每 10 分钟重算一次热度。
     *
     * <p>cron 六位：秒 分 时 日 月 周。
     * {@code 0 0/10 * * * ?} = 每小时的 0、10、20、30、40、50 分整。
     *
     * <p>定时任务本身就跑在独立的调度线程里，不再套 {@code @Async}：
     * 多套一层只会让「任务到底跑没跑」更难追踪，没有实际收益。
     */
    @Scheduled(cron = "0 0/10 * * * ?")
    public void scheduledHeat() {
        if (!registry.tryAcquireHeat()) {
            return;
        }
        TaskLog taskLog = registry.begin("重算热度", "SCHEDULED");
        try {
            int rows = bookMapper.recalcHeatAll();
            taskLog.success("更新 " + rows + " 本书");
            log.info("【定时任务】热度重算完成：{} 本，线程={}",
                    rows, Thread.currentThread().getName());
        } catch (Exception e) {
            taskLog.fail("失败：" + e.getMessage());
            log.error("【定时任务】热度重算失败", e);
        } finally {
            registry.releaseHeat();
        }
    }

    /**
     * 每天 03:30 校准章节统计。
     *
     * <p>放凌晨：这个任务要遍历全部书籍逐本 update，
     * 白天跑会和用户请求抢数据库连接。
     */
    @Scheduled(cron = "0 30 3 * * ?")
    public void scheduledStats() {
        if (!registry.tryAcquireStats()) {
            return;
        }
        TaskLog taskLog = registry.begin("校准章节统计", "SCHEDULED");
        try {
            List<Integer> ids = bookMapper.listAllIds();
            int fixed = 0;
            for (Integer id : ids) {
                fixed += bookMapper.syncChapterStats(id);
            }
            taskLog.success("校准 " + ids.size() + " 本书（影响 " + fixed + " 行）");
            log.info("【定时任务】章节统计校准完成：{} 本", ids.size());
        } catch (Exception e) {
            taskLog.fail("失败：" + e.getMessage());
            log.error("【定时任务】章节统计校准失败", e);
        } finally {
            registry.releaseStats();
        }
    }

    // ==================== 查询 ====================

    @Override
    public List<TaskLog> recentLogs() {
        return registry.recent();
    }

    @Override
    public boolean isBusy() {
        return registry.isBusy();
    }
}
