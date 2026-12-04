package com.bookbar.pojo;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 任务执行记录（内存对象，不落库）。
 *
 * <p>为什么不建表：任务日志属于运行时观测数据，写库会污染业务表、
 * 还要额外建第 10 张表（任务规格是 9 张）。这里放在内存环形队列里，
 * 保留最近若干条，重启即清空——对「后台能看到任务跑了没」这个需求足够。
 */
public class TaskLog {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss");

    /** 任务名，如「重算热度」 */
    private final String name;

    /** 触发方式：SCHEDULED 定时 / MANUAL 手动 */
    private final String trigger;

    private final LocalDateTime startTime;

    private LocalDateTime endTime;

    /** RUNNING / SUCCESS / FAILED */
    private String status = "RUNNING";

    /** 结果摘要 */
    private String message = "";

    public TaskLog(String name, String trigger) {
        this.name = name;
        this.trigger = trigger;
        this.startTime = LocalDateTime.now();
    }

    public void success(String message) {
        this.status = "SUCCESS";
        this.message = message;
        this.endTime = LocalDateTime.now();
    }

    public void fail(String message) {
        this.status = "FAILED";
        this.message = message;
        this.endTime = LocalDateTime.now();
    }

    public String getName() { return name; }

    public String getTrigger() { return trigger; }

    public String getStatus() { return status; }

    public String getMessage() { return message; }

    public String getStartTimeText() {
        return startTime == null ? "" : startTime.format(FMT);
    }

    /** 耗时毫秒；未结束时返回已运行时长。 */
    public long getElapsedMs() {
        LocalDateTime end = endTime == null ? LocalDateTime.now() : endTime;
        return java.time.Duration.between(startTime, end).toMillis();
    }

    public boolean isRunning() {
        return "RUNNING".equals(status);
    }
}
