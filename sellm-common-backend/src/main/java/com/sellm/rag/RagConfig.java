package com.sellm.rag;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * RAG 主检索装配:sellm.rag.provider=vector → MilvusRagRetriever(HTTP 调 Python,含关键词降级);
 * 否则(默认 keyword)→ DbRagRetriever 关键词检索。切换不影响 6 处调用方与 RagRetriever 接口。
 */
@Configuration
public class RagConfig {

    @Bean
    @Primary
    public RagRetriever primaryRagRetriever(
            @Value("${sellm.rag.provider:keyword}") String provider,
            @Value("${sellm.smart-layer.base-url:http://localhost:8090}") String smartLayerUrl,
            DbRagRetriever dbRagRetriever) {
        if ("vector".equalsIgnoreCase(provider)) {
            return new MilvusRagRetriever(smartLayerUrl, dbRagRetriever);
        }
        return dbRagRetriever;
    }
}
