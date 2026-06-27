package com.sellm.rag;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 向量检索:HTTP 调 Python smart-layer /v1/rag/retrieve(embedding + Milvus)。
 * 失败/超时/空结果 → 降级到关键词 DbRagRetriever。HTTP/1.1 避免 HTTP/2 协商卡死。
 * 由 RagConfig 在 sellm.rag.provider=vector 时装配为 @Primary。
 */
public class MilvusRagRetriever implements RagRetriever {

    private final String baseUrl;
    private final DbRagRetriever fallback;
    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder()
        .version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(5)).build();

    public MilvusRagRetriever(String baseUrl, DbRagRetriever fallback) {
        this.baseUrl = baseUrl;
        this.fallback = fallback;
    }

    @Override
    public List<KnowledgeDoc> retrieve(String query, int topK) {
        return retrieveByCategory(query, null, topK);
    }

    @Override
    public List<KnowledgeDoc> retrieveByCategory(String query, String category, int topK) {
        try {
            var body = json.createObjectNode();
            body.put("query", query == null ? "" : query);
            if (category != null && !category.isBlank()) body.put("category", category);
            body.put("topK", topK);
            HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl.replaceAll("/+$", "") + "/v1/rag/retrieve"))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                .build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) return fallbackRetrieve(query, category, topK);
            JsonNode docs = json.readTree(resp.body()).path("docs");
            if (!docs.isArray() || docs.isEmpty()) return fallbackRetrieve(query, category, topK);
            List<KnowledgeDoc> out = new ArrayList<>();
            for (JsonNode d : docs) {
                out.add(new KnowledgeDoc(
                    d.path("docId").asText(""), d.path("category").asText(null),
                    d.path("content").asText(""), d.path("source").asText(null)));
            }
            return out;
        } catch (Exception e) {
            return fallbackRetrieve(query, category, topK);
        }
    }

    private List<KnowledgeDoc> fallbackRetrieve(String query, String category, int topK) {
        return fallback.retrieveByCategory(query, category, topK);
    }
}
