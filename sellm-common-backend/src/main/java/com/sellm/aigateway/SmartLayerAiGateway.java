package com.sellm.aigateway;

import com.sellm.anonymizer.AnonymizationResult;
import com.sellm.anonymizer.Anonymizer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

/**
 * 经 Python smart-layer 出网的 AiGateway 实现(平台模式)。
 *
 * <p>与 {@link DefaultAiGateway} 同样守三步红线:脱敏 → 调模型 → 还原,脱敏失败硬阻断不外联。
 * 区别仅在"调模型"那一跳:不在进程内调 {@link AiModel},而是 POST 脱敏后的 prompt 到
 * smart-layer {@code /v1/agents/assessment/invoke},由 Python 层编排 LLM。
 *
 * <p><b>红线</b>:出网的是 {@code [儿童N]/[学校N]} 占位符;还原映射 {@code restoreMap}
 * 只在本进程持有,Python 层永远看不到明文,也不还原。
 *
 * <p>传输自带 JDK HttpClient(强制 HTTP/1.1,与 {@code MilvusRagRetriever} 同款),
 * 不依赖 sellm-agent-common,避免 common-backend → agent-common 的反向依赖。
 */
public class SmartLayerAiGateway implements AiGateway {

    private final Anonymizer anonymizer;
    private final String baseUrl;
    private final int timeoutSeconds;
    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient httpClient;

    public SmartLayerAiGateway(Anonymizer anonymizer, String baseUrl, int timeoutSeconds) {
        this.anonymizer = anonymizer;
        this.baseUrl = baseUrl;
        this.timeoutSeconds = timeoutSeconds;
        this.httpClient = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(timeoutSeconds))
            .build();
    }

    @Override
    public String generate(PromptRequest request) {
        // 脱敏失败抛 AnonymizationException 直接上传播 → 硬阻断,不外联
        AnonymizationResult anonymized = anonymizer.anonymize(
            request.getPrompt(), request.getNames(), request.getSchools());

        String modelOutput;
        try {
            String body = json.writeValueAsString(Map.of(
                "task", "report",
                "prompt", anonymized.getAnonymizedText()));
            String resp = send("/v1/agents/assessment/invoke", body);
            modelOutput = extractContent(resp);
        } catch (RuntimeException e) {
            throw new AiGatewayException("smart-layer 评估 Agent 调用失败", e);
        } catch (Exception e) {
            throw new AiGatewayException("smart-layer 评估 Agent 调用失败", e);
        }

        return anonymizer.restore(modelOutput, anonymized.getRestoreMap());
    }

    /** 解析 smart-layer 响应,取生成文本(content / result 字段兼容)。 */
    private String extractContent(String resp) throws Exception {
        JsonNode root = json.readTree(resp);
        JsonNode content = root.get("content");
        if (content != null && !content.isNull()) return content.asText();
        JsonNode result = root.get("result");
        if (result != null && !result.isNull()) return result.asText();
        return resp;
    }

    /** POST jsonBody 到 baseUrl+path,非 2xx 抛异常。强制 HTTP/1.1。 */
    protected String send(String path, String jsonBody) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(baseUrl + path))
            .timeout(Duration.ofSeconds(timeoutSeconds))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
            .build();
        HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() / 100 != 2) {
            throw new AiGatewayException("smart-layer 返回非 2xx: " + resp.statusCode());
        }
        return resp.body();
    }
}
