package com.bookbar.service;

import com.bookbar.pojo.TaskLog;

import java.util.List;

/**
 * 后台任务服务（阶段 6 · C 档异步能力）。
 *
 * <p>两条触发路径共用同一段业务逻辑：
 * <ul>
 *   <li><b>手动</b>：后台点按钮 → {@code @Async} 立即返回，任务在线程池里跑；</li>
 *   <li><b>定时</b>：{@code @Scheduled} 按 cron 自动跑。</li>
 * </ul>
 * 分开成两个方法而不是一个，是因为 {@code @Async} 和 {@code @Scheduled}
 * 对返回值和异常处理的要求不同，混在一起容易出问题。
 */
public interface TaskService {

    /**
     * 异步重算全部书籍热度。
     *
     * <p>注意：这是 {@code @Async} 方法，<b>调用后立即返回</b>，
     * 真正执行发生在线程池里。调用方拿不到结果，只能通过 {@link #recentLogs()} 查状态。
     *
     * @return 是否成功提交（false 表示已有同类任务在跑，本次跳过）
     */
    boolean recalcHeatAsync(String trigger);

    /**
     * 异步校准全部书籍的章节数与字数。
     *
     * @return 是否成功提交
     */
    boolean syncChapterStatsAsync(String trigger);

    /** 最近的任务执行记录，最新的在前。 */
    List<TaskLog> recentLogs();

    /** 是否有任务正在运行（页面上据此禁用按钮）。 */
    boolean isBusy();
}
