package com.sellm.modelregistry;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * 密钥解析:把模型注册表里的 {@code api_key_ref}(别名)解析为真实 API key。
 *
 * <p><b>红线</b>:真实 key 永不入注册表/日志/响应。本解析器从环境变量
 * {@code SELLM_MODELKEY_<REF 大写>} 取值(或后续接 KMS/Vault)。
 * 别名缺失或对应 env 未配 → 返回 null(该模型视为不可用,调用方应跳过,不报错泄露)。
 *
 * <p>例:apiKeyRef="QWEN" → 读 env SELLM_MODELKEY_QWEN。
 */
@Component
public class ModelKeyResolver {

    private final Environment env;

    public ModelKeyResolver(Environment env) {
        this.env = env;
    }

    /** 解析别名为真实 key;无别名/未配置返回 null。 */
    public String resolve(String apiKeyRef) {
        if (apiKeyRef == null || apiKeyRef.isBlank()) {
            return null;
        }
        String key = "SELLM_MODELKEY_" + apiKeyRef.trim().toUpperCase();
        String val = env.getProperty(key);
        return (val == null || val.isBlank()) ? null : val;
    }

    /** 该模型是否有可用密钥(provider 需要 key 时调用方据此判断是否可路由)。 */
    public boolean hasKey(String apiKeyRef) {
        return resolve(apiKeyRef) != null;
    }
}
