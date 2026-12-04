package com.bookbar.task;

import com.bookbar.pojo.TaskLog;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 任务运行状态登记处（内存，不落库）。
 *
 * <p>单独抽出来的原因：{@code @Async} 方法必须放在<b>独立的 Bean</b> 里
 * 才能被 Spring 代理拦截（同类内部调用不走代理，会退化成同步执行）。
 * 而任务状态需要被「异步执行方」和「页面查询方」同时访问，
 * 所以状态本身也独立成一个 Bean，两边共享。
 */
@Component
public class TaskRegistry {

    /** 最多保留多少条记录 */
    private static final int MAX_LOGS = 50;

    private final Deque<TaskLog> logs = new ConcurrentLinkedDeque<>();

    /** 两个任务的运行中标记，防止连点重复提交 */
    private final AtomicBoolean heatRunning = new AtomicBoolean(false);
    private final AtomicBoolean statsRunning = new AtomicBoolean(false);

    /** 尝试占用热度任务；返回 false 表示已有同类任务在跑。 */
    public boolean tryAcquireHeat() {
        return heatRunning.compareAndSet(false, true);
    }

    public void releaseHeat() {
        heatRunning.set(false);
    }

    public boolean tryAcquireStats() {
        return statsRunning.compareAndSet(false, true);
    }

    public void releaseStats() {
        statsRunning.set(false);
    }

    /** 登记一条新任务记录（状态 RUNNING），返回该记录供后续回填结果。 */
    public TaskLog begin(String name, String trigger) {
        TaskLog taskLog = new TaskLog(name, trigger);
        logs.addFirst(taskLog);
        while (logs.size() > MAX_LOGS) {
            logs.removeLast();
        }
        return taskLog;
    }

    public List<TaskLog> recent() {
        return new ArrayList<>(logs);
    }

    public boolean isBusy() {
        return heatRunning.get() || statsRunning.get();
    }
}
