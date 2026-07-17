package com.sellm.aigateway;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** AI 模型配置(sellm.ai.*)。默认 provider=mock,不外联;配置 openai+apiKey 才启用真实模型。 */
@ConfigurationProperties(prefix = "sellm.ai")
public class AiProperties {
    private String provider = "mock";   // mock | openai
    private String baseUrl = "";        // 如 https://api.openai.com 或兼容服务地址
    private String apiKey = "";
    private String model = "gpt-4o-mini";
    private int timeoutSeconds = 60;    // 整体请求超时;大模型生成长报告常需 20-40s

    /**
     * AiGateway 装配模式:
     * inproc(默认)→ DefaultAiGateway,进程内调 AiModel(单体/过渡,行为不变);
     * smartlayer  → SmartLayerAiGateway,经 Python smart-layer 出网(平台收口)。
     */
    private String gatewayMode = "inproc";
    /** smartlayer 模式下 Python 智能层基址(与各 Agent 共用 sellm.smart-layer.base-url 对齐)。 */
    private String smartLayerBaseUrl = "http://localhost:8090";

    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }
    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
    public String getApiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public int getTimeoutSeconds() { return timeoutSeconds; }
    public void setTimeoutSeconds(int timeoutSeconds) { this.timeoutSeconds = timeoutSeconds; }
    public String getGatewayMode() { return gatewayMode; }
    public void setGatewayMode(String gatewayMode) { this.gatewayMode = gatewayMode; }
    public String getSmartLayerBaseUrl() { return smartLayerBaseUrl; }
    public void setSmartLayerBaseUrl(String smartLayerBaseUrl) { this.smartLayerBaseUrl = smartLayerBaseUrl; }
}
