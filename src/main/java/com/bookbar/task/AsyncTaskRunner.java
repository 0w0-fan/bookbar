package com.bookbar.task;

import com.bookbar.config.AsyncConfig;
import com.bookbar.mapper.BookMapper;
import com.bookbar.pojo.TaskLog;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.List;

/**
 * 异步任务执行器。
 *
 * <p><b>为什么单独一个类</b>：{@code @Async} 靠 Spring AOP 代理实现。
 * 如果把 {@code @Async} 方法和调用它的方法写在同一个类里，
 * 内部调用（{@code this.xxx()}）绕过了代理，注解<b>完全不生效</b>，
 * 方法会同步执行——页面照样卡住，但代码看起来「用了 @Async」。
 * 这是最容易自欺欺人的一个坑，所以异步方法一律放在独立 Bean。
 *
 * <p>本类只负责「跑」，运行状态由 {@link TaskRegistry} 统一登记，
 * 后台页面查的就是那份状态。
 */
@Component
public class AsyncTaskRunner {

    private static final Logger log = LoggerFactory.getLogger(AsyncTaskRunner.class);

    @Resource private BookMapper bookMapper;
    @Resource private TaskRegistry registry;

    /**
     * 异步重算全部书籍热度。
     *
     * <p>调用方（Controller）会在本方法<b>真正开始执行前</b>就拿到返回值，
     * 因为任务被丢进了线程池队列。日志里的线程名会显示 {@code bookbar-async-N}。
     */
    @Async(AsyncConfig.EXECUTOR_NAME)
    public void recalcHeat() {
        TaskLog taskLog = registry.begin("重算热度", "MANUAL");
        try {
            long t0 = System.currentTimeMillis();
            int rows = bookMapper.recalcHeatAll();
            long cost = System.currentTimeMillis() - t0;
            taskLog.success("更新 " + rows + " 本书，耗时 " + cost + " ms");
            log.info("【异步任务】热度重算完成：{} 本，{} ms，线程={}",
                    rows, cost, Thread.currentThread().getName());
        } catch (Exception e) {
            taskLog.fail("失败：" + e.getMessage());
            log.error("【异步任务】热度重算失败", e);
        } finally {
            registry.releaseHeat();
        }
    }

    /**
     * 异步校准全部书籍的章节数与字数。
     *
     * <p>这个任务要遍历 50 本书逐本 update，是真耗时操作，
     * 同步执行会让后台页面转圈好几秒——异步的价值在这里体现得最明显。
     */
    @Async(AsyncConfig.EXECUTOR_NAME)
    public void syncChapterStats() {
        TaskLog taskLog = registry.begin("校准章节统计", "MANUAL");
        try {
            long t0 = System.currentTimeMillis();
            List<Integer> ids = bookMapper.listAllIds();
            int fixed = 0;
            for (Integer id : ids) {
                fixed += bookMapper.syncChapterStats(id);
            }
            long cost = System.currentTimeMillis() - t0;
            taskLog.success("校准 " + ids.size() + " 本书（影响 " + fixed + " 行），耗时 " + cost + " ms");
            log.info("【异步任务】章节统计校准完成：{} 本，{} ms，线程={}",
                    ids.size(), cost, Thread.currentThread().getName());
        } catch (Exception e) {
            taskLog.fail("失败：" + e.getMessage());
            log.error("【异步任务】章节统计校准失败", e);
        } finally {
            registry.releaseStats();
        }
    }
}
