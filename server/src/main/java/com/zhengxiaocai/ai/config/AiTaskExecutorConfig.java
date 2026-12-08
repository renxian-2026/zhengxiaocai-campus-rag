package com.zhengxiaocai.ai.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * AI 相关后台任务线程池配置。
 *
 * <p>为 {@code KnowledgeService} 的文档向量化提供独立线程池，避免阻塞请求线程。</p>
 */
@Configuration
public class AiTaskExecutorConfig {

    /**
     * 知识库向量化专用线程池。
     *
     * @return 任务执行器
     */
    @Bean("knowledgeTaskExecutor")
    public TaskExecutor knowledgeTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("kb-vector-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(60);
        executor.initialize();
        return executor;
    }
}
