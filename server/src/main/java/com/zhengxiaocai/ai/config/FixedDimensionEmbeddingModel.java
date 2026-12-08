package com.zhengxiaocai.ai.config;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

/**
 * 固定向量维度的 EmbeddingModel 包装器。
 *
 * <p>RedisVectorStore 初始化索引时会调用 {@code dimensions()}，
 * 默认实现会向远端 embedding 接口发探测请求；这里直接使用配置的维度。</p>
 */
public class FixedDimensionEmbeddingModel implements EmbeddingModel {

    private final EmbeddingModel delegate;
    private final int dimensions;

    /**
     * @param delegate   实际执行向量化的模型
     * @param dimensions 配置的向量维度
     */
    public FixedDimensionEmbeddingModel(EmbeddingModel delegate, int dimensions) {
        this.delegate = delegate;
        this.dimensions = dimensions;
    }

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        return this.delegate.call(request);
    }

    @Override
    public float[] embed(Document document) {
        return this.delegate.embed(document);
    }

    @Override
    public String getEmbeddingContent(Document document) {
        return this.delegate.getEmbeddingContent(document);
    }

    @Override
    public int dimensions() {
        return this.dimensions;
    }
}
