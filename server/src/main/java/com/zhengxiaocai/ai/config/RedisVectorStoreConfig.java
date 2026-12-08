package com.zhengxiaocai.ai.config;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.redis.RedisVectorStore;
import org.springframework.ai.vectorstore.redis.autoconfigure.RedisVectorStoreProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import redis.clients.jedis.DefaultJedisClientConfig;
import redis.clients.jedis.RedisClient;

/**
 * Redis 向量库手动配置。
 *
 * <p>Spring Boot 4 默认使用 Lettuce，不会创建 JedisConnectionFactory；
 * Spring AI 2.0.1 的 Redis 自动配置依赖 RedisClient，因此在此显式注册 VectorStore。</p>
 */
@Configuration
@EnableConfigurationProperties(RedisVectorStoreProperties.class)
public class RedisVectorStoreConfig {

    /**
     * 创建向量库专用的 Jedis RedisClient。
     *
     * @param host     Redis 主机
     * @param port     Redis 端口
     * @param password Redis 密码，可为空
     * @return RedisClient
     */
    @Bean(destroyMethod = "close")
    public RedisClient redisClient(@Value("${spring.data.redis.host:127.0.0.1}") String host,
                                   @Value("${spring.data.redis.port:6379}") int port,
                                   @Value("${spring.data.redis.password:}") String password) {
        DefaultJedisClientConfig.Builder configBuilder = DefaultJedisClientConfig.builder();
        if (StringUtils.hasText(password)) {
            configBuilder.password(password);
        }
        return RedisClient.builder()
                .hostAndPort(host, port)
                .clientConfig(configBuilder.build())
                .build();
    }

    /**
     * 注册 Redis 向量库，供知识库入库与 RAG 检索使用。
     *
     * @param redisClient    Jedis 客户端
     * @param embeddingModel 嵌入模型
     * @param properties     向量库配置
     * @return RedisVectorStore
     */
    @Bean
    public RedisVectorStore vectorStore(RedisClient redisClient, EmbeddingModel embeddingModel,
                                        RedisVectorStoreProperties properties) {
        return RedisVectorStore.builder(redisClient, embeddingModel)
                .indexName(properties.getIndexName())
                .prefix(properties.getPrefix())
                .initializeSchema(properties.isInitializeSchema())
                .vectorAlgorithm(RedisVectorStore.Algorithm.HNSW)
                .distanceMetric(RedisVectorStore.DistanceMetric.COSINE)
                .metadataFields(
                        RedisVectorStore.MetadataField.tag("docId"),
                        RedisVectorStore.MetadataField.text("docName"),
                        RedisVectorStore.MetadataField.tag("fileType")
                )
                .build();
    }
}
