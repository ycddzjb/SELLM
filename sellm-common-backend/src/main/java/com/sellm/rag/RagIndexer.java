package com.sellm.rag;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

/**
 * 向量模式下启动时把 knowledge_doc(MySQL,源数据)全量灌入 Milvus(经 Python /v1/rag/index,幂等)。
 * keyword 模式跳过。失败仅日志,不阻断启动(降级关键词仍可用)。
 */
@Component
public class RagIndexer implements ApplicationRunner {

    private final KnowledgeDocMapper mapper;
    private final String provider;
    private final String smartLayerUrl;
    private final ObjectMapper json = new ObjectMapper();

    public RagIndexer(KnowledgeDocMapper mapper,
                      @Value("${sellm.rag.provider:keyword}") String provider,
                      @Value("${sellm.smart-layer.base-url:http://localhost:8090}") String smartLayerUrl) {
        this.mapper = mapper;
        this.provider = provider;
        this.smartLayerUrl = smartLayerUrl;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!"vector".equalsIgnoreCase(provider)) return;
        try {
            List<KnowledgeDoc> docs = mapper.findAll();
            if (docs.isEmpty()) return;
            ObjectNode body = json.createObjectNode();
            ArrayNode arr = body.putArray("docs");
            for (KnowledgeDoc d : docs) {
                ObjectNode o = arr.addObject();
                o.put("docId", d.getDocId());
                o.put("category", d.getCategory());
                o.put("content", d.getContent());
                o.put("source", d.getSource());
            }
            HttpClient http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(5)).build();
            HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(smartLayerUrl.replaceAll("/+$", "") + "/v1/rag/index"))
                .timeout(Duration.ofSeconds(120))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                .build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            System.out.println("[RagIndexer] 灌库 Milvus: " + resp.statusCode() + " " + resp.body());
        } catch (Exception e) {
            System.out.println("[RagIndexer] 灌库失败(降级关键词,不阻断启动): " + e.getMessage());
        }
    }
}
