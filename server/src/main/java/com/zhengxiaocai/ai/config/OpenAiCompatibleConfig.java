package com.zhengxiaocai.ai.config;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.ai.openai.http.okhttp.OpenAiHttpClientBuilderCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * OpenAI 兼容接口适配：补齐 embedding usage 字段，并固定向量维度。
 */
@Configuration
public class OpenAiCompatibleConfig {

    /**
     * 注册 OkHttp 拦截器：兼容缺少 prompt_tokens 的 embedding 响应，并为聊天请求开启百炼联网搜索。
     *
     * @return HTTP 客户端定制器
     */
    @Bean
    public OpenAiHttpClientBuilderCustomizer embeddingUsageCompatCustomizer() {
        return builder -> builder
                .interceptor(new EmbeddingUsageCompatInterceptor())
                .interceptor(new EnableSearchInterceptor());
    }

    /**
     * 使用配置中的维度覆盖默认探测逻辑。
     *
     * @param openAiEmbeddingModel 自动配置的 OpenAI embedding 模型（指向百炼 text-embedding-v4）
     * @param dimensions           向量维度
     * @return 带固定维度的 EmbeddingModel
     */
    @Bean
    @Primary
    public EmbeddingModel embeddingModel(OpenAiEmbeddingModel openAiEmbeddingModel,
                                         @Value("${spring.ai.openai.embedding.options.dimensions:2048}") int dimensions) {
        return new FixedDimensionEmbeddingModel(openAiEmbeddingModel, dimensions);
    }
}
