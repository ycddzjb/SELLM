package com.sellm.modelregistry;

/**
 * 模型注册表条目 —— 一个可路由的模型(按模态+档位分工)。
 *
 * <p>模型清单从配置搬到此表,运行时动态路由 + 后台热更。密钥永不入库:
 * {@code apiKeyRef} 存别名,真实 key 由 {@link ModelKeyResolver} 从 env/密钥管理取。
 */
public class ModelRegistryEntry {
    private Long id;
    private String name;            // 展示名
    private String modality;        // TEXT|IMAGE|VIDEO|AUDIO|ASR|EMBEDDING|VISION
    private String tier;            // FAST|STANDARD|POWERFUL
    private String provider;        // openai-compatible|wanx|...
    private String baseUrl;
    private String modelId;
    private String apiKeyRef;       // 密钥别名,⚠️非明文
    private Boolean enabled;
    private Integer priority;
    private java.math.BigDecimal costPer1k;
    private Integer avgLatencyMs;
    private String capabilityJson;

    public ModelRegistryEntry() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getModality() { return modality; }
    public void setModality(String modality) { this.modality = modality; }
    public String getTier() { return tier; }
    public void setTier(String tier) { this.tier = tier; }
    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }
    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
    public String getModelId() { return modelId; }
    public void setModelId(String modelId) { this.modelId = modelId; }
    public String getApiKeyRef() { return apiKeyRef; }
    public void setApiKeyRef(String apiKeyRef) { this.apiKeyRef = apiKeyRef; }
    public Boolean getEnabled() { return enabled; }
    public void setEnabled(Boolean enabled) { this.enabled = enabled; }
    public Integer getPriority() { return priority; }
    public void setPriority(Integer priority) { this.priority = priority; }
    public java.math.BigDecimal getCostPer1k() { return costPer1k; }
    public void setCostPer1k(java.math.BigDecimal costPer1k) { this.costPer1k = costPer1k; }
    public Integer getAvgLatencyMs() { return avgLatencyMs; }
    public void setAvgLatencyMs(Integer avgLatencyMs) { this.avgLatencyMs = avgLatencyMs; }
    public String getCapabilityJson() { return capabilityJson; }
    public void setCapabilityJson(String capabilityJson) { this.capabilityJson = capabilityJson; }
}
