package com.bookbar.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.Arrays;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * 异步与定时任务配置（C 档要求项）。
 *
 * <p>三件事：
 * <ol>
 *   <li>{@code @EnableAsync} 打开 {@code @Async} 支持；</li>
 *   <li>{@code @EnableScheduling} 打开 {@code @Scheduled} 支持；</li>
 *   <li>自定义线程池，<b>不用</b> Spring 默认的 {@code SimpleAsyncTaskExecutor}。</li>
 * </ol>
 *
 * <p>为什么必须自定义线程池：Spring Boot 默认的 {@code SimpleAsyncTaskExecutor}
 * 是「来一个任务起一个线程」，<b>没有上限</b>。后台点几次「重算热度」就可能把线程数堆上去，
 * 在答辩机上很容易把内存吃满。这里固定核心/最大线程数与队列长度，用
 * {@code CallerRunsPolicy} 兜底：队列满了就让调用线程自己跑，
 * 任务不会丢，只是变慢——比直接抛 RejectedExecutionException 更符合后台场景。
 */
@Configuration
@EnableAsync
@EnableScheduling
public class AsyncConfig implements AsyncConfigurer {

    private static final Logger log = LoggerFactory.getLogger(AsyncConfig.class);

    /** 线程池 Bean 名，{@code @Async("bookbarExecutor")} 按名字取用。 */
    public static final String EXECUTOR_NAME = "bookbarExecutor";

    @Bean(name = EXECUTOR_NAME)
    public Executor bookbarExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(100);
        executor.setKeepAliveSeconds(60);
        // 线程名带前缀，日志里一眼能区分是哪个线程跑的
        executor.setThreadNamePrefix("bookbar-async-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        // 关闭时等待在途任务跑完，避免统计数据算到一半被打断
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        log.info("异步线程池已初始化：core={}, max={}, queue={}",
                executor.getCorePoolSize(), executor.getMaxPoolSize(), executor.getQueueCapacity());
        return executor;
    }

    /**
     * {@code @Async} 方法抛出的异常不会传播给调用方（调用方早就返回了），
     * 默认只会打一条警告。这里显式记录，否则任务失败了在日志里很难找。
     */
    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return (ex, method, params) ->
                log.error("异步任务异常：method={}, params={}", method.getName(),
                        Arrays.toString(params), ex);
    }
}
